//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuAccess;
import org.junit.jupiter.api.Test;
import org.lwjgl.opengl.GL42;
import org.lwjgl.opengl.GL43;

class ChaosGlTransitionsTest {
    private static final int FRAGMENT = ChaosGpuAccess.FRAGMENT_STAGE;
    private static final int COMPUTE = ChaosGpuAccess.COMPUTE_STAGE;

    @Test
    void coherentWritesNeedNoBarrier() {
        assertEquals(0, ChaosGlTransitions.memoryBarrierBits(ChaosGpuAccess.COLOR_ATTACHMENT, ChaosGpuAccess.sampled(FRAGMENT), false));
        assertEquals(0, ChaosGlTransitions.memoryBarrierBits(ChaosGpuAccess.TRANSFER_WRITE, ChaosGpuAccess.imageRead(COMPUTE), false));
        assertEquals(0, ChaosGlTransitions.memoryBarrierBits(ChaosGpuAccess.sampled(FRAGMENT), ChaosGpuAccess.imageWrite(COMPUTE), false));
    }

    @Test
    void imageStoresMapToTheReadersBit() {
        ChaosGpuAccess written = ChaosGpuAccess.imageWrite(COMPUTE);
        assertEquals(GL42.GL_TEXTURE_FETCH_BARRIER_BIT, ChaosGlTransitions.memoryBarrierBits(written, ChaosGpuAccess.sampled(FRAGMENT), false));
        assertEquals(GL42.GL_SHADER_IMAGE_ACCESS_BARRIER_BIT, ChaosGlTransitions.memoryBarrierBits(written, ChaosGpuAccess.imageRead(FRAGMENT), false));
        assertEquals(GL42.GL_FRAMEBUFFER_BARRIER_BIT, ChaosGlTransitions.memoryBarrierBits(written, ChaosGpuAccess.COLOR_ATTACHMENT, false));
        assertEquals(GL42.GL_TEXTURE_UPDATE_BARRIER_BIT | GL42.GL_FRAMEBUFFER_BARRIER_BIT, ChaosGlTransitions.memoryBarrierBits(written, ChaosGpuAccess.TRANSFER_READ, false));
    }

    @Test
    void storageWritesMapToTheConsumersBit() {
        ChaosGpuAccess written = ChaosGpuAccess.storageWrite(COMPUTE);
        assertEquals(GL43.GL_SHADER_STORAGE_BARRIER_BIT, ChaosGlTransitions.memoryBarrierBits(written, ChaosGpuAccess.storageRead(FRAGMENT), true));
        assertEquals(GL42.GL_COMMAND_BARRIER_BIT, ChaosGlTransitions.memoryBarrierBits(written, ChaosGpuAccess.INDIRECT, true));
        assertEquals(GL42.GL_VERTEX_ATTRIB_ARRAY_BARRIER_BIT, ChaosGlTransitions.memoryBarrierBits(written, ChaosGpuAccess.VERTEX, true));
        assertEquals(GL42.GL_UNIFORM_BARRIER_BIT, ChaosGlTransitions.memoryBarrierBits(written, ChaosGpuAccess.uniform(FRAGMENT), true));
        assertEquals(GL42.GL_BUFFER_UPDATE_BARRIER_BIT, ChaosGlTransitions.memoryBarrierBits(written, ChaosGpuAccess.TRANSFER_READ, true));
    }
}
