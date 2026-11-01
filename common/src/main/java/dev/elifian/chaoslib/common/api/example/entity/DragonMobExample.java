package dev.elifian.chaoslib.common.api.example.entity;

import dev.elifian.chaoslib.common.api.animatable.GeoLivingEntity;
import dev.elifian.chaoslib.common.api.animation.*;
import dev.elifian.chaoslib.common.api.animation.AnimationState;
import dev.elifian.chaoslib.common.api.example.model.DragonMobModelExample;
import dev.elifian.chaoslib.common.api.multipart.*;
import dev.elifian.chaoslib.common.engine.entity.ChaosPosedRetainedEntity;
import dev.elifian.chaoslib.common.engine.entity.ChaosRetainedEntityPose;
import dev.elifian.chaoslib.common.engine.entity.SimpleChaosRetainedEntityPose;
import dev.elifian.chaoslib.common.multipart.collision.GeoMultipartCollisionView;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
//#if MC < 26.3
import net.minecraft.nbt.CompoundTag;
//#endif
//#if MC >= 26.3
//$$ import net.minecraft.world.level.storage.ValueInput;
//$$ import net.minecraft.world.level.storage.ValueOutput;
//#endif

/** Flying multipart mob: /summon chaoslib:example_dragon, with {Rainbow:1b} for the rainbow shader effect. */
public class DragonMobExample extends PathfinderMob implements GeoLivingEntity, GeoMultipartEntity, ChaosPosedRetainedEntity {
    private static final EntityDataAccessor<Float> ROOT_PITCH = SynchedEntityData.defineId(DragonMobExample.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> RAINBOW = SynchedEntityData.defineId(DragonMobExample.class, EntityDataSerializers.BOOLEAN);
    private static final String RAINBOW_TAG = "Rainbow";

    private double smoothedForwardSpeed;
    private double smoothedClimbSpeed;
    private final MoveControl airMoveControl;
    private final MoveControl groundMoveControl;
    private final PathNavigation airNavigation;
    private final PathNavigation groundNavigation;
    private int groundedTicks;
    private int airborneTicks;
    private int descendingTicks;
    private boolean gliding;

    private static final double GLIDE_DESCENT_SPEED = 0.04d;
    private static final int GLIDE_STATE_HYSTERESIS_TICKS = 10;
    private static final int TAKEOFF_GROUND_TICKS = 220;
    private static final double TAKEOFF_IMPULSE = 0.62d;
    private static final int FLIGHT_STATE_HYSTERESIS_TICKS = 3;
    private static final double GROUND_MOVE_THRESHOLD = 0.0015d;
    private static final double RIDER_SEAT_HEIGHT = 0.42d;
    private static final double RIDER_SEAT_FORWARD = -0.15d;
    private static final double DISMOUNT_CLEARANCE = 0.6d;
    private static final double MAX_SEAT_DRIFT_SQUARED = 16.0d;
    private static final float MAX_PITCH_DEGREES = 35.0f;
    private static final float PITCH_SMOOTHING = 0.12f;
    private static final double FLIGHT_PATH_SMOOTHING = 0.2d;
    private static final double MIN_FORWARD_SPEED = 0.02d;
    private static final double MAX_STANDABLE_SLOPE_DEGREES = 50.0d;
    private static final double SLOPE_SLIDE_ACCELERATION = 0.06d;
    private static final double MAX_SLOPE_SLIDE_SPEED = 0.3d;

    public static final String ANIMATION_FLY = "animation.example_dragon.fly";
    public static final String ANIMATION_GLIDE = "animation.example_dragon.glide";
    public static final String ANIMATION_IDLE = "animation.example_dragon.idle";
    public static final String ANIMATION_WALK = "animation.example_dragon.walk";

    public static final String BONE_BODY = "body";
    public static final String BONE_NECK = "neck";
    public static final String BONE_HEAD = "head";
    public static final String BONE_TAIL_BASE = "tail_base";
    public static final String BONE_TAIL_TIP = "tail_tip";
    public static final String BONE_WING_LEFT_INNER = "wing_left_inner";
    public static final String BONE_WING_LEFT_OUTER = "wing_left_outer";
    public static final String BONE_WING_LEFT_TIP = "wing_left_tip";
    public static final String BONE_WING_RIGHT_INNER = "wing_right_inner";
    public static final String BONE_WING_RIGHT_OUTER = "wing_right_outer";
    public static final String BONE_WING_RIGHT_TIP = "wing_right_tip";
    public static final String BONE_LEG_FRONT_LEFT = "leg_front_left";
    public static final String BONE_LEG_FRONT_RIGHT = "leg_front_right";
    public static final String BONE_LEG_BACK_LEFT = "leg_back_left";
    public static final String BONE_LEG_BACK_RIGHT = "leg_back_right";

    public static final List<String> TRACKED_BONES = List.of(BONE_BODY, BONE_NECK, BONE_HEAD, BONE_TAIL_BASE, BONE_TAIL_TIP, BONE_WING_LEFT_INNER, BONE_WING_LEFT_OUTER, BONE_WING_LEFT_TIP, BONE_WING_RIGHT_INNER, BONE_WING_RIGHT_OUTER, BONE_WING_RIGHT_TIP, BONE_LEG_FRONT_LEFT, BONE_LEG_FRONT_RIGHT, BONE_LEG_BACK_LEFT, BONE_LEG_BACK_RIGHT);

    private static final ChaosRetainedEntityPose FLY = new SimpleChaosRetainedEntityPose(RawAnimation.begin().thenLoop(ANIMATION_FLY), ANIMATION_FLY, 5);
    private static final ChaosRetainedEntityPose GLIDE = new SimpleChaosRetainedEntityPose(RawAnimation.begin().thenLoop(ANIMATION_GLIDE), ANIMATION_GLIDE, 5);
    private static final ChaosRetainedEntityPose WALK = new SimpleChaosRetainedEntityPose(RawAnimation.begin().thenLoop(ANIMATION_WALK), ANIMATION_WALK, 5);
    private static final ChaosRetainedEntityPose IDLE = new SimpleChaosRetainedEntityPose(RawAnimation.begin().thenLoop(ANIMATION_IDLE), ANIMATION_IDLE, 5);

    public DragonMobExample(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.airMoveControl = new FlyingMoveControl(this, 10, true);
        this.groundMoveControl = new MoveControl(this);
        this.airNavigation = this.createFlyingNavigation(level);
        this.groundNavigation = new GroundPathNavigation(this, level);
        this.moveControl = this.airMoveControl;
        this.navigation = this.airNavigation;
        this.setPersistenceRequired();
    }

    private FlyingPathNavigation createFlyingNavigation(Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
        navigation.setCanFloat(true);
        return navigation;
    }

    private void applyMovementMode(boolean airborne) {
        PathNavigation wanted = airborne ? this.airNavigation : this.groundNavigation;
        if (this.navigation == wanted) return;

        this.navigation.stop();
        this.navigation = wanted;
        this.moveControl = airborne ? this.airMoveControl : this.groundMoveControl;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 120.0d)
                .add(Attributes.MOVEMENT_SPEED, 0.22d)
                .add(Attributes.FLYING_SPEED, 0.6d)
                .add(Attributes.FOLLOW_RANGE, 48.0d)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8d);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new DragonCruiseGoal(this));
        this.goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.8d));
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 16.0f));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));
    }

    @Override
    public void tick() {
        super.tick();

        this.updateFlightState();

        if (!this.level().isClientSide()) this.updateFlightPitch();
    }

    /** Saved as Rainbow. */
    public boolean isRainbow() {
        return this.entityData.get(RAINBOW);
    }

    public void setRainbow(boolean rainbow) {
        this.entityData.set(RAINBOW, rainbow);
    }

    private void updateFlightState() {
        this.applyMovementMode(this.isAirborne());

        if (this.onGround()) {
            this.groundedTicks++;
            this.airborneTicks = 0;
            if (!this.level().isClientSide() && this.groundedTicks > TAKEOFF_GROUND_TICKS) {
                this.groundedTicks = 0;
                this.setDeltaMovement(this.getDeltaMovement().add(0.0d, TAKEOFF_IMPULSE, 0.0d));
//#if MC >= 26.3
                //$$ this.needsSync = true;
//#else
                this.hasImpulse = true;
//#endif
            }
            return;
        }

        this.airborneTicks++;
        this.groundedTicks = 0;
        this.updateGlideState();
    }

    private void updateGlideState() {
        boolean descending = this.getDeltaMovement().y < -GLIDE_DESCENT_SPEED;
        this.descendingTicks = descending ? Math.min(GLIDE_STATE_HYSTERESIS_TICKS, this.descendingTicks + 1) : Math.max(0, this.descendingTicks - 1);
        if (this.descendingTicks >= GLIDE_STATE_HYSTERESIS_TICKS) this.gliding = true;
        else if (this.descendingTicks == 0) this.gliding = false;
    }

    public boolean isAirborne() {
        return this.airborneTicks > FLIGHT_STATE_HYSTERESIS_TICKS;
    }

    private void updateFlightPitch() {
        if (!this.isAirborne()) {
            this.smoothedForwardSpeed = 0.0d;
            this.smoothedClimbSpeed = 0.0d;
            this.entityData.set(ROOT_PITCH, 0.0f);
            return;
        }

        double horizontal = Math.sqrt(Mth.square(this.getX() - this.xo) + Mth.square(this.getZ() - this.zo));
        double vertical = this.getY() - this.yo;
        this.smoothedForwardSpeed = Mth.lerp(FLIGHT_PATH_SMOOTHING, this.smoothedForwardSpeed, horizontal);
        this.smoothedClimbSpeed = Mth.lerp(FLIGHT_PATH_SMOOTHING, this.smoothedClimbSpeed, vertical);

        double angle = Math.toDegrees(Math.atan2(this.smoothedClimbSpeed, Math.max(this.smoothedForwardSpeed, MIN_FORWARD_SPEED)));
        float target = (float) Mth.clamp(angle, -MAX_PITCH_DEGREES, MAX_PITCH_DEGREES);
        float pitch = Mth.lerp(PITCH_SMOOTHING, this.entityData.get(ROOT_PITCH), target);
        this.entityData.set(ROOT_PITCH, Math.abs(pitch) < 0.05f ? 0.0f : pitch);
    }

    @Override
    public float getMultipartRootPitchDegrees() {
        return this.entityData.get(ROOT_PITCH);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level);
    }

    @Override
    public boolean onClimbable() {
        return false;
    }

    @Override
//#if MC >= 26.3
    //$$ public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
//#else
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
//#endif
        return false;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.isVehicle() || player.isSecondaryUseActive() || this.level().isClientSide()) {
//#if MC >= 26.3
            //$$ return InteractionResult.SUCCESS;
//#else
            return InteractionResult.sidedSuccess(this.level().isClientSide());
//#endif
        }

        player.startRiding(this);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().isEmpty();
    }

    private Vec3 seatPosition() {
        Vec3 fallback = this.position().add(0.0d, 0.9d + RIDER_SEAT_HEIGHT, 0.0d);
        for (GeoMultipartPartState state : GeoMultipartCollisionView.statesOf(this)) {
            if (!BONE_BODY.equals(state.part().getTrackedBoneName())) continue;

            Vec3 seat = state.pose().withLocalOffset(0.0d, RIDER_SEAT_HEIGHT, RIDER_SEAT_FORWARD).position();
            return seat.distanceToSqr(this.position()) > MAX_SEAT_DRIFT_SQUARED ? fallback : seat;
        }

        return fallback;
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return this.seatPosition().add(0.0d, DISMOUNT_CLEARANCE, 0.0d);
    }

    /** Read by both the GPU mesh and the hitbox controller, so they always show the same pose. */
    @Override
    public ChaosRetainedEntityPose currentPose() {
        if (this.isAirborne()) return this.gliding ? GLIDE : FLY;
        return this.getDeltaMovement().horizontalDistanceSqr() > GROUND_MOVE_THRESHOLD ? WALK : IDLE;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, 5, this::flightAnimation).priority(0).blendMode(AnimationPlaybackController.BlendMode.AVERAGE));
    }

    private PlayState flightAnimation(AnimationState<DragonMobExample> state) {
        return state.setAndContinue(this.currentPose().clip());
    }

    @Override
    public void registerMultipartParts(GeoMultipartPartRegistrar registrar) {
        for (String bone : TRACKED_BONES) registrar.track(bone);
    }

    @Override
    public ResourceLocation getMultipartModelResource() {
        return DragonMobModelExample.MODEL;
    }

    @Override
    public ResourceLocation getMultipartAnimationResource() {
        return DragonMobModelExample.ANIMATION;
    }

    @Override
    public GeoMultipartPushBehaviour getMultipartPushBehaviour(GeoEntityPart<?> part, Entity entity) {
        return GeoMultipartPushBehaviour.NONE;
    }

    @Override
    public boolean hasMultipartSlopeSliding() {
        return true;
    }

    @Override
    public double getMultipartMaxStandableSlope() {
        return MAX_STANDABLE_SLOPE_DEGREES;
    }

    @Override
    public double getMultipartSlopeSlideAcceleration() {
        return SLOPE_SLIDE_ACCELERATION;
    }

    @Override
    public double getMultipartMaxSlopeSlideSpeed() {
        return MAX_SLOPE_SLIDE_SPEED;
    }

    @Override
    public boolean canMultipartPartCollideWith(GeoEntityPart<?> part, Entity entity) {
        return !this.hasPassenger(entity);
    }

    @Override
    public boolean damageMultipartPart(GeoEntityPart<?> part, DamageSource source, float amount) {
//#if MC >= 26.3
        //$$ return this.hurtOrSimulate(source, amount * damageMultiplier(part.getTrackedBoneName()));
//#else
        return this.hurt(source, amount * damageMultiplier(part.getTrackedBoneName()));
//#endif
    }

    private static float damageMultiplier(String trackedBoneName) {
        return switch (trackedBoneName) {
            case BONE_HEAD -> 3.0f;
            case BONE_NECK -> 2.0f;
            case BONE_WING_LEFT_TIP, BONE_WING_RIGHT_TIP -> 1.5f;
            case BONE_WING_LEFT_OUTER, BONE_WING_RIGHT_OUTER -> 1.25f;
            case BONE_BODY -> 1.0f;
            case BONE_TAIL_TIP -> 0.75f;
            default -> 0.5f;
        };
    }

    @Override
    public int getMultipartDebugHitboxColor(String trackedBoneName) {
        return debugColor(trackedBoneName);
    }

    private static int debugColor(String trackedBoneName) {
        return switch (trackedBoneName) {
            case BONE_HEAD -> 0xFFFF3030;
            case BONE_NECK -> 0xFFFF9A30;
            case BONE_BODY -> 0xFF4884C4;
            case BONE_TAIL_BASE, BONE_TAIL_TIP -> 0xFFD68E2C;
            case BONE_WING_LEFT_INNER, BONE_WING_RIGHT_INNER -> 0xFF44C46A;
            case BONE_WING_LEFT_OUTER, BONE_WING_RIGHT_OUTER -> 0xFF2FA8C4;
            case BONE_WING_LEFT_TIP, BONE_WING_RIGHT_TIP -> 0xFF9A5AD8;
            default -> 0xFFB0B0B0;
        };
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldRenderRootDebugHitbox() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

//#if MC >= 1.21.1
    //$$ @Override
    //$$ protected void defineSynchedData(SynchedEntityData.Builder builder) {
        //$$ super.defineSynchedData(builder);
        //$$ builder.define(ROOT_PITCH, 0.0f);
        //$$ builder.define(RAINBOW, false);
    //$$ }
//$$
    //$$ @Override
    //$$ protected void positionRider(Entity passenger, Entity.MoveFunction callback) {
        //$$ if (!this.hasPassenger(passenger)) return;
//$$
        //$$ Vec3 seat = this.seatPosition();
        //$$ Vec3 vehicleAttachment = passenger.getVehicleAttachmentPoint(this);
        //$$ callback.accept(passenger, seat.x - vehicleAttachment.x, seat.y - vehicleAttachment.y, seat.z - vehicleAttachment.z);
    //$$ }
//#else
    @Override
        protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ROOT_PITCH, 0.0f);
        this.entityData.define(RAINBOW, false);
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction callback) {
        if (!this.hasPassenger(passenger)) return;

        Vec3 seat = this.seatPosition();
        callback.accept(passenger, seat.x, seat.y + passenger.getMyRidingOffset(), seat.z);
    }
//#endif

//#if MC >= 26.3
    //$$ @Override
    //$$ public void addAdditionalSaveData(ValueOutput output) {
        //$$ super.addAdditionalSaveData(output);
        //$$ output.putBoolean(RAINBOW_TAG, this.isRainbow());
    //$$ }
//$$
    //$$ @Override
    //$$ public void readAdditionalSaveData(ValueInput input) {
        //$$ super.readAdditionalSaveData(input);
        //$$ this.setRainbow(input.getBooleanOr(RAINBOW_TAG, false));
    //$$ }
//#else
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean(RAINBOW_TAG, this.isRainbow());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setRainbow(tag.getBoolean(RAINBOW_TAG));
    }
//#endif
}
