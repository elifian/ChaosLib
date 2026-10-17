package dev.elifian.chaoslib.common.api.tick;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.tick.ChaosTickSpreadEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client entity ticks spread across the frames between two game ticks, so a crowd of mobs does not land on the tick
 * frame. ChaosLib mobs are spread by default; each ticks at a phase derived from its id and is drawn from that moment.
 */
@ChaosApi.Since("2.2.0")
public final class ChaosTickSpreading {
    private static final Set<EntityType<?>> EXCLUDED_TYPES = ConcurrentHashMap.newKeySet();
    private static volatile boolean spreadsAllEntities;

    private ChaosTickSpreading() {
    }

    /** Ticks this type together with the game tick, as vanilla does. */
    public static void exclude(EntityType<?> type) {
        EXCLUDED_TYPES.add(type);
    }

    public static boolean isExcluded(EntityType<?> type) {
        return EXCLUDED_TYPES.contains(type);
    }

    /** Spreads every client entity, not only ChaosLib mobs. The local player and what it rides are never spread. */
    public static void setSpreadsAllEntities(boolean spreads) {
        spreadsAllEntities = spreads;
    }

    public static boolean spreadsAllEntities() {
        return spreadsAllEntities;
    }

    /** Partial tick to draw this entity with. Use it instead of the frame's when drawing outside entity rendering. */
    public static float partialTick(Entity entity, float framePartialTick) {
        float phase = ((ChaosTickSpreadEntity) entity).chaoslib$tickPhase();
        if (phase < 0.0f) {
            return framePartialTick;
        }
        float shifted = framePartialTick - phase;
        return shifted < 0.0f ? shifted + 1.0f : shifted;
    }
}
