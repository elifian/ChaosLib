package dev.elifian.chaoslib.common.engine.gpu.gl;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderState;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL31;
import org.lwjgl.system.MemoryStack;

final class ChaosGlPipeline extends ChaosGlResource implements ChaosGpuPipeline {
    private static final int UNRESOLVED_LOCATION = Integer.MIN_VALUE;

    final boolean compute;
    final boolean tessellated;
    final ChaosGpuRenderState renderState;
    private final Map<String, Integer> uniformBlockBindings = new HashMap<>();
    private final Object2IntOpenHashMap<String> uniformLocations = new Object2IntOpenHashMap<>();

    ChaosGlPipeline(ChaosGlExecutor owner, String label, int id, boolean compute, boolean tessellated, ChaosGpuRenderState renderState, boolean owned) {
        super(owner, label, id, owned);
        this.compute = compute;
        this.tessellated = tessellated;
        this.renderState = renderState;
        this.uniformLocations.defaultReturnValue(UNRESOLVED_LOCATION);
    }

    @Override
    public boolean isCompute() {
        return this.compute;
    }

    @Override
    public int uniform(String name) {
        if (this.id == 0) {
            return -1;
        }
        if (!this.owned) {
            return GL20.glGetUniformLocation(this.id, name);
        }
        int location = this.uniformLocations.getInt(name);
        if (location == UNRESOLVED_LOCATION) {
            location = GL20.glGetUniformLocation(this.id, name);
            this.uniformLocations.put(name, location);
        }
        return location;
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
