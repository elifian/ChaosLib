package dev.elifian.chaoslib.common.api.molang;

import dev.elifian.chaoslib.common.api.ChaosApi;

import java.util.List;
import java.util.function.Supplier;

@ChaosApi.Since("2.2.0")
public interface MolangContext {
    MolangValue get(String path);

    void set(String path, MolangValue value);

    void setLazy(String path, Supplier<MolangValue> valueSupplier);

    MolangValue call(String name, List<MolangValue> args);

    MolangContext branch(MolangValue thisValue);
}

