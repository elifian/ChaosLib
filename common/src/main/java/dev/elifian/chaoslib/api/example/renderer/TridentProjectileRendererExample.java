package dev.elifian.chaoslib.api.example.renderer;

import dev.elifian.chaoslib.api.example.entity.TridentProjectileExample;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.elifian.chaoslib.platform.ClientOnly;
import dev.elifian.chaoslib.util.IdentifierUtil;
import net.minecraft.client.model.TridentModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.mojang.math.Axis;

/** Draws the example trident with vanilla's own thrown-trident model. */
@ClientOnly
public class TridentProjectileRendererExample extends EntityRenderer<TridentProjectileExample> {
    private static final ResourceLocation TEXTURE = IdentifierUtil.id("minecraft", "textures/entity/trident.png");

    private final TridentModel model;

    public TridentProjectileRendererExample(EntityRendererProvider.Context context) {
        super(context);
        this.model = new TridentModel(context.bakeLayer(ModelLayers.TRIDENT));
    }

    @Override
    public void render(
            TridentProjectileExample entity,
            float yaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light
    ) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTick, entity.yRotO, entity.getYRot()) - 90.0f));
        poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTick, entity.xRotO, entity.getXRot()) + 90.0f));
        poseStack.mulPose(Axis.YP.rotationDegrees(entity.getFlightRoll(partialTick)));

        ItemStack stack = new ItemStack(Items.TRIDENT);
        VertexConsumer vertices = ItemRenderer.getFoilBufferDirect(
                buffers,
                this.model.renderType(TEXTURE),
                false,
                stack.hasFoil()
        );
//#if MC >= 1.21.1
        this.model.renderToBuffer(poseStack, vertices, light, OverlayTexture.NO_OVERLAY);
//#else
        //$$ this.model.renderToBuffer(poseStack, vertices, light, OverlayTexture.NO_OVERLAY, 1.0f, 1.0f, 1.0f, 1.0f);
//#endif

        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(TridentProjectileExample entity) {
        return TEXTURE;
    }
}
