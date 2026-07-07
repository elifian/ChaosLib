package dev.elifian.chaoslib.mixin.multipart.server;

import dev.elifian.chaoslib.multipart.interaction.GeoMultipartHitResult;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartProjectileHitHintStore;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartServerHitHelper;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@SuppressWarnings("AddedMixinMembersNamePattern")
@Mixin(PersistentProjectileEntity.class)
abstract class PersistentProjectileEntityMixin {
    @Final
    @Shadow
    private IntOpenHashSet ignoredEntities;

    @Shadow
    private IntOpenHashSet piercedEntities;

    @Inject(method = "getEntityCollision", at = @At("RETURN"), cancellable = true)
    private void appendMultipartEntityCollision(Vec3d from, Vec3d to, CallbackInfoReturnable<EntityHitResult> cir) {
        PersistentProjectileEntity self = (PersistentProjectileEntity) (Object) this;
        World world = self.getWorld();

        double vanillaDistanceSquared = Double.POSITIVE_INFINITY;
        EntityHitResult vanillaHit = cir.getReturnValue();
        if (vanillaHit != null) {
            vanillaDistanceSquared = from.squaredDistanceTo(vanillaHit.getPos());
        }

        Vec3d multipartCollisionHalfExtents = multipartCollisionHalfExtents(self.getBoundingBox());
        Box searchBox = self.getBoundingBox().stretch(self.getVelocity()).expand(1.0d);
        Optional<GeoMultipartHitResult> multipartHit = GeoMultipartServerHitHelper.findWorldHit(
                world,
                self,
                from,
                to,
                searchBox,
                this::canMultipartProjectileHit,
                vanillaDistanceSquared,
                0.0d,
                multipartCollisionHalfExtents
        );
        if (multipartHit.isEmpty()) {
            return;
        }

        GeoMultipartProjectileHitHintStore.put(self, multipartHit.get().part().getOwner(), multipartHit.get().part().getTrackedBoneName(), world.getTime());
        cir.setReturnValue(new EntityHitResult(multipartHit.get().part().getOwner(), multipartHit.get().hitPos()));
    }

    @Unique
    private boolean canMultipartProjectileHit(Entity entity) {
        PersistentProjectileEntity self = (PersistentProjectileEntity) (Object) this;
        if (!entity.isAlive()) {
            return false;
        }

        if (entity == self) {
            return false;
        }

        Entity owner = self.getOwner();
        boolean leftOwner = ((ProjectileEntityAccessor) (ProjectileEntity) self).isLeftOwner();
        if (owner != null && !leftOwner && owner.isConnectedThroughVehicle(entity)) {
            return false;
        }

        if (this.piercedEntities != null && this.piercedEntities.contains(entity.getId())) {
            return false;
        }

        return !this.ignoredEntities.contains(entity.getId());
    }

    @Unique
    private static Vec3d multipartCollisionHalfExtents(Box box) {
        return new Vec3d(
                (box.maxX - box.minX) * 0.5d,
                (box.maxY - box.minY) * 0.5d,
                (box.maxZ - box.minZ) * 0.5d
        );
    }
}
