package dev.elifian.chaoslib.common.engine.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

@ClientOnly
public abstract class ChaosRetainedEntityRenderer<E extends Entity, S> extends ChaosRetainedRenderer<E, S> {
    public static final int VANILLA_DAMAGE_TINT = 0x4DFF0000;
    public static final float VANILLA_DEATH_ROTATION = 90.0f;

    public int damageTint(E entity) {
        return VANILLA_DAMAGE_TINT;
    }

    public float deathRotation(E entity) {
        return VANILLA_DEATH_ROTATION;
    }

    public int opacity(E entity) {
        return 100;
    }

    public ChaosShaderEffect.@Nullable Applied shaderEffect(E entity) {
        return null;
    }

    public boolean hasImmediateAdditions(E entity) {
        return false;
    }

    public void renderImmediateAdditions(
            E entity,
            S state,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
    }

    public final void renderAdditions(
            E entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        if (hasImmediateAdditions(entity)) {
            S state = definition().state().apply(entity);
            renderImmediateAdditions(entity, state, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        }
    }
}
