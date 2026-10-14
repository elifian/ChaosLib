package dev.elifian.chaoslib.common.mixin.engine.client;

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
