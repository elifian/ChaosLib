package dev.elifian.chaoslib.common.renderer.hook;

import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.common.api.locomotion.GeoWalkerEntity;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.common.engine.entity.ChaosRetainedEntity;
import dev.elifian.chaoslib.common.multipart.collision.GeoMultipartPhysics;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.tick.ChaosTickSpreadPolicy;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

@ClientOnly
public final class ChaosLibTickSpreadPolicy implements ChaosTickSpreadPolicy {
    @Override
    public boolean isLibraryEntity(Entity entity) {
        return entity instanceof GeoAnimatable || entity instanceof GeoMultipartEntity || entity instanceof ChaosRetainedEntity;
    }

    @Override
    public boolean ticksWithGame(Entity entity, Player player) {
        return entity instanceof GeoWalkerEntity || entity instanceof GeoAnimatable animatable && !animatable.spreadsClientTicks() || entity instanceof GeoMultipartEntity multipart && GeoMultipartPhysics.isCarrying(multipart, player);
    }
}
