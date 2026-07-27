//#if MC < 1.21.1
//$$ package dev.elifian.chaoslib.compat.iris;
//$$
//$$ import dev.elifian.chaoslib.gpu.render.ChaosShaderRenderPhase;
//$$ import net.minecraft.client.renderer.RenderType;
//$$ import net.minecraft.client.renderer.ShaderInstance;
//$$
//$$ /** Loader-neutral entry point into shader-pack program compilation. */
//$$ public final class ChaosShaderPackPrograms {
    //$$ public interface Provider {
        //$$ void invalidateAll();
//$$
        //$$ ShaderInstance getShader(ChaosShaderRenderPhase phase, RenderType renderLayer);
//$$
        //$$ ShaderInstance getShader(ChaosShaderRenderPhase phase, RenderType renderLayer, boolean skinned);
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
    //$$ public static ShaderInstance getShadowShader(ChaosShaderRenderPhase phase) {
        //$$ Provider current = provider;
        //$$ return current == null ? null : current.getShadowShader(phase);
    //$$ }
//$$ }
//#endif
