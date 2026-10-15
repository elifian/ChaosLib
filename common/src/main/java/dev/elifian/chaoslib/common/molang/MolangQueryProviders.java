package dev.elifian.chaoslib.common.molang;

import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class MolangQueryProviders {
    private MolangQueryProviders() {
    }

    public static MolangQueryProvider composite(MolangQueryProvider... providers) {
        return new MolangQueryProvider() {
            @Override
            public @Nullable MolangRuntime.MolangValue getQueryValue(String normalizedPath) {
                for (MolangQueryProvider provider : providers) {
                    if (provider == null) {
                        continue;
                    }
                    MolangRuntime.MolangValue value = provider.getQueryValue(normalizedPath);
                    if (value != null) {
                        return value;
                    }
                }
                return null;
            }

            @Override
            public @Nullable MolangRuntime.MolangValue callQuery(String normalizedName,
                    List<MolangRuntime.MolangValue> args) {
                for (MolangQueryProvider provider : providers) {
                    if (provider == null) {
                        continue;
                    }
                    MolangRuntime.MolangValue value = provider.callQuery(normalizedName, args);
                    if (value != null) {
                        return value;
                    }
                }
                return null;
            }
        };
    }
}
