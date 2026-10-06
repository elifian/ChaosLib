package dev.elifian.chaoslib.common.api.multipart;

import net.minecraft.world.entity.Entity;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Registry of global {@link GeoMultipartRule} vetoes applied to every multipart hitbox query, so that
 * third parties can filter collisions, targeting, projectiles, damage and interactions without mixins.
 */
public final class GeoMultipartRules {
    private static final List<GeoMultipartRule> RULES = new CopyOnWriteArrayList<>();

    private GeoMultipartRules() {
    }

    /**
     * Registers a global rule. Rules are evaluated after owner and part level checks and can only deny.
     */
    public static void register(GeoMultipartRule rule) {
        RULES.add(rule);
    }

    /**
     * Unregisters a previously registered rule.
     */
    public static void unregister(GeoMultipartRule rule) {
        RULES.remove(rule);
    }

    /**
     * Returns whether every registered rule and the other side of the query allow the interaction.
     */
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
