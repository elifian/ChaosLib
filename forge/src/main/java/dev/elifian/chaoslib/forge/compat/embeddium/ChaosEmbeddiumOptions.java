package dev.elifian.chaoslib.forge.compat.embeddium;

import com.google.common.collect.ImmutableList;
import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumBlockEntityOptionRegistry;
import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumGpuSkinningMode;
import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumOptionsStorage;
import dev.elifian.chaoslib.common.config.ChaosAmdRenderingSafetyMode;
import dev.elifian.chaoslib.common.config.ChaosLibClientOptions;
import dev.elifian.chaoslib.common.config.ChaosLibObjectOverride;
import dev.elifian.chaoslib.common.config.ChaosLibRenderingOptions;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuDriverInfo;
import me.jellysquid.mods.sodium.client.gui.options.OptionFlag;
import me.jellysquid.mods.sodium.client.gui.options.OptionGroup;
import me.jellysquid.mods.sodium.client.gui.options.OptionImpact;
import me.jellysquid.mods.sodium.client.gui.options.OptionImpl;
import me.jellysquid.mods.sodium.client.gui.options.OptionPage;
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

public final class ChaosEmbeddiumOptions {
    private ChaosEmbeddiumOptions() {
    }

    public static void register() {
        OptionGUIConstructionEvent.BUS.addListener(ChaosEmbeddiumOptions::addPages);
    }

    private static void addPages(OptionGUIConstructionEvent event) {
        event.addPage(page("block_entity_rendering", "chaoslib.sodium.page.block_entity_rendering", globalGroups()));
        List<OptionGroup> individual = individualGroups();
        if (!individual.isEmpty()) {
            event.addPage(page("block_entity_rendering_individual",
                    "chaoslib.sodium.page.block_entity_rendering_individual", individual));
        }
    }

    private static OptionPage page(String id, String title, List<OptionGroup> groups) {
        return new OptionPage(OptionIdentifier.create(ChaosLib.MOD_ID, id),
                Component.translatable(title), ImmutableList.copyOf(groups));
    }

    private static List<OptionGroup> globalGroups() {
        ChaosSodiumOptionsStorage storage = new ChaosSodiumOptionsStorage();
        return List.of(OptionGroup.createBuilder().setId(ChaosLib.id("embeddium/global"))
                .add(bool(storage, "debug_overlay", (o, v) -> o.sodium.showDebugOverlay = v,
                        o -> o.sodium.showDebugOverlay, OptionImpact.LOW))
                .add(bool(storage, "block_zones", (o, v) -> o.sodium.showBlockZones = v,
                        o -> o.sodium.showBlockZones, OptionImpact.LOW))
                .add(bool(storage, "lod", (o, v) -> o.rendering.lod = v, o -> o.rendering.lod, OptionImpact.MEDIUM))
                .add(bool(storage, "occlusion_culling", (o, v) -> o.rendering.occlusionCulling = v,
                        o -> o.rendering.occlusionCulling, OptionImpact.HIGH))
                .add(OptionImpl.createBuilder(Integer.class, storage)
                        .setId(ChaosLib.id("embeddium/block_render_distance"))
                        .setName(Component.translatable("chaoslib.sodium.option.block_render_distance"))
                        .setTooltip(Component.translatable("chaoslib.sodium.option.block_render_distance.tooltip"))
                        .setBinding((o, v) -> o.rendering.blockRenderDistance = v,
                                o -> o.rendering.blockRenderDistance)
                        .setControl(option -> new SliderControl(option,
                                ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_STEP,
                                ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_UNLIMITED,
                                ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_STEP,
                                ChaosEmbeddiumOptions::formatBlockDistance))
                        .setImpact(OptionImpact.HIGH).build())
                .add(OptionImpl.createBuilder(ChaosAmdRenderingSafetyMode.class, storage)
                        .setId(ChaosLib.id("embeddium/amd_rendering_safety_mode"))
                        .setName(Component.translatable("chaoslib.config.option.amd_rendering_safety_mode"))
                        .setTooltip(Component.translatable("chaoslib.config.option.amd_rendering_safety_mode.tooltip"))
                        .setBinding((o, v) -> o.rendering.amdRenderingSafetyMode = v,
                                o -> o.rendering.amdRenderingSafetyMode)
                        .setControl(option -> new CyclingControl<>(option, ChaosAmdRenderingSafetyMode.class,
                                amdNames()))
                        .setEnabled(ChaosGpuDriverInfo.isAmdAtiRadeon())
                        .setImpact(OptionImpact.HIGH)
                        .setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE).build())
                .build());
    }

    private static List<OptionGroup> individualGroups() {
        ChaosSodiumOptionsStorage storage = new ChaosSodiumOptionsStorage();
        List<OptionGroup> result = new ArrayList<>();
        for (ChaosSodiumBlockEntityOptionRegistry.Entry entry : ChaosSodiumBlockEntityOptionRegistry.entries()) {
            String base = "object/" + entry.optionPath();
            result.add(OptionGroup.createBuilder().setId(ChaosLib.id("embeddium/" + base))
                    .add(OptionImpl.createBuilder(Boolean.class, storage)
                            .setId(ChaosLib.id("embeddium/" + base + "/enabled"))
                            .setName(entry.displayName())
                            .setTooltip(Component.translatable("chaoslib.sodium.option.object_override.tooltip"))
                            .setBinding((o, v) -> override(o, entry).enabled = v, o -> override(o, entry).enabled)
                            .setControl(TickBoxControl::new).setImpact(OptionImpact.HIGH)
                            .setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE).build())
                    .add(OptionImpl.createBuilder(ChaosSodiumGpuSkinningMode.class, storage)
                            .setId(ChaosLib.id("embeddium/" + base + "/gpu_skinning"))
                            .setName(Component.translatable("chaoslib.sodium.option.skinning_mode"))
                            .setTooltip(Component.translatable("chaoslib.sodium.option.skinning_mode.tooltip"))
                            .setBinding((o, v) -> override(o, entry).gpuSkinningMode = v,
                                    o -> override(o, entry).gpuSkinningMode)
                            .setControl(option -> new CyclingControl<>(option, ChaosSodiumGpuSkinningMode.class,
                                    skinningNames())).setImpact(OptionImpact.HIGH)
                            .setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE).build()).build());
        }
        return result;
    }

    private static OptionImpl<ChaosLibClientOptions, Boolean> bool(
            ChaosSodiumOptionsStorage storage, String key,
            BiConsumer<ChaosLibClientOptions, Boolean> setter,
            Function<ChaosLibClientOptions, Boolean> getter, OptionImpact impact) {
        return OptionImpl.createBuilder(Boolean.class, storage)
                .setId(ChaosLib.id("embeddium/" + key))
                .setName(Component.translatable("chaoslib.sodium.option." + key))
                .setTooltip(Component.translatable("chaoslib.sodium.option." + key + ".tooltip"))
                .setBinding(setter, getter).setControl(TickBoxControl::new)
                .setImpact(impact).build();
    }

    private static Component formatBlockDistance(int value) {
        if (value >= ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_UNLIMITED) {
            return Component.translatable("chaoslib.sodium.option.block_render_distance.unlimited");
        }
        if (value >= ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_CHUNKS) {
            return Component.translatable("chaoslib.sodium.option.block_render_distance.chunks");
        }
        if (value == ChaosLibRenderingOptions.DEFAULT_BLOCK_RENDER_DISTANCE) {
            return Component.translatable("chaoslib.sodium.option.block_render_distance.default", value);
        }
        return Component.translatable("chaoslib.sodium.option.block_render_distance.value", value);
    }

    private static ChaosLibObjectOverride override(ChaosLibClientOptions options,
                                                   ChaosSodiumBlockEntityOptionRegistry.Entry entry) {
        return options.sodium.getOrCreateObjectOverride(entry.key());
    }

    private static Component[] skinningNames() {
        ChaosSodiumGpuSkinningMode[] values = ChaosSodiumGpuSkinningMode.values();
        Component[] names = new Component[values.length];
        for (int i = 0; i < values.length; i++) {
            names[i] = values[i].displayText();
        }
        return names;
    }

    private static Component[] amdNames() {
        ChaosAmdRenderingSafetyMode[] values = ChaosAmdRenderingSafetyMode.values();
        Component[] names = new Component[values.length];
        for (int i = 0; i < values.length; i++) {
            names[i] = values[i].displayText();
        }
        return names;
    }
}
