package dev.elifian.chaoslib.common.multipart.hook;

import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.common.client.multipart.GeoMultipartRaycastHelper;
import dev.elifian.chaoslib.common.mixin.multipart.client.MinecraftClientAccessor;
import dev.elifian.chaoslib.common.multipart.interaction.GeoMultipartHitResult;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;

import java.util.Optional;

@ClientOnly
public final class GeoMultipartClientHooks {
    private GeoMultipartClientHooks() {
    }

    public static void updatePickTarget(Minecraft client, float tickDelta) {
        Entity cameraEntity = client.getCameraEntity();
        if (cameraEntity == null) {
            return;
        }

        GeoMultipartRaycastHelper.findMultipartHit(client, cameraEntity, tickDelta).ifPresent(hitResult -> {
            client.hitResult = hitResult;
            client.crosshairPickEntity = hitResult.getEntity();
        });
    }

    public static void sendAttackHint(Minecraft client) {
        findTargetedPart(client).ifPresent(hit -> {
            Entity owner = hit.part().getOwner();
            if (!(owner instanceof GeoMultipartEntity)) {
                return;
            }

            if (client.gameMode != null && client.gameMode.hasMissTime()) {
                ((MinecraftClientAccessor) client).setAttackCooldown(10);
            }
        });
    }

    @Deprecated
    public static void sendUseHint(Minecraft client) {
    }

    public static boolean shouldForceRender(Entity entity, double cameraX, double cameraY, double cameraZ) {
        if (!(entity instanceof GeoMultipartEntity multipart) || !multipart.hasMultipartCollisions()) {
            return false;
        }

        double distance = multipart.getMultipartForcedRenderDistance();
        if (distance <= 0.0d) {
            return false;
        }

        return entity.distanceToSqr(cameraX, cameraY, cameraZ) <= distance * distance;
    }

    public static boolean shouldHideRootDebugHitbox(Entity entity) {
        return entity instanceof GeoMultipartEntity multipart && !multipart.shouldRenderRootDebugHitbox();
    }

    public static AABB resolveRootDebugHitbox(Entity entity, AABB vanillaBox) {
        if (!shouldHideRootDebugHitbox(entity)) {
            return vanillaBox;
        }

        return new AABB(entity.getX(), entity.getY(), entity.getZ(), entity.getX(), entity.getY(), entity.getZ());
    }

    public static Optional<GeoMultipartHitResult> findTargetedPart(Minecraft client) {
        Entity cameraEntity = client.getCameraEntity();
        if (cameraEntity == null) {
            return Optional.empty();
        }

        return GeoMultipartRaycastHelper.findMultipartPartHit(client, cameraEntity, partialTick(client));
    }

    public static Optional<EntityHitResult> findTargetedEntityHit(Minecraft client, float tickDelta) {
        Entity cameraEntity = client.getCameraEntity();
        if (cameraEntity == null) {
            return Optional.empty();
        }

        return GeoMultipartRaycastHelper.findMultipartHit(client, cameraEntity, tickDelta);
    }

    private static float partialTick(Minecraft client) {
//#if MC >= 1.21.1
        return client.getTimer().getGameTimeDeltaPartialTick(false);
//#else
        //$$ return client.getFrameTime();
//#endif
    }
}
