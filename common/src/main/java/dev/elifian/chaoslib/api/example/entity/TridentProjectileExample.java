package dev.elifian.chaoslib.api.example.entity;

import dev.elifian.chaoslib.api.example.ChaosExampleContent;

import dev.elifian.chaoslib.api.multipart.GeoEntityPart;
import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.api.multipart.GeoMultipartPartRegistrar;
import dev.elifian.chaoslib.api.multipart.GeoMultipartPositionWriter;
import dev.elifian.chaoslib.api.multipart.GeoMultipartPushBehaviour;
import dev.elifian.chaoslib.api.multipart.GeoTrackedBonePose;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * A thrown trident whose hitbox is an oriented box aligned with its flight, not an axis-aligned block.
 * <p>
 * It is also the example of a multipart owner that is not a living entity and has no animated model:
 * its parts are posed directly in {@link #writeMultipartPositions} from the entity's own state, so the
 * hitbox exists on both sides every tick without a renderer producing bone poses.
 */
public class TridentProjectileExample extends AbstractArrow implements GeoMultipartEntity {
    private static final EntityDataAccessor<Boolean> PLANTED =
            SynchedEntityData.defineId(TridentProjectileExample.class, EntityDataSerializers.BOOLEAN);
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
        super(ChaosExampleContent.tridentProjectile(), owner, level, stack, null);
//#else
        //$$ super(ChaosExampleContent.tridentProjectile(), owner, level);
//#endif
        this.pickup = Pickup.DISALLOWED;
    }

    @Override
//#if MC >= 1.21.1
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PLANTED, false);
//#else
    //$$ protected void defineSynchedData() {
    //$$ super.defineSynchedData();
    //$$ this.entityData.define(PLANTED, false);
//#endif
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.inGround && !this.entityData.get(PLANTED)) {
            this.entityData.set(PLANTED, true);
        }
    }

//#if MC >= 1.21.1
    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(Items.TRIDENT);
    }
//#else
    //$$ @Override
    //$$ protected ItemStack getPickupItem() {
    //$$     return new ItemStack(Items.TRIDENT);
    //$$ }
//#endif

    /**
     * Matches vanilla's {@code TridentModel}: its spikes reach 4 pixels ahead of the entity position and
     * the pole ends 27 pixels behind it, so the box is 31 pixels long and sits mostly behind the entity.
     * The model origin sits near the fork, not at the middle, which is why a centred box looks displaced.
     * Its cross-section is deliberately wider than the visual shaft to make collision tests convenient.
     */
    @Override
    public void registerMultipartParts(GeoMultipartPartRegistrar registrar) {
        registrar.trackPart(new GeoEntityPart<>(
                this,
                BONE_SHAFT,
                SHAFT_WIDTH,
                SHAFT_LENGTH,
                SHAFT_DEPTH,
                0.0f,
                SHAFT_CENTER_OFFSET,
                0.0f
        ));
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

    /**
     * Returns the same model-space rotation used by {@code TridentProjectileRendererExample}.
     * <p>
     * The hitbox keeps the model's local Y axis and origin, so its rotation and offset stay identical to
     * the rendered trident after it becomes planted.
     */
    private Quaternionf shaftRotation() {
        return new Quaternionf()
                .rotateY((float) Math.toRadians(this.getYRot() - 90.0f))
                .rotateZ((float) Math.toRadians(this.getXRot() + 90.0f))
                .rotateY((float) Math.toRadians(this.getFlightRoll(0.0f)));
    }

    /**
     * Rolls around the shaft while flying and freezes that roll on the impact tick.
     */
    public float getFlightRoll(float partialTick) {
        return TridentFlightMath.rollDegrees(this.tickCount, this.inGroundTime, this.inGround, partialTick);
    }

    /**
     * Demonstrates projectile-on-multipart-projectile attachment. The normal arrow implementation
     * treats a non-living entity as a failed damage target and reverses the velocity; this example
     * instead plants the incoming trident just inside the hit surface, exactly like a block impact.
     */
    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (result.getEntity() instanceof TridentProjectileExample target && target.isPlanted()) {
            Vec3 movement = this.getDeltaMovement();
            Vec3 embeddedPosition = movement.lengthSqr() > 1.0E-12d
                    ? result.getLocation().subtract(movement.normalize().scale(EMBED_DEPTH))
                    : result.getLocation();
            this.setPos(embeddedPosition.x, embeddedPosition.y, embeddedPosition.z);
            this.setDeltaMovement(Vec3.ZERO);
            this.inGround = true;
            this.entityData.set(PLANTED, true);
            this.inGroundTime = 0;
            this.shakeTime = 7;
            return;
        }
        super.onHitEntity(result);
    }

    /**
     * A planted trident is solid enough to stand on; one still in flight must not block whatever it is
     * flying at, or it would stop dead in the air the moment it reached its target.
     */
    @Override
    public boolean hasMultipartCollisions() {
        return this.isPlanted();
    }

    /** Synced planted state used by client collision and debug rendering. */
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
