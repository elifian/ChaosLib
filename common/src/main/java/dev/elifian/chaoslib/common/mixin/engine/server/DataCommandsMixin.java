package dev.elifian.chaoslib.common.mixin.engine.server;

import com.google.common.collect.ImmutableList;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.elifian.chaoslib.common.engine.blockdata.RetainedDataAccessor;
//#if MC >= 26.3
//$$ import net.minecraft.server.commands.ArgProvider;
//$$ import net.minecraft.server.commands.data.DataAccessor;
//#endif
import net.minecraft.server.commands.data.DataCommands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//#if MC >= 26.3
//$$ import java.util.List;
//#endif
import java.util.function.Function;

@Mixin(DataCommands.class)
abstract class DataCommandsMixin {
//#if MC >= 26.3
    //$$ @ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE", target = "Ljava/util/List;of(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/List;", remap = false))
    //$$ private static List<ArgProvider.Factory<DataAccessor>> chaoslib$addRetained(List<ArgProvider.Factory<DataAccessor>> providers) {
        //$$ return ImmutableList.<ArgProvider.Factory<DataAccessor>>builder()
                //$$ .addAll(providers)
                //$$ .add(RetainedDataAccessor.PROVIDER)
                //$$ .build();
    //$$ }
//#else
    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE", target = "Lcom/google/common/collect/ImmutableList;" + "of(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Lcom/google/common/collect/ImmutableList;", remap = false))
    private static ImmutableList<Function<String, DataCommands.DataProvider>> chaoslib$addRetained(ImmutableList<Function<String, DataCommands.DataProvider>> providers) {
        return ImmutableList.<Function<String, DataCommands.DataProvider>>builder()
                .addAll(providers)
                .add(RetainedDataAccessor.PROVIDER)
                .build();
    }
//#endif
}
