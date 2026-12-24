//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuColorAttachment;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuDiskCache;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuFeature;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPendingPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipelineDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPassDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuSamplerDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuSamplerObject;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.gpucheck.ChaosGpuScenarios;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL33;

/** Runs the shared executor scenarios on hidden GLFW windows with core contexts, plus the GL-only checks. Skips without a display. */
class ChaosGlExecutorContextTest {
    @TempDir
    Path cacheDirectory;

    @ParameterizedTest(name = "GL {0}.{1} core")
    @CsvSource({"4, 6", "3, 3"})
    void readsBackOnContext(int major, int minor) throws IOException {
        assumeTrue(System.getenv("DISPLAY") != null || System.getenv("WAYLAND_DISPLAY") != null, "no display");
        assumeTrue(GLFW.glfwInit(), "GLFW could not initialize");
        GLFW.glfwDefaultWindowHints();
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, major);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, minor);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_CORE_PROFILE);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_FORWARD_COMPAT, GLFW.GLFW_TRUE);
        long window = GLFW.glfwCreateWindow(16, 16, "ChaosLib GL test", 0L, 0L);
        assumeTrue(window != 0L, "no GL " + major + "." + minor + " core context");
        try {
            GLFW.glfwMakeContextCurrent(window);
            GL.createCapabilities();
            if (!RenderSystem.isOnRenderThread()) RenderSystem.initRenderThread();
            ChaosGlInterop.forgetHostProgram = () -> {
            };
            ChaosGlExecutor executor = new ChaosGlExecutor(() -> this.cacheDirectory, () -> false);
            System.out.println("ChaosGlExecutorContextTest on " + executor.version() + " / " + executor.renderer());
            scenarios(executor);
            samplerBindings(executor);
            diskCache(executor);
            compileHelpers(executor);
            executor.flushDeletions();
        } finally {
            GLFW.glfwMakeContextCurrent(0L);
            GLFW.glfwDestroyWindow(window);
            GL.setCapabilities(null);
        }
    }

    private static void scenarios(ChaosGlExecutor executor) {
        ChaosGpuScenarios.Run run = new ChaosGpuScenarios.Run(executor, ChaosGpuScenarios.all());
        while (run.step()) {
            executor.endFrame();
            executor.flushDeletions();
        }
        List<ChaosGpuScenarios.Outcome> outcomes = run.outcomes();
        outcomes.forEach(outcome -> System.out.println(outcome.line()));
        String failures = outcomes.stream()
                .filter(outcome -> !outcome.skipped() && !outcome.passed())
                .map(ChaosGpuScenarios.Outcome::line)
                .collect(Collectors.joining("\n"));
        assertTrue(failures.isEmpty(), failures);
    }

    /** Sampler objects bound by passes leave their units, and host bindings go away on request. */
    private static void samplerBindings(ChaosGlExecutor executor) {
        for (int unit = 0; unit < 4; unit++) assertEquals(0, samplerBinding(unit), "sampler left on unit " + unit + " after the scenarios");
        ChaosGpuSamplerObject linear = executor.createSampler(ChaosGpuSamplerDescriptor.LINEAR_CLAMP);
        executor.bindHost(new ChaosGpuBindings().sampler(5, linear));
        assertTrue(samplerBinding(5) != 0, "bindHost did not bind the sampler");
        executor.forgetHostBindings();
        assertEquals(0, samplerBinding(5), "sampler bound through bindHost survived forgetHostBindings");
        linear.close();
    }

    private void diskCache(ChaosGlExecutor executor) throws IOException {
        if (!executor.supports(ChaosGpuFeature.PROGRAM_CACHE)) return;
        ChaosGpuPipelineDescriptor descriptor = ChaosGpuPipelineDescriptor.draw("cached", ChaosGpuScenarios.fullscreen(), ChaosGpuScenarios.fragment("cached", "out vec4 color; void main() { color = vec4(0.125, 0.25, 0.5, 1.0); }"));
        drawCached(executor, descriptor);
        ChaosGpuDiskCache.flush();
        assertTrue(countEntries() > 0, "cold run stored no program binary");

        ChaosGlExecutor warm = new ChaosGlExecutor(() -> this.cacheDirectory, () -> false);
        drawCached(warm, descriptor);

        try (DirectoryStream<Path> files = Files.newDirectoryStream(this.cacheDirectory, "*.v2")) {
            for (Path file : files) Files.write(file, new byte[] {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17});
        }
        ChaosGlExecutor corrupted = new ChaosGlExecutor(() -> this.cacheDirectory, () -> false);
        drawCached(corrupted, descriptor);
        ChaosGpuDiskCache.flush();
        assertTrue(countEntries() > 0, "corrupted entry was not replaced");
    }

    /**
     * A program missing from the cache builds in a helper process and draws like one built here; a broken one fails
     * with the message of a build in the game.
     */
    private void compileHelpers(ChaosGlExecutor local) throws IOException {
        if (!local.supports(ChaosGpuFeature.PROGRAM_CACHE)) return;
        Path directory = Files.createDirectories(this.cacheDirectory.resolve("helpers"));
        ChaosGlExecutor helped = new ChaosGlExecutor(() -> directory, () -> true);
        ChaosGpuPipelineDescriptor descriptor = ChaosGpuPipelineDescriptor.draw("helped", ChaosGpuScenarios.fullscreen(), ChaosGpuScenarios.fragment("helped", "out vec4 color; void main() { color = vec4(0.125, 0.25, 0.5, 1.0); }"));
        ChaosGpuPendingPipeline pending = helped.beginPipeline(descriptor);
        long deadline = System.nanoTime() + 30_000_000_000L;
        while (!pending.isReady() && System.nanoTime() < deadline) Thread.onSpinWait();
        assertTrue(pending.isReady(), "helper build never became ready");
        draw(helped, pending.finish());
        assertTrue(ProcessHandle.current().children().findAny().isPresent(), "no helper process serves the build");

        // A killed helper costs its build a local one, never the program.
        ProcessHandle.current().children().forEach(ProcessHandle::destroyForcibly);
        draw(helped, helped.beginPipeline(ChaosGpuPipelineDescriptor.draw("after kill", ChaosGpuScenarios.fullscreen(), ChaosGpuScenarios.fragment("after kill", "out vec4 color; void main() { color = vec4(0.125, 0.25, 0.5, 1.0); }"))).finish());

        ChaosGpuPipelineDescriptor broken = ChaosGpuPipelineDescriptor.draw("broken", ChaosGpuScenarios.fullscreen(), ChaosGpuScenarios.fragment("broken", "out vec4 color; void main() { color = undefinedValue; }"));
        String localMessage = assertThrows(IllegalStateException.class, () -> local.createPipeline(broken)).getMessage();
        ChaosGpuPendingPipeline failing = helped.beginPipeline(broken);
        assertEquals(localMessage, assertThrows(IllegalStateException.class, failing::finish).getMessage());
    }

    private static void drawCached(ChaosGlExecutor executor, ChaosGpuPipelineDescriptor descriptor) {
        draw(executor, executor.createPipeline(descriptor));
    }

    private static void draw(ChaosGlExecutor executor, ChaosGpuPipeline pipeline) {
        ChaosGpuTexture probe = ChaosGpuScenarios.color(executor, "probe", 1, 1);
        try (ChaosGpuRenderPass pass = executor.beginRenderPass(ChaosGpuRenderPassDescriptor.of("cached", null, ChaosGpuColorAttachment.overwrite(probe)))) {
            pass.setPipeline(pipeline);
            pass.drawFullscreen();
        }
        assertArrayEquals(new float[] {0.125F, 0.25F, 0.5F, 1.0F}, ChaosGpuScenarios.readTexel(executor, probe, 0, 0), ChaosGpuScenarios.EPSILON);
        pipeline.close();
        probe.close();
    }

    private long countEntries() throws IOException {
        try (DirectoryStream<Path> files = Files.newDirectoryStream(this.cacheDirectory, "*.v2")) {
            long count = 0L;
            for (Path ignored : files) count++;
            return count;
        }
    }

    private static int samplerBinding(int unit) {
        int previous = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
        int sampler = GL11.glGetInteger(GL33.GL_SAMPLER_BINDING);
        GL13.glActiveTexture(previous);
        return sampler;
    }
}
