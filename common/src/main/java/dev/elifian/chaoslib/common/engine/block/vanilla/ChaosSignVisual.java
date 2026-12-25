//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.block.vanilla;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.elifian.chaoslib.common.api.block.ChaosBlockEntityVisual;
import dev.elifian.chaoslib.common.engine.block.ChaosPosedDraw;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTakeover.ModelSource;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTextures.Look;
import dev.elifian.chaoslib.common.mixin.render.block.HangingSignRendererAccessor;
import dev.elifian.chaoslib.common.mixin.render.block.SignRendererAccessor;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.HangingSignRenderer;
import net.minecraft.client.renderer.blockentity.SignRenderer;
import net.minecraft.client.resources.model.Material;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.WoodType;
import org.jetbrains.annotations.Nullable;

/**
 * Sign and hanging sign bodies on the vanilla sign models, one baked model per wood, form and turn within a quarter in
 * the sign atlas; the instance yaw takes the quarter turns. The text stays with the vanilla renderer, which skips the
 * body while the engine draws it ({@code SignRendererMixin}); a sign without text stays out of the section list, and
 * {@link #textChanged} meshes the section again when text appears or goes. From 26.2 sign bodies are block models and
 * take no visual. Render thread only, except {@link #hasText}.
 */
@ClientOnly
public final class ChaosSignVisual extends ChaosVanillaVisual<SignBlockEntity, ChaosSignVisual.Variant> {
    // A standing sign's board reaches 0.58 above the block centre; hanging sign chains reach the block top.
    private static final float BOUNDING_RADIUS = 0.9f;

    private final Family family;

    /** The sign models of one vanilla renderer. */
    enum Family {
        SIGN(SignRenderer.class, ModelLayers::createSignModelName, Sheets::getSignMaterial, List.of("sign", "stick"), 0.75f * 0.6666667f, 0.6666667f),
        HANGING(HangingSignRenderer.class, ModelLayers::createHangingSignModelName, Sheets::getHangingSignMaterial, List.of("board", "plank", "vChains", "normalChains"), 0.9375f, 1.0f);

        private final Class<?> renderer;
        private final Function<WoodType, ModelLayerLocation> layer;
        private final Function<WoodType, Material> material;
        private final List<String> parts;
        // Height of the turn centre above the block floor, and the model scale of the renderer.
        private final float height;
        private final float scale;

        Family(Class<?> renderer, Function<WoodType, ModelLayerLocation> layer, Function<WoodType, Material> material, List<String> parts, float height, float scale) {
            this.renderer = renderer;
            this.layer = layer;
            this.material = material;
            this.parts = parts;
            this.height = height;
            this.scale = scale;
        }
    }

    /** The parts a renderer shows for a block and its offset after the turn. */
    enum Form {
        STANDING(Family.SIGN, 0.0f, 0.0f, List.of("sign", "stick")),
        WALL(Family.SIGN, -0.3125f, -0.4375f, List.of("sign")),
        CEILING(Family.HANGING, -0.3125f, 0.0f, List.of("board", "normalChains")),
        CEILING_ATTACHED(Family.HANGING, -0.3125f, 0.0f, List.of("board", "vChains")),
        WALL_HANGING(Family.HANGING, -0.3125f, 0.0f, List.of("board", "plank", "normalChains"));

        final Family family;
        private final float offsetY;
        private final float offsetZ;
        private final List<String> parts;

        Form(Family family, float offsetY, float offsetZ, List<String> parts) {
            this.family = family;
            this.offsetY = offsetY;
            this.offsetZ = offsetZ;
            this.parts = parts;
        }

        // SignRenderer shows the stick for standing signs only; HangingSignModel.evaluateVisibleParts picks the rest.
        static Form of(BlockState state) {
            Block block = state.getBlock();
            if (block instanceof StandingSignBlock) return STANDING;
            if (block instanceof WallSignBlock) return WALL;
            if (block instanceof CeilingHangingSignBlock) return state.getValue(BlockStateProperties.ATTACHED) ? CEILING_ATTACHED : CEILING;
            return WALL_HANGING;
        }
    }

    record Variant(WoodType wood, @Nullable Look look, Form form, float turnDegrees) {
    }

    ChaosSignVisual(Family family) {
        super(family.renderer);
        this.family = family;
    }

    // Entity Model Features names sign models by the renderer that bakes the layer, so the renderer's roots answer.
    @Override
    ModelSource bakesFrom() {
        return WoodType.values().map(wood -> ModelSource.of(this.rendererRoot(wood), this.family.parts)).reduce(ModelSource.LAYER, ModelSource::and);
    }

    @Override
    ResourceLocation texture(SignBlockEntity sign) {
        return textureFile(this.family.material.apply(SignBlock.getWoodType(sign.getBlockState().getBlock())));
    }

    @Override
    public Draw draw(SignBlockEntity sign) {
        float yaw = quarterTurns(vanillaTurn(sign.getBlockState()));
        return this.model(this.variant(sign, yaw)).draw(null, BOUNDING_RADIUS, 0.0f, yaw);
    }

    @Override
    public @Nullable ChaosPosedDraw<SignBlockEntity> posedDraw(SignBlockEntity sign) {
        float yaw = quarterTurns(vanillaTurn(sign.getBlockState()));
        return this.posed(sign, this.variant(sign, yaw), yaw, BOUNDING_RADIUS);
    }

    private Variant variant(SignBlockEntity sign, float yawDegrees) {
        BlockState state = sign.getBlockState();
        return new Variant(SignBlock.getWoodType(state.getBlock()), this.look(sign, this.texture(sign)), Form.of(state), vanillaTurn(state) - yawDegrees);
    }

    // SignRenderer shows the stick on standing signs only; HangingSignModel.evaluateVisibleParts picks plank and chains.
    @Override
    void setInputs(SignBlockEntity sign, List<ModelPart> parts, float partialTick) {
        BlockState state = sign.getBlockState();
        WoodType wood = SignBlock.getWoodType(state.getBlock());
        if (this.family == Family.SIGN) ((SignRendererAccessor) this.renderer()).chaoslib$signModels().get(wood).stick.visible = state.getBlock() instanceof StandingSignBlock;
        else ((HangingSignRendererAccessor) this.renderer()).chaoslib$hangingSignModels().get(wood).evaluateVisibleParts(state);
    }

    // Vanilla draws signs without culling, which shows the hanging chains, flat planes, from both sides.
    @Override
    Rendered rendered(Variant variant) {
        Form form = variant.form();
        PoseStack modelToDraw = new PoseStack();
        modelPose(modelToDraw, form, variant.turnDegrees());
        return new Rendered(List.of(this.rendererRoot(variant.wood())), modelToDraw.last().pose(), form.family.material.apply(variant.wood()), variant.look(), true);
    }

    private ModelPart rendererRoot(WoodType wood) {
        if (this.family == Family.SIGN) return ((SignRendererAccessor) this.renderer()).chaoslib$signModels().get(wood).root;
        return ((HangingSignRendererAccessor) this.renderer()).chaoslib$hangingSignModels().get(wood).root;
    }

    @Override
    public Residual residual(SignBlockEntity sign) {
        return hasText(sign) ? Residual.VANILLA : Residual.NONE;
    }

    /**
     * Whether either side shows a line, raw or filtered; any thread, as section meshing asks it. A sign swaps whole
     * immutable SignText objects, so a builder thread reads one consistent side.
     */
    public static boolean hasText(SignBlockEntity sign) {
        return hasText(sign.getFrontText()) || hasText(sign.getBackText());
    }

    /**
     * Meshes the section of a sign the engine draws again when its text appeared or went, which moves the sign into or
     * out of the section list; text arrives in a block entity packet, which sends no block update of its own.
     */
    public static void textChanged(SignBlockEntity sign, boolean hadText) {
        Level level = sign.getLevel();
        if (level == null || !level.isClientSide() || hadText == hasText(sign) || !ChaosBlockEntityVisual.draws(sign)) return;
        BlockState state = sign.getBlockState();
        level.sendBlockUpdated(sign.getBlockPos(), state, state, Block.UPDATE_IMMEDIATE);
        ChaosBlockEntityVisual.redraw(sign);
    }

    private static boolean hasText(SignText text) {
        return hasLine(text.getMessages(false)) || hasLine(text.getMessages(true));
    }

    private static boolean hasLine(Component[] lines) {
        for (Component line : lines) {
            if (!line.getString().isEmpty()) return true;
        }
        return false;
    }

    @Override
    Model bake(Variant variant) {
        Form form = variant.form();
        PoseStack modelToDraw = new PoseStack();
        modelPose(modelToDraw, form, variant.turnDegrees());
        // Vanilla draws signs without culling, which shows the hanging chains, flat planes, from both sides.
        return bakeDoubleSided(children(vanillaLayer(form.family.layer.apply(variant.wood())), form.parts), form.family.material.apply(variant.wood()), variant.look(), modelToDraw, null, null);
    }

    /** SignRenderer's turn, -getYRotationDegrees, as 0-360. */
    static float vanillaTurn(BlockState state) {
        return Mth.positiveModulo(-((SignBlock) state.getBlock()).getYRotationDegrees(state), 360.0f);
    }

    /** translateSign and renderSign of the form's renderer after the move to the block centre, for a turn within a quarter. */
    static void modelPose(PoseStack pose, Form form, float turnDegrees) {
        float scale = form.family.scale;
        pose.translate(0.0f, form.family.height - 0.5f, 0.0f);
        pose.mulPose(Axis.YP.rotationDegrees(turnDegrees));
        pose.translate(0.0f, form.offsetY, form.offsetZ);
        pose.scale(scale, -scale, -scale);
    }
}
