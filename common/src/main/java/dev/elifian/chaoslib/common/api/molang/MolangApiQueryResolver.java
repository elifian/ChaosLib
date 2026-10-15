package dev.elifian.chaoslib.common.api.molang;

import dev.elifian.chaoslib.common.api.ChaosApi;
import org.jetbrains.annotations.Nullable;

import java.util.List;

@ChaosApi.Since("2.2.0")
public interface MolangApiQueryResolver {
    @Nullable MolangValue resolveValue(String normalizedPath, MolangContext context);

    @Nullable MolangValue resolveCall(String normalizedName, List<MolangValue> args, MolangContext context);
}
