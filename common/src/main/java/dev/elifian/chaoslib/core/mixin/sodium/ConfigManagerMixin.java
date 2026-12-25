//#file-if MC >= 1.21.1
//$$ package dev.elifian.chaoslib.core.mixin.sodium;
//$$
//$$ import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
//$$ import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
//$$ import dev.elifian.chaoslib.core.sodium.SodiumModOrder;
//$$ import it.unimi.dsi.fastutil.objects.ObjectArrayList;
//$$ import java.util.Comparator;
//$$ import net.caffeinemc.mods.sodium.client.config.ConfigManager;
//$$ import net.caffeinemc.mods.sodium.client.config.structure.ModOptions;
//$$ import org.spongepowered.asm.mixin.Mixin;
//$$ import org.spongepowered.asm.mixin.injection.At;
//$$
//$$ @Mixin(value = ConfigManager.class, remap = false)
//$$ public abstract class ConfigManagerMixin {
    //$$ @WrapOperation(method = "registerConfigs", at = @At(value = "INVOKE", target = "Lit/unimi/dsi/fastutil/objects/ObjectArrayList;sort(Ljava/util/Comparator;)V"))
    //$$ private static void chaosLib$groupOwnMods(ObjectArrayList<ModOptions> mods, Comparator<ModOptions> byName, Operation<Void> sort) {
        //$$ sort.call(mods, byName);
        //$$ SodiumModOrder.group(mods);
    //$$ }
//$$ }
