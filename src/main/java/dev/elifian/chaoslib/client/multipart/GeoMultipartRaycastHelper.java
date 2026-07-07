package dev.elifian.chaoslib.client.multipart;

import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.api.multipart.GeoTrackedBonePose;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartHitResult;
import dev.elifian.chaoslib.api.multipart.GeoEntityPart;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Optional;

@OnlyIn(Dist.CLIENT)
public final class GeoMultipartRaycastHelper {
    private GeoMultipartRaycastHelper() {
    }

    public static Optional<EntityHitResult> findMultipartHit(MinecraftClient client, Entity cameraEntity, float tickDelta) {
        return findMultipartPartHit(client, cameraEntity, tickDelta)
                .map(hit -> new EntityHitResult(hit.part().getOwner(), hit.hitPos()));
    }

    public static Optional<GeoMultipartHitResult> findMultipartPartHit(MinecraftClient client, Entity cameraEntity, float tickDelta) {
        if (client.world == null || client.interactionManager == null) {
            return Optional.empty();
        }

        double reach = client.interactionManager.getReachDistance();
        Vec3d start = cameraEntity.getCameraPosVec(tickDelta);
        Vec3d end = start.add(cameraEntity.getRotationVec(tickDelta).multiply(reach));
        double vanillaDistanceSquared = currentHitDistanceSquared(start, client.crosshairTarget, reach);
        Box searchBox = new Box(start, end).expand(2.0);

        GeoEntityPart<?> bestPart = null;
        Vec3d bestHitPos = null;
        double bestDistanceSquared = vanillaDistanceSquared;

        for (Entity entity : client.world.getOtherEntities(cameraEntity, searchBox)) {
            if (!(entity instanceof GeoMultipartEntity multipart)
                    || entity.isSpectator()) {
                continue;
            }

            GeoMultipartClientPoseStore.PoseSnapshot snapshot = GeoMultipartClientPoseStore.snapshot(entity);
            if (snapshot == null || !snapshot.hasPoses()) {
                continue;
            }

            for (var part : multipart.getMultipartPartManager().getTrackedParts()) {
                if (!part.hasCollision()) {
                    continue;
                }

                GeoTrackedBonePose trackedPose = snapshot.getPoseOrNull(part.getTrackedBoneName(), tickDelta);
                Optional<Vec3d> hitPos = trackedPose != null
                        ? GeoMultipartHitboxHelper.raycast(GeoMultipartHitboxHelper.resolvePartPose(trackedPose, part), part, start, end)
                        : part.raycast(start, end);
                if (hitPos.isEmpty()) {
                    continue;
                }

                double hitDistanceSquared = start.squaredDistanceTo(hitPos.get());
                if (hitDistanceSquared < bestDistanceSquared) {
                    bestDistanceSquared = hitDistanceSquared;
                    bestPart = part;
                    bestHitPos = hitPos.get();
                }
            }
        }

        return bestPart == null || bestHitPos == null
                ? Optional.empty()
                : Optional.of(new GeoMultipartHitResult(bestPart, bestHitPos, bestDistanceSquared));
    }

    public static HitResult fallbackTarget(Entity cameraEntity, float tickDelta, double reach) {
        Vec3d start = cameraEntity.getCameraPosVec(tickDelta);
        Vec3d end = start.add(cameraEntity.getRotationVec(tickDelta).multiply(reach));
        return cameraEntity.getWorld().raycast(new RaycastContext(
                start,
                end,
                RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE,
                cameraEntity
        ));
    }

    private static double currentHitDistanceSquared(Vec3d start, HitResult hitResult, double reach) {
        if (hitResult == null || hitResult.getType() == HitResult.Type.MISS) {
            return reach * reach;
        }
        return start.squaredDistanceTo(hitResult.getPos());
    }
}
