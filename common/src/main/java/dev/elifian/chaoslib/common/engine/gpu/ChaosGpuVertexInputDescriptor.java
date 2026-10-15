package dev.elifian.chaoslib.common.engine.gpu;

import java.util.ArrayList;
import java.util.List;

public final class ChaosGpuVertexInputDescriptor {
    private final String label;
    private final List<ChaosGpuVertexAttribute> attributes = new ArrayList<>();
    private ChaosGpuBuffer indexBuffer;

    private ChaosGpuVertexInputDescriptor(String label) {
        this.label = label;
    }

    public static ChaosGpuVertexInputDescriptor create(String label) {
        return new ChaosGpuVertexInputDescriptor(label);
    }

    public ChaosGpuVertexInputDescriptor floats(int location, ChaosGpuBuffer buffer, int components,
                                                ChaosGpuAttributeType type, int stride, long offset) {
        return add(location, buffer, components, type, ChaosGpuVertexAttribute.Kind.FLOAT, stride, offset, 0);
    }

    public ChaosGpuVertexInputDescriptor normalized(int location, ChaosGpuBuffer buffer, int components,
                                                    ChaosGpuAttributeType type, int stride, long offset) {
        return add(location, buffer, components, type, ChaosGpuVertexAttribute.Kind.NORMALIZED, stride, offset, 0);
    }

    public ChaosGpuVertexInputDescriptor integers(int location, ChaosGpuBuffer buffer, int components,
                                                  ChaosGpuAttributeType type, int stride, long offset) {
        return add(location, buffer, components, type, ChaosGpuVertexAttribute.Kind.INTEGER, stride, offset, 0);
    }

    public ChaosGpuVertexInputDescriptor add(int location, ChaosGpuBuffer buffer, int components,
            ChaosGpuAttributeType type,
                                             ChaosGpuVertexAttribute.Kind kind, int stride, long offset, int divisor) {
        this.attributes.add(new ChaosGpuVertexAttribute(location, buffer, components, type, kind, stride, offset,
                divisor));
        return this;
    }

    public ChaosGpuVertexInputDescriptor instanced(int divisor) {
        ChaosGpuVertexAttribute last = this.attributes.remove(this.attributes.size() - 1);
        this.attributes.add(new ChaosGpuVertexAttribute(last.location(), last.buffer(), last.components(), last.type(),
                last.kind(), last.stride(), last.offset(), divisor));
        return this;
    }

    public ChaosGpuVertexInputDescriptor indices(ChaosGpuBuffer buffer) {
        this.indexBuffer = buffer;
        return this;
    }

    public String label() {
        return this.label;
    }

    public List<ChaosGpuVertexAttribute> attributes() {
        return this.attributes;
    }

    public ChaosGpuBuffer indexBuffer() {
        return this.indexBuffer;
    }
}
