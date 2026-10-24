//#if MC >= 1.21.1
//$$ package dev.elifian.chaoslib.core.sodium;
//$$
//$$ import dev.elifian.chaoslib.common.platform.ClientOnly;
//$$ import dev.elifian.chaoslib.core.mixin.sodium.SodiumOptionAccessor;
//$$ import java.util.Set;
//$$ import java.util.concurrent.ConcurrentHashMap;
//$$ import net.caffeinemc.mods.sodium.client.config.structure.Config;
//$$ import net.caffeinemc.mods.sodium.client.config.structure.StatefulOption;
//$$ import net.minecraft.network.chat.CommonComponents;
//$$ import net.minecraft.network.chat.Component;
//$$ import org.jetbrains.annotations.Nullable;
//$$
//$$ @ClientOnly
//$$ public final class ChaosSodiumDefaults {
    //$$ private static final Set<String> NAMESPACES = ConcurrentHashMap.newKeySet();
//$$
    //$$ static {
        //$$ NAMESPACES.add("chaoslib");
    //$$ }
//$$
    //$$ private ChaosSodiumDefaults() {
    //$$ }
//$$
    //$$ public static void markOptionsOf(String namespace) {
        //$$ NAMESPACES.add(namespace);
    //$$ }
//$$
    //$$ public static @Nullable Object defaultValueOf(StatefulOption<?> option) {
        //$$ SodiumOptionAccessor access = (SodiumOptionAccessor) option;
        //$$ Config state = access.chaosLib$state();
        //$$ if (state == null || !NAMESPACES.contains(access.chaosLib$id().getNamespace())) return null;
        //$$ return option.getDefaultValue().get(state);
    //$$ }
//$$
    //$$ public static Component markDefault(Component label) {
        //$$ return Component.translatable("chaoslib.sodium.default", label);
    //$$ }
//$$
    //$$ public static Component withDefaultLine(Component tooltip, boolean defaultValue) {
        //$$ return Component.translatable("chaoslib.sodium.default_tooltip", tooltip, defaultValue ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF);
    //$$ }
//$$ }
//#endif
