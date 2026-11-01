package dev.elifian.chaoslib.common.api.example.entity;

import dev.elifian.chaoslib.common.api.example.model.MultipartMobModelExample;
import dev.elifian.chaoslib.common.api.animatable.GeoLivingEntity;
import dev.elifian.chaoslib.common.api.animation.*;
import dev.elifian.chaoslib.common.api.multipart.GeoEntityPart;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartPartRegistrar;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartPushBehaviour;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartStepHeight;
import dev.elifian.chaoslib.common.engine.entity.ChaosPosedRetainedEntity;
import dev.elifian.chaoslib.common.engine.entity.ChaosRetainedEntityPose;
import dev.elifian.chaoslib.common.engine.entity.SimpleChaosRetainedEntityPose;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
//#if MC >= 26.3
//$$ import net.minecraft.server.level.ServerLevel;
//#endif

/** Multipart mob: /summon chaoslib:example_multipart_entity. */
public class MultipartMobExample extends PathfinderMob implements GeoLivingEntity, GeoMultipartEntity, ChaosPosedRetainedEntity {
    public static final String BONE_SHELL_BOTTOM = "shell_bottom";
    public static final String BONE_SHELL_MID = "shell_mid";
    public static final String BONE_SHELL_TOP = "shell_top";
    public static final String BONE_HEAD = "head";
    public static final String BONE_ARM_LEFT = "arm_left";
    public static final String BONE_ARM_RIGHT = "arm_right";


    private static final int ATTACK_ANIMATION_TICKS = 12;
    private static final double MOVE_THRESHOLD_SQ = 0.0015d;
    private static final int POSE_TRANSITION_TICKS = 5;
    private static final ChaosRetainedEntityPose WALK = new SimpleChaosRetainedEntityPose(RawAnimation.begin().thenLoop("animation.example_multipart_entity.walk"), "animation.example_multipart_entity.walk", POSE_TRANSITION_TICKS);
    private static final ChaosRetainedEntityPose IDLE = new SimpleChaosRetainedEntityPose(RawAnimation.begin().thenLoop("animation.example_multipart_entity.idle"), "animation.example_multipart_entity.idle", POSE_TRANSITION_TICKS);
    private static final ChaosRetainedEntityPose ATTACK = new SimpleChaosRetainedEntityPose(RawAnimation.begin().thenPlayAndHold("animation.example_multipart_entity.attack"), "animation.example_multipart_entity.attack");
    private static final boolean STEP_UP_ENABLED = false;
    private static final GeoMultipartStepHeight STEP_UP_HEIGHT = GeoMultipartStepHeight.voxels(8.0d);
    private static final boolean STEP_UP_DIRECTION_RESTRICTED = false;
    private static final boolean FORCED_PLAYER_POSE_ENABLED = false;
    private static final boolean SLOPE_SLIDING_ENABLED = true;
    private static final double MAX_STANDABLE_SLOPE_DEGREES = 45.0d;
    private static final double SLOPE_SLIDE_ACCELERATION = 0.08d;
    private static final double MAX_SLOPE_SLIDE_SPEED = 0.35d;

    private static final EntityDataAccessor<Integer> ATTACK_TICKS = SynchedEntityData.defineId(MultipartMobExample.class, EntityDataSerializers.INT);

    public MultipartMobExample(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 80.0d)
                .add(Attributes.MOVEMENT_SPEED, 0.24d)
                .add(Attributes.ATTACK_DAMAGE, 5.0d)
                .add(Attributes.FOLLOW_RANGE, 32.0d)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6d);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0d, false));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8d));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0f));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    @Override
    public void tick() {
        super.tick();

        if (!this.level().isClientSide()) {
            int attackTicks = this.entityData.get(ATTACK_TICKS);
            if (attackTicks > 0) this.entityData.set(ATTACK_TICKS, attackTicks - 1);
        }
    }

    public boolean isAttackAnimationActive() {
        return this.entityData.get(ATTACK_TICKS) > 0;
    }

    /** Read by both the GPU mesh and the hitbox controller, so they always show the same pose. */
    @Override
    public ChaosRetainedEntityPose currentPose() {
        if (this.isAttackAnimationActive()) return ATTACK;
        return this.getDeltaMovement().horizontalDistanceSqr() > MOVE_THRESHOLD_SQ ? WALK : IDLE;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, 5, this::poseAnimation).priority(0).blendMode(AnimationPlaybackController.BlendMode.AVERAGE));
    }

    private PlayState poseAnimation(AnimationState<MultipartMobExample> state) {
        return state.setAndContinue(this.currentPose().clip());
    }

    @Override
    public void registerMultipartParts(GeoMultipartPartRegistrar registrar) {
        registrar.trackDetailed(BONE_SHELL_BOTTOM);
        registrar.track(BONE_SHELL_MID);
        registrar.track(BONE_SHELL_TOP);
        registrar.track(BONE_HEAD);
        registrar.track(BONE_ARM_LEFT);
        registrar.track(BONE_ARM_RIGHT);
    }

    @Override
    public ResourceLocation getMultipartModelResource() {
        return MultipartMobModelExample.MODEL;
    }

    @Override
    public ResourceLocation getMultipartAnimationResource() {
        return MultipartMobModelExample.ANIMATION;
    }

    @Override
    public GeoMultipartPushBehaviour getMultipartPushBehaviour(GeoEntityPart<?> part, Entity entity) {
        return GeoMultipartPushBehaviour.NONE;
    }

    @Override
    public boolean hasMultipartStepUp() {
        return STEP_UP_ENABLED;
    }

    @Override
    public GeoMultipartStepHeight getMultipartStepUpHeight(GeoEntityPart<?> part, Entity entity) {
        return STEP_UP_HEIGHT;
    }

    @Override
    public boolean restrictsMultipartStepUpDirection(GeoEntityPart<?> part, Entity entity) {
        return STEP_UP_DIRECTION_RESTRICTED;
    }

    @Override
    public boolean allowsMultipartForcedPlayerPose() {
        return FORCED_PLAYER_POSE_ENABLED;
    }

    @Override
    public boolean hasMultipartSlopeSliding() {
        return SLOPE_SLIDING_ENABLED;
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
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean damageMultipartPart(GeoEntityPart<?> part, DamageSource source, float amount) {
        float multiplier = switch (part.getTrackedBoneName()) {
            case BONE_HEAD -> 3.0f;
            case BONE_SHELL_TOP -> 1.5f;
            case BONE_ARM_LEFT, BONE_ARM_RIGHT -> 1.0f;
            case BONE_SHELL_MID -> 0.5f;
            default -> 0.25f;
        };

//#if MC >= 26.3
        //$$ return this.hurtOrSimulate(source, amount * multiplier);
//#else
        return this.hurt(source, amount * multiplier);
//#endif
    }

    @Override
    public int getMultipartDebugHitboxColor(String trackedBoneName) {
        return switch (trackedBoneName) {
            case BONE_HEAD -> 0xFFFF0000;
            case BONE_SHELL_TOP -> 0xFF4884C4;
            case BONE_SHELL_MID -> 0xFFD68E2C;
            case BONE_SHELL_BOTTOM -> 0xFFB22A30;
            default -> 0xFFFFA500;
        };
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
        //$$ builder.define(ATTACK_TICKS, 0);
    //$$ }
//#else
    @Override
        protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ATTACK_TICKS, 0);
    }
//#endif

//#if MC >= 26.3
    //$$ @Override
    //$$ public boolean doHurtTarget(ServerLevel level, Entity target) {
        //$$ this.entityData.set(ATTACK_TICKS, ATTACK_ANIMATION_TICKS);
        //$$ return super.doHurtTarget(level, target);
    //$$ }
//#else
    @Override
    public boolean doHurtTarget(Entity target) {
        if (!this.level().isClientSide()) this.entityData.set(ATTACK_TICKS, ATTACK_ANIMATION_TICKS);

        return super.doHurtTarget(target);
    }
//#endif
}
