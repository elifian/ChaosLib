package dev.elifian.chaoslib.compat.embeddium;

import dev.elifian.chaoslib.api.animatable.GeoAnimatable;
import dev.elifian.chaoslib.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.api.model.GeoModel;
import dev.elifian.chaoslib.api.renderer.GeoBlockRenderer;
import dev.elifian.chaoslib.api.renderer.GeoEntityRenderer;
import dev.elifian.chaoslib.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.client.render.ChaosGuiBlurRenderer;
import dev.elifian.chaoslib.compat.chloride.ChlorideCompat;
import dev.elifian.chaoslib.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.gpu.render.ChaosGpuRenderRuntime;
import dev.elifian.chaoslib.mixin.compat.embeddium.ConsoleActiveMessageAccessor;
import dev.elifian.chaoslib.mixin.compat.embeddium.ConsoleRendererAccessor;
import dev.elifian.chaoslib.renderer.block.ChaosBlockEntityRenderDispatch;
import me.jellysquid.mods.sodium.client.gui.console.ConsoleRenderer;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.IEventBus;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@OnlyIn(Dist.CLIENT)
public final class ChaosEmbeddiumDebugOverlay {
    private static final String OVERLAY_ID = "chaoslib_embeddium_debug";
    private static final Map<String, Snapshot> SNAPSHOTS = new ConcurrentHashMap<>();
    private static final int TEXT_COLOR = 0xFFE0E0E0;
    private static final int TITLE_COLOR = 0xFFFF8080;
    private static final int BACKGROUND_COLOR = 0x66000000;
    private static final int BACKGROUND_COLOR_NO_BLUR = 0x90000000;

    private ChaosEmbeddiumDebugOverlay() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(ChaosEmbeddiumDebugOverlay::onRegisterGuiOverlays);
    }

    public static int resolveTopLeftReservedOffset() {
        if (!ChaosLibClientConfig.embeddium().showDebugOverlay) {
            return 0;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null || client.options.hudHidden || client.options.debugEnabled) {
            return 0;
        }

        OverlayState state = resolveOverlayState(client);
        if (state == null) {
            return 0;
        }

        int y = 8 + resolveEmbeddiumConsoleOffset(client) + resolveChlorideFpsOffset(client);
        return y + state.lines().length * 10 + 5;
    }

    public static void recordBlockEntityDecision(BlockEntity blockEntity, ChaosEmbeddiumGpuSkinningMode mode, String path, boolean gpuPathSupported, boolean gpuLiveCapable, String reasonKey) {
        SNAPSHOTS.put(blockEntity.getClass().getName(), new Snapshot(mode, path, gpuPathSupported, gpuLiveCapable, reasonKey));
    }

    public static void recordEntityDecision(Entity entity, String path, boolean gpuPathSupported, boolean gpuLiveCapable, String reasonKey) {
        SNAPSHOTS.put(entity.getClass().getName(), new Snapshot(null, path, gpuPathSupported, gpuLiveCapable, reasonKey));
    }

    private static void onRegisterGuiOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.DEBUG_TEXT.id(), OVERLAY_ID, ChaosEmbeddiumDebugOverlay::renderOverlay);
    }

    private static void renderOverlay(ForgeGui gui, DrawContext drawContext, float partialTick, int screenWidth, int screenHeight) {
        boolean showDebugOverlay = ChaosLibClientConfig.embeddium().showDebugOverlay;
        ChaosBlockEntityRenderDispatch.setDiagnosticsEnabled(showDebugOverlay);
        if (!showDebugOverlay) {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null || client.options.hudHidden || client.options.debugEnabled) {
            return;
        }

        OverlayState state = resolveOverlayState(client);
        if (state == null) {
            return;
        }

        int x = 8;
        int y = 8 + resolveEmbeddiumConsoleOffset(client) + resolveChlorideFpsOffset(client);
        drawPanel(client, drawContext, x, y, state.lines());
    }

    private static void drawPanel(MinecraftClient client, DrawContext drawContext, int x, int y, Text[] lines) {
        int lineHeight = 10;
        int maxWidth = 0;
        for (Text line : lines) {
            maxWidth = Math.max(maxWidth, client.textRenderer.getWidth(line));
        }

        int left = x - 3;
        int top = y - 3;
        int right = x + maxWidth + 3;
        int bottom = y + lines.length * lineHeight + 1;
        boolean blurred = ChaosGuiBlurRenderer.blur(drawContext, left, top, right - left, bottom - top);
        drawContext.fill(left, top, right, bottom, blurred ? BACKGROUND_COLOR : BACKGROUND_COLOR_NO_BLUR);
        for (int i = 0; i < lines.length; i++) {
            drawContext.drawText(client.textRenderer, lines[i], x, y + i * lineHeight, i == 0 ? TITLE_COLOR : TEXT_COLOR, true);
        }
    }

    private static BlockEntity resolveTargetedBlockEntity(MinecraftClient client) {
        if (!(client.crosshairTarget instanceof BlockHitResult blockHit) || blockHit.getType() != HitResult.Type.BLOCK) {
            return null;
        }

        return client.world == null ? null : client.world.getBlockEntity(blockHit.getBlockPos());
    }

    private static Entity resolveTargetedEntity(MinecraftClient client) {
        if (client.targetedEntity != null) {
            return client.targetedEntity;
        }

        if (client.crosshairTarget instanceof EntityHitResult entityHit && entityHit.getType() == HitResult.Type.ENTITY) {
            return entityHit.getEntity();
        }

        if (client.world == null || client.interactionManager == null) {
            return null;
        }

        Entity cameraEntity = client.getCameraEntity();
        if (cameraEntity == null) {
            return null;
        }

        float tickDelta = client.getTickDelta();
        double reach = client.interactionManager.getReachDistance();
        Vec3d start = cameraEntity.getCameraPosVec(tickDelta);
        Vec3d end = start.add(cameraEntity.getRotationVec(tickDelta).multiply(reach));
        double bestDistanceSquared = currentHitDistanceSquared(start, client.crosshairTarget, reach);
        Entity bestEntity = null;
        Box searchBox = new Box(start, end).expand(2.0);

        for (Entity entity : client.world.getOtherEntities(cameraEntity, searchBox, candidate -> candidate instanceof GeoAnimatable && !candidate.isSpectator())) {
            Box hitbox = entity.getBoundingBox().expand(0.25d);
            var hit = hitbox.raycast(start, end);
            if (hit.isEmpty()) {
                continue;
            }

            double hitDistanceSquared = start.squaredDistanceTo(hit.get());
            if (hitDistanceSquared < bestDistanceSquared) {
                bestDistanceSquared = hitDistanceSquared;
                bestEntity = entity;
            }
        }

        return bestEntity;
    }

    private static OverlayState resolveEntityOverlayState(MinecraftClient client, Entity entity) {
        DiagnosticState state = resolveEntityDiagnosticState(client, entity);
        Text[] lines = new Text[]{Text.translatable("chaoslib.embeddium.debug.title"), Text.translatable("chaoslib.embeddium.debug.target", entity.getDisplayName()), Text.translatable("chaoslib.embeddium.debug.preparation_path", Text.translatable("chaoslib.embeddium.debug.path." + state.path().toLowerCase())), Text.translatable("chaoslib.embeddium.debug.gpu_path_supported", yesNo(state.gpuPathSupported())), Text.translatable("chaoslib.embeddium.debug.gpu_live_path_available", yesNo(state.gpuLiveCapable()))};
        if (state.shouldShowReason()) {
            lines = appendReason(lines, state.reasonKey());
        }
        return new OverlayState(lines);
    }

    private static OverlayState resolveOverlayState(MinecraftClient client) {
        if (client.world == null || client.player == null) {
            return null;
        }

        BlockEntity blockEntity = resolveTargetedBlockEntity(client);
        if (blockEntity instanceof GeoBlockEntity) {
            return resolveBlockEntityOverlayState(blockEntity);
        }

        Entity entity = resolveTargetedEntity(client);
        if (entity instanceof GeoAnimatable) {
            return resolveEntityOverlayState(client, entity);
        }

        return null;
    }

    private static OverlayState resolveBlockEntityOverlayState(BlockEntity blockEntity) {
        ChaosEmbeddiumBlockEntityOptionRegistry.Entry entry = ChaosEmbeddiumBlockEntityOptionRegistry.get(blockEntity.getClass().getName());
        if (entry == null) {
            return null;
        }

        DiagnosticState state = resolveBlockEntityDiagnosticState(blockEntity);
        ChaosBlockEntityRenderDispatch.Snapshot renderSnapshot = ChaosBlockEntityRenderDispatch.get(blockEntity);
        ChaosEmbeddiumGpuSkinningMode mode = ChaosEmbeddiumBlockEntitySettings.resolveGpuSkinningMode(blockEntity);
        Text[] lines = new Text[]{Text.translatable("chaoslib.embeddium.debug.title"), Text.translatable("chaoslib.embeddium.debug.target", entry.displayName()), Text.translatable("chaoslib.embeddium.debug.render_backend", renderSnapshot.backend().displayText()), Text.translatable("chaoslib.embeddium.debug.skinning", effectiveSkinningText(mode, state)), Text.translatable("chaoslib.embeddium.debug.preparation_path", Text.translatable("chaoslib.embeddium.debug.path." + state.path().toLowerCase())), Text.translatable("chaoslib.embeddium.debug.gpu_path_supported", yesNo(state.gpuPathSupported())), Text.translatable("chaoslib.embeddium.debug.gpu_live_path_available", yesNo(state.gpuLiveCapable()))};
        if (state.shouldShowReason()) {
            lines = appendReason(lines, state.reasonKey());
        }
        return new OverlayState(lines);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static DiagnosticState resolveEntityDiagnosticState(MinecraftClient client, Entity entity) {
        Snapshot snapshot = SNAPSHOTS.get(entity.getClass().getName());
        if (snapshot != null) {
            return snapshotToDiagnostic(snapshot);
        }

        EntityRenderer renderer = client.getEntityRenderDispatcher().getRenderer(entity);
        if (!(renderer instanceof GeoEntityRenderer geoRenderer)) {
            return new DiagnosticState("UNSEEN", false, false, "renderer_not_geo");
        }

        GeoModel model = geoRenderer.getGeoModel();
        BakedGeoModel bakedModel = model.getBakedModel(model.getModelResource((GeoAnimatable) entity));
        boolean gpuPathSupported = ChaosGpuRenderRuntime.isGpuPathSupported(bakedModel);
        ChaosGpuGeoMesh mesh = ChaosGpuGeoMesh.getOrCreate(bakedModel);
        if (model.requiresCpuPoseSampling((GeoAnimatable) entity, mesh)) {
            return new DiagnosticState("CPU", false, false, "custom_cpu_pose");
        }

        GeoModel.GpuLiveRenderAnimationSupport support = model.getGpuLiveRenderAnimationSupport((GeoAnimatable) entity, mesh);
        return fromGpuSupport("entity", gpuPathSupported, support);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static DiagnosticState resolveBlockEntityDiagnosticState(BlockEntity blockEntity) {
        Snapshot snapshot = SNAPSHOTS.get(blockEntity.getClass().getName());
        if (snapshot != null) {
            return snapshotToDiagnostic(snapshot);
        }

        BlockEntityRenderer renderer = MinecraftClient.getInstance().getBlockEntityRenderDispatcher().get(blockEntity);
        if (!(renderer instanceof GeoBlockRenderer geoRenderer)) {
            return new DiagnosticState("UNSEEN", false, false, "renderer_not_geo");
        }

        try {
            GeoModel model = geoRenderer.getGeoModel();
            BakedGeoModel bakedModel = model.getBakedModel(model.getModelResource((GeoAnimatable) blockEntity));
            boolean gpuPathSupported = ChaosGpuRenderRuntime.isGpuPathSupported(bakedModel);
            ChaosGpuGeoMesh mesh = ChaosGpuGeoMesh.getOrCreate(bakedModel);
            GeoModel.GpuLiveRenderAnimationSupport support = model.getGpuLiveRenderAnimationSupport((GeoAnimatable) blockEntity, mesh);
            ChaosEmbeddiumGpuSkinningMode mode = ChaosEmbeddiumBlockEntitySettings.resolveGpuSkinningMode(blockEntity);
            if (mode == ChaosEmbeddiumGpuSkinningMode.FORCE_CPU) {
                return new DiagnosticState("CPU", false, false, "forced_cpu");
            }

            return fromGpuSupport("block_entity", gpuPathSupported, support);
        } catch (Throwable throwable) {
            return new DiagnosticState("UNSEEN", false, false, "not_rendered_yet");
        }
    }

    private static DiagnosticState fromGpuSupport(String subject, boolean gpuPathSupported, GeoModel.GpuLiveRenderAnimationSupport support) {
        final DiagnosticState diagnosticState = gpuPathSupported ? new DiagnosticState("GPU_LIVE", true, true, "gpu_animation") : new DiagnosticState("CPU", false, false, "gpu_backend_unavailable");
        return switch (support) {
            case NO_ANIMATION_DATA_AND_NO_GPU_PROCEDURAL ->
                    new DiagnosticState("NONE", gpuPathSupported, false, "no_animation");
            case CUSTOM_CPU_POSE -> new DiagnosticState("CPU", false, false, "custom_cpu_pose");
            case ANIMATION_RESOURCE_REQUIRES_CPU ->
                    new DiagnosticState("CPU", gpuPathSupported, false, "animation_requires_cpu");
            case GPU_PROCEDURAL_ONLY, GPU_LIVE_SAFE -> diagnosticState;
        };
    }

    private static DiagnosticState snapshotToDiagnostic(Snapshot snapshot) {
        if ("UNSEEN".equals(snapshot.path())) {
            return new DiagnosticState(snapshot.path(), snapshot.gpuPathSupported(), snapshot.gpuLiveCapable(), "not_rendered_yet");
        }
        if ("NONE".equals(snapshot.path())) {
            return new DiagnosticState(snapshot.path(), snapshot.gpuPathSupported(), snapshot.gpuLiveCapable(), "no_animation");
        }

        return new DiagnosticState(snapshot.path(), snapshot.gpuPathSupported(), snapshot.gpuLiveCapable(), snapshot.reasonKey());
    }

    private static int resolveEmbeddiumConsoleOffset(MinecraftClient client) {
        ConsoleRenderer renderer = ConsoleRendererAccessor.getInstance();
        if (renderer == null) {
            return 0;
        }

        List<?> activeMessages = ((ConsoleRendererAccessor) renderer).getActiveMessages();
        if (activeMessages == null || activeMessages.isEmpty()) {
            return 0;
        }

        int y = 4;
        for (Object message : activeMessages) {
            Text text = ((ConsoleActiveMessageAccessor) message).getText();
            List<?> wrapped = client.textRenderer.getTextHandler().wrapLines(text, 250, Style.EMPTY);
            int lineCount = Math.max(1, wrapped.size());
            int height = lineCount * 9 + 2;
            y += height;
        }

        return y;
    }

    private static int resolveChlorideFpsOffset(MinecraftClient client) {
        return ChlorideCompat.resolveTopLeftFpsHudOffset(client);
    }

    private static Text yesNo(boolean value) {
        return Text.translatable(value ? "chaoslib.embeddium.debug.yes" : "chaoslib.embeddium.debug.no");
    }

    private static Text effectiveSkinningText(ChaosEmbeddiumGpuSkinningMode mode, DiagnosticState state) {
        return Text.translatable("chaoslib.embeddium.debug.skinning_effective", mode.displayText(), Text.translatable("chaoslib.embeddium.debug.path." + state.path().toLowerCase()));
    }

    private static double currentHitDistanceSquared(Vec3d start, HitResult hitResult, double reach) {
        if (hitResult == null || hitResult.getType() == HitResult.Type.MISS) {
            return reach * reach;
        }

        return start.squaredDistanceTo(hitResult.getPos());
    }

    private record OverlayState(Text[] lines) {
    }

    private record DiagnosticState(String path, boolean gpuPathSupported, boolean gpuLiveCapable, String reasonKey) {
        private boolean shouldShowReason() {
            return switch (this.reasonKey) {
                case "runtime", "gpu_animation" -> false;
                default -> true;
            };
        }
    }

    private static Text[] appendReason(Text[] lines, String reasonKey) {
        Text[] extended = new Text[lines.length + 1];
        System.arraycopy(lines, 0, extended, 0, lines.length);
        extended[lines.length] = Text.translatable("chaoslib.embeddium.debug.reason", Text.translatable("chaoslib.embeddium.debug.reason." + reasonKey));
        return extended;
    }

    private record Snapshot(ChaosEmbeddiumGpuSkinningMode mode, String path, boolean gpuPathSupported,
                            boolean gpuLiveCapable, String reasonKey) {
    }
}
