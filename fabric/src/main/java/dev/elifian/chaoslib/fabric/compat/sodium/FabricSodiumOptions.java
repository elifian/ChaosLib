//#if MC < 1.21.1
//$$ package dev.elifian.chaoslib.fabric.compat.sodium;
//$$
//$$ import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumGpuSkinningMode;
//$$ import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumOptionsStorage;
//$$ import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumBlockEntityOptionRegistry;
//$$
//$$ import com.google.common.collect.ImmutableList;
//$$ import dev.elifian.chaoslib.common.config.ChaosAmdRenderingSafetyMode;
//$$ import dev.elifian.chaoslib.common.config.ChaosLibClientOptions;
//$$ import dev.elifian.chaoslib.common.config.ChaosLibObjectOverride;
//$$ import dev.elifian.chaoslib.common.config.ChaosLibRenderingOptions;
//$$ import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuDriverInfo;
//$$ import me.jellysquid.mods.sodium.client.gui.options.OptionFlag;
//$$ import me.jellysquid.mods.sodium.client.gui.options.OptionGroup;
//$$ import me.jellysquid.mods.sodium.client.gui.options.OptionImpact;
//$$ import me.jellysquid.mods.sodium.client.gui.options.OptionImpl;
//$$ import me.jellysquid.mods.sodium.client.gui.options.OptionPage;
//$$ import me.jellysquid.mods.sodium.client.gui.options.control.CyclingControl;
//$$ import me.jellysquid.mods.sodium.client.gui.options.control.SliderControl;
//$$ import me.jellysquid.mods.sodium.client.gui.options.control.TickBoxControl;
//$$ import net.minecraft.network.chat.Component;
//$$
//$$ import java.util.ArrayList;
//$$ import java.util.List;
//$$ import java.util.function.BiConsumer;
//$$ import java.util.function.Function;
//$$
//$$ /** Sodium 0.5 adapter; this version predates Sodium's public config entry-point API. */
//$$ public final class FabricSodiumOptions {
    //$$ private FabricSodiumOptions() {}
//$$
    //$$ public static List<OptionPage> createPages() {
        //$$ List<OptionPage> pages = new ArrayList<>();
        //$$ pages.add(new OptionPage(Component.translatable("chaoslib.sodium.page.block_entity_rendering"),
                //$$ ImmutableList.of(globalGroup())));
        //$$ List<OptionGroup> individual = individualGroups();
        //$$ if (!individual.isEmpty()) {
            //$$ pages.add(new OptionPage(Component.translatable(
                    //$$ "chaoslib.sodium.page.block_entity_rendering_individual"),
                    //$$ ImmutableList.copyOf(individual)));
        //$$ }
        //$$ return pages;
    //$$ }
//$$
    //$$ private static OptionGroup globalGroup() {
        //$$ ChaosSodiumOptionsStorage storage = new ChaosSodiumOptionsStorage();
        //$$ return OptionGroup.createBuilder()
                //$$ .add(bool(storage, "debug_overlay", (o, v) -> o.sodium.showDebugOverlay = v,
                        //$$ o -> o.sodium.showDebugOverlay, OptionImpact.LOW))
                //$$ .add(bool(storage, "block_zones", (o, v) -> o.sodium.showBlockZones = v,
                        //$$ o -> o.sodium.showBlockZones, OptionImpact.LOW))
                //$$ .add(bool(storage, "lod", (o, v) -> o.rendering.lod = v, o -> o.rendering.lod,
                        //$$ OptionImpact.MEDIUM))
                //$$ .add(bool(storage, "occlusion_culling", (o, v) -> o.rendering.occlusionCulling = v,
                        //$$ o -> o.rendering.occlusionCulling, OptionImpact.HIGH))
                //$$ .add(OptionImpl.createBuilder(Integer.class, storage)
                        //$$ .setName(Component.translatable("chaoslib.sodium.option.block_render_distance"))
                        //$$ .setTooltip(Component.translatable("chaoslib.sodium.option.block_render_distance.tooltip"))
                        //$$ .setBinding((o, v) -> o.rendering.blockRenderDistance = v,
                                //$$ o -> o.rendering.blockRenderDistance)
                        //$$ .setControl(option -> new SliderControl(option,
                                //$$ ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_STEP,
                                //$$ ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_UNLIMITED,
                                //$$ ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_STEP,
                                //$$ FabricSodiumOptions::formatBlockDistance))
                        //$$ .setImpact(OptionImpact.HIGH).build())
                //$$ .add(OptionImpl.createBuilder(ChaosAmdRenderingSafetyMode.class, storage)
                        //$$ .setName(Component.translatable("chaoslib.config.option.amd_rendering_safety_mode"))
                        //$$ .setTooltip(Component.translatable(
                                //$$ "chaoslib.config.option.amd_rendering_safety_mode.tooltip"))
                        //$$ .setBinding((o, v) -> o.rendering.amdRenderingSafetyMode = v,
                                //$$ o -> o.rendering.amdRenderingSafetyMode)
                        //$$ .setControl(option -> new CyclingControl<>(option, ChaosAmdRenderingSafetyMode.class,
                                //$$ amdNames()))
                        //$$ .setEnabled(ChaosGpuDriverInfo.isAmdAtiRadeon())
                        //$$ .setImpact(OptionImpact.HIGH)
                        //$$ .setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE).build()).build();
    //$$ }
//$$
    //$$ private static Component formatBlockDistance(int value) {
        //$$ if (value >= ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_UNLIMITED) {
            //$$ return Component.translatable("chaoslib.sodium.option.block_render_distance.unlimited");
        //$$ }
        //$$ if (value >= ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_CHUNKS) {
            //$$ return Component.translatable("chaoslib.sodium.option.block_render_distance.chunks");
        //$$ }
        //$$ if (value == ChaosLibRenderingOptions.DEFAULT_BLOCK_RENDER_DISTANCE) {
            //$$ return Component.translatable("chaoslib.sodium.option.block_render_distance.default", value);
        //$$ }
        //$$ return Component.translatable("chaoslib.sodium.option.block_render_distance.value", value);
    //$$ }
//$$
    //$$ private static Component[] amdNames() {
        //$$ ChaosAmdRenderingSafetyMode[] values = ChaosAmdRenderingSafetyMode.values();
        //$$ Component[] names = new Component[values.length];
        //$$ for (int i = 0; i < values.length; i++) names[i] = values[i].displayText();
        //$$ return names;
    //$$ }
//$$
    //$$ private static List<OptionGroup> individualGroups() {
        //$$ ChaosSodiumOptionsStorage storage = new ChaosSodiumOptionsStorage();
        //$$ List<OptionGroup> result = new ArrayList<>();
        //$$ for (ChaosSodiumBlockEntityOptionRegistry.Entry entry : ChaosSodiumBlockEntityOptionRegistry.entries()) {
            //$$ result.add(OptionGroup.createBuilder()
                    //$$ .add(bool(storage, entry.displayName(),
                            //$$ Component.translatable("chaoslib.sodium.option.object_override.tooltip"),
                            //$$ (o, v) -> object(o, entry).enabled = v,
                            //$$ o -> object(o, entry).enabled, true))
                    //$$ .add(OptionImpl.createBuilder(ChaosSodiumGpuSkinningMode.class, storage)
                            //$$ .setName(Component.translatable("chaoslib.sodium.option.skinning_mode"))
                            //$$ .setTooltip(Component.translatable("chaoslib.sodium.option.skinning_mode.tooltip"))
                            //$$ .setBinding((o, v) -> object(o, entry).gpuSkinningMode = v,
                                    //$$ o -> object(o, entry).gpuSkinningMode)
                            //$$ .setControl(option -> new CyclingControl<>(option, ChaosSodiumGpuSkinningMode.class,
                                    //$$ skinningNames())).setImpact(OptionImpact.HIGH)
                            //$$ .setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE).build()).build());
        //$$ }
        //$$ return result;
    //$$ }
//$$
    //$$ private static OptionImpl<ChaosLibClientOptions, Boolean> bool(ChaosSodiumOptionsStorage storage, String key,
            //$$ BiConsumer<ChaosLibClientOptions, Boolean> setter, Function<ChaosLibClientOptions, Boolean> getter,
            //$$ OptionImpact impact) {
        //$$ return OptionImpl.createBuilder(Boolean.class, storage)
                //$$ .setName(Component.translatable("chaoslib.sodium.option." + key))
                //$$ .setTooltip(Component.translatable("chaoslib.sodium.option." + key + ".tooltip"))
                //$$ .setBinding(setter, getter).setControl(TickBoxControl::new).setImpact(impact).build();
    //$$ }
//$$
    //$$ private static OptionImpl<ChaosLibClientOptions, Boolean> bool(ChaosSodiumOptionsStorage storage,
            //$$ Component name, Component tooltip, BiConsumer<ChaosLibClientOptions, Boolean> setter,
            //$$ Function<ChaosLibClientOptions, Boolean> getter, boolean rendererUpdate) {
        //$$ OptionImpl.Builder<ChaosLibClientOptions, Boolean> builder = OptionImpl.createBuilder(Boolean.class,
                //$$ storage)
                //$$ .setName(name).setTooltip(tooltip).setBinding(setter, getter)
                //$$ .setControl(TickBoxControl::new).setImpact(rendererUpdate ? OptionImpact.HIGH : OptionImpact.LOW);
        //$$ return rendererUpdate ? builder.setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE).build() : builder.build();
    //$$ }
//$$
//$$
    //$$ private static ChaosLibObjectOverride object(ChaosLibClientOptions options,
            //$$ ChaosSodiumBlockEntityOptionRegistry.Entry entry) {
        //$$ return options.sodium.getOrCreateObjectOverride(entry.key());
    //$$ }
//$$
//$$
    //$$ private static Component[] skinningNames() {
        //$$ ChaosSodiumGpuSkinningMode[] values = ChaosSodiumGpuSkinningMode.values();
        //$$ Component[] names = new Component[values.length];
        //$$ for (int i = 0; i < values.length; i++) names[i] = values[i].displayText();
        //$$ return names;
    //$$ }
//$$ }
//#endif
