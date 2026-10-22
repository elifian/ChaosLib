//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.mixin.multipart.client;

import dev.elifian.chaoslib.common.client.block.ChaosRetainedBlockZoneDebugRenderer;
import dev.elifian.chaoslib.common.client.multipart.GeoMultipartDebugRenderer;
import dev.elifian.chaoslib.common.multipart.hook.GeoMultipartClientHooks;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.EntityHitboxDebugRenderer;
import net.minecraft.util.debug.DebugValueAccess;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityHitboxDebugRenderer.class)
abstract class EntityHitboxDebugRendererMixin {
    @Inject(method = "showHitboxes", at = @At("HEAD"), cancellable = true)
    private void skipVanillaRootDebugHitbox(Entity entity, float partialTicks, boolean isServerEntity, CallbackInfo ci) {
        if (GeoMultipartClientHooks.shouldHideRootDebugHitbox(entity)) ci.cancel();
    }

    @Inject(method = "emitGizmos", at = @At("TAIL"))
    private void emitMultipartHitboxGizmos(double camX, double camY, double camZ, DebugValueAccess debugValues, Frustum frustum, float partialTicks, CallbackInfo ci) {
        GeoMultipartDebugRenderer.emitGizmos(new Vec3(camX, camY, camZ), frustum, partialTicks);
        ChaosRetainedBlockZoneDebugRenderer.emitGizmos();
    }
}
