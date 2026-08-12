package dev.elifian.chaoslib.multipart.hook;

import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.client.multipart.GeoMultipartRaycastHelper;
import dev.elifian.chaoslib.mixin.multipart.client.MinecraftClientAccessor;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartHitResult;
import dev.elifian.chaoslib.network.c2s.GeoMultipartMeleeHitHintC2SPacket;
import dev.elifian.chaoslib.network.c2s.GeoMultipartUseHintC2SPacket;
import dev.elifian.chaoslib.platform.ClientOnly;
import dev.elifian.chaoslib.platform.Services;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;

import java.util.Optional;

/**
 * Client entry points used by the multipart mixins, so every injection stays a single call.
 */
@ClientOnly
public final class GeoMultipartClientHooks {
    private GeoMultipartClientHooks() {
    }

    /**
     * Replaces the crosshair target when a multipart hitbox is closer than the vanilla pick result.
     */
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

    /**
     * Tells the server which multipart hitbox the player swung at.
     */
    public static void sendAttackHint(Minecraft client) {
        findTargetedPart(client).ifPresent(hit -> {
            Entity owner = hit.part().getOwner();
            if (!(owner instanceof GeoMultipartEntity)) {
                return;
            }

            Services.NETWORK.sendToServer(new GeoMultipartMeleeHitHintC2SPacket(owner.getId(), hit.part().getTrackedBoneName()));
            if (client.gameMode != null && client.gameMode.hasMissTime()) {
                ((MinecraftClientAccessor) client).setAttackCooldown(10);
            }
        });
    }

    /**
     * Tells the server which multipart hitbox the player used.
     */
    public static void sendUseHint(Minecraft client) {
        findTargetedPart(client).ifPresent(hit -> {
            Entity owner = hit.part().getOwner();
            if (!(owner instanceof GeoMultipartEntity)) {
                return;
            }

            Services.NETWORK.sendToServer(new GeoMultipartUseHintC2SPacket(owner.getId(), hit.part().getTrackedBoneName()));
        });
    }

    /**
     * Returns whether the given entity must keep rendering even though the frustum test failed.
     * <p>
     * Multipart hitbox poses only exist while the owner renders, so culling a nearby owner freezes its
     * hitboxes where they last were and turns them into invisible obstacles.
     */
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

    /**
     * Returns whether the owner's own box should be skipped by the F3+B debug renderer.
     */
    public static boolean shouldHideRootDebugHitbox(Entity entity) {
        return entity instanceof GeoMultipartEntity multipart && !multipart.shouldRenderRootDebugHitbox();
    }

    /**
     * Returns the box the F3+B debug renderer should draw for the owner entity.
     */
    public static AABB resolveRootDebugHitbox(Entity entity, AABB vanillaBox) {
        if (!shouldHideRootDebugHitbox(entity)) {
            return vanillaBox;
        }

        return new AABB(entity.getX(), entity.getY(), entity.getZ(), entity.getX(), entity.getY(), entity.getZ());
    }

    /**
     * Returns the multipart hitbox currently under the crosshair, if any.
     */
    public static Optional<GeoMultipartHitResult> findTargetedPart(Minecraft client) {
        Entity cameraEntity = client.getCameraEntity();
        if (cameraEntity == null) {
            return Optional.empty();
        }

        return GeoMultipartRaycastHelper.findMultipartPartHit(client, cameraEntity, partialTick(client));
    }

    /**
     * Returns the multipart hitbox currently under the crosshair as a vanilla hit result, if any.
     */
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
