package dev.elifian.chaoslib.common.mixin.multipart.server;

import dev.elifian.chaoslib.common.multipart.hook.GeoMultipartProjectileHooks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

@Mixin(ProjectileUtil.class)
abstract class ProjectileUtilMixin {
    @Inject(
            method = "getEntityHitResult(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lnet" +
                    "/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava" +
                    "/util/function/Predicate;)Lnet/minecraft/world/phys/EntityHitResult;",
            at = @At("RETURN"),
            cancellable = true
    )
    private static void appendMultipartEntityCollision(
            Level world,
            Entity entity,
            Vec3 from,
            Vec3 to,
            AABB searchBox,
            Predicate<Entity> predicate,
            CallbackInfoReturnable<EntityHitResult> cir
    ) {
        cir.setReturnValue(GeoMultipartProjectileHooks.mergeEntityHitResult(
                world, entity, from, to, searchBox, predicate, 0.0f, cir.getReturnValue()));
    }

    @Inject(
            method = "getEntityHitResult(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;Lnet" +
                    "/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava" +
                    "/util/function/Predicate;F)Lnet/minecraft/world/phys/EntityHitResult;",
            at = @At("RETURN"),
            cancellable = true
    )
    private static void appendMultipartEntityCollisionWithMargin(
            Level world,
            Entity entity,
            Vec3 from,
            Vec3 to,
            AABB searchBox,
            Predicate<Entity> predicate,
            float margin,
            CallbackInfoReturnable<EntityHitResult> cir
    ) {
        cir.setReturnValue(GeoMultipartProjectileHooks.mergeEntityHitResult(
                world, entity, from, to, searchBox, predicate, margin, cir.getReturnValue()));
    }
}
