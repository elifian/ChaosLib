package dev.elifian.chaoslib.common.engine.block.vanilla;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.engine.block.ChaosPosedDraw;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTakeover.ModelSource;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTextures.Look;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.List;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.blockentity.BellRenderer;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import org.jetbrains.annotations.Nullable;
//#if MC < 26.3
import dev.elifian.chaoslib.common.mixin.render.block.BellRendererAccessor;
//#endif

/**
 * Bell body on the vanilla bell model; the frame is a block model. The body swings on the GPU by the BELL_SWING effect
 * from the ticks since the hit and the swing axis; a block event wakes the bell. Render thread only.
 */
@ClientOnly
final class ChaosBellVisual extends ChaosVanillaVisual<BellBlockEntity, ChaosBellVisual.Variant> {
    private static final ChaosShaderEffect BELL_SWING = ChaosShaderEffect.builder(ChaosLib.id("bell_swing")).vertex(ChaosShaderEffect.glsl(ChaosLib.id("shaders/internal/engine/bell_swing.glsl"))).build();
    // The body stays inside its block for every swing angle.
    private static final float BOUNDING_RADIUS = 0.87f;
    private static final List<String> PARTS = List.of("bell_body");

    record Variant(Material material, @Nullable Look look) {
    }

    ChaosBellVisual() {
        super(BellRenderer.class);
    }

    @Override
    boolean solid() {
        return true;
    }

    @Override
    ModelSource bakesFrom() {
        return layerSource(ModelLayers.BELL, PARTS);
    }

    @Override
    ResourceLocation texture(BellBlockEntity bell) {
        return textureFile(sprite());
    }

    @Override
    public Draw draw(BellBlockEntity bell) {
        return this.model(new Variant(sprite(), this.look(bell, this.texture(bell)))).draw(BELL_SWING, BOUNDING_RADIUS, 0.0f, 0.0f);
    }

    @Override
    public @Nullable ChaosPosedDraw<BellBlockEntity> posedDraw(BellBlockEntity bell) {
        return this.posed(bell, new Variant(sprite(), this.look(bell, this.texture(bell))), 0.0f, BOUNDING_RADIUS);
    }

    // BellRenderer.render: the body swings about x or z by the side the hit came from.
    @Override
    void setInputs(BellBlockEntity bell, List<ModelPart> parts, float partialTick) {
        ModelPart body = parts.get(0);
        if (!bell.shaking) {
            body.xRot = 0.0f;
            body.zRot = 0.0f;
            return;
        }
        float ticks = bell.ticks + partialTick;
        float swing = Mth.sin(ticks / (float) Math.PI) / (4.0f + ticks / 3.0f);
        body.xRot = swing * swingSignX(bell.clickDirection);
        body.zRot = swing * swingSignZ(bell.clickDirection);
    }

    @Override
    Rendered rendered(Variant variant) {
        PoseStack modelToDraw = new PoseStack();
        modelPose(modelToDraw);
        return new Rendered(List.of(this.bellBody()), modelToDraw.last().pose(), variant.material(), variant.look(), false);
    }

    @Override
    public int channelCount() {
        return 4;
    }

    @Override
    public boolean moving(BellBlockEntity bell) {
        return bell.shaking;
    }

    @Override
    public void writeChannels(BellBlockEntity bell, float[] channels) {
        channels[0] = bell.ticks;
        channels[1] = bell.ticks + 1.0f;
        channels[2] = bell.shaking ? swingSignX(bell.clickDirection) : 0.0f;
        channels[3] = bell.shaking ? swingSignZ(bell.clickDirection) : 0.0f;
    }

    // BellRenderer: a hit from the north turns xRot by minus the swing, from the south by plus it; up and down do not swing.
    static float swingSignX(Direction hit) {
        return switch (hit) {
            case NORTH -> -1.0f;
            case SOUTH -> 1.0f;
            default -> 0.0f;
        };
    }

    // BellRenderer: a hit from the east turns zRot by minus the swing, from the west by plus it.
    static float swingSignZ(Direction hit) {
        return switch (hit) {
            case EAST -> -1.0f;
            case WEST -> 1.0f;
            default -> 0.0f;
        };
    }

    @Override
    Model bake(Variant variant) {
        PoseStack modelToDraw = new PoseStack();
        modelPose(modelToDraw);
        return bake(vanillaLayer(ModelLayers.BELL), variant.material(), variant.look(), modelToDraw, null, null);
    }

    /** BellRenderer draws in block space; the visual moves it to the block centre. */
    static void modelPose(PoseStack pose) {
        pose.translate(-0.5f, -0.5f, -0.5f);
    }

    //#if MC >= 26.3
    //$$ private static Material sprite() {
        //$$ return BellRenderer.BELL_TEXTURE;
    //$$ }
    //#else
    private static Material sprite() {
        return BellRenderer.BELL_RESOURCE_LOCATION;
    }
    //#endif

    //#if MC < 26.3
    private ModelPart bellBody() {
        return ((BellRendererAccessor) this.renderer()).chaoslib$bellBody();
    }
    //#else
    //$$ private ModelPart bellBody() {
        //$$ return this.posedRoot(ModelLayers.BELL).getChild("bell_body");
    //$$ }
    //#endif
}
