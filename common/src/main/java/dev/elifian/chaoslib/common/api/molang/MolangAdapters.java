package dev.elifian.chaoslib.common.api.molang;

import dev.elifian.chaoslib.common.molang.MolangQueryResolver;
import dev.elifian.chaoslib.common.molang.MolangQueryResolvers;
import dev.elifian.chaoslib.common.molang.MolangRuntime;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

final class MolangAdapters {
    private MolangAdapters() {
    }

    static MolangValue wrap(MolangRuntime.MolangValue value) {
        return new MolangValue(value);
    }

    static MolangRuntime.MolangValue unwrap(@Nullable MolangValue value) {
        return value == null ? MolangRuntime.MolangValue.NULL : value.delegate();
    }

    static List<MolangRuntime.MolangValue> unwrapList(List<MolangValue> values) {
        List<MolangRuntime.MolangValue> unwrapped = new ArrayList<>(values.size());
        for (MolangValue value : values) {
            unwrapped.add(unwrap(value));
        }
        return List.copyOf(unwrapped);
    }

    static MolangRuntime.Context unwrap(MolangContext context) {
        if (context instanceof MolangMutableContext mutableContext) {
            return mutableContext.delegate();
        }
        if (context instanceof WrappedMolangContext wrapped) {
            return wrapped.delegate();
        }
        throw new IllegalArgumentException("Unsupported MolangContext implementation: " + context.getClass().getName());
    }

    static MolangQueryResolver adapt(MolangApiQueryResolver resolver) {
        if (resolver == null) {
            return MolangQueryResolvers.empty();
        }
        return new MolangQueryResolver() {
            @Override
            public MolangRuntime.MolangValue resolveValue(String normalizedPath, MolangRuntime.Context context) {
                return unwrap(resolver.resolveValue(normalizedPath, new WrappedMolangContext(context)));
            }

            @Override
            public MolangRuntime.MolangValue resolveCall(String normalizedName, List<MolangRuntime.MolangValue> args,
                    MolangRuntime.Context context) {
                List<MolangValue> wrappedArgs = new ArrayList<>(args.size());
                for (MolangRuntime.MolangValue arg : args) {
                    wrappedArgs.add(wrap(arg));
                }
                return unwrap(resolver.resolveCall(normalizedName, wrappedArgs, new WrappedMolangContext(context)));
            }
        };
    }

    static MolangApiQueryResolver wrap(MolangQueryResolver resolver) {
        return new MolangApiQueryResolver() {
            @Override
            public MolangValue resolveValue(String normalizedPath, MolangContext context) {
                return MolangAdapters.wrap(resolver.resolveValue(normalizedPath, unwrap(context)));
            }

            @Override
            public MolangValue resolveCall(String normalizedName, List<MolangValue> args, MolangContext context) {
                return MolangAdapters.wrap(resolver.resolveCall(normalizedName, unwrapList(args), unwrap(context)));
            }
        };
    }
}
