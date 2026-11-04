package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * A block entity drawn as one draw per texture, all sharing one run of bone poses the CPU writes per frame: models
 * another mod poses at render time, such as Entity Model Features animations. Bone i of every layer takes pose i.
 *
 * @param yawDegrees turn of the instance about the block centre, 0-360, applied after the poses
 */
@ClientOnly
public record ChaosPosedDraw<B extends BlockEntity>(List<Layer> layers, float boundingRadius, float yawDegrees, Rig<B> rig) {
    /** One texture's share of the model: every bone, with cubes only where the part draws with this texture. */
    public record Layer(BakedGeoModel model, ResourceLocation modelId, ResourceLocation texture, @Nullable ChaosShaderEffect effect) {
    }

    /** Poses the bones of every block entity drawn with one baked model; render thread. */
    public interface Rig<B extends BlockEntity> {
        int boneCount();

        /** Whether the pose changes with time while the inputs rest, so every visible frame poses it again. */
        boolean animated();

        /** Whether the model picks its variant by rules, which a block entity at rest asks again every tick. */
        boolean varies();

        /** Whether the block entity now takes another model variant, asked at rest; cheap on ticks the rules are not due. */
        boolean variantChanged(B blockEntity);

        /**
         * Writes every bone's pose for the frame, part space to the block centre before the instance yaw; a hidden part
         * gets a zero matrix. False when the block entity now needs another draw, such as a new model variant.
         */
        boolean pose(B blockEntity, float partialTick, Matrix4f[] bones);
    }
}
