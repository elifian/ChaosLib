//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.block.vanilla;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.elifian.chaoslib.common.engine.block.ChaosPosedDraw;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTakeover.ModelSource;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTextures.Look;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.List;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BedRenderer;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.entity.BedBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import org.jetbrains.annotations.Nullable;
import dev.elifian.chaoslib.common.mixin.render.block.BedRendererAccessor;

/**
 * Beds of every colour on the vanilla head and foot models, one baked model per sprite and part in the bed atlas, turned
 * by the instance yaw. Static, so beds never enter the moving set. From 26.2 beds are block models and take no visual.
 * Render thread only.
 */
@ClientOnly
final class ChaosBedVisual extends ChaosVanillaVisual<BedBlockEntity, ChaosBedVisual.Variant> {
    // The legs reach the block floor: corner (0.5, -0.5, 0.5) from the block centre.
    private static final float BOUNDING_RADIUS = 0.87f;
    private static final List<String> PARTS = List.of("main", "left_leg", "right_leg");

    record Variant(Material material, @Nullable Look look, BedPart part) {
    }

    ChaosBedVisual() {
        super(BedRenderer.class);
    }

    @Override
    boolean solid() {
        return true;
    }

    @Override
    ModelSource bakesFrom() {
        return layerSource(ModelLayers.BED_HEAD, PARTS).and(layerSource(ModelLayers.BED_FOOT, PARTS));
    }

    @Override
    ResourceLocation texture(BedBlockEntity bed) {
        return textureFile(sprite(bed));
    }

    @Override
    public Draw draw(BedBlockEntity bed) {
        return this.model(this.variant(bed)).draw(null, BOUNDING_RADIUS, 0.0f, yawDegrees(bed.getBlockState().getValue(BedBlock.FACING)));
    }

    @Override
    public @Nullable ChaosPosedDraw<BedBlockEntity> posedDraw(BedBlockEntity bed) {
        return this.posed(bed, this.variant(bed), yawDegrees(bed.getBlockState().getValue(BedBlock.FACING)), BOUNDING_RADIUS);
    }

    private Variant variant(BedBlockEntity bed) {
        Material sprite = sprite(bed);
        return new Variant(sprite, this.look(bed, textureFile(sprite)), bed.getBlockState().getValue(BedBlock.PART));
    }

    /** Both halves light the whole bed, as vanilla's brightness combiner does while the other half is the same bed. */
    @Override
    public int light(BedBlockEntity bed, int packedLight) {
        BlockState state = bed.getBlockState();
        BlockPos other = bed.getBlockPos().relative(BedBlock.getConnectedDirection(state));
        BlockState otherState = bed.getLevel().getBlockState(other);
        if (!otherState.is(state.getBlock()) || otherState.getValue(BedBlock.PART) == state.getValue(BedBlock.PART)) return super.light(bed, packedLight);
        return combinedLight(packedLight, bed.getLevel(), other);
    }

    static Material sprite(BedBlockEntity bed) {
        return Sheets.BED_TEXTURES[bed.getColor().getId()];
    }

    @Override
    Model bake(Variant variant) {
        PoseStack modelToDraw = new PoseStack();
        modelPose(modelToDraw);
        return bake(vanillaLayer(layer(variant.part())), variant.material(), variant.look(), modelToDraw, null, null);
    }

    @Override
    Rendered rendered(Variant variant) {
        PoseStack modelToDraw = new PoseStack();
        modelPose(modelToDraw);
        return new Rendered(List.of(this.rendererPart(variant.part())), modelToDraw.last().pose(), variant.material(), variant.look(), false);
    }

    private static ModelLayerLocation layer(BedPart part) {
        return part == BedPart.HEAD ? ModelLayers.BED_HEAD : ModelLayers.BED_FOOT;
    }

    /**
     * BedRenderer's transform for a south-facing piece, moved to the block centre; its turn by 180 + toYRot about the
     * block's vertical centre line is the instance yaw of -toYRot after this.
     */
    static void modelPose(PoseStack pose) {
        pose.translate(-0.5f, -0.5f, -0.5f);
        pose.translate(0.0f, 0.5625f, 0.0f);
        pose.mulPose(Axis.XP.rotationDegrees(90.0f));
        pose.translate(0.5f, 0.5f, 0.5f);
        pose.mulPose(Axis.ZP.rotationDegrees(180.0f));
        pose.translate(-0.5f, -0.5f, -0.5f);
    }

    private ModelPart rendererPart(BedPart part) {
        BedRendererAccessor renderer = (BedRendererAccessor) this.renderer();
        return part == BedPart.HEAD ? renderer.chaoslib$headRoot() : renderer.chaoslib$footRoot();
    }
}
