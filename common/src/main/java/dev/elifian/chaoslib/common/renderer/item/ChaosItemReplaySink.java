//#file-if MC >= 1.21.1 && MC < 26.3
package dev.elifian.chaoslib.common.renderer.item;

interface ChaosItemReplaySink {
    void begin(int vertexCount);

    void vertex(float x, float y, float z, int argb, float u, float v, int overlay, int light, float nx, float ny, float nz);

    void end();
}
