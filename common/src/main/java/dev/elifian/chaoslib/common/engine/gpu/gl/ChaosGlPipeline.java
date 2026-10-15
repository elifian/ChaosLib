package dev.elifian.chaoslib.common.engine.gpu.gl;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL31;
import org.lwjgl.system.MemoryStack;

final class ChaosGlPipeline extends ChaosGlResource implements ChaosGpuPipeline {
    final boolean compute;
    final boolean tessellated;
    final ChaosGpuRenderState renderState;
    final String computeSource;
    private final Map<String, Integer> uniformBlockBindings = new HashMap<>();

    ChaosGlPipeline(ChaosGlExecutor owner, String label, int id, String computeSource, boolean tessellated,
                    ChaosGpuRenderState renderState, boolean owned) {
        super(owner, label, id, owned);
        this.compute = computeSource != null;
        this.computeSource = computeSource;
        this.tessellated = tessellated;
        this.renderState = renderState;
    }

    @Override
    public boolean isCompute() {
        return this.compute;
    }

    @Override
    public int uniform(String name) {
        return this.id == 0 ? -1 : GL20.glGetUniformLocation(this.id, name);
    }

    @Override
    public List<String> uniformNames() {
        List<String> names = new ArrayList<>();
        if (this.id == 0) {
            return names;
        }
        int count = GL20.glGetProgrami(this.id, GL20.GL_ACTIVE_UNIFORMS);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            for (int index = 0; index < count; index++) {
                names.add(GL20.glGetActiveUniform(this.id, index, 256, stack.mallocInt(1), stack.mallocInt(1)));
            }
        }
        return names;
    }

    void bindUniformBlock(String name, int binding) {
        Integer bound = this.uniformBlockBindings.get(name);
        if (bound != null && bound == binding) {
            return;
        }
        int index = GL31.glGetUniformBlockIndex(this.id, name);
        if (index != GL31.GL_INVALID_INDEX) {
            GL31.glUniformBlockBinding(this.id, index, binding);
        }
        this.uniformBlockBindings.put(name, binding);
    }

    @Override
    ChaosGlDeletionQueue.Kind kind() {
        return ChaosGlDeletionQueue.Kind.PROGRAM;
    }
}
