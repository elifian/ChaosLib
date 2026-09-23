package dev.elifian.chaoslib.engine.entity;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.elifian.chaoslib.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.engine.ChaosEngineGl;
import dev.elifian.chaoslib.platform.ClientOnly;
import dev.elifian.chaoslib.util.GeoImmediateRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL20;
import org.lwjgl.system.MemoryStack;

import java.nio.FloatBuffer;
import java.util.Map;
import java.util.WeakHashMap;

//#if MC >= 1.21.1
import com.mojang.blaze3d.vertex.MeshData;
//#endif

/**
 * Draws one posed retained model through a shader pack program that has a {@link ChaosShaderEffect} woven
 * in (see {@code ChaosShaderPackEffectInjector}). The model is built in its own model space and the
 * entity's placement goes in as a uniform, so the effect's vertex hook sees the same coordinates as in the
 * engine's program. Each call is its own draw, since the effect parameters are per-entity uniforms; this
 * is the shader-pack path, which is already one draw per entity. When the effect reads {@code bone} (the
 * pack program keeps the {@code chaos_EffectBone} uniform), the model is drawn one bone at a time instead.
 */
@ClientOnly
final class ChaosShaderPackEffectDraw {
    private static final Map<ShaderInstance, Locations> LOCATIONS = new WeakHashMap<>();
    /** Texture unit the effect mask is bound to; clear of the units vanilla entity programs sample. */
    private static final int MASK_UNIT = 6;

    private ChaosShaderPackEffectDraw() {
    }

    static void draw(
            ShaderInstance shader,
            RenderType renderType,
            BakedGeoModel model,
            Matrix4f modelMatrix,
            Matrix3f worldNormalMatrix,
            ChaosShaderEffect.Applied applied,
            float time,
            int packedLight,
            int overlay,
            int tint
    ) {
        renderType.setupRenderState();
        RenderSystem.setShader(() -> shader);
        Locations locations = LOCATIONS.computeIfAbsent(shader, Locations::new);
        ChaosEngineGl.useProgram(shader.getId());
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer matrix = stack.mallocFloat(16);
            GL20.glUniformMatrix4fv(locations.modelMatrix, false, modelMatrix.get(matrix));
            GL20.glUniformMatrix3fv(locations.normalMatrix, false, worldNormalMatrix.get(matrix));
        }
        GL20.glUniform4f(locations.params, applied.x(), applied.y(), applied.z(), applied.w());
        GL20.glUniform1f(locations.time, time);
        ResourceLocation mask = applied.effect().maskTexture();
        ChaosEngineGl.uniformInt(locations.hasMask, mask != null ? 1 : 0);
        if (mask != null) {
            ChaosEngineGl.activateTextureUnit(MASK_UNIT);
            ChaosEngineGl.bindTexture2D(Minecraft.getInstance().getTextureManager().getTexture(mask).getId());
            ChaosEngineGl.activateTextureUnit(0);
            ChaosEngineGl.uniformInt(locations.mask, MASK_UNIT);
        }

        PoseStack modelSpace = new PoseStack();
        if (locations.bone < 0) {
            BufferBuilder builder = begin();
            GeoImmediateRenderer.renderModel(model, modelSpace, builder, packedLight, overlay, tint);
            upload(builder);
        } else {
            GeoImmediateRenderer.forEachBone(model, modelSpace, (index, bone, pose) -> {
                if (bone.getCubes().isEmpty()) {
                    return;
                }
                BufferBuilder builder = begin();
                GeoImmediateRenderer.renderCubes(pose, bone, builder, packedLight, overlay, tint);
                // drawWithShader re-applies the shader's own uniforms, not ours, so this survives it.
                ChaosEngineGl.useProgram(shader.getId());
                ChaosEngineGl.uniformInt(locations.bone, index);
                upload(builder);
            });
        }
        renderType.clearRenderState();
    }

    private static BufferBuilder begin() {
//#if MC >= 1.21.1
        return Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
//#else
        //$$ BufferBuilder builder = Tesselator.getInstance().getBuilder();
        //$$ builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        //$$ return builder;
//#endif
    }

    private static void upload(BufferBuilder builder) {
//#if MC >= 1.21.1
        MeshData mesh = builder.build();
        if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
        }
//#else
        //$$ BufferUploader.drawWithShader(builder.end());
//#endif
    }

    private record Locations(
            int modelMatrix, int normalMatrix, int params, int time, int bone, int mask, int hasMask) {
        Locations(ShaderInstance shader) {
            this(ChaosEngineGl.uniformLocation(shader.getId(), "chaos_EffectModelMat"),
                    ChaosEngineGl.uniformLocation(shader.getId(), "chaos_EffectNormalMat"),
                    ChaosEngineGl.uniformLocation(shader.getId(), "chaos_EffectParams"),
                    ChaosEngineGl.uniformLocation(shader.getId(), "chaos_EffectTime"),
                    ChaosEngineGl.uniformLocation(shader.getId(), "chaos_EffectBone"),
                    ChaosEngineGl.uniformLocation(shader.getId(), "chaos_EffectMask"),
                    ChaosEngineGl.uniformLocation(shader.getId(), "chaos_EffectHasMask"));
        }
    }
}
