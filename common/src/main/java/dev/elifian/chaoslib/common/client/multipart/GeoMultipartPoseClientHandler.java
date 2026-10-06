package dev.elifian.chaoslib.common.client.multipart;

import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.common.network.s2c.GeoMultipartPoseSnapshotS2CPacket;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

@ClientOnly
public final class GeoMultipartPoseClientHandler {
    private GeoMultipartPoseClientHandler() {
    }

    public static void handle(GeoMultipartPoseSnapshotS2CPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        Entity entity = minecraft.level.getEntity(packet.entityId());
        if (entity instanceof GeoMultipartEntity multipart) {
            GeoMultipartClientPoseStore.receiveServerSnapshot(entity, multipart, packet);
        }
    }
}
