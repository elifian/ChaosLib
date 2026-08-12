package dev.elifian.chaoslib.api.example.renderer;

import dev.elifian.chaoslib.api.example.entity.DragonMobExample;
import dev.elifian.chaoslib.api.example.model.DragonMobModelExample;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.elifian.chaoslib.api.renderer.GeoEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/**
 * Entity renderer for {@link DragonMobExample}.
 */
public final class DragonMobRendererExample extends GeoEntityRenderer<DragonMobExample> {
    public DragonMobRendererExample(EntityRendererProvider.Context context) {
        super(context, DragonMobModelExample.INSTANCE);
        this.shadowRadius = 1.2f;
    }

    @Override
    protected void rotateEntity(DragonMobExample entity, float entityYaw, float partialTick, PoseStack poseStack) {
        super.rotateEntity(entity, entityYaw, partialTick, poseStack);
        poseStack.mulPose(Axis.XP.rotationDegrees(entity.getRenderPitchDegrees(partialTick)));
    }
}
