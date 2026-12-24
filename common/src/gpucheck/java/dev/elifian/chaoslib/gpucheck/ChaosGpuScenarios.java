package dev.elifian.chaoslib.gpucheck;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuAccess;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBarrier;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuColorAttachment;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuComputePass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuDepthAttachment;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuFeature;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLoadAction;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipelineDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPassDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderState;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuResourceBinding;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuSamplerDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuSamplerObject;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuShaderSource;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuStoreAction;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureFormat;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureViewDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTransitions;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;
import org.lwjgl.system.MemoryUtil;

/**
 * Executor scenarios with known results, written against {@link ChaosGpuExecutor} alone so the OpenGL context test and
 * the in-client Vulkan self check run the same ones. A scenario may span frames; the caller ends a frame between
 * {@link Run#step()} calls.
 */
public final class ChaosGpuScenarios {
    public static final float EPSILON = 1.0e-3F;
    private static final String FULLSCREEN = "#version 330 core\nvoid main() { vec2 corner = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2); gl_Position = vec4(corner * 2.0 - 1.0, 0.0, 1.0); }\n";
    private static final String IMAGE_WRITE = "#version 430 core\nlayout(local_size_x = 4, local_size_y = 4) in; layout(rgba32f, binding = 0) writeonly uniform image2D target; void main() { imageStore(target, ivec2(gl_GlobalInvocationID.xy), vec4(0.75, 0.5, 0.25, 1.0)); }\n";
    private static final String FETCH = "uniform sampler2D source; out vec4 color; void main() { color = texelFetch(source, ivec2(0), 0); }";
    private static final String COUNT = "#version 430 core\nlayout(local_size_x = 2) in; layout(std430, binding = 1) buffer Counter { uint total; }; void main() { atomicAdd(total, 1u); }\n";

    private ChaosGpuScenarios() {
    }

    @FunctionalInterface
    public interface Frame {
        void run(ChaosGpuExecutor executor, Probe probe) throws Exception;
    }

    /** A named check that runs only where the executor supports every feature in {@code requires}, one frame after another. */
    public record Scenario(String name, List<ChaosGpuFeature> requires, List<Frame> frames) {
        public static Scenario of(String name, List<ChaosGpuFeature> requires, Frame... frames) {
            return new Scenario(name, requires, List.of(frames));
        }
    }

    /** What one scenario expected and read; {@code missing} names the unsupported feature of a skipped one. */
    public record Outcome(String scenario, ChaosGpuFeature missing, String expected, String read, Throwable error, boolean matches) {
        public boolean skipped() {
            return this.missing != null;
        }

        public boolean passed() {
            return !skipped() && this.error == null && this.matches;
        }

        public String line() {
            if (skipped()) return this.scenario + ": skipped, needs " + this.missing;
            String line = this.scenario + ": " + (passed() ? "pass" : "FAIL") + ", expected " + this.expected + ", read " + this.read;
            return this.error == null ? line : line + ", exception " + this.error;
        }
    }

    /** Collects expected and read values of one scenario across its frames. */
    public static final class Probe {
        private final StringJoiner expected = new StringJoiner("; ");
        private final StringJoiner read = new StringJoiner("; ");
        private boolean matches = true;

        public void texel(String name, ChaosGpuExecutor executor, ChaosGpuTexture texture, int x, int y, float red, float green, float blue, float alpha) {
            float[] wanted = {red, green, blue, alpha};
            float[] actual = readTexel(executor, texture, x, y);
            boolean close = true;
            for (int channel = 0; channel < 4; channel++) close &= Math.abs(actual[channel] - wanted[channel]) <= EPSILON;
            record(name, format(wanted), format(actual), close);
        }

        public void value(String name, long wanted, long actual) {
            record(name, Long.toString(wanted), Long.toString(actual), wanted == actual);
        }

        public void state(String name, String wanted, String actual, boolean holds) {
            record(name, wanted, actual, holds);
        }

        private void record(String name, String wanted, String actual, boolean holds) {
            this.expected.add(name + " " + wanted);
            this.read.add(name + " " + actual);
            this.matches &= holds;
        }

        private static String format(float[] texel) {
            return String.format(Locale.ROOT, "(%.3f, %.3f, %.3f, %.3f)", texel[0], texel[1], texel[2], texel[3]);
        }
    }

    /** Runs scenarios frame by frame on one executor; not thread safe, call from the render thread. */
    public static final class Run {
        private final ChaosGpuExecutor executor;
        private final List<Scenario> scenarios;
        private final ChaosGpuFeature[] missing;
        private final Probe[] probes;
        private final Throwable[] errors;
        private int frame;

        public Run(ChaosGpuExecutor executor, List<Scenario> scenarios) {
            this.executor = executor;
            this.scenarios = scenarios;
            this.missing = new ChaosGpuFeature[scenarios.size()];
            this.probes = new Probe[scenarios.size()];
            this.errors = new Throwable[scenarios.size()];
            for (int index = 0; index < scenarios.size(); index++) {
                this.probes[index] = new Probe();
                for (ChaosGpuFeature feature : scenarios.get(index).requires()) {
                    if (!executor.supports(feature)) {
                        this.missing[index] = feature;
                        break;
                    }
                }
            }
        }

        /** Runs the next frame of every scenario that has one; returns whether any scenario has frames left. */
        public boolean step() {
            boolean remaining = false;
            for (int index = 0; index < this.scenarios.size(); index++) {
                List<Frame> frames = this.scenarios.get(index).frames();
                if (this.missing[index] != null || this.errors[index] != null || this.frame >= frames.size()) continue;
                try {
                    frames.get(this.frame).run(this.executor, this.probes[index]);
                } catch (Throwable error) {
                    // A self check reports every failure, assertion errors and driver crashes included, and goes on.
                    this.errors[index] = error;
                }
                remaining |= this.frame + 1 < frames.size();
            }
            this.frame++;
            return remaining;
        }

        public List<Outcome> outcomes() {
            List<Outcome> outcomes = new ArrayList<>(this.scenarios.size());
            for (int index = 0; index < this.scenarios.size(); index++) {
                Probe probe = this.probes[index];
                outcomes.add(new Outcome(this.scenarios.get(index).name(), this.missing[index], probe.expected.toString(), probe.read.toString(), this.errors[index], probe.matches));
            }
            return outcomes;
        }
    }

    /** Every backend-neutral scenario; backends add their own checks next to these. */
    public static List<Scenario> all() {
        List<ChaosGpuPipeline> kept = new ArrayList<>(1);
        return List.of(
                Scenario.of("load actions", List.of(), ChaosGpuScenarios::loadActions),
                Scenario.of("attachment level and layer", List.of(), ChaosGpuScenarios::attachmentLevelAndLayer),
                Scenario.of("sampler objects and depth compare", List.of(), ChaosGpuScenarios::samplerObjects),
                Scenario.of("compute image write, transition, sample", List.of(ChaosGpuFeature.COMPUTE, ChaosGpuFeature.SHADER_IMAGE), ChaosGpuScenarios::computeImage),
                Scenario.of("storage write, transition, indirect dispatch", List.of(ChaosGpuFeature.COMPUTE, ChaosGpuFeature.SHADER_STORAGE), ChaosGpuScenarios::indirectDispatch),
                Scenario.of("interrupted and continued pass", List.of(ChaosGpuFeature.COMPUTE, ChaosGpuFeature.SHADER_IMAGE), ChaosGpuScenarios::interruptedPass),
                Scenario.of("render pass target reused and released", List.of(), ChaosGpuScenarios::reusedTarget),
                Scenario.of("several transitions as one barrier", List.of(ChaosGpuFeature.COMPUTE, ChaosGpuFeature.SHADER_IMAGE, ChaosGpuFeature.SHADER_STORAGE), ChaosGpuScenarios::batchedTransitions),
                Scenario.of("specialization constants", List.of(ChaosGpuFeature.SPECIALIZATION_CONSTANT), ChaosGpuScenarios::specialization),
                Scenario.of("ready SPIR-V", List.of(ChaosGpuFeature.SPIRV_SHADER, ChaosGpuFeature.SPECIALIZATION_CONSTANT), ChaosGpuScenarios::readySpirv),
                Scenario.of("two frames with deletions between them", List.of(), (executor, probe) -> firstFrame(executor, probe, kept), (executor, probe) -> secondFrame(executor, probe, kept)));
    }

    private static void loadActions(ChaosGpuExecutor executor, Probe probe) {
        ChaosGpuTexture first = color(executor, "first", 4, 4);
        ChaosGpuTexture second = color(executor, "second", 4, 4);
        ChaosGpuTexture depth = executor.createTexture(ChaosGpuTextureDescriptor.texture2D("depth", ChaosGpuTextureFormat.DEPTH32F, 4, 4, 1));
        executor.beginRenderPass(ChaosGpuRenderPassDescriptor.of("clear", ChaosGpuDepthAttachment.clear(depth, 0.25F), ChaosGpuColorAttachment.clear(first, 1, 0, 0, 1), ChaosGpuColorAttachment.clear(second, 0, 1, 0, 1))).close();
        probe.texel("clear first", executor, first, 0, 0, 1, 0, 0, 1);
        probe.texel("clear second", executor, second, 0, 0, 0, 1, 0, 1);
        probe.texel("clear depth", executor, depth, 0, 0, 0.25F, 0, 0, 1);

        ChaosGpuPipeline blue = executor.createPipeline(ChaosGpuPipelineDescriptor.draw("blue", fullscreen(), fragment("blue", "layout(location = 0) out vec4 first; layout(location = 1) out vec4 second; void main() { first = vec4(0.0, 0.0, 1.0, 1.0); second = vec4(0.0, 0.0, 1.0, 1.0); }")));
        executor.beginRenderPass(ChaosGpuRenderPassDescriptor.of("load", ChaosGpuDepthAttachment.load(depth), ChaosGpuColorAttachment.load(first))).close();
        probe.texel("load first", executor, first, 0, 0, 1, 0, 0, 1);
        probe.texel("load depth", executor, depth, 0, 0, 0.25F, 0, 0, 1);
        try (ChaosGpuRenderPass pass = executor.beginRenderPass(ChaosGpuRenderPassDescriptor.of("dont care", null, ChaosGpuColorAttachment.overwrite(second), ChaosGpuColorAttachment.load(first).discarded()))) {
            pass.setPipeline(blue);
            pass.drawFullscreen();
        }
        probe.texel("dont care second", executor, second, 0, 0, 0, 0, 1, 1);
        blue.close();
        first.close();
        second.close();
        depth.close();
    }

    private static void attachmentLevelAndLayer(ChaosGpuExecutor executor, Probe probe) {
        ChaosGpuTexture array = executor.createTexture(ChaosGpuTextureDescriptor.array2D("array", ChaosGpuTextureFormat.RGBA32F, 4, 4, 2, 2));
        ChaosGpuColorAttachment target = new ChaosGpuColorAttachment(array, 1, 1, ChaosGpuLoadAction.CLEAR, ChaosGpuStoreAction.STORE, 0.5F, 0.25F, 0.75F, 1.0F);
        executor.beginRenderPass(ChaosGpuRenderPassDescriptor.of("level 1 layer 1", null, target)).close();
        ChaosGpuTexture view = executor.createTextureView(array, ChaosGpuTextureViewDescriptor.layer(1, 1, 1));
        ChaosGpuTexture probeTexture = color(executor, "probe", 1, 1);
        ChaosGpuPipeline fetch = executor.createPipeline(ChaosGpuPipelineDescriptor.draw("fetch", fullscreen(), fragment("fetch", FETCH)).resourceBinding("source", ChaosGpuResourceBinding.Kind.TEXTURE, 0));
        fetchInto(executor, fetch, view, probeTexture);
        probe.texel("sampled through a view", executor, probeTexture, 0, 0, 0.5F, 0.25F, 0.75F, 1);
        if (executor.supports(ChaosGpuFeature.TEXTURE_VIEW)) {
            probe.texel("read back through a view", executor, view, 0, 0, 0.5F, 0.25F, 0.75F, 1);
            ChaosGpuTexture levelView = executor.createTextureView(array, ChaosGpuTextureViewDescriptor.layer(0, 1, 1));
            executor.beginRenderPass(ChaosGpuRenderPassDescriptor.of("view attachment", null, ChaosGpuColorAttachment.clear(levelView, 0.25F, 0.5F, 0.125F, 1.0F))).close();
            fetchInto(executor, fetch, levelView, probeTexture);
            probe.texel("view as attachment", executor, probeTexture, 0, 0, 0.25F, 0.5F, 0.125F, 1);
            levelView.close();
        }
        fetch.close();
        probeTexture.close();
        view.close();
        array.close();
    }

    private static void fetchInto(ChaosGpuExecutor executor, ChaosGpuPipeline fetch, ChaosGpuTexture source, ChaosGpuTexture target) {
        try (ChaosGpuRenderPass pass = executor.beginRenderPass(ChaosGpuRenderPassDescriptor.of("fetch", null, ChaosGpuColorAttachment.overwrite(target)))) {
            pass.setPipeline(fetch);
            pass.bind(new ChaosGpuBindings().texture2D(0, source));
            pass.drawFullscreen();
        }
    }

    /** One ramp through a nearest and a linear sampler object and one depth texture with compare on and off, in one draw. */
    private static void samplerObjects(ChaosGpuExecutor executor, Probe probe) {
        ChaosGpuTexture ramp = color(executor, "ramp", 2, 1);
        executor.writeTexture2D(ramp, 0, 0, 2, 1, ChaosGpuTextureFormat.RGBA32F, floats(0, 0, 0, 1, 1, 1, 1, 1));
        ChaosGpuTexture depth = executor.createTexture(ChaosGpuTextureDescriptor.texture2D("shadow", ChaosGpuTextureFormat.DEPTH32F, 1, 1, 1));
        executor.beginRenderPass(ChaosGpuRenderPassDescriptor.of("depth", ChaosGpuDepthAttachment.clear(depth, 0.25F))).close();
        ChaosGpuSamplerObject nearest = executor.createSampler(ChaosGpuSamplerDescriptor.NEAREST_CLAMP);
        ChaosGpuSamplerObject linear = executor.createSampler(ChaosGpuSamplerDescriptor.LINEAR_CLAMP);
        ChaosGpuSamplerObject shadow = executor.createSampler(ChaosGpuSamplerDescriptor.SHADOW);
        String body = "uniform sampler2D nearestRamp; uniform sampler2D linearRamp; uniform sampler2DShadow compared; uniform sampler2D raw; out vec4 color;"
                + " void main() { color = vec4(texture(nearestRamp, vec2(0.5)).r, texture(linearRamp, vec2(0.5)).r, texture(compared, vec3(0.5, 0.5, 0.2)), texture(raw, vec2(0.5)).r); }";
        ChaosGpuPipeline sample = executor.createPipeline(ChaosGpuPipelineDescriptor.draw("samplers", fullscreen(), fragment("samplers", body))
                .resourceBinding("nearestRamp", ChaosGpuResourceBinding.Kind.TEXTURE, 0)
                .resourceBinding("linearRamp", ChaosGpuResourceBinding.Kind.TEXTURE, 1)
                .resourceBinding("compared", ChaosGpuResourceBinding.Kind.TEXTURE, 2)
                .resourceBinding("raw", ChaosGpuResourceBinding.Kind.TEXTURE, 3));
        ChaosGpuTexture probeTexture = color(executor, "probe", 1, 1);
        try (ChaosGpuRenderPass pass = executor.beginRenderPass(ChaosGpuRenderPassDescriptor.of("samplers", null, ChaosGpuColorAttachment.overwrite(probeTexture)))) {
            pass.setPipeline(sample);
            pass.bind(new ChaosGpuBindings()
                    .texture2D(0, ramp)
                    .sampler(0, nearest)
                    .texture2D(1, ramp)
                    .sampler(1, linear)
                    .texture2D(2, depth)
                    .sampler(2, shadow)
                    .texture2D(3, depth)
                    .sampler(3, nearest));
            pass.drawFullscreen();
        }
        probe.texel("nearest, linear, compare on, compare off", executor, probeTexture, 0, 0, 1.0F, 0.5F, 1.0F, 0.25F);
        sample.close();
        probeTexture.close();
        nearest.close();
        linear.close();
        shadow.close();
        ramp.close();
        depth.close();
    }

    private static void computeImage(ChaosGpuExecutor executor, Probe probe) {
        ChaosGpuTexture image = color(executor, "image", 4, 4);
        ChaosGpuPipeline write = executor.createPipeline(ChaosGpuPipelineDescriptor.compute("image write", ChaosGpuShaderSource.raw("image write", IMAGE_WRITE)));
        writeImage(executor, write, image);
        executor.transition(image, ChaosGpuAccess.imageWrite(ChaosGpuAccess.COMPUTE_STAGE), ChaosGpuAccess.sampled(ChaosGpuAccess.FRAGMENT_STAGE));
        ChaosGpuTexture probeTexture = color(executor, "probe", 1, 1);
        ChaosGpuPipeline fetch = executor.createPipeline(ChaosGpuPipelineDescriptor.draw("fetch image", fullscreen(), fragment("fetch image", "uniform sampler2D source; out vec4 color; void main() { color = texelFetch(source, ivec2(3), 0); }")).resourceBinding("source", ChaosGpuResourceBinding.Kind.TEXTURE, 0));
        fetchInto(executor, fetch, image, probeTexture);
        probe.texel("sampled after the write", executor, probeTexture, 0, 0, 0.75F, 0.5F, 0.25F, 1);
        write.close();
        fetch.close();
        probeTexture.close();
        image.close();
    }

    private static void writeImage(ChaosGpuExecutor executor, ChaosGpuPipeline write, ChaosGpuTexture image) {
        try (ChaosGpuComputePass pass = executor.beginComputePass("image write")) {
            pass.setPipeline(write);
            pass.bind(new ChaosGpuBindings().image(0, image, 0, true, ChaosGpuTextureFormat.RGBA32F));
            pass.dispatch(1, 1, 1);
        }
    }

    private static void indirectDispatch(ChaosGpuExecutor executor, Probe probe) {
        ChaosGpuBuffer arguments = executor.createBuffer("arguments", 3L * Integer.BYTES, ChaosGpuBufferUsage.DYNAMIC);
        ChaosGpuBuffer counter = executor.createBuffer("counter", Integer.BYTES, ChaosGpuBufferUsage.DYNAMIC);
        executor.clearBuffer(counter);
        ChaosGpuPipeline plan = executor.createPipeline(ChaosGpuPipelineDescriptor.compute("plan", ChaosGpuShaderSource.raw("plan", "#version 430 core\nlayout(local_size_x = 1) in; layout(std430, binding = 0) buffer Arguments { uint groups[3]; }; void main() { groups[0] = 3u; groups[1] = 1u; groups[2] = 1u; }\n")));
        ChaosGpuPipeline count = executor.createPipeline(ChaosGpuPipelineDescriptor.compute("count", ChaosGpuShaderSource.raw("count", COUNT)));
        try (ChaosGpuComputePass pass = executor.beginComputePass("plan")) {
            pass.setPipeline(plan);
            pass.bind(new ChaosGpuBindings().storage(0, arguments));
            pass.dispatch(1, 1, 1);
        }
        executor.transition(arguments, ChaosGpuAccess.storageWrite(ChaosGpuAccess.COMPUTE_STAGE), ChaosGpuAccess.INDIRECT);
        try (ChaosGpuComputePass pass = executor.beginComputePass("count")) {
            pass.setPipeline(count);
            pass.bind(new ChaosGpuBindings().storage(1, counter));
            pass.dispatchIndirect(arguments, 0L);
        }
        executor.transition(counter, ChaosGpuAccess.storageWrite(ChaosGpuAccess.COMPUTE_STAGE), ChaosGpuAccess.TRANSFER_READ);
        probe.value("invocations", 6, readUint(executor, counter));
        plan.close();
        count.close();
        arguments.close();
        counter.close();
    }

    /**
     * Draws left of a pass barrier and right of it into one cleared target. The barrier after a shader write ends the
     * backend's rendering scope, so the second draw must resume it without clearing again or losing the first draw.
     */
    private static void interruptedPass(ChaosGpuExecutor executor, Probe probe) {
        ChaosGpuTexture image = color(executor, "interrupt image", 4, 4);
        ChaosGpuPipeline write = executor.createPipeline(ChaosGpuPipelineDescriptor.compute("interrupt write", ChaosGpuShaderSource.raw("interrupt write", IMAGE_WRITE)));
        writeImage(executor, write, image);
        ChaosGpuTexture target = color(executor, "interrupted", 4, 1);
        ChaosGpuPipeline blue = executor.createPipeline(ChaosGpuPipelineDescriptor.draw("interrupt blue", fullscreen(), fragment("interrupt blue", "out vec4 color; void main() { color = vec4(0.0, 0.0, 1.0, 1.0); }")));
        ChaosGpuPipeline fetch = executor.createPipeline(ChaosGpuPipelineDescriptor.draw("interrupt fetch", fullscreen(), fragment("interrupt fetch", FETCH)).resourceBinding("source", ChaosGpuResourceBinding.Kind.TEXTURE, 0));
        try (ChaosGpuRenderPass pass = executor.beginRenderPass(ChaosGpuRenderPassDescriptor.of("interrupted", null, ChaosGpuColorAttachment.clear(target, 1, 0, 0, 1)))) {
            pass.setPipeline(blue);
            pass.setRenderState(ChaosGpuRenderState.create().scissor(0, 0, 1, 1));
            pass.drawFullscreen();
            pass.barrier(ChaosGpuBarrier.SHADER_IMAGE_ACCESS | ChaosGpuBarrier.TEXTURE_FETCH);
            pass.setPipeline(fetch);
            pass.bind(new ChaosGpuBindings().texture2D(0, image));
            pass.setRenderState(ChaosGpuRenderState.create().scissor(3, 0, 1, 1));
            pass.drawFullscreen();
            pass.setRenderState(ChaosGpuRenderState.create().noScissor());
        }
        probe.texel("before the barrier", executor, target, 0, 0, 0, 0, 1, 1);
        probe.texel("cleared once", executor, target, 1, 0, 1, 0, 0, 1);
        probe.texel("after the barrier", executor, target, 3, 0, 0.75F, 0.5F, 0.25F, 1);
        write.close();
        blue.close();
        fetch.close();
        target.close();
        image.close();
    }

    /**
     * Begins passes on one set of attachments again and again: a later clear must still clear, later loads must keep
     * earlier draws, and a pass on a new texture after the old one closed must not meet the old framebuffer.
     */
    private static void reusedTarget(ChaosGpuExecutor executor, Probe probe) {
        ChaosGpuTexture target = color(executor, "reused", 4, 1);
        ChaosGpuPipeline blue = executor.createPipeline(ChaosGpuPipelineDescriptor.draw("reused blue", fullscreen(), fragment("reused blue", "out vec4 color; void main() { color = vec4(0.0, 0.0, 1.0, 1.0); }")));
        ChaosGpuPipeline white = executor.createPipeline(ChaosGpuPipelineDescriptor.draw("reused white", fullscreen(), fragment("reused white", "out vec4 color; void main() { color = vec4(1.0); }")));
        executor.beginRenderPass(ChaosGpuRenderPassDescriptor.of("red", null, ChaosGpuColorAttachment.clear(target, 1, 0, 0, 1))).close();
        executor.beginRenderPass(ChaosGpuRenderPassDescriptor.of("green", null, ChaosGpuColorAttachment.clear(target, 0, 1, 0, 1))).close();
        drawColumn(executor, ChaosGpuRenderPassDescriptor.of("first load", null, ChaosGpuColorAttachment.load(target)), blue, 0);
        drawColumn(executor, ChaosGpuRenderPassDescriptor.of("second load", null, ChaosGpuColorAttachment.load(target)), white, 3);
        probe.texel("first load", executor, target, 0, 0, 0, 0, 1, 1);
        probe.texel("cleared again", executor, target, 1, 0, 0, 1, 0, 1);
        probe.texel("second load", executor, target, 3, 0, 1, 1, 1, 1);
        target.close();
        ChaosGpuTexture replacement = color(executor, "replacement", 4, 1);
        drawColumn(executor, ChaosGpuRenderPassDescriptor.of("replacement", null, ChaosGpuColorAttachment.clear(replacement, 1, 0, 0, 1)), blue, 2);
        probe.texel("after the old attachment closed", executor, replacement, 2, 0, 0, 0, 1, 1);
        probe.texel("cleared replacement", executor, replacement, 0, 0, 1, 0, 0, 1);
        blue.close();
        white.close();
        replacement.close();
    }

    /** Draws {@code pipeline} into column {@code x} of a pass on {@code descriptor}. */
    private static void drawColumn(ChaosGpuExecutor executor, ChaosGpuRenderPassDescriptor descriptor, ChaosGpuPipeline pipeline, int x) {
        try (ChaosGpuRenderPass pass = executor.beginRenderPass(descriptor)) {
            pass.setPipeline(pipeline);
            pass.setRenderState(ChaosGpuRenderState.create().scissor(x, 0, 1, descriptor.height()));
            pass.drawFullscreen();
            pass.setRenderState(ChaosGpuRenderState.create().noScissor());
        }
    }

    /** Two image writes and one storage write made visible to their readers by one transition call. */
    private static void batchedTransitions(ChaosGpuExecutor executor, Probe probe) {
        ChaosGpuTexture first = color(executor, "batch first", 4, 4);
        ChaosGpuTexture second = color(executor, "batch second", 4, 4);
        ChaosGpuBuffer counter = executor.createBuffer("batch counter", Integer.BYTES, ChaosGpuBufferUsage.DYNAMIC);
        executor.clearBuffer(counter);
        ChaosGpuPipeline write = executor.createPipeline(ChaosGpuPipelineDescriptor.compute("batch write", ChaosGpuShaderSource.raw("batch write", IMAGE_WRITE)));
        ChaosGpuPipeline count = executor.createPipeline(ChaosGpuPipelineDescriptor.compute("batch count", ChaosGpuShaderSource.raw("batch count", COUNT)));
        writeImage(executor, write, first);
        writeImage(executor, write, second);
        try (ChaosGpuComputePass pass = executor.beginComputePass("batch count")) {
            pass.setPipeline(count);
            pass.bind(new ChaosGpuBindings().storage(1, counter));
            pass.dispatch(1, 1, 1);
        }
        ChaosGpuAccess computeWrite = ChaosGpuAccess.imageWrite(ChaosGpuAccess.COMPUTE_STAGE);
        ChaosGpuAccess fragmentRead = ChaosGpuAccess.sampled(ChaosGpuAccess.FRAGMENT_STAGE);
        executor.transition(new ChaosGpuTransitions()
                .add(first, computeWrite, fragmentRead)
                .add(second, computeWrite, fragmentRead)
                .add(counter, ChaosGpuAccess.storageWrite(ChaosGpuAccess.COMPUTE_STAGE), ChaosGpuAccess.TRANSFER_READ));
        ChaosGpuTexture probeTexture = color(executor, "batch probe", 1, 1);
        ChaosGpuPipeline fetch = executor.createPipeline(ChaosGpuPipelineDescriptor.draw("batch fetch", fullscreen(), fragment("batch fetch", FETCH)).resourceBinding("source", ChaosGpuResourceBinding.Kind.TEXTURE, 0));
        fetchInto(executor, fetch, first, probeTexture);
        probe.texel("first image", executor, probeTexture, 0, 0, 0.75F, 0.5F, 0.25F, 1);
        fetchInto(executor, fetch, second, probeTexture);
        probe.texel("second image", executor, probeTexture, 0, 0, 0.75F, 0.5F, 0.25F, 1);
        probe.value("invocations", 2, readUint(executor, counter));
        write.close();
        count.close();
        fetch.close();
        probeTexture.close();
        first.close();
        second.close();
        counter.close();
    }

    /** Constant 0 stays the backend's reversed-Z flag, so the scenario specializes 1 and up. */
    private static void specialization(ChaosGpuExecutor executor, Probe probe) {
        String body = "#version 450 core\nlayout(constant_id = 1) const float red = 0.0; layout(constant_id = 2) const int green = 0; layout(constant_id = 3) const bool blue = false;"
                + " layout(location = 0) out vec4 color; void main() { color = vec4(red, float(green) * 0.25, blue ? 1.0 : 0.0, 1.0); }\n";
        ChaosGpuPipeline specialized = executor.createPipeline(ChaosGpuPipelineDescriptor.draw("specialized", fullscreen(), ChaosGpuShaderSource.raw("specialized", body))
                .specialize(1, 0.5F)
                .specialize(2, 1)
                .specialize(3, true));
        ChaosGpuTexture probeTexture = color(executor, "probe", 1, 1);
        try (ChaosGpuRenderPass pass = executor.beginRenderPass(ChaosGpuRenderPassDescriptor.of("specialized", null, ChaosGpuColorAttachment.overwrite(probeTexture)))) {
            pass.setPipeline(specialized);
            pass.drawFullscreen();
        }
        probe.texel("float, int, bool in a draw", executor, probeTexture, 0, 0, 0.5F, 0.25F, 1, 1);
        specialized.close();
        probeTexture.close();
        if (!executor.supports(ChaosGpuFeature.COMPUTE) || !executor.supports(ChaosGpuFeature.SHADER_STORAGE)) return;
        ChaosGpuBuffer answer = executor.createBuffer("answer", Integer.BYTES, ChaosGpuBufferUsage.DYNAMIC);
        ChaosGpuPipeline compute = executor.createPipeline(ChaosGpuPipelineDescriptor.compute("specialized compute", ChaosGpuShaderSource.raw("specialized compute", "#version 450 core\nlayout(local_size_x = 1) in; layout(constant_id = 4) const uint answer = 0u; layout(std430, binding = 0) buffer Answer { uint value; }; void main() { value = answer; }\n"))
                .specialize(4, 42));
        try (ChaosGpuComputePass pass = executor.beginComputePass("specialized compute")) {
            pass.setPipeline(compute);
            pass.bind(new ChaosGpuBindings().storage(0, answer));
            pass.dispatch(1, 1, 1);
        }
        executor.transition(answer, ChaosGpuAccess.storageWrite(ChaosGpuAccess.COMPUTE_STAGE), ChaosGpuAccess.TRANSFER_READ);
        probe.value("uint in a dispatch", 42, readUint(executor, answer));
        compute.close();
        answer.close();
    }

    private static void readySpirv(ChaosGpuExecutor executor, Probe probe) {
        ChaosGpuTexture source = color(executor, "spirv source", 1, 1);
        executor.writeTexture2D(source, 0, 0, 1, 1, ChaosGpuTextureFormat.RGBA32F, floats(0.5F, 1.0F, 0.25F, 1.0F));
        ChaosGpuShaderSource vertex = ChaosGpuShaderSource.spirv("ready vertex", ChaosGpuReadySpirv.VERTEX_SOURCE, ChaosGpuReadySpirv.VERTEX);
        ChaosGpuShaderSource fragment = ChaosGpuShaderSource.spirv("ready fragment", ChaosGpuReadySpirv.FRAGMENT_SOURCE, ChaosGpuReadySpirv.FRAGMENT);
        ChaosGpuPipeline ready = executor.createPipeline(ChaosGpuPipelineDescriptor.draw("ready spirv", vertex, fragment).specialize(1, 0.5F));
        ChaosGpuTexture probeTexture = color(executor, "probe", 1, 1);
        fetchInto(executor, ready, source, probeTexture);
        probe.texel("texel times specialized scale", executor, probeTexture, 0, 0, 0.25F, 0.5F, 0.125F, 0.5F);
        ready.close();
        probeTexture.close();
        source.close();
    }

    private static void firstFrame(ChaosGpuExecutor executor, Probe probe, List<ChaosGpuPipeline> kept) {
        ChaosGpuPipeline tinted = executor.createPipeline(ChaosGpuPipelineDescriptor.draw("tinted", fullscreen(), fragment("tinted", "uniform sampler2D source; uniform vec4 tint; out vec4 color; void main() { color = texelFetch(source, ivec2(0), 0) * tint; }"))
                .resourceBinding("source", ChaosGpuResourceBinding.Kind.TEXTURE, 0));
        kept.add(tinted);
        tintedFrame(executor, probe, tinted, "first frame", 0.5F, new float[] {1.0F, 0.5F, 0.25F, 1.0F});
    }

    /** Runs after the frame boundary that let the first frame's textures be destroyed; its pipeline stays alive across it. */
    private static void secondFrame(ChaosGpuExecutor executor, Probe probe, List<ChaosGpuPipeline> kept) {
        ChaosGpuPipeline tinted = kept.remove(0);
        tintedFrame(executor, probe, tinted, "second frame", 1.0F, new float[] {0.25F, 0.75F, 1.0F, 1.0F});
        tinted.close();
    }

    private static void tintedFrame(ChaosGpuExecutor executor, Probe probe, ChaosGpuPipeline tinted, String name, float gray, float[] tint) {
        ChaosGpuTexture source = color(executor, name + " source", 1, 1);
        executor.writeTexture2D(source, 0, 0, 1, 1, ChaosGpuTextureFormat.RGBA32F, floats(gray, gray, gray, 1.0F));
        ChaosGpuTexture target = color(executor, name, 2, 2);
        try (ChaosGpuRenderPass pass = executor.beginRenderPass(ChaosGpuRenderPassDescriptor.of(name, null, ChaosGpuColorAttachment.overwrite(target)))) {
            pass.setPipeline(tinted);
            pass.bind(new ChaosGpuBindings().texture2D(0, source));
            pass.uniformFloat4(tinted.uniform("tint"), tint[0], tint[1], tint[2], tint[3]);
            pass.drawFullscreen();
        }
        probe.texel(name, executor, target, 1, 1, gray * tint[0], gray * tint[1], gray * tint[2], tint[3]);
        source.close();
        target.close();
    }

    /** Reads texel ({@code x}, {@code y}) of level 0 of {@code texture} as four floats. */
    public static float[] readTexel(ChaosGpuExecutor executor, ChaosGpuTexture texture, int x, int y) {
        FloatBuffer texels = MemoryUtil.memAllocFloat(texture.width() * texture.height() * 4);
        try {
            executor.readTexture(texture, texels);
            int base = (y * texture.width() + x) * 4;
            return new float[] {texels.get(base), texels.get(base + 1), texels.get(base + 2), texels.get(base + 3)};
        } finally {
            MemoryUtil.memFree(texels);
        }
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

    public static ChaosGpuTexture color(ChaosGpuExecutor executor, String label, int width, int height) {
        return executor.createTexture(ChaosGpuTextureDescriptor.texture2D(label, ChaosGpuTextureFormat.RGBA32F, width, height, 1));
    }

    public static ChaosGpuShaderSource fullscreen() {
        return ChaosGpuShaderSource.raw("fullscreen", FULLSCREEN);
    }

    /** A GLSL 330 fragment stage from {@code body}, the declarations and {@code main} without the version line. */
    public static ChaosGpuShaderSource fragment(String label, String body) {
        return ChaosGpuShaderSource.raw(label, "#version 330 core\n" + body + "\n");
    }

    public static ByteBuffer floats(float... values) {
        ByteBuffer bytes = ByteBuffer.allocateDirect(values.length * Float.BYTES).order(ByteOrder.nativeOrder());
        for (float value : values) bytes.putFloat(value);
        return bytes.flip();
    }
}
