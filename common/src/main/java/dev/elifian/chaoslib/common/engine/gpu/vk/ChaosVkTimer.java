//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.engine.gpu.vk;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTimer;
import java.nio.LongBuffer;
import java.util.Arrays;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.KHRSynchronization2;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VK12;
import org.lwjgl.vulkan.VkQueryPoolCreateInfo;

final class ChaosVkTimer extends ChaosVkResource implements ChaosGpuTimer {
    private static final int FRAMES_IN_FLIGHT = 4;
    private static final long NO_BEGIN = Long.MIN_VALUE;
    private static final long ALL_COMMANDS = 0x10000L;
    private static final int RESULT_FLAGS = VK10.VK_QUERY_RESULT_64_BIT | VK10.VK_QUERY_RESULT_WITH_AVAILABILITY_BIT;
    private static final int RESULT_STRIDE = 2 * Long.BYTES;

    private final int scopeCount;
    private final FrameSlot[] slots = new FrameSlot[FRAMES_IN_FLIGHT];
    private final long[] openBeginNanos;
    private final long[] results;
    private FrameSlot recording;
    private int nextWriteSlot;
    private int nextReadSlot;

    ChaosVkTimer(ChaosVkExecutor owner, String label, int scopeCount, int markersPerFrame) {
        super(owner, label);
        this.scopeCount = scopeCount;
        this.openBeginNanos = new long[scopeCount];
        this.results = new long[markersPerFrame * 2];
        Arrays.fill(this.openBeginNanos, NO_BEGIN);
        ChaosVkDevice device = owner.device;
        for (int index = 0; index < FRAMES_IN_FLIGHT; index++) {
            this.slots[index] = new FrameSlot(device, markersPerFrame);
        }
    }

    @Override
    public int scopeCount() {
        return this.scopeCount;
    }

    @Override
    public boolean beginFrame() {
        if (this.recording != null) endFrame();
        FrameSlot slot = this.slots[this.nextWriteSlot];
        if (isClosed() || slot.isPending) return false;
        VK12.vkResetQueryPool(this.owner.device.vk, slot.pool, 0, slot.scopes.length);
        slot.markerCount = 0;
        this.recording = slot;
        this.nextWriteSlot = (this.nextWriteSlot + 1) % FRAMES_IN_FLIGHT;
        return true;
    }

    @Override
    public void begin(int scope) {
        mark(scope, false);
    }

    @Override
    public void end(int scope) {
        mark(scope, true);
    }

    @Override
    public void endFrame() {
        if (this.recording != null) {
            this.recording.isPending = true;
            this.recording = null;
        }
    }

    @Override
    public boolean collect(long[] elapsedNanos) {
        while (!isClosed()) {
            FrameSlot slot = this.slots[this.nextReadSlot];
            boolean hasMarkers = slot.markerCount > 0;
            if (!slot.isPending || (hasMarkers && !readResults(slot))) return false;
            if (hasMarkers) addElapsed(slot, elapsedNanos);
            slot.isPending = false;
            this.nextReadSlot = (this.nextReadSlot + 1) % FRAMES_IN_FLIGHT;
            if (hasMarkers) return true;
        }
        return false;
    }

    @Override
    void onClose() {
        ChaosVkDevice device = this.owner.device;
        for (FrameSlot slot : this.slots) {
            long pool = slot.pool;
            device.destroyLater(() -> VK10.vkDestroyQueryPool(device.vk, pool, null));
        }
        this.recording = null;
    }

    private void mark(int scope, boolean isEnd) {
        FrameSlot slot = this.recording;
        if (slot == null || slot.markerCount == slot.scopes.length || scope < 0 || scope >= this.scopeCount) return;
        int index = slot.markerCount++;
        slot.scopes[index] = scope;
        slot.isEnd[index] = isEnd;
        KHRSynchronization2.vkCmdWriteTimestamp2KHR(this.owner.device.currentCommands(), ALL_COMMANDS, slot.pool, index);
    }

    private boolean readResults(FrameSlot slot) {
        ChaosVkDevice device = this.owner.device;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer data = stack.mallocLong(slot.markerCount * 2);
            int result = VK10.vkGetQueryPoolResults(device.vk, slot.pool, 0, slot.markerCount, data, RESULT_STRIDE, RESULT_FLAGS);
            if (result == VK10.VK_NOT_READY) return false;
            device.check(result, "read timer '" + this.label + "'");
            data.get(this.results, 0, slot.markerCount * 2);
        }
        for (int index = 0; index < slot.markerCount; index++) {
            if (this.results[index * 2 + 1] == 0L) return false;
        }
        return true;
    }

    private void addElapsed(FrameSlot slot, long[] elapsedNanos) {
        double period = this.owner.device.timestampPeriod;
        for (int index = 0; index < slot.markerCount; index++) {
            int scope = slot.scopes[index];
            long nanos = (long) (this.results[index * 2] * period);
            if (!slot.isEnd[index]) {
                this.openBeginNanos[scope] = nanos;
            } else if (this.openBeginNanos[scope] != NO_BEGIN) {
                elapsedNanos[scope] += nanos - this.openBeginNanos[scope];
                this.openBeginNanos[scope] = NO_BEGIN;
            }
        }
        for (int index = 0; index < slot.markerCount; index++) this.openBeginNanos[slot.scopes[index]] = NO_BEGIN;
    }

    private static final class FrameSlot {
        final long pool;
        final int[] scopes;
        final boolean[] isEnd;
        int markerCount;
        boolean isPending;

        FrameSlot(ChaosVkDevice device, int markers) {
            this.scopes = new int[markers];
            this.isEnd = new boolean[markers];
            try (MemoryStack stack = MemoryStack.stackPush()) {
                VkQueryPoolCreateInfo info = VkQueryPoolCreateInfo.calloc(stack).sType$Default().queryType(VK10.VK_QUERY_TYPE_TIMESTAMP).queryCount(markers);
                LongBuffer handle = stack.mallocLong(1);
                device.check(VK10.vkCreateQueryPool(device.vk, info, null, handle), "create timer query pool");
                this.pool = handle.get(0);
            }
            VK12.vkResetQueryPool(device.vk, this.pool, 0, markers);
        }
    }
}
