//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import com.sun.management.OperatingSystemMXBean;
import dev.elifian.chaoslib.core.util.ChaosDigests;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryNotEmptyException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystemNotFoundException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.CodeSource;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.Library;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * {@link ChaosGlCompileHelper} processes that build the programs the render thread misses in the program cache. Started
 * at the first request, stopped after {@link #IDLE_SECONDS} without one, so a warm load starts none. A free helper takes
 * the oldest request. A helper that cannot start, or whose GPU differs from the game's (hybrid laptops), turns the pool
 * off for the session; every request it held goes back to the game as a local build.
 */
final class ChaosGlCompilePool {
    private static final Logger LOGGER = LoggerFactory.getLogger("ChaosLib/GPU");
    private static final int MAX_HELPERS = 4;
    // A helper holds about 350 MB resident with the driver loaded.
    private static final long HELPER_MEMORY_BYTES = 512L << 20;
    private static final long RESERVED_MEMORY_BYTES = 1L << 30;
    private static final long IDLE_SECONDS = 10;
    private static final long EXIT_WAIT_SECONDS = 2;
    private static final int STREAM_BUFFER_BYTES = 1 << 16;
    private static final List<Class<?>> HELPER_CLASSES = List.of(ChaosGlCompileHelper.class, ChaosGlCompileProtocol.class);
    /** Classes whose jars the helper loads LWJGL from: core, GLFW, OpenGL. */
    private static final List<Class<?>> LIBRARY_CLASSES = List.of(Library.class, GLFW.class, GL.class);

    /** Where helper classes and copies of jars that live inside a loader's own file system go. */
    private final Supplier<Path> directory;
    private final BooleanSupplier isEnabled;
    private final LinkedBlockingDeque<Job> queue = new LinkedBlockingDeque<>();
    private final Object lock = new Object();
    private final Object commandLock = new Object();
    /** Helpers started and not yet stopped; guarded by {@link #lock}. */
    private int helpers;
    private int maxHelpers;
    private volatile boolean isBroken;
    /** Set on the render thread before the first helper thread starts. */
    private ChaosGlCompileProtocol.@Nullable Hello identity;
    private List<String> contextArguments = List.of();
    /** Resolved by the first helper thread; guarded by {@link #commandLock}. */
    private @Nullable List<String> command;
    private List<Path> classpath = List.of();

    ChaosGlCompilePool(Supplier<Path> directory, BooleanSupplier isEnabled) {
        this.directory = directory;
        this.isEnabled = isEnabled;
    }

    /** Queues a build; null when the pool is off, then the caller builds in the game. Render thread only. */
    @Nullable Job submit(ChaosGlCompileProtocol.Request request) {
        if (this.isBroken || !this.isEnabled.getAsBoolean()) return null;
        if (this.identity == null && !this.prepare()) return null;
        Job job = new Job(request);
        synchronized (this.lock) {
            if (this.isBroken) return null;
            this.queue.add(job);
            // One miss at draw time starts one helper; a warmup's burst starts them all.
            while (this.helpers < Math.min(this.maxHelpers, this.queue.size())) {
                this.helpers++;
                startHelper();
            }
        }
        return job;
    }

    /**
     * Waits for a build the caller needs now, moving it to the front of the queue. Returns the cache entry, or null when
     * the build failed, went back to the game or took longer than timeout; the caller then builds in the game.
     */
    byte @Nullable [] await(Job job, long timeoutNanos) {
        // Under the lock: a helper that finds the queue empty between the two steps would stop and leave the job unserved.
        synchronized (this.lock) {
            if (this.queue.removeFirstOccurrence(job)) this.queue.addFirst(job);
        }
        try {
            return job.entry.get(timeoutNanos, TimeUnit.NANOSECONDS);
        } catch (TimeoutException exception) {
            LOGGER.warn("Shader compile helper took over {} ms, building in the game", TimeUnit.NANOSECONDS.toMillis(timeoutNanos));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException exception) {
            throw new IllegalStateException("Shader compile job never fails exceptionally", exception);
        }
        cancel(job);
        return null;
    }

    void cancel(Job job) {
        job.entry.cancel(false);
        this.queue.remove(job);
    }

    /** Helpers for processors and free memory: the render and server threads keep half the cores. */
    static int helperCount(int processors, long availableMemoryBytes) {
        long byMemory = Math.max(0L, (availableMemoryBytes - RESERVED_MEMORY_BYTES) / HELPER_MEMORY_BYTES);
        return (int) Math.min(byMemory, Math.min(MAX_HELPERS, Math.max(1, processors / 2)));
    }

    private boolean prepare() {
        this.maxHelpers = helperCount(Runtime.getRuntime().availableProcessors(), availableMemory());
        if (this.maxHelpers == 0) {
            this.isBroken = true;
            LOGGER.info("Shader compile helpers off: not enough free memory");
            return false;
        }
        this.identity = new ChaosGlCompileProtocol.Hello(GL11.glGetString(GL11.GL_VENDOR), GL11.glGetString(GL11.GL_RENDERER), GL11.glGetString(GL11.GL_VERSION));
        long window = GLFW.glfwGetCurrentContext();
        this.contextArguments = Stream.of(GLFW.GLFW_CONTEXT_VERSION_MAJOR, GLFW.GLFW_CONTEXT_VERSION_MINOR, GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_FORWARD_COMPAT)
                .map(attribute -> Integer.toString(GLFW.glfwGetWindowAttrib(window, attribute)))
                .toList();
        LOGGER.info("Shader compile helpers: up to {} processes", this.maxHelpers);
        return true;
    }

    private void startHelper() {
        Thread thread = new Thread(this::serve, "ChaosLib shader compile helper");
        thread.setDaemon(true);
        thread.start();
    }

    /** Runs one helper process until it idles out or fails. */
    private void serve() {
        Process process = null;
        Job job = null;
        boolean isReady = false;
        try {
            ProcessBuilder builder = new ProcessBuilder(command()).redirectError(ProcessBuilder.Redirect.INHERIT);
            // The helper builds one program at a time; the driver's own threads only add contention.
            builder.environment().put("__GL_THREADED_OPTIMIZATIONS", "0");
            process = builder.start();
            DataOutputStream out = new DataOutputStream(new BufferedOutputStream(process.getOutputStream(), STREAM_BUFFER_BYTES));
            DataInputStream in = new DataInputStream(new BufferedInputStream(process.getInputStream(), STREAM_BUFFER_BYTES));
            ChaosGlCompileProtocol.Hello hello = ChaosGlCompileProtocol.readHello(in);
            if (!hello.equals(this.identity)) throw new IOException("helper context " + hello + " differs from the game's " + this.identity);
            isReady = true;
            while ((job = take()) != null) {
                ChaosGlCompileProtocol.writeRequest(out, job.request);
                out.flush();
                job.entry.complete(ChaosGlCompileProtocol.readAnswer(in));
            }
        } catch (IOException | InterruptedException | RuntimeException exception) {
            lose(job, isReady, exception);
        } finally {
            if (process != null) stop(process);
        }
    }

    /** The next build, or null once the queue stayed empty for the idle time and this helper may stop. */
    private @Nullable Job take() throws InterruptedException {
        while (true) {
            Job job = this.queue.pollFirst(IDLE_SECONDS, TimeUnit.SECONDS);
            if (job == null) {
                synchronized (this.lock) {
                    if (!this.queue.isEmpty()) continue;
                    this.helpers--;
                    return null;
                }
            }
            if (!job.entry.isDone()) return job;
        }
    }

    /** A helper that never got ready turns the pool off; one that died while ready is replaced while work remains. */
    private void lose(@Nullable Job job, boolean wasReady, Exception exception) {
        if (job != null) job.entry.complete(null);
        synchronized (this.lock) {
            this.helpers--;
            if (!wasReady) {
                if (!this.isBroken) LOGGER.warn("Shader compile helpers off, programs build in the game", exception);
                this.isBroken = true;
                for (Job queued = this.queue.poll(); queued != null; queued = this.queue.poll()) queued.entry.complete(null);
                return;
            }
            LOGGER.warn("Shader compile helper stopped", exception);
            if (!this.queue.isEmpty()) {
                this.helpers++;
                startHelper();
            }
        }
    }

    /** Closing its input ends the helper; one that does not exit in time is killed. */
    private static void stop(Process process) {
        try {
            process.getOutputStream().close();
            if (!process.waitFor(EXIT_WAIT_SECONDS, TimeUnit.SECONDS)) process.destroyForcibly();
        } catch (IOException | InterruptedException exception) {
            process.destroyForcibly();
        }
    }

    private List<String> command() throws IOException {
        synchronized (this.commandLock) {
            // A player may delete the cache folder while the game runs; a failed extraction turns the helpers off.
            if (this.command == null || !this.classpath.stream().allMatch(Files::exists)) this.command = launchCommand();
            return this.command;
        }
    }

    /**
     * The game's own java with a small heap, LWJGL from the jars the game loaded it from and the natives it loaded: LWJGL
     * keeps the folder it extracted them to in {@code org.lwjgl.librarypath}, which the helper inherits with every other
     * {@code org.lwjgl} property.
     */
    private List<String> launchCommand() throws IOException {
        Path root = this.directory.get().resolve("helper");
        Files.createDirectories(root);
        Set<Path> classpath = new LinkedHashSet<>();
        classpath.add(extractHelperClasses(root));
        for (Class<?> library : LIBRARY_CLASSES) classpath.add(codeSource(library, root));
        this.classpath = List.copyOf(classpath);
        String java = ProcessHandle.current().info().command().orElseGet(() -> Path.of(System.getProperty("java.home"), "bin", "java").toString());
        List<String> command = new ArrayList<>(List.of(java, "-Xms8m", "-Xmx128m", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-XX:-UsePerfData"));
        for (String property : System.getProperties().stringPropertyNames()) {
            if (property.startsWith("org.lwjgl.") || property.equals("java.library.path")) command.add("-D" + property + "=" + System.getProperty(property));
        }
        command.add("-cp");
        command.add(String.join(System.getProperty("path.separator"), classpath.stream().map(Path::toString).toList()));
        command.add(ChaosGlCompileHelper.class.getName());
        command.addAll(this.contextArguments);
        return command;
    }

    /**
     * Copies the helper's classes out through their own class loader into a folder named by their digest: ChaosLib may
     * load from a jar nested in another mod's jar, a module layer or a remapped copy that no other process can open.
     */
    private static Path extractHelperClasses(Path root) throws IOException {
        Map<String, byte[]> classes = new LinkedHashMap<>();
        for (Class<?> type : HELPER_CLASSES) readClass(type, classes);
        MessageDigest digest = ChaosDigests.sha256();
        for (Map.Entry<String, byte[]> type : classes.entrySet()) {
            digest.update(type.getKey().getBytes(StandardCharsets.UTF_8));
            digest.update(type.getValue());
        }
        Path folder = root.resolve("classes-" + HexFormat.of().formatHex(digest.digest(), 0, 8));
        if (Files.isDirectory(folder)) return folder;
        Path temporary = Files.createTempDirectory(root, "classes");
        for (Map.Entry<String, byte[]> type : classes.entrySet()) {
            Path file = temporary.resolve(type.getKey());
            Files.createDirectories(file.getParent());
            Files.write(file, type.getValue());
        }
        moveOrDiscard(temporary, folder);
        return folder;
    }

    private static void readClass(Class<?> type, Map<String, byte[]> classes) throws IOException {
        String name = type.getName().replace('.', '/') + ".class";
        try (InputStream in = type.getResourceAsStream('/' + name)) {
            if (in == null) throw new IOException("Cannot read " + name);
            classes.put(name, in.readAllBytes());
        }
        for (Class<?> nested : type.getDeclaredClasses()) readClass(nested, classes);
    }

    /** The jar or folder type loads from; one inside a loader's own file system is copied out first. */
    private static Path codeSource(Class<?> type, Path root) throws IOException {
        CodeSource source = type.getProtectionDomain().getCodeSource();
        if (source == null) throw new IOException("No code source for " + type.getName());
        URI location;
        try {
            location = source.getLocation().toURI();
        } catch (URISyntaxException exception) {
            throw new IOException(exception);
        }
        String text = location.toString();
        if (location.getScheme().equals("jar")) location = URI.create(text.substring("jar:".length(), text.indexOf("!/")));
        Path path;
        try {
            path = Path.of(location);
        } catch (IllegalArgumentException | FileSystemNotFoundException exception) {
            throw new IOException("Cannot open " + text, exception);
        }
        if (path.getFileSystem() == FileSystems.getDefault()) return path;
        Path folder = root.resolve("jar-" + HexFormat.of().formatHex(ChaosDigests.sha256().digest(text.getBytes(StandardCharsets.UTF_8)), 0, 8));
        if (Files.isDirectory(folder)) return folder;
        Path temporary = Files.createTempDirectory(root, "jar");
        try (Stream<Path> files = Files.walk(path)) {
            for (Path file : (Iterable<Path>) files::iterator) {
                Path target = temporary.resolve(path.relativize(file).toString());
                if (Files.isDirectory(file)) Files.createDirectories(target);
                else Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        moveOrDiscard(temporary, folder);
        return folder;
    }

    /** Another game sharing the folder may have moved its copy in first; either copy is the same. */
    private static void moveOrDiscard(Path temporary, Path folder) throws IOException {
        try {
            Files.move(temporary, folder, StandardCopyOption.ATOMIC_MOVE);
        } catch (FileAlreadyExistsException | DirectoryNotEmptyException exception) {
            try (Stream<Path> files = Files.walk(temporary)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
            }
        }
    }

    // MemFree leaves out the page cache the kernel hands back on demand; MemAvailable counts it.
    private static long availableMemory() {
        Path meminfo = Path.of("/proc/meminfo");
        if (Files.isReadable(meminfo)) {
            try (Stream<String> lines = Files.lines(meminfo)) {
                String available = lines.filter(line -> line.startsWith("MemAvailable:")).findFirst().orElse(null);
                if (available != null) return Long.parseLong(available.replaceAll("\\D", "")) << 10;
            } catch (IOException exception) {
                LOGGER.debug("Cannot read {}", meminfo, exception);
            }
        }
        return ((OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean()).getFreeMemorySize();
    }

    /** One program build; its entry completes with the cache entry, or null when the game must build it. */
    static final class Job {
        private final ChaosGlCompileProtocol.Request request;
        private final CompletableFuture<byte[]> entry = new CompletableFuture<>();

        private Job(ChaosGlCompileProtocol.Request request) {
            this.request = request;
        }

        boolean isDone() {
            return this.entry.isDone();
        }

        /** The cache entry once {@link #isDone()}; null when the game must build the program. */
        byte @Nullable [] entry() {
            return this.entry.getNow(null);
        }
    }
}
