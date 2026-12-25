//#file-if MC >= 1.21.1
//$$ package dev.elifian.chaoslib.core.sodium;
//$$
//$$ import java.util.Comparator;
//$$ import java.util.List;
//$$ import net.caffeinemc.mods.sodium.client.config.structure.ModOptions;
//$$
//$$ public final class SodiumModOrder {
    //$$ private static final List<String> ORDER = List.of("avel", "chaoslib", "chaoslib_core", "fallenlib");
//$$
    //$$ private SodiumModOrder() {
    //$$ }
//$$
    //$$ public static void group(List<ModOptions> mods) {
        //$$ List<ModOptions> members = mods.stream().filter(SodiumModOrder::isMember).sorted(Comparator.comparingInt(mod -> ORDER.indexOf(mod.configId()))).toList();
        //$$ if (members.isEmpty()) return;
        //$$ int anchor = 0;
        //$$ while (!isMember(mods.get(anchor))) anchor++;
        //$$ mods.removeAll(members);
        //$$ mods.addAll(anchor, members);
    //$$ }
//$$
    //$$ private static boolean isMember(ModOptions mod) {
        //$$ return ORDER.contains(mod.configId());
    //$$ }
//$$ }
