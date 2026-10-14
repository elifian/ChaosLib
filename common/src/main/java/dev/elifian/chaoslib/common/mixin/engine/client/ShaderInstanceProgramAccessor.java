package dev.elifian.chaoslib.common.mixin.engine.client;

import net.minecraft.client.renderer.ShaderInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ShaderInstance.class)
public interface ShaderInstanceProgramAccessor {
    @Accessor("lastProgramId")
    static void chaoslib$setLastProgramId(int program) {
        throw new AssertionError();
    }
}
