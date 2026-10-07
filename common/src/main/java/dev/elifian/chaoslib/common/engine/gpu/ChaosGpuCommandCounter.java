package dev.elifian.chaoslib.common.engine.gpu;

public final class ChaosGpuCommandCounter {
    private long draws;
    private long dispatches;
    private long pipelineBinds;
    private long targetBinds;
    private long renderStateChanges;
    private long resourceBinds;

    public void countDraw() {
        this.draws++;
    }

    public void countDispatch() {
        this.dispatches++;
    }

    public void countPipelineBind() {
        this.pipelineBinds++;
    }

    public void countTargetBind() {
        this.targetBinds++;
    }

    public void countRenderStateChange() {
        this.renderStateChanges++;
    }

    public void countResourceBinds(int resources) {
        this.resourceBinds += resources;
    }

    public long draws() {
        return this.draws;
    }

    public long dispatches() {
        return this.dispatches;
    }

    public long pipelineBinds() {
        return this.pipelineBinds;
    }

    public long targetBinds() {
        return this.targetBinds;
    }

    public long renderStateChanges() {
        return this.renderStateChanges;
    }

    public long resourceBinds() {
        return this.resourceBinds;
    }

    public long submissions() {
        return this.draws + this.dispatches;
    }

    public long stateChanges() {
        return this.pipelineBinds + this.targetBinds + this.renderStateChanges + this.resourceBinds;
    }
}
