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
//$$ import me.jellysquid.mods.sodium.client.gui.options.control.ControlValueFormatter;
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
            //$$ pages.add(new OptionPage(Component.translatable("chaoslib.sodium.page.block_entity_rendering_individual"),
                    //$$ ImmutableList.copyOf(individual)));
        //$$ }
        //$$ return pages;
    //$$ }
//$$
    //$$ private static OptionGroup globalGroup() {
        //$$ ChaosSodiumOptionsStorage storage = new ChaosSodiumOptionsStorage();
        //$$ return OptionGroup.createBuilder()
                //$$ .add(bool(storage, "enable_forced_block_entity_distances",
                        //$$ (o, v) -> o.sodium.enableForcedBlockEntityDistances = v,
                        //$$ o -> o.sodium.enableForcedBlockEntityDistances, true))
                //$$ .add(radius(storage, "forced_freeze_radius",
                        //$$ (o, v) -> o.sodium.forcedFreezeRadius = v, o -> o.sodium.forcedFreezeRadius))
                //$$ .add(radius(storage, "forced_modeldata_radius",
                        //$$ (o, v) -> o.sodium.forcedModelDataRadius = v, o -> o.sodium.forcedModelDataRadius))
                //$$ .add(bool(storage, "keep_frozen_live_bones_on_ber",
                        //$$ (o, v) -> o.sodium.keepFrozenLiveBonesOnBer = v,
                        //$$ o -> o.sodium.keepFrozenLiveBonesOnBer, true))
                //$$ .add(bool(storage, "debug_overlay", (o, v) -> o.sodium.showDebugOverlay = v,
                        //$$ o -> o.sodium.showDebugOverlay, false)).build();
    //$$ }
//$$
    //$$ private static List<OptionGroup> individualGroups() {
        //$$ ChaosSodiumOptionsStorage storage = new ChaosSodiumOptionsStorage();
        //$$ List<OptionGroup> result = new ArrayList<>();
        //$$ for (ChaosSodiumBlockEntityOptionRegistry.Entry entry : ChaosSodiumBlockEntityOptionRegistry.entries()) {
            //$$ int freeze = storedRadius(entry.defaultFreezeRadius());
            //$$ int modelData = storedRadius(entry.defaultModelDataRadius());
            //$$ result.add(OptionGroup.createBuilder()
                    //$$ .add(bool(storage, entry.displayName(),
                            //$$ Component.translatable("chaoslib.sodium.option.object_override.tooltip"),
                            //$$ (o, v) -> object(o, entry, freeze, modelData).enabled = v,
                            //$$ o -> object(o, entry, freeze, modelData).enabled, true))
                    //$$ .add(radius(storage, "forced_freeze_radius",
                            //$$ (o, v) -> object(o, entry, freeze, modelData).freezeRadius = v,
                            //$$ o -> object(o, entry, freeze, modelData).freezeRadius))
                    //$$ .add(radius(storage, "forced_modeldata_radius",
                            //$$ (o, v) -> object(o, entry, freeze, modelData).modelDataRadius = v,
                            //$$ o -> object(o, entry, freeze, modelData).modelDataRadius))
                    //$$ .add(bool(storage, "keep_frozen_live_bones_on_ber",
                            //$$ (o, v) -> object(o, entry, freeze, modelData).keepAnimatedBones = v,
                            //$$ o -> object(o, entry, freeze, modelData).keepAnimatedBones, true))
                    //$$ .add(OptionImpl.createBuilder(ChaosSodiumGpuSkinningMode.class, storage)
                            //$$ .setName(Component.translatable("chaoslib.sodium.option.skinning_mode"))
                            //$$ .setTooltip(Component.translatable("chaoslib.sodium.option.skinning_mode.tooltip"))
                            //$$ .setBinding((o, v) -> object(o, entry, freeze, modelData).gpuSkinningMode = v,
                                    //$$ o -> object(o, entry, freeze, modelData).gpuSkinningMode)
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
    //$$ private static OptionImpl<ChaosLibClientOptions, Integer> radius(ChaosSodiumOptionsStorage storage, String key,
            //$$ BiConsumer<ChaosLibClientOptions, Integer> setter, Function<ChaosLibClientOptions, Integer> getter) {
        //$$ ControlValueFormatter formatter = value -> value == 0
                //$$ ? Component.translatable("chaoslib.sodium.option.radius.unlimited")
                //$$ : Component.translatable("chaoslib.sodium.option.radius.value", value);
        //$$ return OptionImpl.createBuilder(Integer.class, storage)
                //$$ .setName(Component.translatable("chaoslib.sodium.option." + key))
                //$$ .setTooltip(Component.translatable("chaoslib.sodium.option." + key + ".tooltip"))
                //$$ .setBinding(setter, getter).setControl(o -> new SliderControl(o, 0, 256, 1, formatter))
                //$$ .setImpact(OptionImpact.HIGH).setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE).build();
    //$$ }
//$$
    //$$ private static ChaosLibObjectOverride object(ChaosLibClientOptions options,
            //$$ ChaosSodiumBlockEntityOptionRegistry.Entry entry, int freeze, int modelData) {
        //$$ return options.sodium.getOrCreateObjectOverride(entry.key(), freeze, modelData);
    //$$ }
//$$
    //$$ private static int storedRadius(double radius) {
        //$$ return Double.isFinite(radius) ? Math.max(0, (int) Math.round(radius)) : 0;
    //$$ }
//$$
    //$$ private static Component[] skinningNames() {
        //$$ ChaosSodiumGpuSkinningMode[] values = ChaosSodiumGpuSkinningMode.values();
        //$$ Component[] names = new Component[values.length];
        //$$ for (int i = 0; i < values.length; i++) names[i] = values[i].displayText();
        //$$ return names;
    //$$ }
//$$ }
//#endif
