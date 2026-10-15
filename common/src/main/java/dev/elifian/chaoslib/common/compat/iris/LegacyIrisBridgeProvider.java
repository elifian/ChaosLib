//#if MC < 1.21.1
//$$ package dev.elifian.chaoslib.common.compat.iris;
//$$
//$$ import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
//$$ import dev.elifian.chaoslib.common.compat.iris.access.IrisRenderingPipelineAccess;
//$$ import dev.elifian.chaoslib.common.gpu.render.ChaosShaderRenderPhase;
//$$ import net.irisshaders.iris.Iris;
//$$ import net.irisshaders.iris.pipeline.IrisRenderingPipeline;
//$$ import net.irisshaders.iris.pipeline.WorldRenderingPipeline;
//$$ import it.unimi.dsi.fastutil.objects.Object2IntMap;
//$$ import net.irisshaders.iris.api.v0.IrisApi;
//$$ import net.irisshaders.iris.gl.blending.DepthColorStorage;
//$$ import net.irisshaders.iris.layer.BlockEntityRenderStateShard;
//$$ import net.irisshaders.iris.layer.EntityRenderStateShard;
//$$ import net.irisshaders.iris.layer.GbufferPrograms;
//$$ import net.irisshaders.iris.layer.IsOutlineRenderStateShard;
//$$ import net.irisshaders.iris.layer.OuterWrappedRenderType;
//$$ import net.irisshaders.iris.pipeline.WorldRenderingPhase;
//$$ import net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings;
//$$ import net.irisshaders.iris.shadows.ShadowRenderingState;
//$$ import net.irisshaders.iris.uniforms.CapturedRenderingState;
//$$ import net.irisshaders.iris.vertices.ImmediateState;
//$$ import net.minecraft.client.renderer.RenderType;
//$$ import net.minecraft.client.renderer.ShaderInstance;
//$$ import net.minecraft.world.level.block.state.BlockState;
//$$ import net.minecraft.world.level.block.entity.BlockEntity;
//$$
//$$ import java.util.EnumMap;
//$$ import java.util.Map;
//$$ import java.util.concurrent.ConcurrentHashMap;
//$$ import java.util.function.Supplier;
//$$
//$$ @Deprecated
//$$ public final class LegacyIrisBridgeProvider implements
        //$$ IrisBridge.Provider, ChaosShaderPackPrograms.Provider {
    //$$ private static final Map<ChaosShaderRenderPhase, Map<RenderType, RenderType>> PHASED_RENDER_LAYER_CACHE =
            //$$ new EnumMap<>(ChaosShaderRenderPhase.class);
//$$
    //$$ public LegacyIrisBridgeProvider() {
    //$$ }
//$$
    //$$ static {
        //$$ PHASED_RENDER_LAYER_CACHE.put(ChaosShaderRenderPhase.ENTITIES, new ConcurrentHashMap<>());
        //$$ PHASED_RENDER_LAYER_CACHE.put(ChaosShaderRenderPhase.BLOCK_ENTITIES, new ConcurrentHashMap<>());
        //$$ PHASED_RENDER_LAYER_CACHE.put(ChaosShaderRenderPhase.OUTLINE, new ConcurrentHashMap<>());
    //$$ }
//$$
    //$$ @Override
    //$$ public boolean isShaderPackActive() {
        //$$ return IrisApi.getInstance().isShaderPackInUse();
    //$$ }
//$$
    //$$ @Override
    //$$ public RenderType wrapRenderLayer(RenderType renderLayer, ChaosShaderRenderPhase phase) {
        //$$ if (renderLayer == null) {
            //$$ return null;
        //$$ }
//$$
        //$$ Map<RenderType, RenderType> cache = PHASED_RENDER_LAYER_CACHE.get(phase);
        //$$ if (cache == null) {
            //$$ return renderLayer;
        //$$ }
//$$
        //$$ return cache.computeIfAbsent(renderLayer, key -> wrapRenderLayerInternal(key, phase));
    //$$ }
//$$
    //$$ @Override
    //$$ public int currentRenderedEntityId() {
        //$$ return CapturedRenderingState.INSTANCE.getCurrentRenderedEntity();
    //$$ }
//$$
    //$$ @Override
    //$$ public int currentRenderedBlockEntityId() {
        //$$ return CapturedRenderingState.INSTANCE.getCurrentRenderedBlockEntity();
    //$$ }
//$$
    //$$ @Override
    //$$ public int currentRenderedItemId() {
        //$$ return CapturedRenderingState.INSTANCE.getCurrentRenderedItem();
    //$$ }
//$$
    //$$ @Override
    //$$ public void withPhase(ChaosShaderRenderPhase phase, Runnable action) {
        //$$ if (GbufferPrograms.getCurrentPhase() == mapPhase(phase)) {
            //$$ action.run();
            //$$ return;
        //$$ }
//$$
        //$$ beginPhase(phase);
        //$$ try {
            //$$ action.run();
        //$$ } finally {
            //$$ endPhase(phase);
        //$$ }
    //$$ }
//$$
    //$$ @Override
    //$$ public <T> T withPhase(ChaosShaderRenderPhase phase, Supplier<T> action) {
        //$$ if (GbufferPrograms.getCurrentPhase() == mapPhase(phase)) {
            //$$ return action.get();
        //$$ }
//$$
        //$$ beginPhase(phase);
        //$$ try {
            //$$ return action.get();
        //$$ } finally {
            //$$ endPhase(phase);
        //$$ }
    //$$ }
//$$
    //$$ @Override
    //$$ public void withBlockEntityContext(BlockEntity blockEntity, Runnable action) {
        //$$ Object2IntMap<BlockState> blockStateIds = WorldRenderingSettings.INSTANCE.getBlockStateIds();
        //$$ if (blockStateIds == null) {
            //$$ action.run();
            //$$ return;
        //$$ }
//$$
        //$$ CapturedRenderingState renderingState = CapturedRenderingState.INSTANCE;
        //$$ int previousBlockEntity = renderingState.getCurrentRenderedBlockEntity();
        //$$ int blockEntityId = blockStateIds.getOrDefault(blockEntity.getBlockState(), -1);
        //$$ renderingState.setCurrentBlockEntity(blockEntityId);
        //$$ try {
            //$$ action.run();
        //$$ } finally {
            //$$ renderingState.setCurrentBlockEntity(previousBlockEntity);
        //$$ }
    //$$ }
//$$
    //$$ @Override
    //$$ public boolean isShadowPassActive() {
        //$$ return ShadowRenderingState.areShadowsCurrentlyBeingRendered();
    //$$ }
//$$
    //$$ @Override
    //$$ public void withVanillaVertexFormatState(Runnable action) {
        //$$ boolean previous = ImmediateState.renderWithExtendedVertexFormat;
        //$$ ImmediateState.renderWithExtendedVertexFormat = false;
        //$$ try {
            //$$ action.run();
        //$$ } finally {
            //$$ ImmediateState.renderWithExtendedVertexFormat = previous;
        //$$ }
    //$$ }
//$$
    //$$ @Override
    //$$ public boolean isRenderingLevel() {
        //$$ return ImmediateState.isRenderingLevel;
    //$$ }
//$$
    //$$ @Override
    //$$ public void unlockDepthColorState() {
        //$$ DepthColorStorage.unlockDepthColor();
    //$$ }
//$$
    //$$ @Override
    //$$ public boolean bindDefaultFramebuffer() {
        //$$ WorldRenderingPipeline pipeline = Iris.getPipelineManager().getPipelineNullable();
        //$$ if (pipeline instanceof IrisRenderingPipeline) {
            //$$ ((IrisRenderingPipelineAccess) pipeline).chaoslib$bindDefaultFramebuffer();
            //$$ return true;
        //$$ }
        //$$ return false;
    //$$ }
//$$
    //$$ @Override
    //$$ public void restoreFramebuffer() {
        //$$ WorldRenderingPipeline pipeline = Iris.getPipelineManager().getPipelineNullable();
        //$$ if (pipeline instanceof IrisRenderingPipeline) {
            //$$ ((IrisRenderingPipelineAccess) pipeline).chaoslib$restoreFramebuffer();
        //$$ }
    //$$ }
//$$
    //$$ @Override
    //$$ public void clearCaches() {
        //$$ for (Map<RenderType, RenderType> cache : PHASED_RENDER_LAYER_CACHE.values()) {
            //$$ cache.clear();
        //$$ }
    //$$ }
//$$
    //$$ @Override
    //$$ public void invalidateAll() {
        //$$ ChaosIrisShaderPackProgramCompiler.invalidateAll();
    //$$ }
//$$
    //$$ @Override
    //$$ public ShaderInstance getShader(
            //$$ ChaosShaderRenderPhase phase, RenderType renderLayer) {
        //$$ return ChaosIrisShaderPackProgramCompiler.getShader(phase, renderLayer);
    //$$ }
//$$
    //$$ @Override
    //$$ public ShaderInstance getShader(
            //$$ ChaosShaderRenderPhase phase, RenderType renderLayer, boolean skinned) {
        //$$ return ChaosIrisShaderPackProgramCompiler.getShader(phase, renderLayer, skinned);
    //$$ }
//$$
    //$$ @Override
    //$$ public ShaderInstance getEngineShader(
            //$$ ChaosShaderRenderPhase phase, RenderType renderLayer) {
        //$$ return ChaosIrisShaderPackProgramCompiler.getEngineShader(phase, renderLayer);
    //$$ }
//$$
    //$$ @Override
    //$$ public ShaderInstance getEffectShader(
            //$$ RenderType renderLayer, ChaosShaderEffect effect, boolean glow) {
        //$$ return ChaosIrisShaderPackProgramCompiler.getEffectShader(renderLayer, effect, glow);
    //$$ }
//$$
    //$$ @Override
    //$$ public void warmEngineShaders() {
        //$$ ChaosIrisShaderPackProgramCompiler.warmEngineShaders();
    //$$ }
//$$
    //$$ @Override
    //$$ public ShaderInstance getShadowShader(
            //$$ ChaosShaderRenderPhase phase) {
        //$$ return ChaosIrisShaderPackProgramCompiler.getShadowShader(phase);
    //$$ }
//$$
    //$$ private static RenderType wrapRenderLayerInternal(RenderType renderLayer, ChaosShaderRenderPhase phase) {
        //$$ return switch (phase) {
            //$$ case ENTITIES -> OuterWrappedRenderType.wrapExactlyOnce(
                    //$$ "chaoslib:entities/" + renderLayer,
                    //$$ renderLayer,
                    //$$ EntityRenderStateShard.INSTANCE
            //$$ );
            //$$ case BLOCK_ENTITIES -> OuterWrappedRenderType.wrapExactlyOnce(
                    //$$ "chaoslib:block_entities/" + renderLayer,
                    //$$ renderLayer,
                    //$$ BlockEntityRenderStateShard.INSTANCE
            //$$ );
            //$$ case OUTLINE -> OuterWrappedRenderType.wrapExactlyOnce(
                    //$$ "chaoslib:outline/" + renderLayer,
                    //$$ renderLayer,
                    //$$ IsOutlineRenderStateShard.INSTANCE
            //$$ );
            //$$ default -> renderLayer;
        //$$ };
    //$$ }
//$$
    //$$ private static void beginPhase(ChaosShaderRenderPhase phase) {
        //$$ switch (phase) {
            //$$ case ENTITIES -> GbufferPrograms.beginEntities();
            //$$ case BLOCK_ENTITIES -> GbufferPrograms.beginBlockEntities();
            //$$ case OUTLINE -> GbufferPrograms.beginOutline();
            //$$ default -> GbufferPrograms.setOverridePhase(mapPhase(phase));
        //$$ }
    //$$ }
//$$
    //$$ private static void endPhase(ChaosShaderRenderPhase phase) {
        //$$ switch (phase) {
            //$$ case ENTITIES -> GbufferPrograms.endEntities();
            //$$ case BLOCK_ENTITIES -> GbufferPrograms.endBlockEntities();
            //$$ case OUTLINE -> GbufferPrograms.endOutline();
            //$$ default -> GbufferPrograms.setOverridePhase(null);
        //$$ }
    //$$ }
//$$
    //$$ private static WorldRenderingPhase mapPhase(ChaosShaderRenderPhase phase) {
        //$$ return switch (phase) {
            //$$ case ENTITIES -> WorldRenderingPhase.ENTITIES;
            //$$ case BLOCK_ENTITIES -> WorldRenderingPhase.BLOCK_ENTITIES;
            //$$ case OUTLINE -> WorldRenderingPhase.OUTLINE;
            //$$ case NONE -> WorldRenderingPhase.NONE;
        //$$ };
    //$$ }
//$$ }
//#endif
