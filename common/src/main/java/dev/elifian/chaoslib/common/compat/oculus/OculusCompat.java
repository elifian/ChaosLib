//#if MC < 1.21.1
//$$ package dev.elifian.chaoslib.common.compat.oculus;
//$$
//$$ import dev.elifian.chaoslib.common.compat.iris.IrisCompatInternal;
//$$ import dev.elifian.chaoslib.common.gpu.render.ChaosShaderRenderPhase;
//$$ import net.minecraft.client.renderer.RenderType;
//$$ import net.minecraft.world.level.block.entity.BlockEntity;
//$$
//$$ import java.util.function.Supplier;
//$$
//$$ /**
//$$ * Binary-compatible facade for mods compiled against the former Oculus API.
//$$ *
//$$ * @deprecated use {@code dev.elifian.chaoslib.common.api.iris.IrisCompat}
//$$ */
//$$ @Deprecated
//$$ public final class OculusCompat {
    //$$ private OculusCompat() {
    //$$ }
//$$
    //$$ public static boolean isOculusLoaded() {
        //$$ return IrisCompatInternal.isIrisLoaded();
    //$$ }
//$$
    //$$ public static boolean isOculusShaderPackActive() {
        //$$ return IrisCompatInternal.isIrisShaderPackActive();
    //$$ }
//$$
    //$$ public static RenderType wrapRenderLayer(RenderType renderLayer, ChaosShaderRenderPhase phase) {
        //$$ return IrisCompatInternal.wrapRenderLayer(renderLayer, phase);
    //$$ }
//$$
    //$$ public static RenderType wrapEntityRenderLayer(RenderType renderLayer) {
        //$$ return IrisCompatInternal.wrapEntityRenderLayer(renderLayer);
    //$$ }
//$$
    //$$ public static RenderType wrapEntityRenderLayer(RenderType renderLayer, RenderType shadowRenderLayer) {
        //$$ return IrisCompatInternal.wrapEntityRenderLayer(renderLayer, shadowRenderLayer);
    //$$ }
//$$
    //$$ public static RenderType wrapBlockEntityRenderLayer(RenderType renderLayer) {
        //$$ return IrisCompatInternal.wrapBlockEntityRenderLayer(renderLayer);
    //$$ }
//$$
    //$$ public static RenderType wrapOutlineRenderLayer(RenderType renderLayer) {
        //$$ return IrisCompatInternal.wrapOutlineRenderLayer(renderLayer);
    //$$ }
//$$
    //$$ public static void withPhase(ChaosShaderRenderPhase phase, Runnable action) {
        //$$ IrisCompatInternal.withPhase(phase, action);
    //$$ }
//$$
    //$$ public static <T> T withPhase(ChaosShaderRenderPhase phase, Supplier<T> action) {
        //$$ return IrisCompatInternal.withPhase(phase, action);
    //$$ }
//$$
    //$$ public static void withBlockEntityContext(BlockEntity blockEntity, Runnable action) {
        //$$ IrisCompatInternal.withBlockEntityContext(blockEntity, action);
    //$$ }
//$$
    //$$ public static int currentRenderedEntityId() {
        //$$ return IrisCompatInternal.currentRenderedEntityId();
    //$$ }
//$$
    //$$ public static int currentRenderedBlockEntityId() {
        //$$ return IrisCompatInternal.currentRenderedBlockEntityId();
    //$$ }
//$$
    //$$ public static int currentRenderedItemId() {
        //$$ return IrisCompatInternal.currentRenderedItemId();
    //$$ }
//$$
    //$$ public static boolean isShadowPassActive() {
        //$$ return IrisCompatInternal.isShadowPassActive();
    //$$ }
//$$
    //$$ public static void withVanillaVertexFormatState(Runnable action) {
        //$$ IrisCompatInternal.withVanillaVertexFormatState(action);
    //$$ }
//$$
    //$$ public static boolean isRenderingLevel() {
        //$$ return IrisCompatInternal.isRenderingLevel();
    //$$ }
//$$
    //$$ public static void unlockDepthColorState() {
        //$$ IrisCompatInternal.unlockDepthColorState();
    //$$ }
//$$
    //$$ public static boolean bindDefaultFramebuffer() {
        //$$ return IrisCompatInternal.bindDefaultFramebuffer();
    //$$ }
//$$
    //$$ public static void restoreFramebuffer() {
        //$$ IrisCompatInternal.restoreFramebuffer();
    //$$ }
//$$
    //$$ public static void invalidateCaches() {
        //$$ IrisCompatInternal.invalidateCaches();
    //$$ }
//$$ }
//#endif
