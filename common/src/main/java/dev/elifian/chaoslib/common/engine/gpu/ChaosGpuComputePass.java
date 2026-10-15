package dev.elifian.chaoslib.common.engine.gpu;

public interface ChaosGpuComputePass extends ChaosGpuPass {
    void dispatch(int groupsX, int groupsY, int groupsZ);

    void dispatchIndirect(ChaosGpuBuffer buffer, long byteOffset);

    void async();
}
