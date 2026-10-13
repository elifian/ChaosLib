package dev.elifian.chaoslib.common.engine.gpu.vk;

import java.nio.ByteBuffer;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.shaderc.Shaderc;

final class ChaosVkShaderCompiler implements AutoCloseable {
    private final long compiler;
    private final long options;

    ChaosVkShaderCompiler() throws ChaosVkException {
        try {
            this.compiler = Shaderc.shaderc_compiler_initialize();
        } catch (Throwable failure) {
            throw new ChaosVkException("shaderc is unavailable: " + failure.getMessage());
        }
        if (this.compiler == 0L) {
            throw new ChaosVkException("shaderc failed to initialize");
        }
        this.options = Shaderc.shaderc_compile_options_initialize();
        Shaderc.shaderc_compile_options_set_target_env(this.options, Shaderc.shaderc_target_env_vulkan,
                Shaderc.shaderc_env_version_vulkan_1_2);
        Shaderc.shaderc_compile_options_set_optimization_level(this.options,
                Shaderc.shaderc_optimization_level_performance);
    }

    String preprocess(String source, String label) throws ChaosVkException {
        long result = Shaderc.shaderc_compile_into_preprocessed_text(this.compiler, source,
                Shaderc.shaderc_glsl_compute_shader, label, "main", this.options);
        try {
            if (Shaderc.shaderc_result_get_compilation_status(result) != Shaderc.shaderc_compilation_status_success) {
                throw new ChaosVkException(label + ": " + Shaderc.shaderc_result_get_error_message(result));
            }
            return MemoryUtil.memUTF8(Shaderc.shaderc_result_get_bytes(result));
        } finally {
            Shaderc.shaderc_result_release(result);
        }
    }

    ByteBuffer compileCompute(String source, String label) throws ChaosVkException {
        long result = Shaderc.shaderc_compile_into_spv(this.compiler, source, Shaderc.shaderc_glsl_compute_shader,
                label, "main", this.options);
        try {
            if (Shaderc.shaderc_result_get_compilation_status(result) != Shaderc.shaderc_compilation_status_success) {
                throw new ChaosVkException(label + ": " + Shaderc.shaderc_result_get_error_message(result));
            }
            ByteBuffer spirv = Shaderc.shaderc_result_get_bytes(result);
            ByteBuffer copy = MemoryUtil.memAlloc(spirv.remaining());
            MemoryUtil.memCopy(spirv, copy);
            return copy;
        } finally {
            Shaderc.shaderc_result_release(result);
        }
    }

    @Override
    public void close() {
        Shaderc.shaderc_compile_options_release(this.options);
        Shaderc.shaderc_compiler_release(this.compiler);
    }
}
