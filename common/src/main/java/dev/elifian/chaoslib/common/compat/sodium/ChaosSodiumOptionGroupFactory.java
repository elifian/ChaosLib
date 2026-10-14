//#if MC >= 1.21.1
package dev.elifian.chaoslib.common.compat.sodium;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.config.ChaosAmdRenderingSafetyMode;
import dev.elifian.chaoslib.common.config.ChaosGraphicsApi;
import dev.elifian.chaoslib.common.config.ChaosLibClientOptions;
import dev.elifian.chaoslib.common.config.ChaosLibObjectOverride;
import dev.elifian.chaoslib.common.config.ChaosLibRenderingOptions;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuDriverInfo;
import net.caffeinemc.mods.sodium.api.config.option.OptionFlag;
import net.caffeinemc.mods.sodium.api.config.option.OptionImpact;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.EnumOptionBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionGroupBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionPageBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.jetbrains.annotations.Nullable;

import java.util.List;

@ClientOnly
final class ChaosSodiumOptionGroupFactory {
    private static final ResourceLocation DEBUG_OVERLAY_ID = ChaosLib.id("sodium/debug_overlay");
    private static final ResourceLocation BLOCK_ZONES_ID = ChaosLib.id("sodium/block_zones");
    private static final ResourceLocation LOD_ID = ChaosLib.id("rendering/lod");
    private static final ResourceLocation OCCLUSION_CULLING_ID = ChaosLib.id("rendering/occlusion_culling");
    private static final ResourceLocation BLOCK_RENDER_DISTANCE_ID = ChaosLib.id("rendering/block_render_distance");
    private static final ResourceLocation AMD_RENDERING_SAFETY_MODE_ID =
            ChaosLib.id("rendering/amd_rendering_safety_mode");
    private static final ResourceLocation GRAPHICS_API_ID = ChaosLib.id("rendering/graphics_api");
    private static final ResourceLocation WIDE_VIDEO_SETTINGS_ID =
            ChaosLib.id("additional/wide_sodium_video_settings");
    private static final ResourceLocation REMEMBER_SCROLL_POSITION_ID =
            ChaosLib.id("additional/remember_sodium_scroll_position");

    private ChaosSodiumOptionGroupFactory() {
    }

    static OptionPageBuilder createGlobalPage(ConfigBuilder builder, ChaosSodiumOptionsStorage storage) {
        ChaosLibClientOptions opts = storage.getData();
        ChaosSodiumHighlightedRow.highlight(GRAPHICS_API_ID);

        OptionGroupBuilder group = builder.createOptionGroup()
                .addOption(builder.createBooleanOption(DEBUG_OVERLAY_ID)
                        .setName(Component.translatable("chaoslib.sodium.option.debug_overlay"))
                        .setTooltip(Component.translatable("chaoslib.sodium.option.debug_overlay.tooltip"))
                        .setDefaultValue(false)
                        .setBinding(value -> opts.sodium.showDebugOverlay = value,
                                () -> opts.sodium.showDebugOverlay)
                        .setStorageHandler(storage::save)
                        .setImpact(OptionImpact.LOW))
                .addOption(builder.createBooleanOption(BLOCK_ZONES_ID)
                        .setName(Component.translatable("chaoslib.sodium.option.block_zones"))
                        .setTooltip(Component.translatable("chaoslib.sodium.option.block_zones.tooltip"))
                        .setDefaultValue(true)
                        .setBinding(value -> opts.sodium.showBlockZones = value,
                                () -> opts.sodium.showBlockZones)
                        .setStorageHandler(storage::save)
                        .setImpact(OptionImpact.LOW))
                .addOption(builder.createBooleanOption(LOD_ID)
                        .setName(Component.translatable("chaoslib.sodium.option.lod"))
                        .setTooltip(Component.translatable("chaoslib.sodium.option.lod.tooltip"))
                        .setDefaultValue(true)
                        .setBinding(value -> opts.rendering.lod = value, () -> opts.rendering.lod)
                        .setStorageHandler(storage::save)
                        .setImpact(OptionImpact.MEDIUM))
                .addOption(builder.createBooleanOption(OCCLUSION_CULLING_ID)
                        .setName(Component.translatable("chaoslib.sodium.option.occlusion_culling"))
                        .setTooltip(Component.translatable("chaoslib.sodium.option.occlusion_culling.tooltip"))
                        .setDefaultValue(true)
                        .setBinding(value -> opts.rendering.occlusionCulling = value,
                                () -> opts.rendering.occlusionCulling)
                        .setStorageHandler(storage::save)
                        .setImpact(OptionImpact.HIGH))
                .addOption(builder.createIntegerOption(BLOCK_RENDER_DISTANCE_ID)
                        .setName(Component.translatable("chaoslib.sodium.option.block_render_distance"))
                        .setTooltip(Component.translatable("chaoslib.sodium.option.block_render_distance.tooltip"))
                        .setDefaultValue(ChaosLibRenderingOptions.DEFAULT_BLOCK_RENDER_DISTANCE)
                        .setRange(ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_STEP,
                                ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_UNLIMITED,
                                ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_STEP)
                        .setValueFormatter(value -> {
                            if (value >= ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_UNLIMITED) {
                                return Component.translatable("chaoslib.sodium.option.block_render_distance.unlimited");
                            }
                            if (value >= ChaosLibRenderingOptions.BLOCK_RENDER_DISTANCE_CHUNKS) {
                                return Component.translatable("chaoslib.sodium.option.block_render_distance.chunks");
                            }
                            return Component.translatable("chaoslib.sodium.option.block_render_distance.value", value);
                        })
                        .setBinding(value -> opts.rendering.blockRenderDistance = value,
                                () -> opts.rendering.blockRenderDistance)
                        .setStorageHandler(storage::save)
                        .setImpact(OptionImpact.HIGH))
                .addOption(builder.createEnumOption(AMD_RENDERING_SAFETY_MODE_ID, ChaosAmdRenderingSafetyMode.class)
                        .setName(Component.translatable("chaoslib.config.option.amd_rendering_safety_mode"))
                        .setTooltip(Component.translatable("chaoslib.config.option.amd_rendering_safety_mode.tooltip"))
                        .setElementNameProvider(ChaosAmdRenderingSafetyMode::displayText)
                        .setDefaultValue(ChaosAmdRenderingSafetyMode.AUTO)
                        .setBinding(value -> opts.rendering.amdRenderingSafetyMode = value,
                                () -> opts.rendering.amdRenderingSafetyMode)
                        .setStorageHandler(storage::save)
                        .setEnabled(ChaosGpuDriverInfo.isAmdAtiRadeon())
                        .setImpact(OptionImpact.HIGH)
                        .setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE))
                .addOption(builder.createEnumOption(GRAPHICS_API_ID, ChaosGraphicsApi.class)
                        .setName(Component.translatable("chaoslib.config.option.graphics_api"))
                        .setTooltip(Component.translatable("chaoslib.config.option.graphics_api.tooltip"))
                        .setElementNameProvider(ChaosGraphicsApi::displayText)
                        .setDefaultValue(ChaosLibRenderingOptions.DEFAULT_GRAPHICS_API)
                        .setBinding(value -> opts.rendering.graphicsApi = value, () -> opts.rendering.graphicsApi)
                        .setStorageHandler(storage::save)
                        .setImpact(OptionImpact.MEDIUM));

        return builder.createOptionPage()
                .setName(Component.translatable("chaoslib.sodium.page.block_entity_rendering"))
                .addOptionGroup(group);
    }

    static OptionPageBuilder createAdditionalPage(ConfigBuilder builder, ChaosSodiumOptionsStorage storage) {
        ChaosLibClientOptions opts = storage.getData();

        OptionGroupBuilder group = builder.createOptionGroup()
                .addOption(builder.createBooleanOption(WIDE_VIDEO_SETTINGS_ID)
                        .setName(Component.translatable("chaoslib.config.additional.wide_sodium_video_settings"))
                        .setTooltip(Component.translatable(
                                "chaoslib.config.additional.wide_sodium_video_settings.tooltip"))
                        .setDefaultValue(true)
                        .setBinding(value -> opts.additional.wideSodiumVideoSettings = value,
                                () -> opts.additional.wideSodiumVideoSettings)
                        .setStorageHandler(storage::save)
                        .setImpact(OptionImpact.LOW))
                .addOption(builder.createBooleanOption(REMEMBER_SCROLL_POSITION_ID)
                        .setName(Component.translatable("chaoslib.config.additional.remember_sodium_scroll_position"))
                        .setTooltip(Component.translatable(
                                "chaoslib.config.additional.remember_sodium_scroll_position.tooltip"))
                        .setDefaultValue(true)
                        .setBinding(value -> opts.additional.rememberSodiumScrollPosition = value,
                                () -> opts.additional.rememberSodiumScrollPosition)
                        .setStorageHandler(storage::save)
                        .setImpact(OptionImpact.LOW));

        return builder.createOptionPage()
                .setName(Component.translatable("chaoslib.config.additional.title"))
                .addOptionGroup(group);
    }

    static @Nullable OptionPageBuilder createIndividualPage(ConfigBuilder builder,
                                                            ChaosSodiumOptionsStorage storage) {
        List<ChaosSodiumBlockEntityOptionRegistry.Entry> entries =
                ChaosSodiumBlockEntityOptionRegistry.entries();
        if (entries.isEmpty()) {
            return null;
        }

        OptionPageBuilder page = builder.createOptionPage()
                .setName(Component.translatable("chaoslib.sodium.page.block_entity_rendering_individual"));

        for (ChaosSodiumBlockEntityOptionRegistry.Entry entry : entries) {
            page.addOptionGroup(createObjectGroup(builder, storage, entry));
        }

        return page;
    }

    private static OptionGroupBuilder createObjectGroup(ConfigBuilder builder,
                                                        ChaosSodiumOptionsStorage storage,
                                                        ChaosSodiumBlockEntityOptionRegistry.Entry entry) {
        ChaosLibClientOptions opts = storage.getData();
        ResourceLocation baseId = ChaosLib.id("sodium/object/" + entry.optionPath());

        EnumOptionBuilder<ChaosSodiumGpuSkinningMode> skinningOption =
                builder.createEnumOption(childId(baseId, "gpu_skinning"), ChaosSodiumGpuSkinningMode.class)
                        .setName(Component.translatable("chaoslib.sodium.option.skinning_mode"))
                        .setTooltip(Component.translatable("chaoslib.sodium.option.skinning_mode.tooltip"))
                        .setElementNameProvider(ChaosSodiumGpuSkinningMode::displayText)
                        .setDefaultValue(ChaosSodiumGpuSkinningMode.AUTO)
                        .setBinding(
                                value -> override(opts, entry).gpuSkinningMode = value,
                                () -> override(opts, entry).gpuSkinningMode)
                        .setStorageHandler(storage::save)
                        .setImpact(OptionImpact.HIGH)
                        .setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE);

        return builder.createOptionGroup()
                .setName(entry.displayName().copy())
                .addOption(builder.createBooleanOption(childId(baseId, "enabled"))
                        .setName(entry.displayName().copy())
                        .setTooltip(Component.translatable("chaoslib.sodium.option.object_override.tooltip"))
                        .setDefaultValue(false)
                        .setBinding(value -> override(opts, entry).enabled = value,
                                () -> override(opts, entry).enabled)
                        .setStorageHandler(storage::save)
                        .setImpact(OptionImpact.HIGH)
                        .setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE))
                .addOption(skinningOption);
    }

    private static ChaosLibObjectOverride override(ChaosLibClientOptions opts,
                                                   ChaosSodiumBlockEntityOptionRegistry.Entry entry) {
        return opts.sodium.getOrCreateObjectOverride(entry.key());
    }

    private static ResourceLocation childId(ResourceLocation baseId, String suffix) {
        return ResourceLocation.fromNamespaceAndPath(baseId.getNamespace(), baseId.getPath() + "/" + suffix);
    }

}
//#endif
