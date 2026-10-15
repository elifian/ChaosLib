package dev.elifian.chaoslib.common.mixin.render.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.renderer.hook.EntityRenderDispatcherCullingHooks;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherCullingMixin {
    @Inject(method = "shouldRender", at = @At("RETURN"), cancellable = true)
    private void keepMultipartHitboxPosesFresh(
            Entity entity,
            Frustum frustum,
            double x,
            double y,
            double z,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (EntityRenderDispatcherCullingHooks.shouldForceRender(entity, x, y, z, cir.getReturnValueZ())) {
            cir.setReturnValue(true);
        }
    }

    @Inject(
            method = "render(Lnet/minecraft/world/entity/Entity;DDDFFLcom/mojang/blaze3d/vertex/PoseStack;Lnet" +
                    "/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void cullGeoLivingEntities(
            Entity entity,
            double x,
            double y,
            double z,
            float yaw,
            float tickDelta,
            PoseStack matrices,
            MultiBufferSource vertexConsumers,
            int light,
            CallbackInfo info
    ) {
        if (EntityRenderDispatcherCullingHooks.shouldCull((EntityRenderDispatcher) (Object) this, entity)) {
            info.cancel();
        }
    }
}
