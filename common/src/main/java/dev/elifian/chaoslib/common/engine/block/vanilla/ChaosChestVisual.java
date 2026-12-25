package dev.elifian.chaoslib.common.engine.block.vanilla;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.block.ChaosBlockEntityVisual;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.engine.block.ChaosPosedDraw;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTakeover.ModelSource;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTextures.Look;
import dev.elifian.chaoslib.common.mixin.render.block.ChestRendererAccessor;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.LidBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
//#if MC >= 26.3
//$$ import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
//$$ import net.minecraft.world.level.block.CopperChestBlock;
//$$ import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
//$$ import net.minecraft.world.level.block.entity.TrappedChestBlockEntity;
//#else
import java.util.Calendar;
//#endif

/**
 * Chest family on the vanilla chest model: one baked model per chest type and material, all in the chest atlas, so
 * every chest in view shares one texture run. The lid and lock turn on the GPU by the LID_HINGE effect from a
 * (previous, current) pair of eased lid angles; a chest is in the moving set only while its lid moves, and a block
 * event wakes it ({@link dev.elifian.chaoslib.common.renderer.hook.BlockEntityHooks#wakeVisual}). Render thread only.
 */
@ClientOnly
public final class ChaosChestVisual<B extends BlockEntity & LidBlockEntity> extends ChaosVanillaVisual<B, ChaosChestVisual.Variant> {
    // Rotates the bones params.y and params.z (lid, lock) about the vanilla chest hinge by channel pair 0.
    private static final ChaosShaderEffect LID_HINGE = ChaosShaderEffect.builder(ChaosLib.id("lid_hinge")).vertex(ChaosShaderEffect.glsl(ChaosLib.id("shaders/internal/engine/lid_hinge.glsl"))).build();
    // Half of a double chest with the lid fully open: corner (0.5, 15/16, -3/4) from the block centre.
    private static final float BOUNDING_RADIUS = 1.31f;
    private static final float HALF_PI = (float) (Math.PI / 2);
    private static final List<String> PARTS = List.of("bottom", "lid", "lock");
    private static boolean christmas = christmas();

    private final Function<B, Material> material;

    record Variant(ChestType type, Material material, @Nullable Look look) {
    }

    public ChaosChestVisual(Function<B, Material> material) {
        this(material, null);
    }

    private ChaosChestVisual(Function<B, Material> material, @Nullable Class<?> vanillaRenderer) {
        super(vanillaRenderer);
        this.material = material;
    }

    static <B extends BlockEntity & LidBlockEntity> void registerVanilla(BlockEntityType<B> type) {
        ChaosBlockEntityVisual.register(type, new ChaosChestVisual<B>(chest -> vanillaSprite(chest, chestType(chest.getBlockState()), christmas), ChestRenderer.class));
    }

    static void resetCalendar() {
        christmas = christmas();
    }

    // Chests, trapped and ender chests bake the same layers, and Entity Model Features tells them apart only by the
    // renderer that bakes them, so the renderer's parts answer.
    @Override
    ModelSource bakesFrom() {
        ModelSource source = ModelSource.LAYER;
        for (ChestType type : ChestType.values()) source = source.and(partSource(this.lid(this.rendererParts(type))));
        return source;
    }

    @Override
    ResourceLocation texture(B chest) {
        return textureFile(this.material.apply(chest));
    }

    @Override
    public Draw draw(B chest) {
        return this.model(this.variant(chest)).draw(LID_HINGE, BOUNDING_RADIUS, 0.0f, yawDegrees(chest.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    public @Nullable ChaosPosedDraw<B> posedDraw(B chest) {
        return this.posed(chest, this.variant(chest), yawDegrees(chest.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING)), BOUNDING_RADIUS);
    }

    private Variant variant(B chest) {
        Material sprite = this.material.apply(chest);
        return new Variant(chestType(chest.getBlockState()), sprite, this.look(chest, textureFile(sprite)));
    }

    // ChestRenderer.render: the lid and the lock take the eased lid angle.
    @Override
    void setInputs(B chest, List<ModelPart> parts, float partialTick) {
        float lidRotation = -lidAngle(openness(chest, neighbour(chest), partialTick));
        this.lid(parts).xRot = lidRotation;
        this.lock(parts).xRot = lidRotation;
    }

    @Override
    public int channelCount() {
        return 2;
    }

    @Override
    public boolean moving(B chest) {
        LidBlockEntity neighbour = neighbour(chest);
        return openness(chest, neighbour, 0.0f) != openness(chest, neighbour, 1.0f);
    }

    @Override
    public void writeChannels(B chest, float[] channels) {
        LidBlockEntity neighbour = neighbour(chest);
        channels[0] = lidAngle(openness(chest, neighbour, 0.0f));
        channels[1] = lidAngle(openness(chest, neighbour, 1.0f));
    }

    /** Both halves light a double chest, as vanilla's brightness combiner does. */
    @Override
    public int light(B chest, int packedLight) {
        if (!(neighbour(chest) instanceof BlockEntity other)) return super.light(chest, packedLight);
        return combinedLight(packedLight, chest.getLevel(), other.getBlockPos());
    }

    /** Lid openness of a chest and its other half, the larger of the two, as vanilla's openness combiner. */
    static float openness(LidBlockEntity chest, @Nullable LidBlockEntity neighbour, float partialTick) {
        float own = chest.getOpenNess(partialTick);
        return neighbour == null ? own : Math.max(own, neighbour.getOpenNess(partialTick));
    }

    /** Vanilla's lid angle in radians: openness eased by a cubic. */
    static float lidAngle(float openness) {
        float closed = 1.0f - openness;
        return (1.0f - closed * closed * closed) * HALF_PI;
    }

    // Other half of a double chest, or null for a single chest or an unloaded half.
    private static @Nullable LidBlockEntity neighbour(BlockEntity chest) {
        BlockState state = chest.getBlockState();
        if (chestType(state) == ChestType.SINGLE) return null;
        return chest.getLevel().getBlockEntity(chest.getBlockPos().relative(ChestBlock.getConnectedDirection(state))) instanceof LidBlockEntity lid ? lid : null;
    }

    private static ChestType chestType(BlockState state) {
        return state.hasProperty(ChestBlock.TYPE) ? state.getValue(ChestBlock.TYPE) : ChestType.SINGLE;
    }

    @Override
    Model bake(Variant variant) {
        // The layer has the block corner at its origin; lid_hinge.glsl assumes geometry around the block centre.
        PoseStack modelToDraw = new PoseStack();
        modelToDraw.translate(-0.5f, -0.5f, -0.5f);
        return bake(vanillaLayer(layer(variant.type())), variant.material(), variant.look(), modelToDraw, "lid", "lock");
    }

    @Override
    Rendered rendered(Variant variant) {
        return new Rendered(this.rendererParts(variant.type()), new Matrix4f().translation(-0.5f, -0.5f, -0.5f), variant.material(), variant.look(), false);
    }

    private static ModelLayerLocation layer(ChestType type) {
        return switch (type) {
            case SINGLE -> ModelLayers.CHEST;
            case LEFT -> ModelLayers.DOUBLE_CHEST_LEFT;
            case RIGHT -> ModelLayers.DOUBLE_CHEST_RIGHT;
        };
    }

    //#if MC >= 26.3
    //$$ static Material vanillaSprite(BlockEntity chest, ChestType type, boolean christmas) {
        //$$ return Sheets.chooseSprite(materialType(chest, christmas), type);
    //$$ }
//$$
    //$$ // ChestRenderer.getChestMaterial, which is private.
    //$$ private static ChestRenderState.ChestMaterialType materialType(BlockEntity chest, boolean christmas) {
        //$$ if (chest.getBlockState().getBlock() instanceof CopperChestBlock copper) {
            //$$ return switch (copper.getState()) {
                //$$ case UNAFFECTED -> ChestRenderState.ChestMaterialType.COPPER_UNAFFECTED;
                //$$ case EXPOSED -> ChestRenderState.ChestMaterialType.COPPER_EXPOSED;
                //$$ case WEATHERED -> ChestRenderState.ChestMaterialType.COPPER_WEATHERED;
                //$$ case OXIDIZED -> ChestRenderState.ChestMaterialType.COPPER_OXIDIZED;
            //$$ };
        //$$ }
        //$$ if (chest instanceof EnderChestBlockEntity) return ChestRenderState.ChestMaterialType.ENDER_CHEST;
        //$$ if (christmas) return ChestRenderState.ChestMaterialType.CHRISTMAS;
        //$$ return chest instanceof TrappedChestBlockEntity ? ChestRenderState.ChestMaterialType.TRAPPED : ChestRenderState.ChestMaterialType.REGULAR;
    //$$ }
//$$
    //$$ private static boolean christmas() {
        //$$ return ChestRenderer.xmasTextures();
    //$$ }
    //#else
    static Material vanillaSprite(BlockEntity chest, ChestType type, boolean christmas) {
        return Sheets.chooseMaterial(chest, type, christmas);
    }

    // ChestRenderer's check, kept in a private field there.
    private static boolean christmas() {
        Calendar calendar = Calendar.getInstance();
        return calendar.get(Calendar.MONTH) == Calendar.DECEMBER && calendar.get(Calendar.DAY_OF_MONTH) >= 24 && calendar.get(Calendar.DAY_OF_MONTH) <= 26;
    }
    //#endif

    //#if MC < 26.3
    // In ChestRenderer.render's order: lid, lock, bottom.
    private List<ModelPart> rendererParts(ChestType type) {
        ChestRendererAccessor renderer = (ChestRendererAccessor) this.renderer();
        return switch (type) {
            case SINGLE -> List.of(renderer.chaoslib$lid(), renderer.chaoslib$lock(), renderer.chaoslib$bottom());
            case LEFT -> List.of(renderer.chaoslib$doubleLeftLid(), renderer.chaoslib$doubleLeftLock(), renderer.chaoslib$doubleLeftBottom());
            case RIGHT -> List.of(renderer.chaoslib$doubleRightLid(), renderer.chaoslib$doubleRightLock(), renderer.chaoslib$doubleRightBottom());
        };
    }

    private ModelPart lid(List<ModelPart> parts) {
        return parts.get(0);
    }

    private ModelPart lock(List<ModelPart> parts) {
        return parts.get(1);
    }
    //#else
    //$$ // The renderer's own models: chests, trapped and ender chests share the layers, and Entity Model Features tells
    //$$ // them apart only by the renderer that bakes them.
    //$$ private List<ModelPart> rendererParts(ChestType type) {
        //$$ return List.of(((ChestRendererAccessor) this.renderer()).chaoslib$models().select(type).root());
    //$$ }
//$$
    //$$ private ModelPart lid(List<ModelPart> parts) {
        //$$ return parts.get(0).getChild("lid");
    //$$ }
//$$
    //$$ private ModelPart lock(List<ModelPart> parts) {
        //$$ return parts.get(0).getChild("lock");
    //$$ }
    //#endif
}
