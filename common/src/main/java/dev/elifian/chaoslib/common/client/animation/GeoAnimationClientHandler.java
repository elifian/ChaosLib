package dev.elifian.chaoslib.common.client.animation;

import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.common.api.animation.ChaosAnimations;
import dev.elifian.chaoslib.common.network.s2c.GeoAnimationTriggerS2CPacket;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

@ClientOnly
public final class GeoAnimationClientHandler {
    private GeoAnimationClientHandler() {
    }

    public static void handle(GeoAnimationTriggerS2CPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;
        Entity entity = minecraft.level.getEntity(packet.entityId());
        GeoAnimatable animatable = entity == null ? null : ChaosAnimations.of(entity);
        if (animatable != null) animatable.getAnimatableInstanceCache().getManager().triggerAnimation(packet.animation(), packet.blendMode());
    }
}
