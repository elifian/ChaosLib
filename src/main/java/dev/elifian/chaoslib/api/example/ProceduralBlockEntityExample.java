package dev.elifian.chaoslib.api.example;

import dev.elifian.chaoslib.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.api.animation.AnimatableManager;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

/**
 * Block entity whose bone pose is driven directly by synchronized gameplay state.
 * Use this when a GeckoLib controller would only mirror a numeric field such as progress,
 * rotation, pressure, or fill level.
 */
public class ProceduralBlockEntityExample extends BlockEntity implements GeoBlockEntity {
    private float previousProgress;
    private float progress;

    public ProceduralBlockEntityExample(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) { }
    @Override public boolean hasLivePose() { return this.progress > 0.0f && this.progress < 1.0f; }
    @Override public Object getPoseKey() { return Float.floatToIntBits(this.progress); }

    public float getProgress(float tickDelta) {
        return this.previousProgress + (this.progress - this.previousProgress) * tickDelta;
    }

    public void setProgress(float progress) {
        this.previousProgress = this.progress;
        this.progress = Math.max(0.0f, Math.min(1.0f, progress));
        this.markDirty();
        if (this.world != null && !this.world.isClient) {
            this.world.updateListeners(this.pos, this.getCachedState(), this.getCachedState(), 3);
        }
    }

    @Override
    protected void writeNbt(NbtCompound nbt) {
        super.writeNbt(nbt);
        nbt.putFloat("Progress", this.progress);
    }

    @Override
    public void readNbt(NbtCompound nbt) {
        super.readNbt(nbt);
        this.previousProgress = this.progress;
        this.progress = Math.max(0.0f, Math.min(1.0f, nbt.getFloat("Progress")));
    }

    @Override
    public NbtCompound toInitialChunkDataNbt() {
        return this.createNbt();
    }

    @Override
    public @Nullable Packet<ClientPlayPacketListener> toUpdatePacket() {
        return BlockEntityUpdateS2CPacket.create(this);
    }
}
