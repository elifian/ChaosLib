package dev.elifian.chaoslib.common.engine.block.vanilla;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.elifian.chaoslib.common.engine.block.ChaosPosedDraw;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTakeover.ModelSource;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTextures.Look;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.WallSkullBlock;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import org.jetbrains.annotations.Nullable;
//#if MC < 26.3
import dev.elifian.chaoslib.common.mixin.render.block.SkullBlockRendererAccessor;
import dev.elifian.chaoslib.common.mixin.render.block.SkullModelAccessor;
import net.minecraft.client.model.SkullModel;
//#endif

/**
 * Skeleton, wither skeleton, zombie and creeper heads on their vanilla skull models and mob textures, floor and wall.
 * Floor heads bake their turn within a quarter and take the quarters as instance yaw; wall heads sit off the block
 * centre and bake their facing. Player heads stay vanilla because their skins are downloaded textures, and dragon and
 * piglin heads because their jaw and ears animate. Render thread only.
 */
@ClientOnly
final class ChaosSkullVisual extends ChaosVanillaVisual<SkullBlockEntity, ChaosSkullVisual.Variant> {
    // A wall head: centre a quarter block off the block centre, corner up to 0.75 from it.
    private static final float BOUNDING_RADIUS = 0.75f;
    private static final List<String> PARTS = List.of("head");
    // SkullBlockRenderer's layers and SKIN_BY_TYPE textures, which 26.3 makes private.
    private static final Map<SkullBlock.Types, Head> HEADS = Map.of(SkullBlock.Types.SKELETON, new Head(ModelLayers.SKELETON_SKULL, "skeleton/skeleton"), SkullBlock.Types.WITHER_SKELETON, new Head(ModelLayers.WITHER_SKELETON_SKULL, "skeleton/wither_skeleton"), SkullBlock.Types.ZOMBIE, new Head(ModelLayers.ZOMBIE_HEAD, "zombie/zombie"), SkullBlock.Types.CREEPER, new Head(ModelLayers.CREEPER_HEAD, "creeper/creeper"));

    record Head(ModelLayerLocation layer, ResourceLocation texture) {
        Head(ModelLayerLocation layer, String entityTexture) {
            this(layer, ResourceLocation.tryBuild("minecraft", "textures/entity/" + entityTexture + ".png"));
        }
    }

    record Variant(SkullBlock.Types type, @Nullable Look look, @Nullable Direction wall, float turnDegrees) {
    }

    ChaosSkullVisual() {
        super(SkullBlockRenderer.class);
    }

    @Override
    ModelSource bakesFrom() {
        ModelSource source = ModelSource.LAYER;
        for (Head head : HEADS.values()) source = source.and(layerSource(head.layer(), PARTS));
        return source;
    }

    @Override
    boolean acceptsState(SkullBlockEntity skull) {
        return HEADS.containsKey(((AbstractSkullBlock) skull.getBlockState().getBlock()).getType());
    }

    @Override
    ResourceLocation texture(SkullBlockEntity skull) {
        return HEADS.get(type(skull.getBlockState())).texture();
    }

    @Override
    public Draw draw(SkullBlockEntity skull) {
        BlockState state = skull.getBlockState();
        SkullBlock.Types type = type(state);
        Direction wall = wall(state);
        float turn = vanillaTurn(state, wall);
        float yaw = yawDegrees(wall, turn);
        return this.model(new Variant(type, this.look(skull, this.texture(skull)), wall, turn - yaw)).draw(null, BOUNDING_RADIUS, 0.0f, yaw);
    }

    @Override
    public @Nullable ChaosPosedDraw<SkullBlockEntity> posedDraw(SkullBlockEntity skull) {
        BlockState state = skull.getBlockState();
        Direction wall = wall(state);
        // The turn in the key admits a turned head anew, which poses it again.
        return this.posed(skull, new Variant(type(state), this.look(skull, this.texture(skull)), wall, vanillaTurn(state, wall)), 0.0f, BOUNDING_RADIUS);
    }

    // A posed head has no instance yaw: the turn stays where the renderer puts it, since a pack's animation may replace
    // the head's yRot, and only there.
    @Override
    void setInputs(SkullBlockEntity skull, List<ModelPart> parts, float partialTick) {
        BlockState state = skull.getBlockState();
        this.turnHead(type(state), TURN_BY_POSE ? 0.0f : -vanillaTurn(state, wall(state)));
    }

    @Override
    Rendered rendered(Variant variant) {
        PoseStack modelToDraw = new PoseStack();
        modelPose(modelToDraw, variant.wall(), TURN_BY_POSE ? variant.turnDegrees() : 0.0f);
        return new Rendered(List.of(this.skullRoot(variant.type())), modelToDraw.last().pose(), HEADS.get(variant.type()).texture(), null, variant.look(), true);
    }

    private static SkullBlock.Types type(BlockState state) {
        return (SkullBlock.Types) ((AbstractSkullBlock) state.getBlock()).getType();
    }

    @Override
    Model bake(Variant variant) {
        PoseStack modelToDraw = new PoseStack();
        modelPose(modelToDraw, variant.wall(), variant.turnDegrees());
        Head head = HEADS.get(variant.type());
        return bakeDoubleSided(vanillaLayer(head.layer()), head.texture(), variant.look(), modelToDraw);
    }

    static @Nullable Direction wall(BlockState state) {
        return state.getBlock() instanceof WallSkullBlock ? state.getValue(WallSkullBlock.FACING) : null;
    }

    /**
     * SkullBlockRenderer's head turn as a 0-360 turn of the world: the renderer's flip of x and y makes its yRot of the
     * rotation segment (floor) or the wall's back (wall) a turn by the negative.
     */
    static float vanillaTurn(BlockState state, @Nullable Direction wall) {
        int segment = wall == null ? state.getValue(SkullBlock.ROTATION) : RotationSegment.convertToSegment(wall.getOpposite());
        return Mth.positiveModulo(-RotationSegment.convertToDegrees(segment), 360.0f);
    }

    /** A wall head turns about its own off-centre spot, so only floor heads hand their quarters to the instance yaw. */
    static float yawDegrees(@Nullable Direction wall, float turnDegrees) {
        return wall == null ? quarterTurns(turnDegrees) : 0.0f;
    }

    /** SkullBlockRenderer's transform after the move to the block centre: the floor or wall offset, the turn, the flip. */
    static void modelPose(PoseStack pose, @Nullable Direction wall, float turnDegrees) {
        if (wall == null) pose.translate(0.0f, -0.5f, 0.0f);
        else pose.translate(-wall.getStepX() * 0.25f, -0.25f, -wall.getStepZ() * 0.25f);
        //#if MC >= 26.3
        //$$ pose.rotate(Axis.YP.rotationDegrees(turnDegrees));
        //#else
        pose.mulPose(Axis.YP.rotationDegrees(turnDegrees));
        //#endif
        pose.scale(-1.0f, -1.0f, 1.0f);
    }

    //#if MC >= 26.3
    //$$ // SkullBlockRenderer turns the head by its wall or ground transformation and leaves the model's yRot at zero.
    //$$ private static final boolean TURN_BY_POSE = true;
    //#else
    // SkullBlockRenderer.renderSkull turns the head by setupAnim, which its flip of x and y makes a turn of the world by
    // the negative.
    private static final boolean TURN_BY_POSE = false;
    //#endif

    //#if MC < 26.3
    private SkullModel skullModel(SkullBlock.Types type) {
        return (SkullModel) ((SkullBlockRendererAccessor) this.renderer()).chaoslib$modelByType().get(type);
    }

    private void turnHead(SkullBlock.Types type, float yRotDegrees) {
        this.skullModel(type).setupAnim(0.0f, yRotDegrees, 0.0f);
    }

    private ModelPart skullRoot(SkullBlock.Types type) {
        return ((SkullModelAccessor) this.skullModel(type)).chaoslib$root();
    }
    //#else
    //$$ // SkullModel.setupAnim, which turns the head only.
    //$$ private void turnHead(SkullBlock.Types type, float yRotDegrees) {
        //$$ ModelPart head = this.skullRoot(type).getChild("head");
        //$$ head.yRot = yRotDegrees * Mth.DEG_TO_RAD;
        //$$ head.xRot = 0.0f;
    //$$ }
//$$
    //$$ private ModelPart skullRoot(SkullBlock.Types type) {
        //$$ return this.posedRoot(HEADS.get(type).layer());
    //$$ }
    //#endif
}
