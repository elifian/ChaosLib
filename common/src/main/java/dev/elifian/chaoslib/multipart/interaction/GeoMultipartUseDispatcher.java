package dev.elifian.chaoslib.multipart.interaction;

import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.api.multipart.GeoEntityPart;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

public final class GeoMultipartUseDispatcher {
    private static final ThreadLocal<Boolean> REENTRANT = ThreadLocal.withInitial(() -> false);

    private GeoMultipartUseDispatcher() {
    }

    public static boolean isReentrant() {
        return REENTRANT.get();
    }

    public static <T extends Entity & GeoMultipartEntity> Optional<InteractionResult> dispatch(
            T owner,
            Player player,
            InteractionHand hand,
            Vec3 localHitPos
    ) {
        if (isReentrant()) {
            return Optional.empty();
        }

        Optional<GeoEntityPart<?>> hintedPart = player instanceof ServerPlayer serverPlayer
                ? GeoMultipartUseHintStore.take(serverPlayer, owner, player.level().getGameTime())
                : Optional.empty();
        Vec3 worldHitPos = localHitPos.add(owner.getX(), owner.getY(), owner.getZ());
        Optional<GeoEntityPart<?>> part = hintedPart.isPresent()
                ? hintedPart
                : GeoMultipartServerHitHelper.findOwnerCollisionPartAtPoint(
                        owner,
                        worldHitPos,
                        candidate -> candidate.canBeInteractedBy(player, hand)
                );
        if (part.isEmpty() || !part.get().canBeInteractedBy(player, hand)) {
            return Optional.empty();
        }

        REENTRANT.set(true);
        try {
            return Optional.of(part.get().interact(player, hand, localHitPos, worldHitPos));
        } finally {
            REENTRANT.set(false);
        }
    }

    public static <T extends Entity & GeoMultipartEntity> Optional<InteractionResult> dispatch(T owner, Player player, InteractionHand hand) {
        if (isReentrant()) {
            return Optional.empty();
        }

        if (player instanceof ServerPlayer serverPlayer) {
            Optional<GeoEntityPart<?>> hintedPart = GeoMultipartUseHintStore.take(serverPlayer, owner, player.level().getGameTime())
                    .filter(part -> part.canBeInteractedBy(player, hand));
            if (hintedPart.isPresent()) {
                Vec3 worldHitPos = hintedPart.get().getTrackedPose().position();
                Vec3 localHitPos = worldHitPos.subtract(owner.getX(), owner.getY(), owner.getZ());
                REENTRANT.set(true);
                try {
                    return Optional.of(hintedPart.get().interact(player, hand, localHitPos, worldHitPos));
                } finally {
                    REENTRANT.set(false);
                }
            }
        }

        Vec3 from = player.getEyePosition();
        Vec3 to = from.add(player.getViewVector(1.0f).scale(owner.getMultipartUseSearchRange(player)));
        Optional<GeoMultipartHitResult> hit = GeoMultipartServerHitHelper.findOwnerCollisionHit(
                owner,
                from,
                to,
                0.0d,
                part -> part.canBeInteractedBy(player, hand)
        );
        if (hit.isEmpty()) {
            return Optional.empty();
        }

        Vec3 worldHitPos = hit.get().hitPos();
        Vec3 localHitPos = worldHitPos.subtract(owner.getX(), owner.getY(), owner.getZ());
        REENTRANT.set(true);
        try {
            return Optional.of(hit.get().part().interact(player, hand, localHitPos, worldHitPos));
        } finally {
            REENTRANT.set(false);
        }
    }
}
