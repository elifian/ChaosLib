package dev.elifian.chaoslib.common.mixin.engine.server;

import dev.elifian.chaoslib.common.engine.hook.AnimatedCollisionPalette;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PalettedContainer.class)
abstract class PalettedContainerAnimatedCollisionMixin<T> implements AnimatedCollisionPalette {
    // The set the cached answer belongs to; null until first asked and after read() replaced the palette.
    @Unique
    private @Nullable Set<BlockState> chaoslib$animatedStates;
    @Unique
    private boolean chaoslib$mayHaveAnimated;

    @Shadow
    public abstract boolean maybeHas(Predicate<T> predicate);

    @Override
    public boolean chaoslib$mayHaveAnimatedCollision(Set<BlockState> states) {
        if (this.chaoslib$animatedStates != states) {
            this.chaoslib$mayHaveAnimated = this.maybeHas(states::contains);
            this.chaoslib$animatedStates = states;
        }
        return this.chaoslib$mayHaveAnimated;
    }

    // Every palette entry, including the ones a resize copies over, enters through these two writes, so a cached "no" holds until one of them stores an animated state.
    @Inject(method = "getAndSet(ILjava/lang/Object;)Ljava/lang/Object;", at = @At("HEAD"))
    private void chaoslib$noteAnimatedSwap(int index, T value, CallbackInfoReturnable<T> info) {
        this.chaoslib$noteAnimated(value);
    }

    @Inject(method = "set(ILjava/lang/Object;)V", at = @At("HEAD"))
    private void chaoslib$noteAnimatedSet(int index, T value, CallbackInfo info) {
        this.chaoslib$noteAnimated(value);
    }

    @Inject(method = "read", at = @At("HEAD"))
    private void chaoslib$forgetAnimated(FriendlyByteBuf buffer, CallbackInfo info) {
        this.chaoslib$animatedStates = null;
    }

    @Unique
    private void chaoslib$noteAnimated(T value) {
        Set<BlockState> states = this.chaoslib$animatedStates;
        if (states != null && states.contains(value)) this.chaoslib$mayHaveAnimated = true;
    }
}
