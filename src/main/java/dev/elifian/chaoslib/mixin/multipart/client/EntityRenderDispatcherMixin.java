package dev.elifian.chaoslib.mixin.multipart.client;

import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.entity.PartEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
    @Inject(method = "renderHitbox", at = @At("HEAD"), cancellable = true)
    private static void skipVanillaRootDebugHitbox(
            PoseStack matrices,
            VertexConsumer vertices,
            Entity entity,
            float tickDelta,
            float red,
            float green,
            float blue,
            CallbackInfo ci
    ) {
        if (entity instanceof GeoMultipartEntity multipart && !multipart.shouldRenderRootDebugHitbox() && !entity.isPickable()) {
            ci.cancel();
        }
    }

    @WrapOperation(
            method = "renderHitbox",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getParts()[Lnet/neoforged/neoforge/entity/PartEntity;")
    )
    private static PartEntity<?>[] skipVanillaMultipartDebug(Entity entity, Operation<PartEntity<?>[]> original) {
        if (entity instanceof GeoMultipartEntity) {
            return new PartEntity[0];
        }
        return original.call(entity);
    }

    @WrapOperation(
            method = "renderHitbox",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getBoundingBox()Lnet/minecraft/world/phys/AABB;")
    )
    private static AABB optionallyHideRootDebugHitbox(Entity entity, Operation<AABB> original) {
        if (entity instanceof GeoMultipartEntity multipart && !multipart.shouldRenderRootDebugHitbox() && !entity.isPickable()) {
            return new AABB(entity.getX(), entity.getY(), entity.getZ(), entity.getX(), entity.getY(), entity.getZ());
        }
        return original.call(entity);
    }
}
