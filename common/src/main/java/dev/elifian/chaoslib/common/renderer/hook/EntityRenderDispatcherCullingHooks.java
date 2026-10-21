package dev.elifian.chaoslib.common.renderer.hook;

//#if MC < 26.3
import dev.elifian.chaoslib.common.api.animatable.GeoLivingEntity;
import dev.elifian.chaoslib.common.compat.shaderpack.ChaosShaderPackRendering;
import dev.elifian.chaoslib.common.mixin.render.world.WorldRendererAccessor;
//#endif
import dev.elifian.chaoslib.common.multipart.hook.GeoMultipartClientHooks;
import dev.elifian.chaoslib.common.platform.ClientOnly;
//#if MC < 26.3
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
//#endif
import net.minecraft.world.entity.Entity;
//#if MC < 26.3
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
//#endif

@ClientOnly
public final class EntityRenderDispatcherCullingHooks {
//#if MC < 26.3
    private static final int NO_ENTITY = Integer.MIN_VALUE;
    private static int frustumCheckedEntityId = NO_ENTITY;
//#endif

    private EntityRenderDispatcherCullingHooks() {
    }

    public static boolean shouldForceRender(Entity entity, double x, double y, double z, boolean vanillaResult) {
//#if MC < 26.3
        frustumCheckedEntityId = entity.getId();
//#endif
        return !vanillaResult && GeoMultipartClientHooks.shouldForceRender(entity, x, y, z);
    }

//#if MC < 26.3
    public static boolean shouldCull(EntityRenderDispatcher dispatcher, Entity entity) {
        if (entity.getId() == frustumCheckedEntityId) {
            frustumCheckedEntityId = NO_ENTITY;
            return false;
        }
        if (!(entity instanceof LivingEntity) || !(entity instanceof GeoLivingEntity) || ChaosShaderPackRendering.isRenderingShadow()) {
            return false;
        }

        WorldRendererAccessor worldRenderer = (WorldRendererAccessor) Minecraft.getInstance().levelRenderer;
        Frustum frustum = worldRenderer.getFrustum();
        if (frustum == null) return false;

        Vec3 cameraPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        boolean isVisible = dispatcher.shouldRender(entity, frustum, cameraPos.x, cameraPos.y, cameraPos.z);
        frustumCheckedEntityId = NO_ENTITY;
        return !isVisible;
    }
//#endif
}
