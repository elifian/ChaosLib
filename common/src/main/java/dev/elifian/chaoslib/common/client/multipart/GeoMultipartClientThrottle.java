package dev.elifian.chaoslib.common.client.multipart;

import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.common.multipart.runtime.GeoMultipartRuntimeCoordinator;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
//#if MC >= 26.3
//$$ import net.minecraft.client.gui.components.debug.DebugScreenEntries;
//#endif

@ClientOnly
public final class GeoMultipartClientThrottle {
    private GeoMultipartClientThrottle() {
    }

    public static boolean isFullRate(Entity entity, GeoMultipartEntity multipart) {
        Minecraft client = Minecraft.getInstance();
        Player player = client.player;
        if (player == null || player.level() != entity.level()) return false;
//#if MC >= 26.3
        //$$ if (client.debugEntries.isCurrentlyEnabled(DebugScreenEntries.ENTITY_HITBOXES)) {
//#else
        if (client.getEntityRenderDispatcher().shouldRenderHitBoxes()) {
//#endif
            return true;
        }
        AABB box = GeoMultipartRuntimeCoordinator.getBroadPhaseBoundingBox(multipart);
        double dx = Math.max(Math.max(box.minX - player.getX(), player.getX() - box.maxX), 0.0d);
        double dy = Math.max(Math.max(box.minY - player.getY(), player.getY() - box.maxY), 0.0d);
        double dz = Math.max(Math.max(box.minZ - player.getZ(), player.getZ() - box.maxZ), 0.0d);
        return dx * dx + dy * dy + dz * dz <= multipart.getMultipartReducedUpdateDistanceSquared();
    }

    public static boolean isReducedTick(Entity entity, GeoMultipartEntity multipart) {
        int interval = Math.max(1, multipart.getMultipartReducedSyncIntervalTicks());
        return Math.floorMod(entity.tickCount + entity.getId(), interval) == 0;
    }

    public static boolean isUpdateDue(Entity entity, GeoMultipartEntity multipart) {
        return isReducedTick(entity, multipart) || isFullRate(entity, multipart);
    }
}
