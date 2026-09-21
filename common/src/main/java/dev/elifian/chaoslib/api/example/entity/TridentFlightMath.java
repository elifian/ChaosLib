package dev.elifian.chaoslib.api.example.entity;

/** Spin animation math for {@link TridentProjectileExample}, shared between rendering and the debug hitbox. */
final class TridentFlightMath {
    private static final float ROLL_DEGREES_PER_TICK = 36.0f;

    private TridentFlightMath() {
    }

    static float rollDegrees(int tickCount, int inGroundTime, boolean inGround, float partialTick) {
        float flightAge = inGround ? tickCount - inGroundTime : tickCount + partialTick;
        return flightAge * ROLL_DEGREES_PER_TICK;
    }
}
