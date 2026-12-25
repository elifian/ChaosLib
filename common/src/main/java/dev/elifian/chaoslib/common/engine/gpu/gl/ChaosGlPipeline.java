//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderState;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL31;
import org.lwjgl.system.MemoryStack;

final class ChaosGlPipeline extends ChaosGlResource implements ChaosGpuPipeline {
    final ChaosGlProgram program;
    final boolean compute;
    final boolean tessellated;
    final ChaosGpuRenderState renderState;

    ChaosGlPipeline(ChaosGlExecutor owner, String label, ChaosGlProgram program, boolean compute, boolean tessellated, ChaosGpuRenderState renderState, boolean owned) {
        super(owner, label, program.id, owned);
        this.program = program;
        this.compute = compute;
        this.tessellated = tessellated;
        this.renderState = renderState;
    }

    @Override
    public boolean isCompute() {
        return this.compute;
    }

    @Override
    public int uniform(String name) {
        if (this.id == 0) return -1;
        if (!this.owned) return GL20.glGetUniformLocation(this.id, name);
        int location = this.program.uniformLocations.getInt(name);
        if (location == ChaosGlProgram.UNRESOLVED_LOCATION) {
            location = GL20.glGetUniformLocation(this.id, name);
            this.program.uniformLocations.put(name, location);
        }
        return location;
    }

    @Override
    public List<String> uniformNames() {
        List<String> names = new ArrayList<>();
        if (this.id == 0) return names;
        int count = GL20.glGetProgrami(this.id, GL20.GL_ACTIVE_UNIFORMS);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            for (int index = 0; index < count; index++) {
                names.add(GL20.glGetActiveUniform(this.id, index, 256, stack.mallocInt(1), stack.mallocInt(1)));
            }
        }
        return names;
    }

    void bindUniformBlock(String name, int binding) {
        Integer bound = this.program.uniformBlockBindings.get(name);
        if (bound != null && bound == binding) return;
        int index = GL31.glGetUniformBlockIndex(this.id, name);
        if (index != GL31.GL_INVALID_INDEX) GL31.glUniformBlockBinding(this.id, index, binding);
        this.program.uniformBlockBindings.put(name, binding);
    }

    @Override
    void delete() {
        this.owner.programCache.release(this.program);
    }

    @Override
    ChaosGlDeletionQueue.Kind kind() {
        return ChaosGlDeletionQueue.Kind.PROGRAM;
    }
}
