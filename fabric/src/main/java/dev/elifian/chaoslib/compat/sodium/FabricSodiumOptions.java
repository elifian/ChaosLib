//#if MC < 1.21.1
//$$ package dev.elifian.chaoslib.compat.sodium;
//$$
//$$ import com.google.common.collect.ImmutableList;
//$$ import dev.elifian.chaoslib.config.ChaosLibClientOptions;
//$$ import dev.elifian.chaoslib.config.ChaosLibObjectOverride;
//$$ import me.jellysquid.mods.sodium.client.gui.options.OptionFlag;
//$$ import me.jellysquid.mods.sodium.client.gui.options.OptionGroup;
//$$ import me.jellysquid.mods.sodium.client.gui.options.OptionImpact;
//$$ import me.jellysquid.mods.sodium.client.gui.options.OptionImpl;
//$$ import me.jellysquid.mods.sodium.client.gui.options.OptionPage;
//$$ import me.jellysquid.mods.sodium.client.gui.options.control.CyclingControl;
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
            //$$ pages.add(new OptionPage(Component.translatable("chaoslib.sodium.page.block_entity_rendering_individual"),
                    //$$ ImmutableList.copyOf(individual)));
        //$$ }
        //$$ return pages;
    //$$ }
//$$
    //$$ private static OptionGroup globalGroup() {
        //$$ ChaosSodiumOptionsStorage storage = new ChaosSodiumOptionsStorage();
        //$$ return OptionGroup.createBuilder()
                //$$ .add(bool(storage, "debug_overlay", (o, v) -> o.sodium.showDebugOverlay = v,
                        //$$ o -> o.sodium.showDebugOverlay, false))
                //$$ .add(bool(storage, "block_zones", (o, v) -> o.sodium.showBlockZones = v,
                        //$$ o -> o.sodium.showBlockZones, true))
                //$$ .add(bool(storage, "lod", (o, v) -> o.rendering.lod = v, o -> o.rendering.lod, false)).build();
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
            //$$ boolean rendererUpdate) {
        //$$ return bool(storage, Component.translatable("chaoslib.sodium.option." + key),
                //$$ Component.translatable("chaoslib.sodium.option." + key + ".tooltip"),
                //$$ setter, getter, rendererUpdate);
    //$$ }
//$$
    //$$ private static OptionImpl<ChaosLibClientOptions, Boolean> bool(ChaosSodiumOptionsStorage storage,
            //$$ Component name, Component tooltip, BiConsumer<ChaosLibClientOptions, Boolean> setter,
            //$$ Function<ChaosLibClientOptions, Boolean> getter, boolean rendererUpdate) {
        //$$ OptionImpl.Builder<ChaosLibClientOptions, Boolean> builder = OptionImpl.createBuilder(Boolean.class, storage)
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
