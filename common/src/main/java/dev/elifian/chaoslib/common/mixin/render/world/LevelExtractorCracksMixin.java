//#file-if MC >= 26.3
//$$ package dev.elifian.chaoslib.common.mixin.render.world;
//$$
//$$ import dev.elifian.chaoslib.common.engine.block.ChaosBlockEntityCracks;
//$$ import net.minecraft.client.Camera;
//$$ import net.minecraft.client.multiplayer.ClientLevel;
//$$ import net.minecraft.client.renderer.extract.LevelExtractor;
//$$ import net.minecraft.client.renderer.LevelRenderer;
//$$ import net.minecraft.client.renderer.state.level.LevelRenderState;
//$$ import org.spongepowered.asm.mixin.Final;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.Shadow;
//$$ import org.spongepowered.asm.mixin.injection.At;
//$$ import org.spongepowered.asm.mixin.injection.Inject;
//$$ import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//$$
//$$ /** Block entities the engine draws whole sit in no section list, so their cracks are extracted with the block cracks. */
//$$ @Mixin(LevelExtractor.class)
//$$ abstract class LevelExtractorCracksMixin {
    //$$ @Shadow
    //$$ private ClientLevel level;
//$$
    //$$ @Shadow
    //$$ @Final
    //$$ private LevelRenderer levelRenderer;
//$$
    //$$ @Inject(method = "extractBlockDestroyAnimation", at = @At("HEAD"))
    //$$ private void chaoslib$extractEngineBlockEntityCracks(Camera camera, LevelRenderState levelRenderState, CallbackInfo info) {
        //$$ ChaosBlockEntityCracks.extract(this.level, this.levelRenderer.blockEntityRenderDispatcher(), camera, levelRenderState);
    //$$ }
//$$ }
