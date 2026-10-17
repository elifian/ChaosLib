package dev.elifian.chaoslib.common.locomotion;

import dev.elifian.chaoslib.common.network.s2c.GeoWalkerSnapshotS2CPacket;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

@ClientOnly
public final class GeoWalkerClientHandler {
    private GeoWalkerClientHandler() {
    }

    public static void handle(GeoWalkerSnapshotS2CPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        Entity entity = minecraft.level.getEntity(packet.entityId());
        if (entity != null) {
            GeoWalkerRuntime.receive(entity, packet);
        }
    }
}
