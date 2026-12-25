package dev.elifian.chaoslib.common.mixin.engine.server;

import dev.elifian.chaoslib.common.api.animatable.ChaosAnimated;
import dev.elifian.chaoslib.common.engine.animation.ChaosAnimatedHolder;
import dev.elifian.chaoslib.common.engine.animation.ChaosAnimationRuntime;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class EntityAnimatedMixin implements ChaosAnimatedHolder {
    @Unique
    private @Nullable ChaosAnimated<?> chaoslib$animated;

    @Override
    public @Nullable ChaosAnimated<?> chaoslib$animated() {
        return this.chaoslib$animated;
    }

    @Override
    public void chaoslib$setAnimated(@Nullable ChaosAnimated<?> animated) {
        this.chaoslib$animated = animated;
    }

    @Inject(method = "setRemoved", at = @At("HEAD"))
    private void chaoslib$releaseAnimated(Entity.RemovalReason reason, CallbackInfo info) {
        ChaosAnimationRuntime.release(this);
    }
}
