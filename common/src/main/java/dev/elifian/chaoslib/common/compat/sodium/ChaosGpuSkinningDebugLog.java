//#if MC < 1.21.1
//$$ package dev.elifian.chaoslib.common.compat.sodium;
//$$
//$$ import dev.elifian.chaoslib.common.api.animatable.GeoAnimatable;
//$$ import dev.elifian.chaoslib.common.api.animatable.GeoBlockEntity;
//$$ import dev.elifian.chaoslib.common.api.model.GeoModel;
//$$ import dev.elifian.chaoslib.common.api.renderer.GeoBlockRenderer;
//$$ import dev.elifian.chaoslib.common.api.renderer.GeoEntityRenderer;
//$$ import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
//$$ import dev.elifian.chaoslib.common.client.block.ChaosRetainedBlockZoneDebugRenderer;
//$$ import dev.elifian.chaoslib.common.client.render.ChaosGuiBlurRenderer;
//$$ import dev.elifian.chaoslib.common.config.ChaosLibClientConfig;
//$$ import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;
//$$ import dev.elifian.chaoslib.common.gpu.render.ChaosGpuRenderRuntime;
//$$ import dev.elifian.chaoslib.common.platform.ClientOnly;
//$$ import dev.elifian.chaoslib.common.renderer.block.ChaosBlockEntityRenderDispatch;
//$$ import net.minecraft.client.Minecraft;
//$$ import net.minecraft.client.gui.GuiGraphics;
//$$ import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
//$$ import net.minecraft.client.renderer.entity.EntityRenderer;
//$$ import net.minecraft.network.chat.Component;
//$$ import net.minecraft.world.entity.Entity;
//$$ import net.minecraft.world.level.block.entity.BlockEntity;
//$$ import net.minecraft.world.phys.AABB;
//$$ import net.minecraft.world.phys.BlockHitResult;
//$$ import net.minecraft.world.phys.EntityHitResult;
//$$ import net.minecraft.world.phys.HitResult;
//$$ import net.minecraft.world.phys.Vec3;
//$$
//$$ import java.util.Map;
//$$ import java.util.Optional;
//$$ import java.util.concurrent.ConcurrentHashMap;
//$$ import java.util.function.IntSupplier;
//$$
//$$ /** Loader-neutral GPU diagnostics and overlay. */
//$$ @ClientOnly
//$$ public final class ChaosGpuSkinningDebugLog {
    //$$ private static final Map<String, Snapshot> SNAPSHOTS = new ConcurrentHashMap<>();
    //$$ private static final int TEXT_COLOR = 0xFFE0E0E0;
    //$$ private static final int TITLE_COLOR = 0xFFFF8080;
    //$$ private static final int BACKGROUND_COLOR = 0x66000000;
    //$$ private static final int BACKGROUND_COLOR_NO_BLUR = 0x90000000;
//$$
    //$$ private static IntSupplier topOffsetProvider = () -> 0;
//$$
    //$$ private ChaosGpuSkinningDebugLog() {
    //$$ }
//$$
    //$$ /** Lets a loader module reserve room for HUDs drawn above the overlay. */
    //$$ public static void setTopOffsetProvider(IntSupplier provider) {
        //$$ topOffsetProvider = provider == null ? () -> 0 : provider;
    //$$ }
//$$
    //$$ public static int resolveTopLeftReservedOffset(float partialTick) {
        //$$ if (!ChaosLibClientConfig.sodium().showDebugOverlay) {
            //$$ return 0;
        //$$ }
//$$
        //$$ Minecraft client = Minecraft.getInstance();
        //$$ if (client.level == null || client.player == null || client.options.hideGui) {
            //$$ return 0;
        //$$ }
//$$
        //$$ OverlayState state = resolveOverlayState(client, partialTick);
        //$$ if (state == null) {
            //$$ return 0;
        //$$ }
//$$
        //$$ return topOffset() + state.lines().length * 10 + 5;
    //$$ }
//$$
    //$$ private static int topOffset() {
        //$$ return 8 + Math.max(0, topOffsetProvider.getAsInt());
    //$$ }
//$$
    //$$ public static void recordBlockEntityDecision(BlockEntity blockEntity, ChaosSodiumGpuSkinningMode mode,
                                                 //$$ String path, boolean gpuPathSupported, boolean gpuLiveCapable,
                                                 //$$ String reasonKey) {
        //$$ SNAPSHOTS.put(blockEntity.getClass().getName(),
                //$$ new Snapshot(mode, path, gpuPathSupported, gpuLiveCapable, reasonKey));
    //$$ }
//$$
    //$$ public static void recordEntityDecision(Entity entity, String path, boolean gpuPathSupported,
                                            //$$ boolean gpuLiveCapable, String reasonKey) {
        //$$ SNAPSHOTS.put(entity.getClass().getName(),
                //$$ new Snapshot(null, path, gpuPathSupported, gpuLiveCapable, reasonKey));
    //$$ }
//$$
    //$$ public static void renderOverlay(GuiGraphics graphics, float partialTick) {
        //$$ ChaosRetainedBlockZoneDebugRenderer.renderOverlay(graphics, partialTick);
        //$$ boolean enabled = ChaosLibClientConfig.sodium().showDebugOverlay;
        //$$ ChaosBlockEntityRenderDispatch.setDiagnosticsEnabled(enabled);
        //$$ if (!enabled) {
            //$$ return;
        //$$ }
//$$
        //$$ Minecraft client = Minecraft.getInstance();
        //$$ if (client.level == null || client.player == null || client.options.hideGui) {
            //$$ return;
        //$$ }
//$$
        //$$ OverlayState state = resolveOverlayState(client, partialTick);
        //$$ if (state != null) {
            //$$ drawPanel(client, graphics, 8, topOffset(), state.lines());
        //$$ }
    //$$ }
//$$
    //$$ private static void drawPanel(Minecraft client, GuiGraphics graphics, int x, int y, Component[] lines) {
        //$$ int maxWidth = 0;
        //$$ for (Component line : lines) {
            //$$ maxWidth = Math.max(maxWidth, client.font.width(line));
        //$$ }
//$$
        //$$ int left = x - 3;
        //$$ int top = y - 3;
        //$$ int right = x + maxWidth + 3;
        //$$ int bottom = y + lines.length * 10 + 1;
        //$$ boolean blurred = ChaosGuiBlurRenderer.blur(graphics, left, top, right - left, bottom - top);
        //$$ graphics.fill(left, top, right, bottom, blurred ? BACKGROUND_COLOR : BACKGROUND_COLOR_NO_BLUR);
        //$$ for (int i = 0; i < lines.length; i++) {
            //$$ graphics.drawString(client.font, lines[i], x, y + i * 10,
                    //$$ i == 0 ? TITLE_COLOR : TEXT_COLOR, true);
        //$$ }
    //$$ }
//$$
    //$$ private static OverlayState resolveOverlayState(Minecraft client, float partialTick) {
        //$$ BlockEntity blockEntity = resolveTargetedBlockEntity(client);
        //$$ if (blockEntity instanceof GeoBlockEntity) {
            //$$ return resolveBlockEntityOverlayState(blockEntity);
        //$$ }
//$$
        //$$ Entity entity = resolveTargetedEntity(client, partialTick);
        //$$ return entity instanceof GeoAnimatable ? resolveEntityOverlayState(client, entity) : null;
    //$$ }
//$$
    //$$ private static BlockEntity resolveTargetedBlockEntity(Minecraft client) {
        //$$ if (!(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            //$$ return null;
        //$$ }
        //$$ return client.level == null ? null : client.level.getBlockEntity(hit.getBlockPos());
    //$$ }
//$$
    //$$ private static Entity resolveTargetedEntity(Minecraft client, float partialTick) {
        //$$ if (client.crosshairPickEntity != null) {
            //$$ return client.crosshairPickEntity;
        //$$ }
        //$$ if (client.hitResult instanceof EntityHitResult hit && hit.getType() == HitResult.Type.ENTITY) {
            //$$ return hit.getEntity();
        //$$ }
        //$$ if (client.level == null || client.gameMode == null) {
            //$$ return null;
        //$$ }
//$$
        //$$ Entity camera = client.getCameraEntity();
        //$$ if (camera == null) {
            //$$ return null;
        //$$ }
//$$
        //$$ double reach = client.gameMode.getPickRange();
        //$$ Vec3 start = camera.getEyePosition(partialTick);
        //$$ Vec3 end = start.add(camera.getViewVector(partialTick).scale(reach));
        //$$ double bestDistanceSquared = currentHitDistanceSquared(start, client.hitResult, reach);
        //$$ Entity bestEntity = null;
        //$$ AABB searchBox = new AABB(start, end).inflate(2.0);
//$$
        //$$ for (Entity entity : client.level.getEntities(camera, searchBox,
                //$$ candidate -> candidate instanceof GeoAnimatable && !candidate.isSpectator())) {
            //$$ Optional<Vec3> hit = entity.getBoundingBox().inflate(0.25d).clip(start, end);
            //$$ if (hit.isPresent()) {
                //$$ double distanceSquared = start.distanceToSqr(hit.get());
                //$$ if (distanceSquared < bestDistanceSquared) {
                    //$$ bestDistanceSquared = distanceSquared;
                    //$$ bestEntity = entity;
                //$$ }
            //$$ }
        //$$ }
        //$$ return bestEntity;
    //$$ }
//$$
    //$$ private static OverlayState resolveEntityOverlayState(Minecraft client, Entity entity) {
        //$$ DiagnosticState state = resolveEntityDiagnosticState(client, entity);
        //$$ Component[] lines = new Component[]{
                //$$ Component.translatable("chaoslib.sodium.debug.title"),
                //$$ Component.translatable("chaoslib.sodium.debug.target", entity.getDisplayName()),
                //$$ Component.translatable("chaoslib.sodium.debug.preparation_path", pathText(state)),
                //$$ Component.translatable("chaoslib.sodium.debug.gpu_path_supported",
                        //$$ yesNo(state.gpuPathSupported())),
                //$$ Component.translatable("chaoslib.sodium.debug.gpu_live_path_available",
                        //$$ yesNo(state.gpuLiveCapable()))
        //$$ };
        //$$ return new OverlayState(state.shouldShowReason() ? appendReason(lines, state.reasonKey()) : lines);
    //$$ }
//$$
    //$$ private static OverlayState resolveBlockEntityOverlayState(BlockEntity blockEntity) {
        //$$ ChaosSodiumBlockEntityOptionRegistry.Entry entry =
                //$$ ChaosSodiumBlockEntityOptionRegistry.get(blockEntity.getClass().getName());
        //$$ if (entry == null) {
            //$$ return null;
        //$$ }
//$$
        //$$ DiagnosticState state = resolveBlockEntityDiagnosticState(blockEntity);
        //$$ ChaosSodiumGpuSkinningMode mode = ChaosSodiumBlockEntitySettings.resolveGpuSkinningMode(blockEntity);
        //$$ Component[] lines = new Component[]{
                //$$ Component.translatable("chaoslib.sodium.debug.title"),
                //$$ Component.translatable("chaoslib.sodium.debug.target", entry.displayName()),
                //$$ Component.translatable("chaoslib.sodium.debug.render_backend",
                        //$$ ChaosBlockEntityRenderDispatch.get(blockEntity).backend().displayText()),
                //$$ Component.translatable("chaoslib.sodium.debug.skinning",
                        //$$ Component.translatable("chaoslib.sodium.debug.skinning_effective", mode.displayText(),
                                //$$ pathText(state))),
                //$$ Component.translatable("chaoslib.sodium.debug.preparation_path", pathText(state)),
                //$$ Component.translatable("chaoslib.sodium.debug.gpu_path_supported",
                        //$$ yesNo(state.gpuPathSupported())),
                //$$ Component.translatable("chaoslib.sodium.debug.gpu_live_path_available",
                        //$$ yesNo(state.gpuLiveCapable()))
        //$$ };
        //$$ return new OverlayState(state.shouldShowReason() ? appendReason(lines, state.reasonKey()) : lines);
    //$$ }
//$$
    //$$ @SuppressWarnings({"rawtypes", "unchecked"})
    //$$ private static DiagnosticState resolveEntityDiagnosticState(Minecraft client, Entity entity) {
        //$$ Snapshot snapshot = SNAPSHOTS.get(entity.getClass().getName());
        //$$ if (snapshot != null) {
            //$$ return snapshotToDiagnostic(snapshot);
        //$$ }
//$$
        //$$ EntityRenderer renderer = client.getEntityRenderDispatcher().getRenderer(entity);
        //$$ if (!(renderer instanceof GeoEntityRenderer geoRenderer)) {
            //$$ return new DiagnosticState("UNSEEN", false, false, "renderer_not_geo");
        //$$ }
//$$
        //$$ GeoModel model = geoRenderer.getGeoModel();
        //$$ BakedGeoModel bakedModel = model.getBakedModel(model.getModelResource((GeoAnimatable) entity));
        //$$ boolean gpuPathSupported = ChaosGpuRenderRuntime.isGpuPathSupported(bakedModel);
        //$$ ChaosGpuGeoMesh mesh = ChaosGpuGeoMesh.getOrCreate(bakedModel);
        //$$ if (model.requiresCpuPoseSampling((GeoAnimatable) entity, mesh)) {
            //$$ return new DiagnosticState("CPU", false, false, "custom_cpu_pose");
        //$$ }
        //$$ return fromGpuSupport(gpuPathSupported,
                //$$ model.getGpuLiveRenderAnimationSupport((GeoAnimatable) entity, mesh));
    //$$ }
//$$
    //$$ @SuppressWarnings({"rawtypes", "unchecked"})
    //$$ private static DiagnosticState resolveBlockEntityDiagnosticState(BlockEntity blockEntity) {
        //$$ Snapshot snapshot = SNAPSHOTS.get(blockEntity.getClass().getName());
        //$$ if (snapshot != null) {
            //$$ return snapshotToDiagnostic(snapshot);
        //$$ }
//$$
        //$$ BlockEntityRenderer renderer = Minecraft.getInstance().getBlockEntityRenderDispatcher()
                //$$ .getRenderer(blockEntity);
        //$$ if (!(renderer instanceof GeoBlockRenderer geoRenderer)) {
            //$$ return new DiagnosticState("UNSEEN", false, false, "renderer_not_geo");
        //$$ }
//$$
        //$$ try {
            //$$ GeoModel model = geoRenderer.getGeoModel();
            //$$ BakedGeoModel bakedModel = model.getBakedModel(model.getModelResource((GeoAnimatable) blockEntity));
            //$$ boolean gpuPathSupported = ChaosGpuRenderRuntime.isGpuPathSupported(bakedModel);
            //$$ ChaosGpuGeoMesh mesh = ChaosGpuGeoMesh.getOrCreate(bakedModel);
            //$$ if (ChaosSodiumBlockEntitySettings.resolveGpuSkinningMode(blockEntity)
                    //$$ == ChaosSodiumGpuSkinningMode.FORCE_CPU) {
                //$$ return new DiagnosticState("CPU", false, false, "forced_cpu");
            //$$ }
            //$$ return fromGpuSupport(gpuPathSupported,
                    //$$ model.getGpuLiveRenderAnimationSupport((GeoAnimatable) blockEntity, mesh));
        //$$ } catch (Throwable ignored) {
            //$$ return new DiagnosticState("UNSEEN", false, false, "not_rendered_yet");
        //$$ }
    //$$ }
//$$
    //$$ private static DiagnosticState fromGpuSupport(boolean gpuPathSupported,
                                                  //$$ GeoModel.GpuLiveRenderAnimationSupport support) {
        //$$ return switch (support) {
            //$$ case NO_ANIMATION_DATA_AND_NO_GPU_PROCEDURAL ->
                    //$$ new DiagnosticState("NONE", gpuPathSupported, false, "no_animation");
            //$$ case CUSTOM_CPU_POSE -> new DiagnosticState("CPU", false, false, "custom_cpu_pose");
            //$$ case ANIMATION_RESOURCE_REQUIRES_CPU ->
                    //$$ new DiagnosticState("CPU", gpuPathSupported, false, "animation_requires_cpu");
            //$$ case GPU_PROCEDURAL_ONLY, GPU_LIVE_SAFE -> gpuPathSupported
                    //$$ ? new DiagnosticState("GPU_LIVE", true, true, "gpu_animation")
                    //$$ : new DiagnosticState("CPU", false, false, "gpu_backend_unavailable");
        //$$ };
    //$$ }
//$$
    //$$ private static DiagnosticState snapshotToDiagnostic(Snapshot snapshot) {
        //$$ String reason = switch (snapshot.path()) {
            //$$ case "UNSEEN" -> "not_rendered_yet";
            //$$ case "NONE" -> "no_animation";
            //$$ default -> snapshot.reasonKey();
        //$$ };
        //$$ return new DiagnosticState(snapshot.path(), snapshot.gpuPathSupported(), snapshot.gpuLiveCapable(),
                //$$ reason);
    //$$ }
//$$
    //$$ private static Component pathText(DiagnosticState state) {
        //$$ return Component.translatable("chaoslib.sodium.debug.path." + state.path().toLowerCase());
    //$$ }
//$$
    //$$ private static Component yesNo(boolean value) {
        //$$ return Component.translatable(value ? "chaoslib.sodium.debug.yes" : "chaoslib.sodium.debug.no");
    //$$ }
//$$
    //$$ private static double currentHitDistanceSquared(Vec3 start, HitResult hitResult, double reach) {
        //$$ return hitResult == null || hitResult.getType() == HitResult.Type.MISS
                //$$ ? reach * reach : start.distanceToSqr(hitResult.getLocation());
    //$$ }
//$$
    //$$ private static Component[] appendReason(Component[] lines, String reasonKey) {
        //$$ Component[] extended = new Component[lines.length + 1];
        //$$ System.arraycopy(lines, 0, extended, 0, lines.length);
        //$$ extended[lines.length] = Component.translatable("chaoslib.sodium.debug.reason",
                //$$ Component.translatable("chaoslib.sodium.debug.reason." + reasonKey));
        //$$ return extended;
    //$$ }
//$$
    //$$ private record OverlayState(Component[] lines) {
    //$$ }
//$$
    //$$ private record DiagnosticState(String path, boolean gpuPathSupported, boolean gpuLiveCapable,
            //$$ String reasonKey) {
        //$$ private boolean shouldShowReason() {
            //$$ return !"runtime".equals(this.reasonKey) && !"gpu_animation".equals(this.reasonKey);
        //$$ }
    //$$ }
//$$
    //$$ private record Snapshot(ChaosSodiumGpuSkinningMode mode, String path, boolean gpuPathSupported,
                            //$$ boolean gpuLiveCapable, String reasonKey) {
    //$$ }
//$$ }
//#endif
