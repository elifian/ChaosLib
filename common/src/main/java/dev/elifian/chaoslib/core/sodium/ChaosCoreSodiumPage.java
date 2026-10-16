//#if MC < 1.21.1
//$$ package dev.elifian.chaoslib.core.sodium;
//$$
//$$ import com.google.common.collect.ImmutableList;
//$$ import dev.elifian.chaoslib.common.platform.ClientOnly;
//$$ import dev.elifian.chaoslib.core.config.ChaosCoreConfig;
//$$ import dev.elifian.chaoslib.core.config.ChaosCoreOptions;
//$$ import dev.elifian.chaoslib.core.config.ChaosGraphicsApi;
//$$ import java.util.Arrays;
//$$ import me.jellysquid.mods.sodium.client.gui.options.OptionGroup;
//$$ import me.jellysquid.mods.sodium.client.gui.options.OptionImpact;
//$$ import me.jellysquid.mods.sodium.client.gui.options.OptionImpl;
//$$ import me.jellysquid.mods.sodium.client.gui.options.control.CyclingControl;
//$$ import me.jellysquid.mods.sodium.client.gui.options.storage.OptionStorage;
//$$ import net.minecraft.network.chat.Component;
//$$
//$$ @ClientOnly
//$$ public final class ChaosCoreSodiumPage {
    //$$ private static final OptionStorage<ChaosCoreOptions> STORAGE = new OptionStorage<>() {
        //$$ @Override
        //$$ public ChaosCoreOptions getData() {
            //$$ return ChaosCoreConfig.get();
        //$$ }
//$$
        //$$ @Override
        //$$ public void save() {
            //$$ ChaosCoreConfig.save();
        //$$ }
    //$$ };
//$$
    //$$ private ChaosCoreSodiumPage() {
    //$$ }
//$$
    //$$ public static Component title() {
        //$$ return Component.translatable("chaoslib.sodium.page.gpu_tab");
    //$$ }
//$$
    //$$ public static ImmutableList<OptionGroup> groups() {
        //$$ Component[] names = Arrays.stream(ChaosGraphicsApi.values()).map(ChaosGraphicsApi::displayText)
                //$$ .toArray(Component[]::new);
        //$$ OptionGroup group = OptionGroup.createBuilder()
                //$$ .add(OptionImpl.createBuilder(ChaosGraphicsApi.class, STORAGE)
                        //$$ .setName(Component.translatable("chaoslib.config.option.graphics_api"))
                        //$$ .setTooltip(Component.translatable("chaoslib.config.option.graphics_api.tooltip"))
                        //$$ .setControl(option -> new CyclingControl<>(option, ChaosGraphicsApi.class, names))
                        //$$ .setBinding((options, value) -> options.graphicsApi = value, options -> options.graphicsApi)
                        //$$ .setImpact(OptionImpact.MEDIUM)
                        //$$ .build())
                //$$ .build();
        //$$ return ImmutableList.of(group);
    //$$ }
//$$ }
//#endif
