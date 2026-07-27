package dev.elifian.chaoslib.compat.embeddium;

import com.google.common.collect.ImmutableList;
import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.config.ChaosLibClientOptions;
import dev.elifian.chaoslib.config.ChaosLibObjectOverride;
import dev.elifian.chaoslib.compat.sodium.ChaosSodiumBlockEntityOptionRegistry;
import dev.elifian.chaoslib.compat.sodium.ChaosSodiumGpuSkinningMode;
import dev.elifian.chaoslib.compat.sodium.ChaosSodiumOptionsStorage;
import me.jellysquid.mods.sodium.client.gui.options.OptionFlag;
import me.jellysquid.mods.sodium.client.gui.options.OptionGroup;
import me.jellysquid.mods.sodium.client.gui.options.OptionImpact;
import me.jellysquid.mods.sodium.client.gui.options.OptionImpl;
import me.jellysquid.mods.sodium.client.gui.options.OptionPage;
import me.jellysquid.mods.sodium.client.gui.options.control.ControlValueFormatter;
import me.jellysquid.mods.sodium.client.gui.options.control.CyclingControl;
import me.jellysquid.mods.sodium.client.gui.options.control.SliderControl;
import me.jellysquid.mods.sodium.client.gui.options.control.TickBoxControl;
import net.minecraft.network.chat.Component;
import org.embeddedt.embeddium.api.OptionGUIConstructionEvent;
import org.embeddedt.embeddium.client.gui.options.OptionIdentifier;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** Embeddium 1.20.1 adapter for the shared ChaosLib client configuration. */
public final class ChaosEmbeddiumOptions {
    private ChaosEmbeddiumOptions() {}

    public static void register() {
        OptionGUIConstructionEvent.BUS.addListener(ChaosEmbeddiumOptions::addPages);
    }

    private static void addPages(OptionGUIConstructionEvent event) {
        event.addPage(page("block_entity_rendering", "chaoslib.embeddium.page.block_entity_rendering",
                globalGroups()));
        List<OptionGroup> individual = individualGroups();
        if (!individual.isEmpty()) {
            event.addPage(page("block_entity_rendering_individual",
                    "chaoslib.embeddium.page.block_entity_rendering_individual", individual));
        }
    }

    private static OptionPage page(String id, String title, List<OptionGroup> groups) {
        return new OptionPage(OptionIdentifier.create(ChaosLib.MOD_ID, id),
                Component.translatable(title), ImmutableList.copyOf(groups));
    }

    private static List<OptionGroup> globalGroups() {
        ChaosSodiumOptionsStorage storage = new ChaosSodiumOptionsStorage();
        return List.of(OptionGroup.createBuilder().setId(ChaosLib.id("embeddium/global"))
                .add(bool(storage, "enable_forced_block_entity_distances",
                        "chaoslib.embeddium.option.enable_forced_block_entity_distances",
                        "chaoslib.embeddium.option.enable_forced_block_entity_distances.tooltip",
                        (o, v) -> o.sodium.enableForcedBlockEntityDistances = v,
                        o -> o.sodium.enableForcedBlockEntityDistances, true))
                .add(radius(storage, "forced_freeze_radius", "chaoslib.embeddium.option.forced_freeze_radius",
                        "chaoslib.embeddium.option.forced_freeze_radius.tooltip",
                        (o, v) -> o.sodium.forcedFreezeRadius = v, o -> o.sodium.forcedFreezeRadius))
                .add(radius(storage, "forced_modeldata_radius", "chaoslib.embeddium.option.forced_modeldata_radius",
                        "chaoslib.embeddium.option.forced_modeldata_radius.tooltip",
                        (o, v) -> o.sodium.forcedModelDataRadius = v, o -> o.sodium.forcedModelDataRadius))
                .add(bool(storage, "keep_frozen_live_bones_on_ber",
                        "chaoslib.embeddium.option.keep_frozen_live_bones_on_ber",
                        "chaoslib.embeddium.option.keep_frozen_live_bones_on_ber.tooltip",
                        (o, v) -> o.sodium.keepFrozenLiveBonesOnBer = v,
                        o -> o.sodium.keepFrozenLiveBonesOnBer, true))
                .add(bool(storage, "debug_overlay", "chaoslib.embeddium.option.debug_overlay",
                        "chaoslib.embeddium.option.debug_overlay.tooltip",
                        (o, v) -> o.sodium.showDebugOverlay = v, o -> o.sodium.showDebugOverlay, false))
                .build());
    }

    private static List<OptionGroup> individualGroups() {
        ChaosSodiumOptionsStorage storage = new ChaosSodiumOptionsStorage();
        List<OptionGroup> result = new ArrayList<>();
        for (ChaosSodiumBlockEntityOptionRegistry.Entry entry : ChaosSodiumBlockEntityOptionRegistry.entries()) {
            int freeze = storedRadius(entry.defaultFreezeRadius());
            int modelData = storedRadius(entry.defaultModelDataRadius());
            String base = "object/" + entry.optionPath();
            result.add(OptionGroup.createBuilder().setId(ChaosLib.id("embeddium/" + base))
                    .add(bool(storage, base + "/enabled", entry.displayName(),
                            Component.translatable("chaoslib.embeddium.option.object_override.tooltip"),
                            (o, v) -> override(o, entry, freeze, modelData).enabled = v,
                            o -> override(o, entry, freeze, modelData).enabled, true))
                    .add(radius(storage, base + "/freeze", "chaoslib.embeddium.option.forced_freeze_radius",
                            "chaoslib.embeddium.option.forced_freeze_radius.tooltip",
                            (o, v) -> override(o, entry, freeze, modelData).freezeRadius = v,
                            o -> override(o, entry, freeze, modelData).freezeRadius))
                    .add(radius(storage, base + "/modeldata", "chaoslib.embeddium.option.forced_modeldata_radius",
                            "chaoslib.embeddium.option.forced_modeldata_radius.tooltip",
                            (o, v) -> override(o, entry, freeze, modelData).modelDataRadius = v,
                            o -> override(o, entry, freeze, modelData).modelDataRadius))
                    .add(bool(storage, base + "/bones",
                            "chaoslib.embeddium.option.keep_frozen_live_bones_on_ber",
                            "chaoslib.embeddium.option.keep_frozen_live_bones_on_ber.tooltip",
                            (o, v) -> override(o, entry, freeze, modelData).keepAnimatedBones = v,
                            o -> override(o, entry, freeze, modelData).keepAnimatedBones, true))
                    .add(OptionImpl.createBuilder(ChaosSodiumGpuSkinningMode.class, storage)
                            .setId(ChaosLib.id("embeddium/" + base + "/gpu_skinning"))
                            .setName(Component.translatable("chaoslib.embeddium.option.skinning_mode"))
                            .setTooltip(Component.translatable("chaoslib.embeddium.option.skinning_mode.tooltip"))
                            .setBinding((o, v) -> override(o, entry, freeze, modelData).gpuSkinningMode = v,
                                    o -> override(o, entry, freeze, modelData).gpuSkinningMode)
                            .setControl(option -> new CyclingControl<>(option, ChaosSodiumGpuSkinningMode.class,
                                    skinningNames())).setImpact(OptionImpact.HIGH)
                            .setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE).build()).build());
        }
        return result;
    }

    private static OptionImpl<ChaosLibClientOptions, Boolean> bool(
            ChaosSodiumOptionsStorage storage, String id, String name, String tooltip,
            BiConsumer<ChaosLibClientOptions, Boolean> setter,
            Function<ChaosLibClientOptions, Boolean> getter, boolean rendererUpdate) {
        return bool(storage, id, Component.translatable(name), Component.translatable(tooltip),
                setter, getter, rendererUpdate);
    }

    private static OptionImpl<ChaosLibClientOptions, Boolean> bool(
            ChaosSodiumOptionsStorage storage, String id, Component name, Component tooltip,
            BiConsumer<ChaosLibClientOptions, Boolean> setter,
            Function<ChaosLibClientOptions, Boolean> getter, boolean rendererUpdate) {
        OptionImpl.Builder<ChaosLibClientOptions, Boolean> builder = OptionImpl.createBuilder(Boolean.class, storage)
                .setId(ChaosLib.id("embeddium/" + id)).setName(name).setTooltip(tooltip)
                .setBinding(setter, getter).setControl(TickBoxControl::new)
                .setImpact(rendererUpdate ? OptionImpact.HIGH : OptionImpact.LOW);
        return rendererUpdate ? builder.setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE).build() : builder.build();
    }

    private static OptionImpl<ChaosLibClientOptions, Integer> radius(
            ChaosSodiumOptionsStorage storage, String id, String name, String tooltip,
            BiConsumer<ChaosLibClientOptions, Integer> setter,
            Function<ChaosLibClientOptions, Integer> getter) {
        ControlValueFormatter formatter = value -> value == 0
                ? Component.translatable("chaoslib.embeddium.option.radius.unlimited")
                : Component.translatable("chaoslib.embeddium.option.radius.value", value);
        return OptionImpl.createBuilder(Integer.class, storage).setId(ChaosLib.id("embeddium/" + id))
                .setName(Component.translatable(name)).setTooltip(Component.translatable(tooltip))
                .setBinding(setter, getter).setControl(option -> new SliderControl(option, 0, 256, 1, formatter))
                .setImpact(OptionImpact.HIGH).setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE).build();
    }

    private static ChaosLibObjectOverride override(ChaosLibClientOptions options,
                                                   ChaosSodiumBlockEntityOptionRegistry.Entry entry,
                                                   int freeze, int modelData) {
        return options.sodium.getOrCreateObjectOverride(entry.key(), freeze, modelData);
    }

    private static int storedRadius(double radius) {
        return Double.isFinite(radius) ? Math.max(0, (int) Math.round(radius)) : 0;
    }

    private static Component[] skinningNames() {
        ChaosSodiumGpuSkinningMode[] values = ChaosSodiumGpuSkinningMode.values();
        Component[] names = new Component[values.length];
        for (int i = 0; i < values.length; i++) {
            names[i] = Component.translatable("chaoslib.embeddium.option.skinning_mode.value."
                    + values[i].name().toLowerCase());
        }
        return names;
    }
}
