//#file-if MC >= 26.3
package dev.elifian.chaoslib.gpucheck;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuAccess;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuColorAttachment;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuComputePass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuFeature;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipelineDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPassDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuShaderSource;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureFormat;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTransitions;
import dev.elifian.chaoslib.common.engine.gpu.vk.ChaosVkDevice;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runs {@link ChaosGpuScenarios} and the Vulkan-only checks on the client's own executor when the JVM has
 * {@code -Dchaoslib.gpuCheck=true}, logs one line per scenario and the totals, then stops the client. Each frame of a
 * scenario runs on its own render frame, so the game's submit and deletion queue rotation sit between them. The run
 * starts once the first resource reload has finished: the host pass scenario needs the game's compiled pipelines, and
 * stopping while the reload still compiles them on its worker threads crashes the JVM on the destroyed device.
 */
@EventBusSubscriber(modid = ChaosLib.MOD_ID, value = Dist.CLIENT)
public final class ChaosGpuSelfCheck {
    private static final Logger LOGGER = LoggerFactory.getLogger("ChaosLib/GpuCheck");
    private static final boolean ENABLED = Boolean.getBoolean("chaoslib.gpuCheck");
    private static final String COUNT = "#version 430 core\nlayout(local_size_x = 2) in; layout(std430, binding = 1) buffer Counter { uint total; }; void main() { atomicAdd(total, 1u); }\n";
    private static ChaosGpuScenarios.Run run;
    private static boolean finished;

    private ChaosGpuSelfCheck() {
    }

    /** Fires on the render thread before the frame renders, from the first loading overlay frame on. */
    @SubscribeEvent
    public static void onFrame(RenderFrameEvent.Pre event) {
        if (!ENABLED || finished || !Minecraft.getInstance().isGameLoadFinished()) return;
        try {
            if (run == null) {
                ChaosGpuExecutor executor = ChaosGpu.executor();
                if (!executor.isAvailable()) {
                    finished = true;
                    LOGGER.error("gpu self check: the {} executor has no device on this graphics backend", executor.name());
                    LOGGER.info("gpu self check: 0 passed, 1 failed");
                    Minecraft.getInstance().stop();
                    return;
                }
                LOGGER.info("gpu self check on {} ({}, {})", executor.name(), executor.renderer(), executor.version());
                run = new ChaosGpuScenarios.Run(executor, scenarios());
            }
            if (run.step()) return;
            finished = true;
            report(run.outcomes());
        } catch (Throwable error) {
            finished = true;
            LOGGER.error("gpu self check could not run", error);
            LOGGER.info("gpu self check: 0 passed, 1 failed");
        }
        Minecraft.getInstance().stop();
    }

    private static List<ChaosGpuScenarios.Scenario> scenarios() {
        List<ChaosGpuScenarios.Scenario> scenarios = new ArrayList<>(ChaosGpuScenarios.all());
        scenarios.add(ChaosGpuScenarios.Scenario.of("pipeline cache across starts", List.of(ChaosGpuFeature.PROGRAM_CACHE), ChaosGpuSelfCheck::pipelineCache));
        scenarios.add(ChaosGpuScenarios.Scenario.of("free steps inside an open host pass", List.of(ChaosGpuFeature.COMPUTE, ChaosGpuFeature.SHADER_STORAGE), ChaosGpuSelfCheck::openHostPass));
        scenarios.add(ChaosGpuScenarios.Scenario.of("host pass closed while its resume is pending", List.of(), ChaosGpuSelfCheck::hostPassClosedSuspended));
        return scenarios;
    }

    /** The host pass ends right after ChaosGpu interrupted it; a later host pass on the same target loads both draws. */
    private static void hostPassClosedSuspended(ChaosGpuExecutor executor, ChaosGpuScenarios.Probe probe) {
        ChaosGpuTexture hostTarget = executor.createHostTexture2D("suspended host target", ChaosGpuTextureFormat.RGBA8, 3, 1);
        ChaosGpuTexture cyan = executor.createHostTexture2D("suspended cyan", ChaosGpuTextureFormat.RGBA8, 1, 1);
        executor.writeTexture2D(cyan, 0, 0, 1, 1, ChaosGpuTextureFormat.RGBA8, rgba8(0x00, 0xFF, 0xFF, 0xFF));
        ChaosGpuTexture green = ChaosGpuScenarios.color(executor, "suspended green", 1, 1);
        GpuSampler nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        try (RenderPass host = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "gpu self check suspended pass", executor.hostView(hostTarget), Optional.of(new Vector4f(1.0F, 0.0F, 0.0F, 1.0F)))) {
            host.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.TRACY_BLIT));
            RenderSystem.bindDefaultUniforms(host);
            host.setUniform("InSampler", executor.hostView(cyan), nearest);
            host.enableScissor(0, 0, 1, 1);
            host.draw(3, 1, 0, 0);
            executor.beginRenderPass(ChaosGpuRenderPassDescriptor.of("while suspended", null, ChaosGpuColorAttachment.clear(green, 0, 1, 0, 1))).close();
        }
        try (RenderPass host = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "gpu self check later pass", executor.hostView(hostTarget), Optional.empty())) {
            host.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.TRACY_BLIT));
            RenderSystem.bindDefaultUniforms(host);
            host.setUniform("InSampler", executor.hostView(cyan), nearest);
            host.enableScissor(1, 0, 1, 1);
            host.draw(3, 1, 0, 0);
        }
        probe.texel("draw before the interruption", executor, hostTarget, 0, 0, 0, 1, 1, 1);
        probe.texel("later host pass", executor, hostTarget, 1, 0, 0, 1, 1, 1);
        probe.texel("host clear", executor, hostTarget, 2, 0, 1, 0, 0, 1);
        probe.texel("ChaosGpu clear while suspended", executor, green, 0, 0, 0, 1, 0, 1);
        green.close();
        cyan.close();
        hostTarget.close();
    }

    /**
     * Minecraft opens a pass that clears its target red and blits cyan into column 0. Without host state capture
     * ChaosGpu then clears one target twice, renders magenta into a host texture, dispatches, copies and declares
     * transitions. Minecraft draws on: column 1 with the pipeline and sampler it bound before, column 2 from the
     * magenta texture. Column 3 shows the clear ran once.
     */
    private static void openHostPass(ChaosGpuExecutor executor, ChaosGpuScenarios.Probe probe) {
        ChaosGpuTexture hostTarget = executor.createHostTexture2D("host pass target", ChaosGpuTextureFormat.RGBA8, 4, 1);
        ChaosGpuTexture cyan = executor.createHostTexture2D("host cyan", ChaosGpuTextureFormat.RGBA8, 1, 1);
        executor.writeTexture2D(cyan, 0, 0, 1, 1, ChaosGpuTextureFormat.RGBA8, rgba8(0x00, 0xFF, 0xFF, 0xFF));
        ChaosGpuTexture magenta = executor.createHostTexture2D("host magenta", ChaosGpuTextureFormat.RGBA8, 1, 1);
        ChaosGpuTexture clearedTwice = ChaosGpuScenarios.color(executor, "cleared twice", 1, 1);
        ChaosGpuTexture copied = executor.createTexture(ChaosGpuTextureDescriptor.texture2D("copied", ChaosGpuTextureFormat.RGBA8, 1, 1, 1));
        ChaosGpuBuffer counter = executor.createBuffer("host pass counter", Integer.BYTES, ChaosGpuBufferUsage.DYNAMIC);
        executor.clearBuffer(counter);
        ChaosGpuPipeline count = executor.createPipeline(ChaosGpuPipelineDescriptor.compute("host pass count", ChaosGpuShaderSource.raw("host pass count", COUNT)));
        GpuSampler nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        try (RenderPass host = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "gpu self check host pass", executor.hostView(hostTarget), Optional.of(new Vector4f(1.0F, 0.0F, 0.0F, 1.0F)))) {
            host.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.TRACY_BLIT));
            RenderSystem.bindDefaultUniforms(host);
            host.setUniform("InSampler", executor.hostView(cyan), nearest);
            host.enableScissor(0, 0, 1, 1);
            host.draw(3, 1, 0, 0);
            executor.beginRenderPass(ChaosGpuRenderPassDescriptor.of("first clear", null, ChaosGpuColorAttachment.clear(clearedTwice, 0, 1, 0, 1))).close();
            executor.beginRenderPass(ChaosGpuRenderPassDescriptor.of("second clear", null, ChaosGpuColorAttachment.clear(clearedTwice, 0, 0, 1, 1))).close();
            executor.beginRenderPass(ChaosGpuRenderPassDescriptor.of("magenta", null, ChaosGpuColorAttachment.clear(magenta, 1, 0, 1, 1))).close();
            try (ChaosGpuComputePass pass = executor.beginComputePass("host pass count")) {
                pass.setPipeline(count);
                pass.bind(new ChaosGpuBindings().storage(1, counter));
                pass.dispatch(1, 1, 1);
            }
            executor.copyTexture(cyan, copied);
            executor.transition(new ChaosGpuTransitions()
                    .add(magenta, ChaosGpuAccess.COLOR_ATTACHMENT, ChaosGpuAccess.sampled(ChaosGpuAccess.FRAGMENT_STAGE))
                    .add(counter, ChaosGpuAccess.storageWrite(ChaosGpuAccess.COMPUTE_STAGE), ChaosGpuAccess.TRANSFER_READ));
            host.enableScissor(1, 0, 1, 1);
            host.draw(3, 1, 0, 0);
            host.setUniform("InSampler", executor.hostView(magenta), nearest);
            host.enableScissor(2, 0, 1, 1);
            host.draw(3, 1, 0, 0);
        }
        probe.texel("host draw before", executor, hostTarget, 0, 0, 0, 1, 1, 1);
        probe.texel("host draw after with its bound state", executor, hostTarget, 1, 0, 0, 1, 1, 1);
        probe.texel("host draw of the ChaosGpu texture", executor, hostTarget, 2, 0, 1, 0, 1, 1);
        probe.texel("host clear once", executor, hostTarget, 3, 0, 1, 0, 0, 1);
        probe.texel("second clear of a reused target", executor, clearedTwice, 0, 0, 0, 0, 1, 1);
        probe.texel("copy", executor, copied, 0, 0, 0, 1, 1, 1);
        probe.value("dispatch invocations", 2, readUint(executor, counter));
        count.close();
        counter.close();
        copied.close();
        clearedTwice.close();
        magenta.close();
        cyan.close();
        hostTarget.close();
    }

    private static ByteBuffer rgba8(int red, int green, int blue, int alpha) {
        ByteBuffer bytes = ByteBuffer.allocateDirect(4);
        bytes.put((byte) red).put((byte) green).put((byte) blue).put((byte) alpha);
        return bytes.flip();
    }

    private static long readUint(ChaosGpuExecutor executor, ChaosGpuBuffer buffer) {
        IntBuffer value = MemoryUtil.memAllocInt(1);
        try {
            executor.readBuffer(buffer, 0L, value);
            return Integer.toUnsignedLong(value.get(0));
        } finally {
            MemoryUtil.memFree(value);
        }
    }

    /** The cache is written when the device goes down at exit, so only the next start can see the seed. */
    private static void pipelineCache(ChaosGpuExecutor executor, ChaosGpuScenarios.Probe probe) {
        ChaosVkDevice.PipelineCacheSeed seed = ChaosVkDevice.pipelineCacheSeed();
        if (seed.bytes() == 0) {
            probe.state("seed", "none on a first start, start again", "none", true);
            return;
        }
        probe.state("seed", "accepted", (seed.accepted() ? "accepted " : "rejected ") + seed.bytes() + " bytes", seed.accepted());
    }

    private static void report(List<ChaosGpuScenarios.Outcome> outcomes) {
        int passed = 0;
        int failed = 0;
        for (ChaosGpuScenarios.Outcome outcome : outcomes) {
            if (outcome.skipped()) {
                LOGGER.warn(outcome.line());
            } else if (outcome.passed()) {
                LOGGER.info(outcome.line());
                passed++;
            } else {
                LOGGER.error(outcome.line(), outcome.error());
                failed++;
            }
        }
        LOGGER.info("gpu self check: {} passed, {} failed", passed, failed);
    }
}
