package dev.elifian.chaoslib.common.renderer.hook;

import dev.elifian.chaoslib.common.api.animatable.GeoLivingEntity;
import dev.elifian.chaoslib.common.compat.iris.IrisCompatInternal;
import dev.elifian.chaoslib.common.mixin.render.client.WorldRendererAccessor;
import dev.elifian.chaoslib.common.multipart.hook.GeoMultipartClientHooks;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

@ClientOnly
public final class EntityRenderDispatcherCullingHooks {
    private EntityRenderDispatcherCullingHooks() {
    }

    public static boolean shouldForceRender(Entity entity, double x, double y, double z, boolean vanillaResult) {
        return !vanillaResult && GeoMultipartClientHooks.shouldForceRender(entity, x, y, z);
    }

    public static boolean shouldCull(EntityRenderDispatcher dispatcher, Entity entity) {
        if (!(entity instanceof LivingEntity) || !(entity instanceof GeoLivingEntity)) {
            return false;
        }

        if (IrisCompatInternal.isShadowPassActive()) {
            return false;
        }

        WorldRendererAccessor worldRenderer = (WorldRendererAccessor) Minecraft.getInstance().levelRenderer;
        Frustum frustum = worldRenderer.getFrustum();
        if (frustum == null) {
            return false;
        }

        Vec3 cameraPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        return !dispatcher.shouldRender(entity, frustum, cameraPos.x, cameraPos.y, cameraPos.z);
    }
}
