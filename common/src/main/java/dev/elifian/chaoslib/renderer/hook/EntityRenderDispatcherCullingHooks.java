package dev.elifian.chaoslib.renderer.hook;

import dev.elifian.chaoslib.api.animatable.GeoLivingEntity;
import dev.elifian.chaoslib.compat.iris.IrisCompatInternal;
import dev.elifian.chaoslib.mixin.render.client.WorldRendererAccessor;
import dev.elifian.chaoslib.multipart.hook.GeoMultipartClientHooks;
import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Entry points used by the entity render dispatcher culling mixin, so every injection stays a single call. */
@ClientOnly
public final class EntityRenderDispatcherCullingHooks {
    private EntityRenderDispatcherCullingHooks() {
    }

    /** @return whether the entity must render even though the vanilla frustum test rejected it */
    public static boolean shouldForceRender(Entity entity, double x, double y, double z, boolean vanillaResult) {
        return !vanillaResult && GeoMultipartClientHooks.shouldForceRender(entity, x, y, z);
    }

    /** @return whether the vanilla entity render call must be cancelled */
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
