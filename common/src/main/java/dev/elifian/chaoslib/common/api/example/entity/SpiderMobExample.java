package dev.elifian.chaoslib.common.api.example.entity;

import dev.elifian.chaoslib.common.api.animatable.GeoLivingEntity;
import dev.elifian.chaoslib.common.api.animation.*;
import dev.elifian.chaoslib.common.api.example.model.SpiderMobModelExample;
import dev.elifian.chaoslib.common.api.locomotion.GeoFootRig;
import dev.elifian.chaoslib.common.api.locomotion.GeoGait;
import dev.elifian.chaoslib.common.api.locomotion.GeoLeg;
import dev.elifian.chaoslib.common.api.locomotion.GeoWalkerEntity;
import dev.elifian.chaoslib.common.api.locomotion.GeoWalkerSteering;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

/**
 * Spider whose legs are simulated instead of animated: it steps over anything and with grip walks up walls and along
 * ceilings. /summon chaoslib:example_spider
 */
public class SpiderMobExample extends PathfinderMob implements GeoLivingEntity, GeoMultipartEntity, ChaosPosedRetainedEntity, GeoWalkerEntity {
    public static final String BONE_BODY = "body";
    public static final String BONE_ABDOMEN = "abdomen";
    public static final int LEG_COUNT = 8;

    private static final double MOVE_THRESHOLD_SQ = 0.0004d;
    private static final double FOLLOW_RANGE = 12.0d;
    private static final double FOLLOW_STOP_DISTANCE = 2.5d;
    private static final int POSE_TRANSITION_TICKS = 5;
    private static final ChaosRetainedEntityPose WALK = new SimpleChaosRetainedEntityPose(
            RawAnimation.begin().thenLoop("animation.example_spider.walk"),
            "animation.example_spider.walk", POSE_TRANSITION_TICKS);
    private static final ChaosRetainedEntityPose IDLE = new SimpleChaosRetainedEntityPose(
            RawAnimation.begin().thenLoop("animation.example_spider.idle"),
            "animation.example_spider.idle", POSE_TRANSITION_TICKS);
    public static final GeoFootRig FOOT_RIG = footRig();
    public static final GeoGait GAIT = GeoGait.walk().scaled(0.57d).withGrip(true).withLegMoveSpeed(0.3d);

    private Vec3 wanderDirection = Vec3.ZERO;
    private @Nullable Player followed;
    private boolean resting = true;
    private int decisionTicks;

    public SpiderMobExample(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setNoGravity(true);
        this.noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 24.0d)
                .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE);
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
            legs[i] = GeoLeg.of(upperLegBone(i), lowerLegBone(i), side * reach, 10.0f, pair * 2.0f - 3.0f).withPole(0, 1, 0);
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
    public void steer(GeoWalkerSteering steering) {
        if (--this.decisionTicks <= 0) {
            this.decide(steering);
        }
        Vec3 desired = this.wanderDirection;
        if (this.followed != null) {
            Vec3 offset = this.followed.position().subtract(steering.position());
            if (!this.followed.isAlive() || offset.length() > FOLLOW_RANGE * 1.5d) {
                this.followed = null;
            } else {
                desired = offset;
                this.resting = offset.length() < FOLLOW_STOP_DISTANCE;
            }
        }
        Vec3 up = steering.up();
        Vec3 along = desired.subtract(up.scale(desired.dot(up)));
        if (along.lengthSqr() < 1.0e-4d) {
            Vec3 forward = steering.forward();
            along = forward.subtract(up.scale(forward.dot(up)));
            this.wanderDirection = along;
        }
        steering.face(along);
        if (!this.resting) {
            steering.walk(along.normalize().scale(GAIT.maxSpeed()));
        }
    }

    private void decide(GeoWalkerSteering steering) {
        this.followed = null;
        float roll = this.random.nextFloat();
        if (roll < 0.3f) {
            this.resting = true;
            this.decisionTicks = 40 + this.random.nextInt(60);
            return;
        }
        this.resting = false;
        this.decisionTicks = 60 + this.random.nextInt(100);
        Player player = this.level().getNearestPlayer(this, FOLLOW_RANGE);
        if (player != null && !player.isSpectator() && roll < 0.5f) {
            this.followed = player;
            return;
        }
        Vec3 up = steering.up();
        Vec3 forward = steering.forward();
        Vector3d turned = new Vector3d(forward.x, forward.y, forward.z).rotateAxis((this.random.nextDouble() - 0.5d) * Math.PI * 1.5d, up.x, up.y, up.z);
        this.wanderDirection = new Vec3(turned.x, turned.y, turned.z);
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
        controllers.add(new AnimationController<>(this, 5, this::poseAnimation)
                .priority(0)
                .blendMode(AnimationPlaybackController.BlendMode.AVERAGE));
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
        if (trackedBoneName.equals(BONE_BODY) || trackedBoneName.equals(BONE_ABDOMEN)) {
            return 0xFFB22A30;
        }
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
