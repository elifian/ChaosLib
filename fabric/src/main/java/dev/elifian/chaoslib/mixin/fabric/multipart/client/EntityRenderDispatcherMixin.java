package dev.elifian.chaoslib.mixin.fabric.multipart.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fabric counterpart of the NeoForge hitbox mixin. Vanilla has no {@code Entity.getParts()}, so the
 * part-array wrap that NeoForge needs has no equivalent here.
 */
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
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getBoundingBox()Lnet/minecraft/world/phys/AABB;")
    )
    private static AABB optionallyHideRootDebugHitbox(Entity entity, Operation<AABB> original) {
        if (entity instanceof GeoMultipartEntity multipart && !multipart.shouldRenderRootDebugHitbox() && !entity.isPickable()) {
            return new AABB(entity.getX(), entity.getY(), entity.getZ(), entity.getX(), entity.getY(), entity.getZ());
        }
        return original.call(entity);
    }
}
