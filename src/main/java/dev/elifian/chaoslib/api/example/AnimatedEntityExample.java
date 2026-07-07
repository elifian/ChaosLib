package dev.elifian.chaoslib.api.example;

import dev.elifian.chaoslib.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.api.animation.AnimatableManager;
import dev.elifian.chaoslib.api.animation.AnimationController;
import dev.elifian.chaoslib.api.animation.RawAnimation;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.world.World;
import net.minecraftforge.network.NetworkHooks;

/**
 * Complete basic entity-side animation example.
 *
 * <p>The server changes {@link #setActive(boolean)}. Vanilla tracked data replicates the value;
 * the client animation predicate then selects either the idle or active clip.</p>
 */
public class AnimatedEntityExample extends Entity implements GeoAnimatable {
    private static final TrackedData<Boolean> ACTIVE = DataTracker.registerData(
            AnimatedEntityExample.class,
            TrackedDataHandlerRegistry.BOOLEAN
    );

    public AnimatedEntityExample(EntityType<? extends AnimatedEntityExample> type, World world) {
        super(type, world);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, 5, state -> state.setAndContinue(
                RawAnimation.begin().thenLoop(this.isActive()
                        ? "animation.example.active"
                        : "animation.example.idle")
        )));
    }

    @Override
    public double getTick() {
        return this.age;
    }

    @Override
    protected void initDataTracker() {
        this.dataTracker.startTracking(ACTIVE, false);
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        this.setActive(nbt.getBoolean("Active"));
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
        nbt.putBoolean("Active", this.isActive());
    }

    public boolean isActive() {
        return this.dataTracker.get(ACTIVE);
    }

    public void setActive(boolean active) {
        this.dataTracker.set(ACTIVE, active);
    }

    @Override
    public Packet<ClientPlayPacketListener> createSpawnPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
