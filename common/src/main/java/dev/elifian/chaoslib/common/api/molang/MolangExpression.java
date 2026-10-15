package dev.elifian.chaoslib.common.api.molang;

import dev.elifian.chaoslib.common.api.ChaosApi;

@FunctionalInterface
@ChaosApi.Since("2.2.0")
public interface MolangExpression {
    MolangValue evaluate(MolangContext context);

    default double evaluateNumber(MolangContext context) {
        return this.evaluate(context).asNumber();
    }
}

