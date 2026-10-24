//#if MC >= 1.21.1
//$$ package dev.elifian.chaoslib.core.mixin.sodium;
//$$
//$$ import net.caffeinemc.mods.sodium.client.config.structure.Config;
//$$ import net.caffeinemc.mods.sodium.client.config.structure.Option;
//$$ import net.minecraft.resources.ResourceLocation;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.gen.Accessor;
//$$
//$$ @Mixin(value = Option.class, remap = false)
//$$ public interface SodiumOptionAccessor {
    //$$ @Accessor("id")
    //$$ ResourceLocation chaosLib$id();
//$$
    //$$ @Accessor("state")
    //$$ Config chaosLib$state();
//$$ }
//#endif
