//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.engine.gpu.vk;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexAttribute;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInput;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInputDescriptor;
import java.util.List;

final class ChaosVkVertexInput extends ChaosVkResource implements ChaosGpuVertexInput {
    final int[] locations;
    final ChaosVkBuffer[] buffers;
    final long[] offsets;
    final int[] strides;
    final int[] divisors;
    final int[] formats;
    final ChaosVkBuffer indices;

    ChaosVkVertexInput(ChaosVkExecutor owner, ChaosGpuVertexInputDescriptor descriptor) {
        super(owner, descriptor.label());
        List<ChaosGpuVertexAttribute> attributes = descriptor.attributes();
        int count = attributes.size();
        this.locations = new int[count];
        this.buffers = new ChaosVkBuffer[count];
        this.offsets = new long[count];
        this.strides = new int[count];
        this.divisors = new int[count];
        this.formats = new int[count];
        for (int index = 0; index < count; index++) {
            ChaosGpuVertexAttribute attribute = attributes.get(index);
            this.locations[index] = attribute.location();
            this.buffers[index] = (ChaosVkBuffer) attribute.buffer();
            this.offsets[index] = attribute.offset();
            this.strides[index] = attribute.stride() == 0 ? attribute.components() * ChaosVkDevice.attributeBytes(attribute.type()) : attribute.stride();
            this.divisors[index] = attribute.divisor();
            this.formats[index] = ChaosVkDevice.vertexFormat(attribute);
        }
        this.indices = (ChaosVkBuffer) descriptor.indexBuffer();
    }

    int find(int location) {
        for (int index = 0; index < this.locations.length; index++) {
            if (this.locations[index] == location) return index;
        }
        return -1;
    }

    @Override
    void onClose() {
    }
}
