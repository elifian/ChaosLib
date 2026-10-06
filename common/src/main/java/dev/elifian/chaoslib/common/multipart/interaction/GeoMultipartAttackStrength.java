package dev.elifian.chaoslib.common.multipart.interaction;

import net.minecraft.world.entity.player.Player;

public final class GeoMultipartAttackStrength {
    private static final ThreadLocal<Float> CURRENT = new ThreadLocal<>();

    private GeoMultipartAttackStrength() {
    }

    public static void begin(Player player) {
        CURRENT.set(player.getAttackStrengthScale(0.5f));
    }

    public static void end() {
        CURRENT.remove();
    }

    public static float resolve(Player player) {
        Float captured = CURRENT.get();
        return captured != null ? captured : player.getAttackStrengthScale(0.5f);
    }
}
