package dev.elifian.chaoslib.mixin.render.client;

import dev.elifian.chaoslib.api.animatable.GeoLivingEntity;
import dev.elifian.chaoslib.compat.oculus.OculusCompat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherCullingMixin {
    @Shadow
    public abstract boolean shouldRender(Entity entity, Frustum frustum, double x, double y, double z);

    @Inject(
            method = "render(Lnet/minecraft/entity/Entity;DDDFFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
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
            MatrixStack matrices,
            VertexConsumerProvider vertexConsumers,
            int light,
            CallbackInfo info
    ) {
        if (!(entity instanceof LivingEntity) || !(entity instanceof GeoLivingEntity)) {
            return;
        }

        if (OculusCompat.isShadowPassActive()) {
            return;
        }

        WorldRendererAccessor worldRenderer = (WorldRendererAccessor) MinecraftClient.getInstance().worldRenderer;
        Frustum frustum = worldRenderer.getFrustum();
        if (frustum == null) {
            return;
        }

        Vec3d cameraPos = MinecraftClient.getInstance().gameRenderer.getCamera().getPos();
        if (!shouldRender(entity, frustum, cameraPos.x, cameraPos.y, cameraPos.z)) {
            info.cancel();
        }
    }
}
