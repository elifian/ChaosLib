package dev.elifian.chaoslib.common.mixin.engine.server;

import com.google.common.collect.ImmutableList;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.elifian.chaoslib.common.engine.blockdata.RetainedDataAccessor;
import net.minecraft.server.commands.data.DataCommands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Function;

@Mixin(DataCommands.class)
abstract class DataCommandsMixin {
    @ModifyExpressionValue(
            method = "<clinit>",
            at = @At(value = "INVOKE", target = "Lcom/google/common/collect/ImmutableList;of(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Lcom/google/common/collect/ImmutableList;", remap = false)
    )
    private static ImmutableList<Function<String, DataCommands.DataProvider>> chaoslib$addRetained(ImmutableList<Function<String, DataCommands.DataProvider>> providers) {
        return ImmutableList.<Function<String, DataCommands.DataProvider>>builder().addAll(providers).add(RetainedDataAccessor.PROVIDER).build();
    }
}
