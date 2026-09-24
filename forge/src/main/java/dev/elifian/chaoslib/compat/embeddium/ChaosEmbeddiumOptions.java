package dev.elifian.chaoslib.compat.embeddium;

import com.google.common.collect.ImmutableList;
import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.compat.sodium.ChaosSodiumBlockEntityOptionRegistry;
import dev.elifian.chaoslib.compat.sodium.ChaosSodiumGpuSkinningMode;
import dev.elifian.chaoslib.compat.sodium.ChaosSodiumOptionsStorage;
import dev.elifian.chaoslib.config.ChaosLibClientOptions;
import dev.elifian.chaoslib.config.ChaosLibObjectOverride;
import me.jellysquid.mods.sodium.client.gui.options.OptionFlag;
import me.jellysquid.mods.sodium.client.gui.options.OptionGroup;
import me.jellysquid.mods.sodium.client.gui.options.OptionImpact;
import me.jellysquid.mods.sodium.client.gui.options.OptionImpl;
import me.jellysquid.mods.sodium.client.gui.options.OptionPage;
import me.jellysquid.mods.sodium.client.gui.options.control.CyclingControl;
import me.jellysquid.mods.sodium.client.gui.options.control.TickBoxControl;
import net.minecraft.network.chat.Component;
import org.embeddedt.embeddium.api.OptionGUIConstructionEvent;
import org.embeddedt.embeddium.client.gui.options.OptionIdentifier;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

public final class ChaosEmbeddiumOptions {
    private ChaosEmbeddiumOptions() {
    }

    public static void register() {
        OptionGUIConstructionEvent.BUS.addListener(ChaosEmbeddiumOptions::addPages);
    }

    private static void addPages(OptionGUIConstructionEvent event) {
        event.addPage(page("block_entity_rendering", "chaoslib.embeddium.page.block_entity_rendering", globalGroups()));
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
                .add(bool(storage, "debug_overlay", "chaoslib.embeddium.option.debug_overlay",
                        "chaoslib.embeddium.option.debug_overlay.tooltip",
                        (o, v) -> o.sodium.showDebugOverlay = v, o -> o.sodium.showDebugOverlay, false))
                .add(bool(storage, "block_zones", "chaoslib.embeddium.option.block_zones",
                        "chaoslib.embeddium.option.block_zones.tooltip",
                        (o, v) -> o.sodium.showBlockZones = v, o -> o.sodium.showBlockZones, true))
                .add(bool(storage, "lod", "chaoslib.embeddium.option.lod",
                        "chaoslib.embeddium.option.lod.tooltip",
                        (o, v) -> o.rendering.lod = v, o -> o.rendering.lod, false))
                .build());
    }

    private static List<OptionGroup> individualGroups() {
        ChaosSodiumOptionsStorage storage = new ChaosSodiumOptionsStorage();
        List<OptionGroup> result = new ArrayList<>();
        for (ChaosSodiumBlockEntityOptionRegistry.Entry entry : ChaosSodiumBlockEntityOptionRegistry.entries()) {
            String base = "object/" + entry.optionPath();
            result.add(OptionGroup.createBuilder().setId(ChaosLib.id("embeddium/" + base))
                    .add(bool(storage, base + "/enabled", entry.displayName(),
                            Component.translatable("chaoslib.embeddium.option.object_override.tooltip"),
                            (o, v) -> override(o, entry).enabled = v,
                            o -> override(o, entry).enabled, true))
                    .add(OptionImpl.createBuilder(ChaosSodiumGpuSkinningMode.class, storage)
                            .setId(ChaosLib.id("embeddium/" + base + "/gpu_skinning"))
                            .setName(Component.translatable("chaoslib.embeddium.option.skinning_mode"))
                            .setTooltip(Component.translatable("chaoslib.embeddium.option.skinning_mode.tooltip"))
                            .setBinding((o, v) -> override(o, entry).gpuSkinningMode = v,
                                    o -> override(o, entry).gpuSkinningMode)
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

    private static ChaosLibObjectOverride override(ChaosLibClientOptions options,
                                                   ChaosSodiumBlockEntityOptionRegistry.Entry entry) {
        return options.sodium.getOrCreateObjectOverride(entry.key());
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
