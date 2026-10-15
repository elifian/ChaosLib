//#if MC < 1.21.1
//$$ package dev.elifian.chaoslib.common.compat.iris;
//$$
//$$ import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
//$$ import dev.elifian.chaoslib.common.gpu.render.ChaosShaderRenderPhase;
//$$ import net.minecraft.client.renderer.RenderType;
//$$ import net.minecraft.client.renderer.ShaderInstance;
//$$
//$$ /** Loader-neutral entry point into shader-pack program compilation. */
//$$ @Deprecated
//$$ public final class ChaosShaderPackPrograms {
    //$$ public interface Provider {
        //$$ void invalidateAll();
//$$
        //$$ ShaderInstance getShader(ChaosShaderRenderPhase phase, RenderType renderLayer);
//$$
        //$$ ShaderInstance getShader(ChaosShaderRenderPhase phase, RenderType renderLayer, boolean skinned);
//$$
        //$$ ShaderInstance getEngineShader(ChaosShaderRenderPhase phase, RenderType renderLayer);
//$$
        //$$ ShaderInstance getEffectShader(RenderType renderLayer, ChaosShaderEffect effect, boolean glow);
//$$
        //$$ void warmEngineShaders();
//$$
        //$$ ShaderInstance getShadowShader(ChaosShaderRenderPhase phase);
    //$$ }
//$$
    //$$ private static volatile Provider provider;
//$$
    //$$ private ChaosShaderPackPrograms() {
    //$$ }
//$$
    //$$ public static void setProvider(Provider newProvider) {
        //$$ provider = newProvider;
    //$$ }
//$$
    //$$ public static void invalidateAll() {
        //$$ Provider current = provider;
        //$$ if (current != null) {
            //$$ current.invalidateAll();
        //$$ }
    //$$ }
//$$
    //$$ public static ShaderInstance getShader(ChaosShaderRenderPhase phase, RenderType renderLayer) {
        //$$ Provider current = provider;
        //$$ return current == null ? null : current.getShader(phase, renderLayer);
    //$$ }
//$$
    //$$ public static ShaderInstance getShader(ChaosShaderRenderPhase phase, RenderType renderLayer, boolean skinned) {
        //$$ Provider current = provider;
        //$$ return current == null ? null : current.getShader(phase, renderLayer, skinned);
    //$$ }
//$$
    //$$ public static ShaderInstance getEngineShader(ChaosShaderRenderPhase phase, RenderType renderLayer) {
        //$$ Provider current = provider;
        //$$ return current == null ? null : current.getEngineShader(phase, renderLayer);
    //$$ }
//$$
    //$$ public static ShaderInstance getEffectShader(RenderType renderLayer, ChaosShaderEffect effect, boolean glow) {
        //$$ Provider current = provider;
        //$$ return current == null ? null : current.getEffectShader(renderLayer, effect, glow);
    //$$ }
//$$
    //$$ public static void warmEngineShaders() {
        //$$ Provider current = provider;
        //$$ if (current != null) {
            //$$ current.warmEngineShaders();
        //$$ }
    //$$ }
//$$
    //$$ public static ShaderInstance getShadowShader(ChaosShaderRenderPhase phase) {
        //$$ Provider current = provider;
        //$$ return current == null ? null : current.getShadowShader(phase);
    //$$ }
//$$ }
//#endif
