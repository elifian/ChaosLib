package dev.elifian.chaoslib.common.api.molang;

import dev.elifian.chaoslib.common.api.ChaosApi;
import org.jetbrains.annotations.Nullable;

import java.util.List;

@ChaosApi.Since("2.2.0")
public interface MolangApiQueryProvider {
    default @Nullable MolangValue getQueryValue(String normalizedPath) {
        return null;
    }

    default @Nullable MolangValue callQuery(String normalizedName, List<MolangValue> args) {
        return null;
    }
}
