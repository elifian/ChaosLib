package dev.elifian.chaoslib.compat.embeddium;

import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.config.ChaosAmdRenderingSafetyMode;
import dev.elifian.chaoslib.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.config.ChaosLibClientOptions;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuDriverInfo;
import me.jellysquid.mods.sodium.client.gui.options.OptionFlag;
import me.jellysquid.mods.sodium.client.gui.options.OptionGroup;
import me.jellysquid.mods.sodium.client.gui.options.OptionImpact;
import me.jellysquid.mods.sodium.client.gui.options.OptionImpl;
import me.jellysquid.mods.sodium.client.gui.options.control.CyclingControl;
import me.jellysquid.mods.sodium.client.gui.options.control.ControlValueFormatter;
import me.jellysquid.mods.sodium.client.gui.options.control.SliderControl;
import me.jellysquid.mods.sodium.client.gui.options.control.TickBoxControl;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

@OnlyIn(Dist.CLIENT)
final class ChaosEmbeddiumOptionGroupFactory {
    private static final Identifier GLOBAL_GROUP_ID = ChaosLib.id("embeddium/global");
    private static final Identifier ENABLE_ID = ChaosLib.id("embeddium/enable_forced_block_entity_distances");
    private static final Identifier FREEZE_DISTANCE_ID = ChaosLib.id("embeddium/forced_freeze_radius");
    private static final Identifier MODEL_DATA_DISTANCE_ID = ChaosLib.id("embeddium/forced_modeldata_radius");
    private static final Identifier KEEP_LIVE_BONES_ID = ChaosLib.id("embeddium/keep_frozen_live_bones_on_ber");
    private static final Identifier DEBUG_OVERLAY_ID = ChaosLib.id("embeddium/debug_overlay");
    private static final Identifier GPU_SKINNING_MODE_ID = ChaosLib.id("embeddium/gpu_skinning_mode");
    private static final Identifier AMD_RENDERING_SAFETY_MODE_ID = ChaosLib.id("rendering/amd_rendering_safety_mode");
    private static final int UNLIMITED_DISTANCE = 0;
    private static final int MIN_DISTANCE = 0;
    private static final int MAX_DISTANCE = 256;
    private static final int STEP = 1;

    private ChaosEmbeddiumOptionGroupFactory() {
    }

    public static List<OptionGroup> createGlobalGroups() {
        ChaosEmbeddiumOptionsStorage storage = new ChaosEmbeddiumOptionsStorage();
        OptionImpl<ChaosLibClientOptions, Boolean> enableOverrideOption = OptionImpl.createBuilder(Boolean.class, storage)
                .setId(ENABLE_ID)
                .setName(Text.translatable("chaoslib.embeddium.option.enable_forced_block_entity_distances"))
                .setTooltip(Text.translatable("chaoslib.embeddium.option.enable_forced_block_entity_distances.tooltip"))
                .setBinding((opts, value) -> opts.embeddium.enableForcedBlockEntityDistances = value, opts -> opts.embeddium.enableForcedBlockEntityDistances)
                .setControl(TickBoxControl::new)
                .setImpact(OptionImpact.HIGH)
                .setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE)
                .build();

        return List.of(OptionGroup.createBuilder()
                .setId(GLOBAL_GROUP_ID)
                .add(enableOverrideOption)
                .add(OptionImpl.createBuilder(Integer.class, storage)
                        .setId(FREEZE_DISTANCE_ID)
                        .setName(Text.translatable("chaoslib.embeddium.option.forced_freeze_radius"))
                        .setTooltip(Text.translatable("chaoslib.embeddium.option.forced_freeze_radius.tooltip"))
                        .setBinding((opts, value) -> opts.embeddium.forcedFreezeRadius = value, opts -> opts.embeddium.forcedFreezeRadius)
                        .setControl(option -> new SliderControl(option, MIN_DISTANCE, MAX_DISTANCE, STEP, radiusFormatter()))
                        .setEnabledPredicate(() -> Boolean.TRUE.equals(enableOverrideOption.getValue()))
                        .setImpact(OptionImpact.HIGH)
                        .setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE)
                        .build())
                .add(OptionImpl.createBuilder(Boolean.class, storage)
                        .setId(KEEP_LIVE_BONES_ID)
                        .setName(Text.translatable("chaoslib.embeddium.option.keep_frozen_live_bones_on_ber"))
                        .setTooltip(Text.translatable("chaoslib.embeddium.option.keep_frozen_live_bones_on_ber.tooltip"))
                        .setBinding((opts, value) -> opts.embeddium.keepFrozenLiveBonesOnBer = value, opts -> opts.embeddium.keepFrozenLiveBonesOnBer)
                        .setControl(TickBoxControl::new)
                        .setEnabledPredicate(() -> Boolean.TRUE.equals(enableOverrideOption.getValue()))
                        .setImpact(OptionImpact.HIGH)
                        .setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE)
                        .build())
                .add(OptionImpl.createBuilder(Integer.class, storage)
                        .setId(MODEL_DATA_DISTANCE_ID)
                        .setName(Text.translatable("chaoslib.embeddium.option.forced_modeldata_radius"))
                        .setTooltip(Text.translatable("chaoslib.embeddium.option.forced_modeldata_radius.tooltip"))
                        .setBinding((opts, value) -> opts.embeddium.forcedModelDataRadius = value, opts -> opts.embeddium.forcedModelDataRadius)
                        .setControl(option -> new SliderControl(option, MIN_DISTANCE, MAX_DISTANCE, STEP, radiusFormatter()))
                        .setEnabledPredicate(() -> Boolean.TRUE.equals(enableOverrideOption.getValue()))
                        .setImpact(OptionImpact.HIGH)
                        .setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE)
                        .build())
                .add(OptionImpl.createBuilder(Boolean.class, storage)
                        .setId(DEBUG_OVERLAY_ID)
                        .setName(Text.translatable("chaoslib.embeddium.option.debug_overlay"))
                        .setTooltip(Text.translatable("chaoslib.embeddium.option.debug_overlay.tooltip"))
                        .setBinding((opts, value) -> opts.embeddium.showDebugOverlay = value, opts -> opts.embeddium.showDebugOverlay)
                        .setControl(TickBoxControl::new)
                        .setImpact(OptionImpact.LOW)
                        .build())
                .add(OptionImpl.createBuilder(ChaosAmdRenderingSafetyMode.class, storage)
                        .setId(AMD_RENDERING_SAFETY_MODE_ID)
                        .setName(Text.translatable("chaoslib.config.option.amd_rendering_safety_mode"))
                        .setTooltip(Text.translatable("chaoslib.config.option.amd_rendering_safety_mode.tooltip"))
                        .setBinding(
                                (opts, value) -> opts.rendering.amdRenderingSafetyMode = value,
                                opts -> opts.rendering.amdRenderingSafetyMode
                        )
                        .setControl(option -> new CyclingControl<>(option, ChaosAmdRenderingSafetyMode.class, amdRenderingSafetyModeNames()))
                        .setEnabledPredicate(ChaosGpuDriverInfo::isAmdAtiRadeon)
                        .setImpact(OptionImpact.HIGH)
                        .setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE)
                        .build())
                .build());
    }

    public static List<OptionGroup> createIndividualGroups() {
        ChaosEmbeddiumOptionsStorage storage = new ChaosEmbeddiumOptionsStorage();
        List<OptionGroup> groups = new ArrayList<>();
        for (ChaosEmbeddiumBlockEntityOptionRegistry.Entry entry : ChaosEmbeddiumBlockEntityOptionRegistry.entries()) {
            groups.add(createObjectGroup(storage, entry));
        }

        return List.copyOf(groups);
    }

    private static ControlValueFormatter radiusFormatter() {
        return value -> value == UNLIMITED_DISTANCE
                ? Text.translatable("chaoslib.embeddium.option.radius.unlimited")
                : Text.translatable("chaoslib.embeddium.option.radius.value", value);
    }

    private static OptionGroup createObjectGroup(ChaosEmbeddiumOptionsStorage storage, ChaosEmbeddiumBlockEntityOptionRegistry.Entry entry) {
        int defaultFreeze = toStoredRadius(entry.defaultFreezeRadius());
        int defaultModelData = toStoredRadius(entry.defaultModelDataRadius());
        Identifier baseId = ChaosLib.id("embeddium/object/" + entry.optionPath());
        OptionImpl<ChaosLibClientOptions, Boolean> enableObjectOption = OptionImpl.createBuilder(Boolean.class, storage)
                .setId(Identifier.of(baseId.getNamespace(), baseId.getPath() + "/enabled"))
                .setName(entry.displayName().copy())
                .setTooltip(Text.translatable("chaoslib.embeddium.option.object_override.tooltip"))
                .setBinding(
                        (opts, value) -> opts.embeddium.getOrCreateObjectOverride(entry.key(), defaultFreeze, defaultModelData).enabled = value,
                        opts -> opts.embeddium.getOrCreateObjectOverride(entry.key(), defaultFreeze, defaultModelData).enabled
                )
                .setControl(TickBoxControl::new)
                .setImpact(OptionImpact.HIGH)
                .setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE)
                .build();

        return OptionGroup.createBuilder()
                .setId(baseId)
                .add(enableObjectOption)
                .add(OptionImpl.createBuilder(Integer.class, storage)
                        .setId(Identifier.of(baseId.getNamespace(), baseId.getPath() + "/freeze"))
                        .setName(Text.translatable("chaoslib.embeddium.option.forced_freeze_radius"))
                        .setTooltip(Text.translatable("chaoslib.embeddium.option.forced_freeze_radius.tooltip"))
                        .setBinding(
                                (opts, value) -> opts.embeddium.getOrCreateObjectOverride(entry.key(), defaultFreeze, defaultModelData).freezeRadius = value,
                                opts -> opts.embeddium.getOrCreateObjectOverride(entry.key(), defaultFreeze, defaultModelData).freezeRadius
                        )
                        .setControl(option -> new SliderControl(option, MIN_DISTANCE, MAX_DISTANCE, STEP, radiusFormatter()))
                        .setEnabledPredicate(() -> Boolean.TRUE.equals(enableObjectOption.getValue()))
                        .setImpact(OptionImpact.HIGH)
                        .setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE)
                        .build())
                .add(OptionImpl.createBuilder(Boolean.class, storage)
                        .setId(Identifier.of(baseId.getNamespace(), baseId.getPath() + "/bones"))
                        .setName(Text.translatable("chaoslib.embeddium.option.keep_frozen_live_bones_on_ber"))
                        .setTooltip(Text.translatable("chaoslib.embeddium.option.keep_frozen_live_bones_on_ber.tooltip"))
                        .setBinding(
                                (opts, value) -> opts.embeddium.getOrCreateObjectOverride(entry.key(), defaultFreeze, defaultModelData).keepAnimatedBones = value,
                                opts -> opts.embeddium.getOrCreateObjectOverride(entry.key(), defaultFreeze, defaultModelData).keepAnimatedBones
                        )
                        .setControl(TickBoxControl::new)
                        .setEnabledPredicate(() -> Boolean.TRUE.equals(enableObjectOption.getValue()))
                        .setImpact(OptionImpact.HIGH)
                        .setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE)
                        .build())
                .add(OptionImpl.createBuilder(Integer.class, storage)
                        .setId(Identifier.of(baseId.getNamespace(), baseId.getPath() + "/modeldata"))
                        .setName(Text.translatable("chaoslib.embeddium.option.forced_modeldata_radius"))
                        .setTooltip(Text.translatable("chaoslib.embeddium.option.forced_modeldata_radius.tooltip"))
                        .setBinding(
                                (opts, value) -> opts.embeddium.getOrCreateObjectOverride(entry.key(), defaultFreeze, defaultModelData).modelDataRadius = value,
                                opts -> opts.embeddium.getOrCreateObjectOverride(entry.key(), defaultFreeze, defaultModelData).modelDataRadius
                        )
                        .setControl(option -> new SliderControl(option, MIN_DISTANCE, MAX_DISTANCE, STEP, radiusFormatter()))
                        .setEnabledPredicate(() -> Boolean.TRUE.equals(enableObjectOption.getValue()))
                        .setImpact(OptionImpact.HIGH)
                        .setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE)
                        .build())
                .add(OptionImpl.createBuilder(ChaosEmbeddiumGpuSkinningMode.class, storage)
                        .setId(Identifier.of(baseId.getNamespace(), baseId.getPath() + "/gpu_skinning"))
                        .setName(Text.translatable("chaoslib.embeddium.option.skinning_mode"))
                        .setTooltip(Text.translatable("chaoslib.embeddium.option.skinning_mode.tooltip"))
                        .setBinding(
                                (opts, value) -> opts.embeddium.getOrCreateObjectOverride(entry.key(), defaultFreeze, defaultModelData).gpuSkinningMode = value,
                                opts -> opts.embeddium.getOrCreateObjectOverride(entry.key(), defaultFreeze, defaultModelData).gpuSkinningMode
                        )
                        .setControl(option -> new CyclingControl<>(option, ChaosEmbeddiumGpuSkinningMode.class, gpuSkinningModeNames()))
                        .setEnabledPredicate(() -> Boolean.TRUE.equals(enableObjectOption.getValue()))
                        .setImpact(OptionImpact.HIGH)
                        .setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE)
                        .build())
                .build();
    }

    private static Text[] gpuSkinningModeNames() {
        ChaosEmbeddiumGpuSkinningMode[] values = ChaosEmbeddiumGpuSkinningMode.values();
        Text[] names = new Text[values.length];
        for (int i = 0; i < values.length; i++) {
            names[i] = values[i].displayText();
        }
        return names;
    }

    private static Text[] amdRenderingSafetyModeNames() {
        ChaosAmdRenderingSafetyMode[] values = ChaosAmdRenderingSafetyMode.values();
        Text[] names = new Text[values.length];
        for (int i = 0; i < values.length; i++) {
            names[i] = values[i].displayText();
        }
        return names;
    }

    private static int toStoredRadius(double value) {
        if (!Double.isFinite(value)) {
            return 0;
        }

        return Math.max(0, (int) Math.round(value));
    }
}
