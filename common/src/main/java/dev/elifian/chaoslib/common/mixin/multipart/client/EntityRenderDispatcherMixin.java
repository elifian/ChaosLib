//#file-if MC < 26.3
package dev.elifian.chaoslib.common.mixin.multipart.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.elifian.chaoslib.common.multipart.hook.GeoMultipartClientHooks;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
    @Inject(method = "renderHitbox", at = @At("HEAD"), cancellable = true)
//#if MC >= 1.21.1
    //$$ private static void skipVanillaRootDebugHitbox(PoseStack matrices, VertexConsumer vertices, Entity entity, float tickDelta, float red, float green, float blue, CallbackInfo ci) {
//#else
    private static void skipVanillaRootDebugHitbox(PoseStack matrices, VertexConsumer vertices, Entity entity, float tickDelta, CallbackInfo ci) {
//#endif
        if (GeoMultipartClientHooks.shouldHideRootDebugHitbox(entity)) ci.cancel();
    }

    @WrapOperation(method = "renderHitbox", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getBoundingBox()Lnet/minecraft/world/phys/AABB;"))
    private static AABB optionallyHideRootDebugHitbox(Entity entity, Operation<AABB> original) {
        return GeoMultipartClientHooks.resolveRootDebugHitbox(entity, original.call(entity));
    }
}
