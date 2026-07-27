package dev.elifian.chaoslib.client.animation;

import dev.elifian.chaoslib.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.network.s2c.GeoAnimationTriggerS2CPacket;
import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

@ClientOnly
public final class GeoAnimationClientHandler {
    private GeoAnimationClientHandler() {
    }

    public static void handle(GeoAnimationTriggerS2CPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        Entity entity = minecraft.level.getEntity(packet.entityId());
        if (entity instanceof GeoAnimatable animatable) {
            animatable.getAnimatableInstanceCache().getManager()
                    .triggerAnimation(packet.animation(), packet.blendMode());
        }
    }
}
//#if MC < 1.21.1
//$$
//#endif
