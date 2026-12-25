//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import dev.elifian.chaoslib.core.util.ChaosDigests;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuDiskCache;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipelineDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuResourceBinding;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuShaderSource;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.ARBGetProgramBinary;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLCapabilities;
import org.lwjgl.system.MemoryUtil;

/**
 * Linked programs: live program objects shared by every pipeline built from the same key while one uses them, and their
 * binaries on disk across launches. Disk keys mix the driver identity into the source digest, so a driver update misses
 * instead of feeding the driver a stale binary.
 */
final class ChaosGlProgramCache {
    /** A binary larger than this is not worth keeping. */
    private static final long MAX_BINARY_BYTES = 64L << 20;
    // Compressed bytes: one dimension of a heavy shader pack takes about 3.5 MB, and 966 entries of five packs 14.4 MB.
    private static final long MAX_DISK_BYTES = 32L << 20;

    /** Resolved on first use, after the host has set up its directories. */
    private final Supplier<Path> directory;
    private final ChaosGlDeletionQueue deletions;
    private final Map<String, ChaosGlProgram> programs = new HashMap<>();
    private boolean isAvailable;
    private boolean isInitialized;
    private String driverIdentity;
    private ChaosGpuDiskCache disk;

    ChaosGlProgramCache(Supplier<Path> directory, ChaosGlDeletionQueue deletions) {
        this.directory = directory;
        this.deletions = deletions;
    }

    private record Binary(int format, ByteBuffer data) {
    }

    /** Everything the linked program depends on: stage sources, attribute, output and resource bindings, varyings. */
    String key(ChaosGpuPipelineDescriptor descriptor) {
        initialize();
        MessageDigest digest = ChaosDigests.sha256();
        updateStage(digest, "compute", descriptor.compute());
        updateStage(digest, "vertex", descriptor.vertex());
        updateStage(digest, "tessellation control", descriptor.tessellationControl());
        updateStage(digest, "tessellation evaluation", descriptor.tessellationEvaluation());
        updateStage(digest, "geometry", descriptor.geometry());
        updateStage(digest, "fragment", descriptor.fragment());
        updateLocations(digest, "attribute", descriptor.attributeLocations());
        updateLocations(digest, "output", descriptor.fragmentOutputs());
        for (String varying : descriptor.feedbackVaryings()) {
            updateText(digest, "varying");
            updateText(digest, varying);
        }
        for (ChaosGpuResourceBinding resource : descriptor.resourceBindings()) {
            updateText(digest, resource.kind().name());
            updateText(digest, resource.name());
            updateText(digest, Integer.toString(resource.binding()));
        }
        return ChaosGpuDiskCache.key(this.driverIdentity, HexFormat.of().formatHex(digest.digest()));
    }

    boolean isAvailable() {
        return initialize();
    }

    /** The live program built from key with one more user, or null when no pipeline uses one. */
    @Nullable ChaosGlProgram acquire(String key) {
        ChaosGlProgram program = this.programs.get(key);
        if (program != null) program.users++;
        return program;
    }

    /**
     * Shares a program just linked or loaded under key, unless a pipeline built alongside it already shares one; that
     * one stays and this program serves only its own pipeline.
     */
    ChaosGlProgram adopt(String key, int id, int firstDrawMode, boolean needsFirstDraw) {
        if (this.programs.containsKey(key)) return new ChaosGlProgram(id, null, firstDrawMode, needsFirstDraw);
        ChaosGlProgram program = new ChaosGlProgram(id, key, firstDrawMode, needsFirstDraw);
        this.programs.put(key, program);
        return program;
    }

    /** Drops one user; the last one deletes the program once the frames in flight are done with it. */
    void release(ChaosGlProgram program) {
        if (--program.users > 0) return;
        if (program.key != null) this.programs.remove(program.key);
        this.deletions.enqueue(ChaosGlDeletionQueue.Kind.PROGRAM, program.id);
    }

    boolean load(int program, String key) {
        Binary binary = readDisk(key);
        if (binary == null) return false;
        ARBGetProgramBinary.glProgramBinary(program, binary.format(), binary.data());
        MemoryUtil.memFree(binary.data());
        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            ChaosGlShaderDiagnostics.cacheRejected();
            this.disk.remove(key);
            return false;
        }
        return true;
    }

    /** Loads a binary a compile helper built and stores it like one linked here; false when the driver refuses it. */
    boolean loadEntry(int program, String key, byte[] entry) {
        Binary binary = binary(entry);
        ARBGetProgramBinary.glProgramBinary(program, binary.format(), binary.data());
        MemoryUtil.memFree(binary.data());
        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            ChaosGlShaderDiagnostics.cacheRejected();
            return false;
        }
        this.disk.write(key, entry);
        return true;
    }

    private @Nullable Binary readDisk(String key) {
        byte[] entry = this.disk.read(key);
        if (entry == null || entry.length <= ChaosGlCompileProtocol.ENTRY_FORMAT_BYTES) return null;
        return binary(entry);
    }

    private static Binary binary(byte[] entry) {
        int length = entry.length - ChaosGlCompileProtocol.ENTRY_FORMAT_BYTES;
        ByteBuffer data = MemoryUtil.memAlloc(length);
        data.put(entry, ChaosGlCompileProtocol.ENTRY_FORMAT_BYTES, length).flip();
        return new Binary(ChaosGlCompileProtocol.entryFormat(entry), data);
    }

    void prepareLink(int program) {
        if (this.isAvailable) {
            ARBGetProgramBinary.glProgramParameteri(program, ARBGetProgramBinary.GL_PROGRAM_BINARY_RETRIEVABLE_HINT, GL11.GL_TRUE);
        }
    }

    void store(int program, String key) {
        if (!this.isAvailable) return;
        int length = GL20.glGetProgrami(program, ARBGetProgramBinary.GL_PROGRAM_BINARY_LENGTH);
        if (length <= 0 || length > MAX_BINARY_BYTES) return;
        ByteBuffer data = MemoryUtil.memAlloc(length);
        int[] written = new int[1];
        int[] format = new int[1];
        ARBGetProgramBinary.glGetProgramBinary(program, written, format, data);
        data.limit(written[0]);
        this.disk.write(key, ChaosGlCompileProtocol.entry(format[0], data));
        MemoryUtil.memFree(data);
    }

    private boolean initialize() {
        if (!this.isInitialized) {
            this.isInitialized = true;
            GLCapabilities caps = GL.getCapabilities();
            this.isAvailable = (caps.OpenGL41 || caps.GL_ARB_get_program_binary) && GL11.glGetInteger(ARBGetProgramBinary.GL_NUM_PROGRAM_BINARY_FORMATS) > 0;
            this.driverIdentity = GL11.glGetString(GL11.GL_VENDOR) + '\n' + GL11.glGetString(GL11.GL_RENDERER) + '\n' + GL11.glGetString(GL11.GL_VERSION);
            this.disk = new ChaosGpuDiskCache(this.directory.get(), MAX_DISK_BYTES);
        }
        return this.isAvailable;
    }

    private static void updateStage(MessageDigest digest, String stage, ChaosGpuShaderSource source) {
        if (source != null) {
            updateText(digest, stage);
            updateText(digest, source.text());
        }
    }

    private static void updateLocations(MessageDigest digest, String kind, Map<String, Integer> locations) {
        for (Map.Entry<String, Integer> location : new TreeMap<>(locations).entrySet()) {
            updateText(digest, kind);
            updateText(digest, location.getKey());
            updateText(digest, location.getValue().toString());
        }
    }

    private static void updateText(MessageDigest digest, String text) {
        digest.update(text.getBytes(StandardCharsets.UTF_8));
        digest.update((byte) 0);
    }
}
