package dev.elifian.chaoslib.common.api.example.entity;

import dev.elifian.chaoslib.common.api.animatable.GeoLivingEntity;
import dev.elifian.chaoslib.common.api.animation.*;
import dev.elifian.chaoslib.common.api.example.model.SpiderMobModelExample;
import dev.elifian.chaoslib.common.api.locomotion.GeoFootRig;
import dev.elifian.chaoslib.common.api.locomotion.GeoGait;
import dev.elifian.chaoslib.common.api.locomotion.GeoLeg;
import dev.elifian.chaoslib.common.api.locomotion.GeoWalkerController;
import dev.elifian.chaoslib.common.api.locomotion.GeoWalkerEntity;
import dev.elifian.chaoslib.common.api.locomotion.GroundPathController;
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
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Ground walker driven by vanilla goals and navigation: the legs are simulated, but where it goes is plain pathfinding. /summon chaoslib:example_ground_walker */
public class GroundWalkerExample extends PathfinderMob
        implements GeoLivingEntity, GeoMultipartEntity, ChaosPosedRetainedEntity, GeoWalkerEntity {
    public static final int LEG_COUNT = 8;

    private static final double MOVE_THRESHOLD_SQ = 0.0004d;
    private static final int POSE_TRANSITION_TICKS = 5;
    private static final ChaosRetainedEntityPose WALK = new SimpleChaosRetainedEntityPose(RawAnimation.begin().thenLoop("animation.example_spider.walk"), "animation.example_spider.walk", POSE_TRANSITION_TICKS);
    private static final ChaosRetainedEntityPose IDLE = new SimpleChaosRetainedEntityPose(RawAnimation.begin().thenLoop("animation.example_spider.idle"), "animation.example_spider.idle", POSE_TRANSITION_TICKS);
    public static final GeoFootRig FOOT_RIG = footRig();
    public static final GeoGait GAIT = GeoGait.walk()
            .scaled(0.57d)
            .withLegMoveSpeed(0.3d);

    private final GeoWalkerController controller = new GroundPathController(this);

    public GroundWalkerExample(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setNoGravity(true);
        this.noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 24.0d)
                .add(Attributes.MOVEMENT_SPEED, 0.25d)
                .add(Attributes.ATTACK_DAMAGE, 2.0d)
                .add(Attributes.FOLLOW_RANGE, 16.0d);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new MeleeAttackGoal(this, 1.2d, true));
        this.goalSelector.addGoal(1, new WaterAvoidingRandomStrollGoal(this, 1.0d));
        this.goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 8.0f));
        this.goalSelector.addGoal(3, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(0, new NearestPlayerTargetGoal(this, 24.0d));
    }

    private static GeoFootRig footRig() {
        GeoLeg[] legs = new GeoLeg[LEG_COUNT];
        for (int i = 0; i < LEG_COUNT; i++) {
            int pair = i / 2;
            float side = i % 2 == 0 ? 1.0f : -1.0f;
            float reach = pair == 3 ? 38.0f : 36.0f;
            legs[i] = GeoLeg.of(SpiderMobExample.upperLegBone(i), SpiderMobExample.lowerLegBone(i), side * reach, 10.0f, pair * 2.0f - 3.0f)
                    .withPole(0, 1, 0)
                    .withStepRange(1.0f, 1.0f);
        }
        return GeoFootRig.of(SpiderMobExample.BONE_BODY, legs);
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

    private PlayState poseAnimation(AnimationState<GroundWalkerExample> state) {
        return state.setAndContinue(this.currentPose().clip());
    }

    @Override
    public void registerMultipartParts(GeoMultipartPartRegistrar registrar) {
        registrar.trackDetailed(SpiderMobExample.BONE_BODY);
        registrar.track(SpiderMobExample.BONE_ABDOMEN);
        for (int i = 0; i < LEG_COUNT; i++) {
            registrar.track(SpiderMobExample.upperLegBone(i));
            registrar.track(SpiderMobExample.lowerLegBone(i));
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
