package dev.elifian.chaoslib.common.network;

import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.common.api.animation.AnimationPlaybackController;
import dev.elifian.chaoslib.common.api.animation.RawAnimation;
import dev.elifian.chaoslib.common.network.s2c.GeoAnimationTriggerS2CPacket;
import dev.elifian.chaoslib.common.platform.Services;
import net.minecraft.world.entity.Entity;
import dev.elifian.chaoslib.common.animatable.cache.AnimationRuntimeSide;

public final class GeoAnimationSync {
    private GeoAnimationSync() {
    }

    public static void trigger(
            GeoAnimatable animatable,
            RawAnimation animation,
            AnimationPlaybackController.BlendMode blendMode
    ) {
        if (animation == null || animation.isEmpty()) {
            throw new IllegalArgumentException("Triggered animation must contain at least one stage");
        }
        AnimationPlaybackController.BlendMode resolvedBlendMode = blendMode == null
                ? AnimationPlaybackController.BlendMode.ADDITIVE
                : blendMode;
        if (animatable instanceof Entity entity && !entity.level().isClientSide()) {
            animatable.getAnimatableInstanceCache().getManager(AnimationRuntimeSide.SERVER_AUTHORITATIVE)
                    .triggerAnimation(animation, resolvedBlendMode);
            Services.NETWORK.sendToTracking(
                    entity,
                    new GeoAnimationTriggerS2CPacket(entity.getId(), animation, resolvedBlendMode)
            );
            return;
        }
        animatable.getAnimatableInstanceCache().getManager().triggerAnimation(animation, resolvedBlendMode);
    }
}
