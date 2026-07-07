package dev.elifian.chaoslib.multipart.interaction;

import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.api.multipart.GeoEntityPart;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.Optional;

public final class GeoMultipartDamageDispatcher {
    private static final ThreadLocal<Boolean> REENTRANT = ThreadLocal.withInitial(() -> false);

    private GeoMultipartDamageDispatcher() {
    }

    public static boolean isReentrant() {
        return REENTRANT.get();
    }

    public static <T extends LivingEntity & GeoMultipartEntity> Optional<Boolean> dispatch(T owner, DamageSource source, float amount) {
        if (isReentrant()) {
            return Optional.empty();
        }

        Optional<GeoEntityPart<T>> part = resolveHitPart(owner, source);
        if (part.isEmpty()) {
            return Optional.empty();
        }
        if (!canApplyMultipartDamage(owner, source)) {
            return Optional.of(false);
        }

        REENTRANT.set(true);
        try {
            return Optional.of(part.get().damage(source, amount));
        } finally {
            REENTRANT.set(false);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends LivingEntity & GeoMultipartEntity> Optional<GeoEntityPart<T>> resolveHitPart(T owner, DamageSource source) {
        Entity directSource = source.getSource();
        if (directSource instanceof ProjectileEntity projectile) {
            Optional<GeoEntityPart<?>> hintedPart = GeoMultipartProjectileHitHintStore.take(projectile, owner, projectile.getWorld().getTime());
            if (hintedPart.isPresent()) {
                return hintedPart.map(part -> (GeoEntityPart<T>) part);
            }

            Vec3d from = projectile.prevX == projectile.getX() && projectile.prevY == projectile.getY() && projectile.prevZ == projectile.getZ()
                    ? projectile.getPos().subtract(projectile.getVelocity())
                    : new Vec3d(projectile.prevX, projectile.prevY, projectile.prevZ);
            return GeoMultipartServerHitHelper.findOwnerCollisionHit(owner, from, projectile.getPos())
                    .map(hit -> (GeoEntityPart<T>) hit.part());
        }

        Entity attacker = source.getAttacker();
        if (attacker instanceof ServerPlayerEntity serverPlayer) {
            Optional<GeoEntityPart<?>> hintedPart = GeoMultipartMeleeHitHintStore.take(serverPlayer, owner, serverPlayer.getWorld().getTime());
            if (hintedPart.isPresent()) {
                return hintedPart.map(part -> (GeoEntityPart<T>) part);
            }
        }

        if (attacker instanceof LivingEntity livingAttacker) {
            double range = attacker instanceof PlayerEntity ? 6.0d : 4.0d;
            Vec3d from = livingAttacker.getEyePos();
            Vec3d to = from.add(livingAttacker.getRotationVec(1.0f).multiply(range));
            return GeoMultipartServerHitHelper.findOwnerCollisionHit(owner, from, to)
                    .map(hit -> (GeoEntityPart<T>) hit.part());
        }

        return Optional.empty();
    }

    private static boolean canApplyMultipartDamage(LivingEntity owner, DamageSource source) {
        Entity attacker = source.getAttacker();
        if (attacker instanceof PlayerEntity playerAttacker) {
            // Mirror vanilla melee pacing so multipart hits only land on real cooled-down attacks.
            if (playerAttacker.getAttackCooldownProgress(0.5f) < 0.9f) {
                return false;
            }
        }
        return true;
    }
}
