package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.engine.ChaosEngineSlotTable;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.nio.ByteBuffer;
import net.minecraft.util.Mth;

@ClientOnly
public final class ChaosEngineBlockTable extends ChaosEngineSlotTable {
    public static final int TARGET_MASK = 0xFFFF << ChaosGpuLayout.BLOCK_TARGET_SHIFT;

    public ChaosEngineBlockTable(int initialCapacity) {
        super("ChaosEngineBlockTable", ChaosGpuLayout.BLOCK_RECORD_BYTES, initialCapacity);
    }

    public void write(int slot, int blockX, int blockY, int blockZ, int drawSlot, float offsetX, float offsetY, float offsetZ, float radius, int poseBase, int bucketCount, int boneCount, float phase, float animSpeed, int tint, int packedLight, int flags, int faceLightWordA, int faceLightWordB, float startCycle, int scaleAndYaw, float effectX, float effectY, float effectZ, float effectW) {
        int base = recordOffset(slot);
        ByteBuffer buffer = this.mirror;
        buffer.putInt(base, blockX);
        buffer.putInt(base + 4, blockY);
        buffer.putInt(base + 8, blockZ);
        buffer.putInt(base + 12, drawSlot);
        buffer.putFloat(base + 16, offsetX);
        buffer.putFloat(base + 20, offsetY);
        buffer.putFloat(base + 24, offsetZ);
        buffer.putFloat(base + 28, radius);
        buffer.putInt(base + 32, poseBase);
        buffer.putInt(base + 36, bucketCount);
        buffer.putInt(base + 40, boneCount);
        buffer.putFloat(base + 44, phase);
        buffer.putInt(base + 48, tint);
        buffer.putInt(base + 52, packedLight);
        buffer.putInt(base + 56, flags);
        buffer.putFloat(base + 60, animSpeed);
        buffer.putInt(base + 64, faceLightWordA);
        buffer.putInt(base + 68, faceLightWordB);
        buffer.putFloat(base + 72, startCycle);
        buffer.putInt(base + 76, scaleAndYaw);
        buffer.putFloat(base + 80, effectX);
        buffer.putFloat(base + 84, effectY);
        buffer.putFloat(base + 88, effectZ);
        buffer.putFloat(base + 92, effectW);
        markDirty(slot);
    }

    public static int packScaleAndYaw(float scale, float yawDegrees) {
        float turns = yawDegrees / 360.0f;
        turns -= (float) Math.floor(turns);
        int yaw = Math.round(turns * 65536.0f) & 0xFFFF;
        return (yaw << 16) | toHalf(scale);
    }

    private static int toHalf(float value) {
        int bits = Float.floatToIntBits(value);
        int sign = (bits >>> 16) & 0x8000;
        int rounded = (bits & 0x7FFFFFFF) + 0x1000;
        if (rounded >= 0x47800000) return sign | 0x7BFF;
        if (rounded >= 0x38800000) return sign | ((rounded - 0x38000000) >>> 13);
        if (rounded < 0x33000000) return sign;
        int exponent = (bits & 0x7FFFFFFF) >>> 23;
        return sign | ((((bits & 0x7FFFFF) | 0x800000) + (0x800000 >>> (exponent - 102))) >>> (126 - exponent));
    }

    public void retrigger(int slot, float nowSeconds, float targetCycle) {
        if (!isAllocated(slot)) return;

        int base = recordOffset(slot);
        int flags = this.mirror.getInt(base + 56);
        if ((flags & ChaosGpuLayout.BLOCK_FLAG_ACTIVE) == 0 || (flags & ChaosGpuLayout.BLOCK_FLAG_ANIM_TRIGGERED) == 0) {
            return;
        }

        float triggerTime = this.mirror.getFloat(base + 44);
        float speed = this.mirror.getFloat(base + 60);
        float startCycle = this.mirror.getFloat(base + 72);
        float previousTarget = unpackTarget(flags);
        float currentCycle = interpolateTriggeredCycle(startCycle, previousTarget, triggerTime, nowSeconds, speed);

        flags = (flags & ~TARGET_MASK) | packTarget(targetCycle);
        this.mirror.putFloat(base + 44, nowSeconds);
        this.mirror.putInt(base + 56, flags);
        this.mirror.putFloat(base + 72, currentCycle);
        markDirty(slot);
    }

    /** Sets the light words of a record, keeping the space index that shares word B. */
    public void writeLight(int slot, int packedLight, int faceLightWordA, int faceLightWordB) {
        int base = recordOffset(slot);
        int space = this.mirror.getInt(base + 68) & (-1 << ChaosGpuLayout.BLOCK_SPACE_SHIFT);
        this.mirror.putInt(base + 52, packedLight);
        this.mirror.putInt(base + 64, faceLightWordA);
        this.mirror.putInt(base + 68, space | faceLightWordB);
        markDirty(slot);
    }

    public void writeRadius(int slot, float radius) {
        this.mirror.putFloat(recordOffset(slot) + 28, radius);
        markDirty(slot);
    }

    public static int packTarget(float cycle) {
        int quantized = Math.round(Mth.clamp(cycle, 0.0f, 1.0f) * 65535.0f);
        return quantized << ChaosGpuLayout.BLOCK_TARGET_SHIFT;
    }

    public static float unpackTarget(int flags) {
        return (flags >>> ChaosGpuLayout.BLOCK_TARGET_SHIFT) / 65535.0f;
    }

    static float interpolateTriggeredCycle(float startCycle, float targetCycle, float triggerTime, float nowSeconds, float speed) {
        float distance = Math.max(Math.abs(targetCycle - startCycle), 1.0e-4f);
        float progress = Mth.clamp((nowSeconds - triggerTime) * speed / distance, 0.0f, 1.0f);
        return startCycle + (targetCycle - startCycle) * progress;
    }
    public float animationCycle(int slot, float nowSeconds) {
        int base = recordOffset(slot);
        int flags = this.mirror.getInt(base + 56);
        float phase = this.mirror.getFloat(base + 44);
        float speed = this.mirror.getFloat(base + 60);
        if ((flags & ChaosGpuLayout.BLOCK_FLAG_ANIM_TRIGGERED) != 0) {
            float startCycle = this.mirror.getFloat(base + 72);
            float targetCycle = unpackTarget(flags);
            return interpolateTriggeredCycle(startCycle, targetCycle, phase, nowSeconds, speed);
        }
        float cycle = nowSeconds * speed + phase;
        return cycle - (float) Math.floor(cycle);
    }

    @Override
    public void writePackedLight(int slot, int packedLight) {
        this.mirror.putInt(recordOffset(slot) + 52, packedLight);
        markDirty(slot);
    }
}
