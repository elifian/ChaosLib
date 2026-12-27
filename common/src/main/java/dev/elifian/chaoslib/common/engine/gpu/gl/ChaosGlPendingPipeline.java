//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPendingPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipelineDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuResourceBinding;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuShaderSource;
import dev.elifian.chaoslib.common.gpu.debug.ChaosGlDebug;
import java.util.Map;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.ARBParallelShaderCompile;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL31;
import org.lwjgl.opengl.GL32;
import org.lwjgl.opengl.GL40;
import org.lwjgl.opengl.GL43;
import org.lwjgl.opengl.GLCapabilities;
import org.lwjgl.opengl.KHRParallelShaderCompile;

final class ChaosGlPendingPipeline implements ChaosGpuPendingPipeline {
    private static final int DRIVER_THREADS = Math.max(1, Runtime.getRuntime().availableProcessors() - 1);
    private static final int MAX_STAGES = 6;
    private static Boolean compilesInParallel;

    private final ChaosGlExecutor executor;
    private final ChaosGlProgramCache programCache;
    private final ChaosGpuPipelineDescriptor descriptor;
    private final String cacheKey;
    /** The live program of another pipeline built from the same key, which this one shares instead of building. */
    private @Nullable ChaosGlProgram shared;
    private int program;
    private final int[] shaders = new int[MAX_STAGES];
    private final ChaosGpuShaderSource[] shaderSources = new ChaosGpuShaderSource[MAX_STAGES];
    private int shaderCount;
    /** Loaded from a cached binary, so there is no link to check. */
    private boolean isLoadedFromBinary;
    private long stallNanos;
    private boolean isFinished;

    private ChaosGlPendingPipeline(ChaosGlExecutor executor, ChaosGlProgramCache programCache, ChaosGpuPipelineDescriptor descriptor) {
        this.executor = executor;
        this.programCache = programCache;
        this.descriptor = descriptor;
        this.cacheKey = programCache.key(descriptor);
    }

    static ChaosGlPendingPipeline begin(ChaosGlExecutor executor, ChaosGlProgramCache programCache, ChaosGpuPipelineDescriptor descriptor) {
        if (!descriptor.specializationConstants().isEmpty()) {
            throw new UnsupportedOperationException("Pipeline " + descriptor.label() + " uses specialization constants, which OpenGL lacks");
        }
        enableParallelCompile();
        ChaosGlPendingPipeline pending = new ChaosGlPendingPipeline(executor, programCache, descriptor);
        long startNanos = System.nanoTime();
        try {
            pending.start();
        } catch (RuntimeException exception) {
            pending.release();
            throw exception;
        }
        pending.stallNanos = System.nanoTime() - startNanos;
        return pending;
    }

    @Override
    public boolean isReady() {
        return this.shared != null || this.isLoadedFromBinary || !compilesInParallel || GL20.glGetProgrami(this.program, ARBParallelShaderCompile.GL_COMPLETION_STATUS_ARB) == GL11.GL_TRUE;
    }

    @Override
    public ChaosGpuPipeline finish() {
        if (this.isFinished) {
            throw new IllegalStateException("Pipeline " + this.descriptor.label() + " is already finished");
        }
        this.isFinished = true;
        String label = this.descriptor.label();
        if (this.shared != null) return pipeline(label, this.shared);
        long finishStartNanos = System.nanoTime();
        try {
            if (!this.isLoadedFromBinary) checkLinked(label);
        } catch (RuntimeException exception) {
            release();
            throw exception;
        }
        ChaosGlShaderDiagnostics.ready(label, this.stallNanos + System.nanoTime() - finishStartNanos, this.isLoadedFromBinary, this.program);
        if (!this.descriptor.resourceBindings().isEmpty()) applyResourceBindings();
        releaseShaders();
        ChaosGlDebug.check("ChaosGlExecutor.createPipeline." + label);
        // A program linked here from source is finished by the link; one loaded from a binary waits for its first draw.
        boolean needsFirstDraw = this.isLoadedFromBinary && this.descriptor.compute() == null;
        return pipeline(label, this.programCache.adopt(this.cacheKey, this.program, firstDrawMode(), needsFirstDraw));
    }

    private ChaosGlPipeline pipeline(String label, ChaosGlProgram program) {
        return new ChaosGlPipeline(this.executor, label, program, this.descriptor.compute() != null, this.descriptor.tessellationEvaluation() != null, this.descriptor.renderState(), true);
    }

    private int firstDrawMode() {
        if (this.descriptor.tessellationEvaluation() != null) return GL40.GL_PATCHES;
        if (this.descriptor.geometry() != null) return GL20.glGetProgrami(this.program, GL32.GL_GEOMETRY_INPUT_TYPE);
        return GL11.GL_TRIANGLES;
    }

    /** Linking and loading a binary both reset sampler uniforms and block bindings, so this runs after either. */
    private void applyResourceBindings() {
        boolean hasStorageBlocks = GL.getCapabilities().OpenGL43;
        GL20.glUseProgram(this.program);
        for (ChaosGpuResourceBinding resource : this.descriptor.resourceBindings()) {
            switch (resource.kind()) {
                case TEXTURE, IMAGE -> {
                    int location = GL20.glGetUniformLocation(this.program, resource.name());
                    if (location >= 0) GL20.glUniform1i(location, resource.binding());
                }
                case UNIFORM_BLOCK -> {
                    int block = GL31.glGetUniformBlockIndex(this.program, resource.name());
                    if (block != GL31.GL_INVALID_INDEX) GL31.glUniformBlockBinding(this.program, block, resource.binding());
                }
                case STORAGE_BLOCK -> {
                    if (!hasStorageBlocks) continue;
                    int block = GL43.glGetProgramResourceIndex(this.program, GL43.GL_SHADER_STORAGE_BLOCK, resource.name());
                    if (block != GL31.GL_INVALID_INDEX) GL43.glShaderStorageBlockBinding(this.program, block, resource.binding());
                }
            }
        }
        ChaosGlInterop.useProgram(0);
    }

    @Override
    public void cancel() {
        if (this.isFinished) return;
        this.isFinished = true;
        release();
    }

    private static void enableParallelCompile() {
        if (compilesInParallel != null) return;
        GLCapabilities caps = GL.getCapabilities();
        boolean isSupported = caps.GL_ARB_parallel_shader_compile || caps.GL_KHR_parallel_shader_compile;
        int threads = DRIVER_THREADS;
        if (caps.GL_ARB_parallel_shader_compile) ARBParallelShaderCompile.glMaxShaderCompilerThreadsARB(threads);
        else if (caps.GL_KHR_parallel_shader_compile) KHRParallelShaderCompile.glMaxShaderCompilerThreadsKHR(threads);
        compilesInParallel = isSupported;
        ChaosGlShaderDiagnostics.logDriver(compilesInParallel, threads);
    }

    /** Shares a live program built from the same key, else loads its binary, else builds it from source. */
    private void start() {
        this.shared = this.programCache.acquire(this.cacheKey);
        if (this.shared != null) return;
        this.program = GL20.glCreateProgram();
        this.isLoadedFromBinary = this.programCache.isAvailable() && this.programCache.load(this.program, this.cacheKey);
        if (!this.isLoadedFromBinary) startLink();
    }

    private void startLink() {
        addStage(GL43.GL_COMPUTE_SHADER, this.descriptor.compute());
        addStage(GL20.GL_VERTEX_SHADER, this.descriptor.vertex());
        addStage(GL40.GL_TESS_CONTROL_SHADER, this.descriptor.tessellationControl());
        addStage(GL40.GL_TESS_EVALUATION_SHADER, this.descriptor.tessellationEvaluation());
        addStage(GL32.GL_GEOMETRY_SHADER, this.descriptor.geometry());
        addStage(GL20.GL_FRAGMENT_SHADER, this.descriptor.fragment());
        compileStages();
        for (Map.Entry<String, Integer> attribute : this.descriptor.attributeLocations().entrySet()) {
            GL20.glBindAttribLocation(this.program, attribute.getValue(), attribute.getKey());
        }
        for (Map.Entry<String, Integer> output : this.descriptor.fragmentOutputs().entrySet()) {
            GL30.glBindFragDataLocation(this.program, output.getValue(), output.getKey());
        }
        if (!this.descriptor.feedbackVaryings().isEmpty()) {
            GL30.glTransformFeedbackVaryings(this.program, this.descriptor.feedbackVaryings().toArray(new CharSequence[0]), GL30.GL_INTERLEAVED_ATTRIBS);
        }
        this.programCache.prepareLink(this.program);
        ChaosGlShaderDiagnostics.beforeLink(this.descriptor.label());
        GL20.glLinkProgram(this.program);
    }

    private void addStage(int type, @Nullable ChaosGpuShaderSource source) {
        if (source == null) return;
        int shader = GL20.glCreateShader(type);
        this.shaders[this.shaderCount] = shader;
        this.shaderSources[this.shaderCount] = source;
        this.shaderCount++;
        uploadSource(shader, source);
    }

    private void compileStages() {
        for (int index = 0; index < this.shaderCount; index++) {
            GL20.glCompileShader(this.shaders[index]);
            GL20.glAttachShader(this.program, this.shaders[index]);
        }
    }

    private void uploadSource(int shader, ChaosGpuShaderSource source) {
        ChaosGlShaderDiagnostics.beforeSource(this.descriptor.label(), source);
        GL20.glShaderSource(shader, source.text());
    }

    private void checkLinked(String label) {
        if (GL20.glGetProgrami(this.program, GL20.GL_LINK_STATUS) == GL11.GL_TRUE) {
            this.programCache.store(this.program, this.cacheKey);
            return;
        }
        for (int index = 0; index < this.shaderCount; index++) {
            int shader = this.shaders[index];
            if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
                throw new IllegalStateException(ChaosGlShaderDiagnostics.compileFailure(label, this.shaderSources[index], GL20.glGetShaderInfoLog(shader)));
            }
        }
        throw new IllegalStateException(ChaosGlShaderDiagnostics.linkFailure(label, GL20.glGetProgramInfoLog(this.program), this.shaderSources, this.shaderCount));
    }

    private void release() {
        if (this.shared != null) {
            this.programCache.release(this.shared);
            return;
        }
        releaseShaders();
        GL20.glDeleteProgram(this.program);
    }

    private void releaseShaders() {
        for (int index = 0; index < this.shaderCount; index++) {
            GL20.glDetachShader(this.program, this.shaders[index]);
            GL20.glDeleteShader(this.shaders[index]);
        }
        this.shaderCount = 0;
    }
}
