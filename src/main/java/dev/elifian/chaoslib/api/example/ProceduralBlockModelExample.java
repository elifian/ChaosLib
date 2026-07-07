package dev.elifian.chaoslib.api.example;

import dev.elifian.chaoslib.api.animation.AnimationState;
import dev.elifian.chaoslib.api.model.GeoModel;
import dev.elifian.chaoslib.model.AnimatedBoneSelection;
import net.minecraft.util.Identifier;

/** CPU/GPU procedural bone pose with a stable pose key. */
public final class ProceduralBlockModelExample extends GeoModel<ProceduralBlockEntityExample> {
    public static final ProceduralBlockModelExample INSTANCE = new ProceduralBlockModelExample();
    private static final String PISTON = "piston";
    private static final AnimatedBoneSelection LIVE_BONES = AnimatedBoneSelection.of(PISTON);
    private static final Identifier MODEL = new Identifier("example_mod", "geo/procedural_block.geo.json");
    private static final Identifier TEXTURE = new Identifier("example_mod", "textures/block/procedural_block.png");

    private ProceduralBlockModelExample() { }
    @Override public Identifier getModelResource(ProceduralBlockEntityExample animatable) { return MODEL; }
    @Override public Identifier getTextureResource(ProceduralBlockEntityExample animatable) { return TEXTURE; }
    @Override public Identifier getAnimationResource(ProceduralBlockEntityExample animatable) { return null; }
    @Override public AnimatedBoneSelection getBakeExcludedBones() { return LIVE_BONES; }
    @Override public AnimatedBoneSelection getLiveRenderBones(ProceduralBlockEntityExample animatable) { return LIVE_BONES; }
    @Override public AnimatedBoneSelection getFrozenRenderBones(ProceduralBlockEntityExample animatable) { return LIVE_BONES; }

    @Override
    public void applyCpuPose(ProceduralBlockEntityExample animatable, long instanceId, AnimationState<ProceduralBlockEntityExample> state) {
        super.applyCpuPose(animatable, instanceId, state);
        this.getBone(PISTON).ifPresent(bone -> bone.setPosY(animatable.getProgress(state.getPartialTick()) * 4.0f));
    }

    @Override
    public void applyGpuPose(ProceduralBlockEntityExample animatable, AnimationState<ProceduralBlockEntityExample> state) {
        super.applyGpuPose(animatable, state);
        this.getBoneHandle(PISTON).ifPresent(bone -> {
            bone.setTrackingMatrices(true);
            bone.setPosY(animatable.getProgress(state.getPartialTick()) * 4.0f);
        });
    }
}
