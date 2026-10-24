package dev.elifian.chaoslib.common.api.example.entity;

import dev.elifian.chaoslib.common.api.example.ChaosExampleContent;
import dev.elifian.chaoslib.common.api.example.item.TridentItemExample;
import dev.elifian.chaoslib.common.api.multipart.*;
import dev.elifian.chaoslib.common.engine.entity.ChaosRetainedEntity;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
//#if MC >= 26.3
//$$ import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
//#else
import net.minecraft.world.entity.projectile.AbstractArrow;
//#endif
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Reference thrown-trident projectile with an oriented multipart hitbox, spawned by {@link TridentItemExample}. */
public class TridentProjectileExample extends AbstractArrow implements GeoMultipartEntity, ChaosRetainedEntity {
    private static final EntityDataAccessor<Boolean> PLANTED = SynchedEntityData.defineId(TridentProjectileExample.class, EntityDataSerializers.BOOLEAN);
    private static final String BONE_SHAFT = "trident_shaft";
    private static final float SHAFT_LENGTH = 31.0f / 16.0f;
    private static final float SHAFT_WIDTH = 8.0f / 16.0f;
    private static final float SHAFT_DEPTH = 8.0f / 16.0f;
    private static final float SHAFT_CENTER_OFFSET = 11.5f / 16.0f;
    private static final double EMBED_DEPTH = 0.05d;
    private static final int DEBUG_COLOR = 0xFF40E0D0;

    public TridentProjectileExample(EntityType<? extends TridentProjectileExample> type, Level level) {
        super(type, level);
        this.pickup = Pickup.DISALLOWED;
    }

    public TridentProjectileExample(Level level, LivingEntity owner, ItemStack stack) {
//#if MC >= 1.21.1
        //$$ super(ChaosExampleContent.tridentProjectile(), owner, level, stack, null);
//#else
        super(ChaosExampleContent.tridentProjectile(), owner, level);
//#endif
        this.pickup = Pickup.DISALLOWED;
    }

    @Override
//#if MC >= 1.21.1
    //$$ protected void defineSynchedData(SynchedEntityData.Builder builder) {
        //$$ super.defineSynchedData(builder);
        //$$ builder.define(PLANTED, false);
//#else
        protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(PLANTED, false);
//#endif
    }

    @Override
    public void tick() {
        super.tick();
//#if MC >= 26.3
        //$$ if (!this.level().isClientSide() && this.isInGround() && !this.entityData.get(PLANTED)) {
//#else
        if (!this.level().isClientSide() && this.inGround && !this.entityData.get(PLANTED)) {
//#endif
            this.entityData.set(PLANTED, true);
        }
    }

    //#if MC >= 1.21.1
    //$$ @Override
    //$$ protected ItemStack getDefaultPickupItem() {
        //$$ return new ItemStack(Items.TRIDENT);
    //$$ }
//#else
    @Override
    protected ItemStack getPickupItem() {
        return new ItemStack(Items.TRIDENT);
    }
//#endif

    @Override
    public void registerMultipartParts(GeoMultipartPartRegistrar registrar) {
        registrar.trackPart(new GeoEntityPart<>(this, BONE_SHAFT, SHAFT_WIDTH, SHAFT_LENGTH, SHAFT_DEPTH, 0.0f, SHAFT_CENTER_OFFSET, 0.0f));
    }

    @Override
    public ResourceLocation getMultipartModelResource() {
        return null;
    }

    @Override
    public boolean writesOwnMultipartPoses() {
        return true;
    }



    @Override
    public void writeMultipartPositions(GeoMultipartPositionWriter<?> writer) {
        writer.setPose(BONE_SHAFT, new GeoTrackedBonePose(this.position(), this.shaftRotation()));
    }

    private Quaternionf shaftRotation() {
        return new Quaternionf().rotateY((float) Math.toRadians(this.getYRot() - 90.0f)).rotateZ((float) Math.toRadians(this.getXRot() + 90.0f)).rotateY((float) Math.toRadians(this.getFlightRoll(0.0f)));
    }

    @Override
    public float getMultipartRenderYawDegrees(float partialTick) {
        return this.getViewYRot(partialTick);
    }

    @Override
    public float getMultipartRootPitchDegrees() {
        return 90.0f - this.getXRot();
    }

    public float getFlightRoll(float partialTick) {
//#if MC >= 26.3
        //$$ return TridentFlightMath.rollDegrees(this.tickCount, this.inGroundTime, this.isInGround(), partialTick);
//#else
        return TridentFlightMath.rollDegrees(this.tickCount, this.inGroundTime, this.inGround, partialTick);
//#endif
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (result.getEntity() instanceof TridentProjectileExample target && target.isPlanted()) {
            Vec3 movement = this.getDeltaMovement();
            Vec3 embeddedPosition = movement.lengthSqr() > 1.0E-12d ? result.getLocation().subtract(movement.normalize().scale(EMBED_DEPTH)) : result.getLocation();
            this.setPos(embeddedPosition.x, embeddedPosition.y, embeddedPosition.z);
            this.setDeltaMovement(Vec3.ZERO);
//#if MC >= 26.3
            //$$ this.setInGround(true);
//#else
            this.inGround = true;
//#endif
            this.entityData.set(PLANTED, true);
            this.inGroundTime = 0;
            this.shakeTime = 7;
            return;
        }
        super.onHitEntity(result);
    }

    @Override
    public boolean hasMultipartCollisions() {
        return this.isPlanted();
    }

    public boolean isPlanted() {
        return this.entityData.get(PLANTED);
    }

    @Override
    public boolean canMultipartPartBeHitByProjectile(GeoEntityPart<?> part, Entity projectile) {
        return this.isPlanted() && projectile != this;
    }

    @Override
    public boolean canMultipartPartBeTargetedBy(GeoEntityPart<?> part, Entity picker) {
        return true;
    }

    @Override
    public GeoMultipartPushBehaviour getMultipartPushBehaviour(GeoEntityPart<?> part, Entity entity) {
        return GeoMultipartPushBehaviour.NONE;
    }

    @Override
    public int getMultipartDebugHitboxColor(String trackedBoneName) {
        return DEBUG_COLOR;
    }

    @Override
    public boolean shouldRenderRootDebugHitbox() {
        return false;
    }
}
