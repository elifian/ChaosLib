package dev.elifian.chaoslib.common.engine.block.vanilla;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.block.ChaosEntityModelGeometry;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.compat.emf.EmfCompat;
import dev.elifian.chaoslib.common.engine.block.ChaosPosedDraw;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTakeover.ModelSource;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTextures.Look;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.ShulkerBoxRenderer;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import org.jetbrains.annotations.Nullable;
//#if MC < 26.3
import dev.elifian.chaoslib.common.mixin.render.block.ShulkerBoxRendererAccessor;
import net.minecraft.client.model.ShulkerModel;
//#endif

/**
 * Shulker boxes of every colour on the vanilla shulker model, one baked model per sprite and facing in the shulker atlas.
 * The lid turns and rises on the GPU by the SHULKER_LID effect from a (previous, current) progress pair; a block event
 * wakes the box. Render thread only.
 */
@ClientOnly
final class ChaosShulkerBoxVisual extends ChaosVanillaVisual<ShulkerBoxBlockEntity, ChaosShulkerBoxVisual.Variant> {
    private static final ChaosShaderEffect SHULKER_LID = ChaosShaderEffect.builder(ChaosLib.id("shulker_lid")).vertex(ChaosShaderEffect.glsl(ChaosLib.id("shaders/internal/engine/shulker_lid.glsl"))).build();
    // Lid fully open: risen half a block and turned, corner (0.5, 1, 0.5) from the block centre along any facing.
    private static final float BOUNDING_RADIUS = 1.23f;
    private static final List<String> PARTS = List.of("base", "lid");

    record Variant(Material material, @Nullable Look look, Direction facing) {
    }

    ChaosShulkerBoxVisual() {
        super(ShulkerBoxRenderer.class);
    }

    @Override
    ModelSource bakesFrom() {
        return this.boxSource();
    }

    @Override
    ResourceLocation texture(ShulkerBoxBlockEntity box) {
        return textureFile(sprite(box.getColor()));
    }

    @Override
    public Draw draw(ShulkerBoxBlockEntity box) {
        Direction facing = box.getBlockState().getValue(ShulkerBoxBlock.FACING);
        Material sprite = sprite(box.getColor());
        return this.model(new Variant(sprite, this.look(box, textureFile(sprite)), facing)).draw(SHULKER_LID, BOUNDING_RADIUS, facing.get3DDataValue(), 0.0f);
    }

    @Override
    public @Nullable ChaosPosedDraw<ShulkerBoxBlockEntity> posedDraw(ShulkerBoxBlockEntity box) {
        Material sprite = sprite(box.getColor());
        return this.posed(box, new Variant(sprite, this.look(box, textureFile(sprite)), box.getBlockState().getValue(ShulkerBoxBlock.FACING)), 0.0f, BOUNDING_RADIUS);
    }

    // ShulkerBoxRenderer.render: the lid rises half a block and turns 270 degrees with the progress.
    @Override
    void setInputs(ShulkerBoxBlockEntity box, List<ModelPart> parts, float partialTick) {
        float progress = box.getProgress(partialTick);
        ModelPart lid = this.shulkerLid();
        lid.setPos(0.0f, 24.0f - progress * 0.5f * 16.0f, 0.0f);
        lid.yRot = 270.0f * progress * Mth.DEG_TO_RAD;
    }

    // An open box shows the inside of its base and lid, which vanilla draws without culling.
    @Override
    Rendered rendered(Variant variant) {
        PoseStack modelToDraw = new PoseStack();
        modelPose(modelToDraw, variant.facing());
        return new Rendered(this.shulkerParts(), modelToDraw.last().pose(), variant.material(), variant.look(), true);
    }

    @Override
    public int channelCount() {
        return 2;
    }

    @Override
    public boolean moving(ShulkerBoxBlockEntity box) {
        return box.getProgress(0.0f) != box.getProgress(1.0f);
    }

    @Override
    public void writeChannels(ShulkerBoxBlockEntity box, float[] channels) {
        channels[0] = box.getProgress(0.0f);
        channels[1] = box.getProgress(1.0f);
    }

    @Override
    Model bake(Variant variant) {
        ModelPart root = this.boxRoot();
        // The closed pose ShulkerBoxRenderer sets before drawing; shulker_lid.glsl moves the lid from here.
        ModelPart lid = root.getChild("lid");
        lid.setPos(0.0f, 24.0f, 0.0f);
        lid.yRot = 0.0f;
        PoseStack modelToDraw = new PoseStack();
        modelPose(modelToDraw, variant.facing());
        // An open box shows the inside of its base and lid, which vanilla draws without culling.
        return bakeDoubleSided(root, variant.material(), variant.look(), modelToDraw, "lid", null);
    }

    /** ShulkerBoxRenderer's transform after its move to the block centre. */
    static void modelPose(PoseStack pose, Direction facing) {
        pose.scale(0.9995f, 0.9995f, 0.9995f);
        //#if MC >= 26.3
        //$$ pose.rotate(facing.getRotation());
        //#else
        pose.mulPose(facing.getRotation());
        //#endif
        pose.scale(1.0f, -1.0f, -1.0f);
        pose.translate(0.0f, -1.0f, 0.0f);
    }

    //#if MC >= 26.3
    //$$ static Material sprite(@Nullable DyeColor color) {
        //$$ return color == null ? Sheets.DEFAULT_SHULKER_TEXTURE_LOCATION : Sheets.getShulkerBoxSprite(color);
    //$$ }
//$$
    //$$ private static ModelLayerLocation layer() {
        //$$ return ModelLayers.SHULKER_BOX;
    //$$ }
    //#else
    static Material sprite(@Nullable DyeColor color) {
        return color == null ? Sheets.DEFAULT_SHULKER_TEXTURE_LOCATION : Sheets.SHULKER_TEXTURE_LOCATION.get(color.getId());
    }
    //#endif

    //#if MC < 26.3
    private ModelPart shulkerLid() {
        return ((ShulkerBoxRendererAccessor) this.renderer()).chaoslib$model().getLid();
    }

    // ShulkerModel.parts: base, lid; the head is the mob's.
    private List<ModelPart> shulkerParts() {
        ShulkerModel<?> model = ((ShulkerBoxRendererAccessor) this.renderer()).chaoslib$model();
        List<ModelPart> parts = new ArrayList<>();
        model.parts().forEach(parts::add);
        return List.copyOf(parts);
    }

    // The box renderer holds the shulker mob's layer, which EMF replaces under the box's own model name only while the
    // renderer builds it; a bake of the layer here gets the mob's model, so the renderer's parts answer instead.
    private ModelSource boxSource() {
        return partSource(this.shulkerLid());
    }

    // The renderer's own parts, for the same reason.
    private ModelPart boxRoot() {
        List<ModelPart> parts = this.shulkerParts();
        Map<String, ModelPart> children = new LinkedHashMap<>();
        for (int i = 0; i < PARTS.size(); i++) children.put(PARTS.get(i), parts.get(i));
        return new ModelPart(List.of(), children);
    }
    //#else
    //$$ private ModelPart shulkerLid() {
        //$$ return this.posedRoot(layer()).getChild("lid");
    //$$ }
//$$
    //$$ private List<ModelPart> shulkerParts() {
        //$$ ModelPart root = this.posedRoot(layer());
        //$$ return List.of(root.getChild("base"), root.getChild("lid"));
    //$$ }
//$$
    //$$ private ModelSource boxSource() {
        //$$ return layerSource(layer(), PARTS);
    //$$ }
//$$
    //$$ private ModelPart boxRoot() {
        //$$ return children(vanillaLayer(layer()), PARTS);
    //$$ }
    //#endif
}
