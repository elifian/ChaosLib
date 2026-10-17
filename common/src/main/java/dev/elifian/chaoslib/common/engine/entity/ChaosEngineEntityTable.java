package dev.elifian.chaoslib.common.engine.entity;

import dev.elifian.chaoslib.common.engine.ChaosEngineSlotTable;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.platform.ClientOnly;

import java.nio.ByteBuffer;

@ClientOnly
public final class ChaosEngineEntityTable extends ChaosEngineSlotTable {
    public ChaosEngineEntityTable(int initialCapacity) {
        super("ChaosEngineEntityTable", ChaosGpuLayout.ENTITY_RECORD_BYTES, initialCapacity);
    }

    public void write(
            int slot,
            int blockX,
            int blockY,
            int blockZ,
            float offsetX,
            float offsetY,
            float offsetZ,
            float yaw,
            float pitch,
            int drawSlot,
            int poseBase,
            int bucketCount,
            int boneCount,
            int tint,
            int packedLight,
            float phase,
            float animSpeed,
            float radius
    ) {
        int base = recordOffset(slot);
        ByteBuffer buffer = this.mirror;
        buffer.putInt(base, blockX);
        buffer.putInt(base + 4, blockY);
        buffer.putInt(base + 8, blockZ);
        buffer.putInt(base + 12, drawSlot);
        buffer.putFloat(base + 16, offsetX);
        buffer.putFloat(base + 20, offsetY);
        buffer.putFloat(base + 24, offsetZ);
        buffer.putFloat(base + 28, yaw);
        buffer.putInt(base + 32, blockX);
        buffer.putInt(base + 36, blockY);
        buffer.putInt(base + 40, blockZ);
        buffer.putInt(base + 44, ChaosGpuLayout.ENTITY_FLAG_ACTIVE);
        buffer.putFloat(base + 48, offsetX);
        buffer.putFloat(base + 52, offsetY);
        buffer.putFloat(base + 56, offsetZ);
        buffer.putFloat(base + 60, yaw);
        buffer.putInt(base + 64, poseBase);
        buffer.putInt(base + 68, bucketCount);
        buffer.putInt(base + 72, boneCount);
        buffer.putInt(base + 76, tint);
        buffer.putInt(base + 80, packedLight);
        buffer.putFloat(base + 84, phase);
        buffer.putFloat(base + 88, animSpeed);
        buffer.putFloat(base + 92, radius);
        buffer.putFloat(base + 96, pitch);
        buffer.putFloat(base + 100, pitch);
        buffer.putFloat(base + 104, 0.0f);
        buffer.putInt(base + 112, 0);
        buffer.putFloat(base + 128, 0.0f);
        buffer.putFloat(base + 132, 0.0f);
        buffer.putFloat(base + 136, 0.0f);
        buffer.putFloat(base + 140, 0.0f);
        buffer.putFloat(base + 116, 0.0f);
        buffer.putFloat(base + 120, 0.0f);
        markDirty(slot);
    }

    public void tick(
            int slot,
            int blockX,
            int blockY,
            int blockZ,
            float offsetX,
            float offsetY,
            float offsetZ,
            float yaw,
            float pitch
    ) {
        int base = recordOffset(slot);
        ByteBuffer buffer = this.mirror;
        buffer.putInt(base, buffer.getInt(base + 32));
        buffer.putInt(base + 4, buffer.getInt(base + 36));
        buffer.putInt(base + 8, buffer.getInt(base + 40));
        buffer.putFloat(base + 16, buffer.getFloat(base + 48));
        buffer.putFloat(base + 20, buffer.getFloat(base + 52));
        buffer.putFloat(base + 24, buffer.getFloat(base + 56));
        buffer.putFloat(base + 28, buffer.getFloat(base + 60));
        buffer.putInt(base + 32, blockX);
        buffer.putInt(base + 36, blockY);
        buffer.putInt(base + 40, blockZ);
        buffer.putFloat(base + 48, offsetX);
        buffer.putFloat(base + 52, offsetY);
        buffer.putFloat(base + 56, offsetZ);
        buffer.putFloat(base + 60, yaw);
        buffer.putFloat(base + 96, buffer.getFloat(base + 100));
        buffer.putFloat(base + 100, pitch);
        markDirty(slot);
    }

    @Override
    public void writePackedLight(int slot, int packedLight) {
        this.mirror.putInt(recordOffset(slot) + 80, packedLight);
        markDirty(slot);
    }

    public void writeAnimationPhase(int slot, float phase, float animSpeed) {
        int base = recordOffset(slot);
        this.mirror.putFloat(base + 84, phase);
        this.mirror.putFloat(base + 88, animSpeed);
        markDirty(slot);
    }

    public void writePoseSlot(int slot, int poseBase, int bucketCount, int boneCount) {
        int base = recordOffset(slot);
        this.mirror.putInt(base + 64, poseBase);
        this.mirror.putInt(base + 68, bucketCount);
        this.mirror.putInt(base + 72, boneCount);
        markDirty(slot);
    }
    public void writeEffects(int slot, int damageTint, float deathRoll, float deathStartSeconds, float transparency) {
        int base = recordOffset(slot);
        ByteBuffer buffer = this.mirror;
        float storedRoll = buffer.getFloat(base + 120);
        float deathStart = deathRoll == 0.0f ? 0.0f : storedRoll == 0.0f ? deathStartSeconds : buffer.getFloat(base + 116);
        if (buffer.getInt(base + 112) == damageTint
                && buffer.getFloat(base + 116) == deathStart
                && storedRoll == deathRoll
                && buffer.getFloat(base + 124) == transparency) {
            return;
        }
        buffer.putInt(base + 112, damageTint);
        buffer.putFloat(base + 116, deathStart);
        buffer.putFloat(base + 120, deathRoll);
        buffer.putFloat(base + 124, transparency);
        markDirty(slot);
    }

    public void writeEffectParams(int slot, float x, float y, float z, float w) {
        int base = recordOffset(slot);
        ByteBuffer buffer = this.mirror;
        if (buffer.getFloat(base + 128) == x && buffer.getFloat(base + 132) == y && buffer.getFloat(base + 136) == z && buffer.getFloat(base + 140) == w) {
            return;
        }
        buffer.putFloat(base + 128, x);
        buffer.putFloat(base + 132, y);
        buffer.putFloat(base + 136, z);
        buffer.putFloat(base + 140, w);
        markDirty(slot);
    }

    public void writeTickPhase(int slot, float tickPhase) {
        int base = recordOffset(slot);
        if (this.mirror.getFloat(base + 104) != tickPhase) {
            this.mirror.putFloat(base + 104, tickPhase);
            markDirty(slot);
        }
    }

    public float interpolatedPitch(int slot, float partialTick) {
        int base = recordOffset(slot);
        float previous = this.mirror.getFloat(base + 96);
        return previous + (this.mirror.getFloat(base + 100) - previous) * partialTick;
    }
}
