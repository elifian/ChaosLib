//#file-if MC < 26.3
package dev.elifian.chaoslib.core.mixin;

import net.minecraft.client.renderer.EffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EffectInstance.class)
public interface EffectInstanceProgramAccessor {
    @Accessor("lastProgramId")
    static void chaoslib$setLastProgramId(int program) {
        throw new AssertionError();
    }
}
