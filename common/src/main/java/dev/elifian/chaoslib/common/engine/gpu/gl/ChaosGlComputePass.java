package dev.elifian.chaoslib.common.engine.gpu.gl;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuCommandCounter;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuComputePass;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL43;

final class ChaosGlComputePass extends ChaosGlPass implements ChaosGpuComputePass {
    ChaosGlComputePass(ChaosGlExecutor executor) {
        super(executor);
    }

    ChaosGlComputePass begin(String label) {
        start(label);
        return this;
    }

    @Override
    public void dispatch(int groupsX, int groupsY, int groupsZ) {
        countDispatch();
        GL43.glDispatchCompute(groupsX, groupsY, groupsZ);
    }

    @Override
    public void dispatchIndirect(ChaosGpuBuffer buffer, long byteOffset) {
        countDispatch();
        GL15.glBindBuffer(GL43.GL_DISPATCH_INDIRECT_BUFFER, this.executor.use(buffer));
        GL43.glDispatchComputeIndirect(byteOffset);
        GL15.glBindBuffer(GL43.GL_DISPATCH_INDIRECT_BUFFER, 0);
    }

    @Override
    public void async() {
    }

    private void countDispatch() {
        ChaosGpuCommandCounter counter = this.executor.commandCounter;
        if (counter != null) {
            counter.countDispatch();
        }
    }
}
