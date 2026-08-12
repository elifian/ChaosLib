package dev.elifian.chaoslib.api.example.entity;

import dev.elifian.chaoslib.ChaosLib;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Assets, bones and per-part rules of {@link DragonMobExample}, free of entity classes. */
public final class DragonRig {
    public static final ResourceLocation MODEL = ChaosLib.id("geo/example_dragon.geo.json");
    public static final ResourceLocation TEXTURE = ChaosLib.id("textures/entity/example_dragon.png");
    public static final ResourceLocation ANIMATION = ChaosLib.id("animations/example_dragon.animation.json");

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

    public static final List<String> TRACKED_BONES = List.of(
            BONE_BODY,
            BONE_NECK,
            BONE_HEAD,
            BONE_TAIL_BASE,
            BONE_TAIL_TIP,
            BONE_WING_LEFT_INNER,
            BONE_WING_LEFT_OUTER,
            BONE_WING_LEFT_TIP,
            BONE_WING_RIGHT_INNER,
            BONE_WING_RIGHT_OUTER,
            BONE_WING_RIGHT_TIP,
            BONE_LEG_FRONT_LEFT,
            BONE_LEG_FRONT_RIGHT,
            BONE_LEG_BACK_LEFT,
            BONE_LEG_BACK_RIGHT
    );

    private DragonRig() {
    }

    /** Returns the damage a hit on the given bone deals relative to the raw amount. */
    public static float damageMultiplier(String trackedBoneName) {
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

    /** Returns the F3+B outline colour of the given bone's hitbox. */
    public static int debugColor(String trackedBoneName) {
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
}
