package dev.elifian.chaoslib.mixin.multipart.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.elifian.chaoslib.multipart.hook.GeoMultipartClientHooks;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the F3+B hitbox of a multipart owner out of the debug renderer when the owner asks for it; its
 * parts draw their own boxes.
 */
@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
    @Inject(method = "renderHitbox", at = @At("HEAD"), cancellable = true)
    private static void skipVanillaRootDebugHitbox(
            PoseStack matrices,
            VertexConsumer vertices,
            Entity entity,
            float tickDelta,
//#if MC >= 1.21.1
            float red,
            float green,
            float blue,
//#endif
            CallbackInfo ci
    ) {
        if (GeoMultipartClientHooks.shouldHideRootDebugHitbox(entity)) {
            ci.cancel();
        }
    }

    @WrapOperation(
            method = "renderHitbox",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getBoundingBox()Lnet/minecraft/world/phys/AABB;")
    )
    private static AABB optionallyHideRootDebugHitbox(Entity entity, Operation<AABB> original) {
        return GeoMultipartClientHooks.resolveRootDebugHitbox(entity, original.call(entity));
    }
}
