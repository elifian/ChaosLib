package dev.elifian.chaoslib.common.api.multipart;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.world.entity.Entity;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Global vetoes on every part query, so other mods can filter collisions, targeting, projectiles, damage and use. */
@ChaosApi.Since("2.2.0")
public final class GeoMultipartRules {
    private static final List<GeoMultipartRule> RULES = new CopyOnWriteArrayList<>();

    private GeoMultipartRules() {
    }

    /** Rules run after the owner and part checks and can only deny. */
    public static void register(GeoMultipartRule rule) {
        RULES.add(rule);
    }

    public static void unregister(GeoMultipartRule rule) {
        RULES.remove(rule);
    }

    /** Whether every rule and the other side of the query allow the interaction. */
    public static boolean allows(GeoMultipartInteractionType type, GeoEntityPart<?> part, Entity other) {
        if (other instanceof GeoMultipartCollisionAware aware && !aware.canInteractWithMultipart(type, part)) {
            return false;
        }

        for (GeoMultipartRule rule : RULES) {
            if (!rule.allows(type, part, other)) {
                return false;
            }
        }

        return true;
    }
}
