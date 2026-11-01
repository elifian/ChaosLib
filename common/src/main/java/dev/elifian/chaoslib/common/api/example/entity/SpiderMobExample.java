package dev.elifian.chaoslib.common.api.example.entity;

import dev.elifian.chaoslib.common.api.animatable.GeoLivingEntity;
import dev.elifian.chaoslib.common.api.animation.*;
import dev.elifian.chaoslib.common.api.example.model.SpiderMobModelExample;
import dev.elifian.chaoslib.common.api.locomotion.GeoFootRig;
import dev.elifian.chaoslib.common.api.locomotion.GeoGait;
import dev.elifian.chaoslib.common.api.locomotion.GeoLeg;
import dev.elifian.chaoslib.common.api.locomotion.GeoWalkerController;
import dev.elifian.chaoslib.common.api.locomotion.GeoWalkerEntity;
import dev.elifian.chaoslib.common.api.locomotion.SurfaceReactiveController;
import dev.elifian.chaoslib.common.api.multipart.GeoEntityPart;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartPartRegistrar;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartPushBehaviour;
import dev.elifian.chaoslib.common.engine.entity.ChaosPosedRetainedEntity;
import dev.elifian.chaoslib.common.engine.entity.ChaosRetainedEntityPose;
import dev.elifian.chaoslib.common.engine.entity.SimpleChaosRetainedEntityPose;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Spider whose legs are simulated instead of animated, so it walks over anything and up walls. /summon chaoslib:example_spider */
public class SpiderMobExample extends PathfinderMob
        implements GeoLivingEntity, GeoMultipartEntity, ChaosPosedRetainedEntity, GeoWalkerEntity {
    public static final String BONE_BODY = "body";
    public static final String BONE_ABDOMEN = "abdomen";
    public static final int LEG_COUNT = 8;

    private static final double MOVE_THRESHOLD_SQ = 0.0004d;
    private static final double FOLLOW_RANGE = 12.0d;
    private static final int POSE_TRANSITION_TICKS = 5;
    private static final ChaosRetainedEntityPose WALK = new SimpleChaosRetainedEntityPose(RawAnimation.begin().thenLoop("animation.example_spider.walk"), "animation.example_spider.walk", POSE_TRANSITION_TICKS);
    private static final ChaosRetainedEntityPose IDLE = new SimpleChaosRetainedEntityPose(RawAnimation.begin().thenLoop("animation.example_spider.idle"), "animation.example_spider.idle", POSE_TRANSITION_TICKS);
    public static final GeoFootRig FOOT_RIG = footRig();
    public static final GeoGait GAIT = GeoGait.walk()
            .scaled(0.57d)
            .withGrip(true)
            .withLegMoveSpeed(0.3d);

    private SurfaceReactiveController controller;

    public SpiderMobExample(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setNoGravity(true);
        this.noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 24.0d).add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE);
    }

    @Override
    protected void registerGoals() {
        this.controller = new SurfaceReactiveController(this);
        this.goalSelector.addGoal(0, new WalkerChaseTargetGoal(this, this.controller::setTarget));
        this.targetSelector.addGoal(0, new NearestPlayerTargetGoal(this, FOLLOW_RANGE));
    }

    public static String upperLegBone(int leg) {
        return "leg_" + leg;
    }

    public static String lowerLegBone(int leg) {
        return "leg_" + leg + "_lower";
    }

    private static GeoFootRig footRig() {
        GeoLeg[] legs = new GeoLeg[LEG_COUNT];
        for (int i = 0; i < LEG_COUNT; i++) {
            int pair = i / 2;
            float side = i % 2 == 0 ? 1.0f : -1.0f;
            float reach = pair == 3 ? 38.0f : 36.0f;
            legs[i] = GeoLeg.of(upperLegBone(i), lowerLegBone(i), side * reach, 10.0f, pair * 2.0f - 3.0f).withPole(0, 1, 0).withStepRange(1.5f, 0.75f);
        }
        return GeoFootRig.of(BONE_BODY, legs);
    }

    @Override
    public GeoFootRig getFootRig() {
        return FOOT_RIG;
    }

    @Override
    public GeoGait getGait() {
        return GAIT;
    }

    @Override
    public GeoWalkerController getWalkerController() {
        return this.controller;
    }

    @Override
    public void onFootStep(Vec3 position, BlockState ground) {
        if (!ground.isAir()) {
            this.level().playSound(null, position.x, position.y, position.z, ground.getSoundType().getStepSound(), SoundSource.HOSTILE, 0.08f, 1.4f + this.random.nextFloat() * 0.2f);
        }
    }

    @Override
    public void travel(Vec3 input) {
    }

    @Override
    public ChaosRetainedEntityPose currentPose() {
        double dx = this.getX() - this.xo;
        double dy = this.getY() - this.yo;
        double dz = this.getZ() - this.zo;
        return dx * dx + dy * dy + dz * dz > MOVE_THRESHOLD_SQ ? WALK : IDLE;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, 5, this::poseAnimation).priority(0).blendMode(AnimationPlaybackController.BlendMode.AVERAGE));
    }

    private PlayState poseAnimation(AnimationState<SpiderMobExample> state) {
        return state.setAndContinue(this.currentPose().clip());
    }

    @Override
    public void registerMultipartParts(GeoMultipartPartRegistrar registrar) {
        registrar.trackDetailed(BONE_BODY);
        registrar.track(BONE_ABDOMEN);
        for (int i = 0; i < LEG_COUNT; i++) {
            registrar.track(upperLegBone(i));
            registrar.track(lowerLegBone(i));
        }
    }

    @Override
    public ResourceLocation getMultipartModelResource() {
        return SpiderMobModelExample.MODEL;
    }

    @Override
    public ResourceLocation getMultipartAnimationResource() {
        return SpiderMobModelExample.ANIMATION;
    }

    @Override
    public GeoMultipartPushBehaviour getMultipartPushBehaviour(GeoEntityPart<?> part, Entity entity) {
        return GeoMultipartPushBehaviour.NONE;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public int getMultipartDebugHitboxColor(String trackedBoneName) {
        if (trackedBoneName.equals(BONE_BODY) || trackedBoneName.equals(BONE_ABDOMEN)) return 0xFFB22A30;
        return trackedBoneName.endsWith("_lower") ? 0xFF4884C4 : 0xFFD68E2C;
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
}
