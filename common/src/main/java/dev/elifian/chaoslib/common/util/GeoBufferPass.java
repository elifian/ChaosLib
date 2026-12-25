package dev.elifian.chaoslib.common.util;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh.UvRegion;
import dev.elifian.chaoslib.common.gpu.render.ChaosGpuGeoRenderer;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
//#if MC >= 26.3
//$$ import net.minecraft.client.renderer.rendertype.RenderTypes;
//#else
import com.mojang.blaze3d.vertex.VertexConsumer;
//#endif

/**
 * Draws a posed Geo model as one render pass through the normal buffers, where the dynamic GPU path cannot: under a shader
 * pack (its programs replace the host shader and cannot fetch bones or instances), without GPU skinning, and for item forms
 * on 26.3. The draws then take the pack's entity programs, its shadow pass and the vanilla lighting like any entity.
 */
@ClientOnly
public final class GeoBufferPass {
    private GeoBufferPass() {
    }

    /**
     * Draws the base layer and, when an emissive texture glows, its emissive bones full bright on top, blended by the
     * emissive strength as the GPU path mixes them; a null bone set means every bone, an empty emissive set means none.
     * A pass of some bones with an animated texture maps their UV bounds to the whole frame, as the GPU mesh does. Bone
     * lights are indexed in depth-first bone order ({@link ChaosGpuGeoMesh#getIndexedBones}); null lights every bone with
     * packedLight.
     */
    public static void render(MultiBufferSource bufferSource, PoseStack poseStack, BakedGeoModel model, RenderType renderType, ResourceLocation texture, @Nullable ResourceLocation emissiveTexture, float emissiveStrength, @Nullable Set<String> emissiveBones, @Nullable Set<String> includedBones, int packedLight, @Nullable int[] boneLights, int packedOverlay, float red, float green, float blue, float alpha) {
        UvRegion uvRegion = ChaosGpuGeoRenderer.shouldNormalizeAnimatedTextureUv(texture, includedBones) ? ChaosGpuGeoMesh.uvRegion(model, includedBones) : null;
        submit(bufferSource, poseStack, renderType, model, includedBones, uvRegion, packedLight, boneLights, packedOverlay, packTint(red, green, blue, alpha));
        if (emissiveTexture == null || emissiveStrength <= 0.0f) return;

        Set<String> glowBones = emissiveBones;
        if (glowBones == null) {
            glowBones = includedBones;
        } else if (includedBones != null) {
            glowBones = new HashSet<>(glowBones);
            glowBones.retainAll(includedBones);
        }
        if (glowBones != null && glowBones.isEmpty()) return;
        submit(bufferSource, poseStack, emissiveRenderType(emissiveTexture), model, glowBones, uvRegion, LightTexture.FULL_BRIGHT, null, packedOverlay, packTint(red, green, blue, alpha * Math.min(emissiveStrength, 1.0f)));
    }

    /** Draws every bone of the posed model with one packed RGBA tint. */
    public static void renderModel(MultiBufferSource bufferSource, PoseStack poseStack, BakedGeoModel model, RenderType renderType, int packedLight, int packedOverlay, int tint) {
        submit(bufferSource, poseStack, renderType, model, null, null, packedLight, null, packedOverlay, tint);
    }

    private static int packTint(float red, float green, float blue, float alpha) {
        return (Math.round(Mth.clamp(red, 0.0f, 1.0f) * 255.0f) << 24) | (Math.round(Mth.clamp(green, 0.0f, 1.0f) * 255.0f) << 16) | (Math.round(Mth.clamp(blue, 0.0f, 1.0f) * 255.0f) << 8) | Math.round(Mth.clamp(alpha, 0.0f, 1.0f) * 255.0f);
    }

//#if MC >= 26.3
    //$$ private static RenderType emissiveRenderType(ResourceLocation texture) {
        //$$ return RenderTypes.entityTranslucentEmissive(texture);
    //$$ }
//$$
    //$$ private static void submit(MultiBufferSource bufferSource, PoseStack poseStack, RenderType renderType, BakedGeoModel model, @Nullable Set<String> bones, @Nullable UvRegion uvRegion, int packedLight, @Nullable int[] boneLights, int packedOverlay, int tint) {
        //$$ GeoSubmitRenderer.submitModel(bufferSource, poseStack, renderType, model, bones, uvRegion, packedLight, boneLights, packedOverlay, tint);
    //$$ }
//#else
    private static RenderType emissiveRenderType(ResourceLocation texture) {
        return RenderType.entityTranslucentEmissive(texture);
    }

    private static void submit(MultiBufferSource bufferSource, PoseStack poseStack, RenderType renderType, BakedGeoModel model, @Nullable Set<String> bones, @Nullable UvRegion uvRegion, int packedLight, @Nullable int[] boneLights, int packedOverlay, int tint) {
        VertexConsumer buffer = bufferSource.getBuffer(renderType);
        if (bones == null && uvRegion == null && boneLights == null) {
            GeoImmediateRenderer.renderModel(model, poseStack, buffer, packedLight, packedOverlay, tint);
            return;
        }
        GeoImmediateRenderer.forEachBone(model, poseStack, (index, bone, bonePose) -> {
            if (bones == null || bones.contains(bone.getName())) GeoImmediateRenderer.renderCubes(bonePose, bone, buffer, uvRegion, boneLights == null ? packedLight : boneLights[index], packedOverlay, tint);
        });
    }
//#endif
}
