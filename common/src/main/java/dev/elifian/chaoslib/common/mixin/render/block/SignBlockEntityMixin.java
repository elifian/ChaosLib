//#file-if MC < 26.3
package dev.elifian.chaoslib.common.mixin.render.block;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosSignVisual;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//#if MC >= 1.21.1
//$$ import net.minecraft.core.HolderLookup;
//#endif

/** Text set by the edit screen or loaded from a block entity packet moves a sign into or out of its section list. */
@Mixin(SignBlockEntity.class)
abstract class SignBlockEntityMixin {
    @Inject(method = "setText", at = @At("HEAD"))
    private void chaoslib$readTextBefore(SignText text, boolean front, CallbackInfoReturnable<Boolean> info, @Share("hadText") LocalBooleanRef hadText) {
        hadText.set(ChaosSignVisual.hasText((SignBlockEntity) (Object) this));
    }

    @Inject(method = "setText", at = @At("RETURN"))
    private void chaoslib$remeshOnText(SignText text, boolean front, CallbackInfoReturnable<Boolean> info, @Share("hadText") LocalBooleanRef hadText) {
        ChaosSignVisual.textChanged((SignBlockEntity) (Object) this, hadText.get());
    }

//#if MC >= 1.21.1
    //$$ @Inject(method = "loadAdditional", at = @At("HEAD"))
    //$$ private void chaoslib$readLoadedTextBefore(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo info, @Share("hadText") LocalBooleanRef hadText) {
        //$$ hadText.set(ChaosSignVisual.hasText((SignBlockEntity) (Object) this));
    //$$ }
//$$
    //$$ @Inject(method = "loadAdditional", at = @At("RETURN"))
    //$$ private void chaoslib$remeshOnLoadedText(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo info, @Share("hadText") LocalBooleanRef hadText) {
        //$$ ChaosSignVisual.textChanged((SignBlockEntity) (Object) this, hadText.get());
    //$$ }
//#else
    @Inject(method = "load", at = @At("HEAD"))
    private void chaoslib$readLoadedTextBefore(CompoundTag tag, CallbackInfo info, @Share("hadText") LocalBooleanRef hadText) {
        hadText.set(ChaosSignVisual.hasText((SignBlockEntity) (Object) this));
    }

    @Inject(method = "load", at = @At("RETURN"))
    private void chaoslib$remeshOnLoadedText(CompoundTag tag, CallbackInfo info, @Share("hadText") LocalBooleanRef hadText) {
        ChaosSignVisual.textChanged((SignBlockEntity) (Object) this, hadText.get());
    }
//#endif
}
