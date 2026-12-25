package dev.elifian.chaoslib.common.mixin.engine.server;

import dev.elifian.chaoslib.common.engine.binding.ChaosBlockBindings;
import dev.elifian.chaoslib.common.engine.hitbox.ChaosBlockHitboxIndex;
import java.util.Collection;
import net.minecraft.core.Holder;
import net.minecraft.tags.TagKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Every tag reload rebinds each holder, so this is the one place tag membership changes on both sides.
@Mixin(Holder.Reference.class)
abstract class HitboxHolderTagsMixin<T> {
    @Inject(method = "bindTags", at = @At("TAIL"))
    private void chaoslib$rebuildHitboxTags(Collection<TagKey<T>> tags, CallbackInfo info) {
        ChaosBlockBindings.onTagsBound();
        ChaosBlockHitboxIndex.onTagsBound();
    }
}
