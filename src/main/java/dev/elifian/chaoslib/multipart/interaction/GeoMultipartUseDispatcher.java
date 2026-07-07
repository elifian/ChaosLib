package dev.elifian.chaoslib.multipart.interaction;

import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.api.multipart.GeoEntityPart;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

import java.util.Optional;

public final class GeoMultipartUseDispatcher {
    private static final ThreadLocal<Boolean> REENTRANT = ThreadLocal.withInitial(() -> false);

    private GeoMultipartUseDispatcher() {
    }

    public static boolean isReentrant() {
        return REENTRANT.get();
    }

    public static <T extends LivingEntity & GeoMultipartEntity> Optional<ActionResult> dispatch(
            T owner,
            PlayerEntity player,
            Hand hand,
            Vec3d localHitPos
    ) {
        if (isReentrant()) {
            return Optional.empty();
        }

        Optional<GeoEntityPart<?>> hintedPart = player instanceof net.minecraft.server.network.ServerPlayerEntity serverPlayer
                ? GeoMultipartUseHintStore.take(serverPlayer, owner, player.getWorld().getTime())
                : Optional.empty();
        Vec3d worldHitPos = localHitPos.add(owner.getX(), owner.getY(), owner.getZ());
        Optional<GeoEntityPart<?>> part = hintedPart.isPresent()
                ? hintedPart
                : GeoMultipartServerHitHelper.findOwnerCollisionPartAtPoint(owner, worldHitPos);
        if (part.isEmpty()) {
            return Optional.empty();
        }

        REENTRANT.set(true);
        try {
            return Optional.of(part.get().interact(player, hand, localHitPos, worldHitPos));
        } finally {
            REENTRANT.set(false);
        }
    }

    public static <T extends LivingEntity & GeoMultipartEntity> Optional<ActionResult> dispatch(T owner, PlayerEntity player, Hand hand) {
        if (isReentrant()) {
            return Optional.empty();
        }

        if (player instanceof net.minecraft.server.network.ServerPlayerEntity serverPlayer) {
            Optional<GeoEntityPart<?>> hintedPart = GeoMultipartUseHintStore.take(serverPlayer, owner, player.getWorld().getTime());
            if (hintedPart.isPresent()) {
                Vec3d worldHitPos = hintedPart.get().getTrackedPose().position();
                Vec3d localHitPos = worldHitPos.subtract(owner.getX(), owner.getY(), owner.getZ());
                REENTRANT.set(true);
                try {
                    return Optional.of(hintedPart.get().interact(player, hand, localHitPos, worldHitPos));
                } finally {
                    REENTRANT.set(false);
                }
            }
        }

        Vec3d from = player.getEyePos();
        Vec3d to = from.add(player.getRotationVec(1.0f).multiply(6.0d));
        Optional<GeoMultipartHitResult> hit = GeoMultipartServerHitHelper.findOwnerCollisionHit(owner, from, to);
        if (hit.isEmpty()) {
            return Optional.empty();
        }

        Vec3d worldHitPos = hit.get().hitPos();
        Vec3d localHitPos = worldHitPos.subtract(owner.getX(), owner.getY(), owner.getZ());
        REENTRANT.set(true);
        try {
            return Optional.of(hit.get().part().interact(player, hand, localHitPos, worldHitPos));
        } finally {
            REENTRANT.set(false);
        }
    }
}
