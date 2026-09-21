package dev.elifian.chaoslib.engine.entity;

import dev.elifian.chaoslib.engine.render.ChaosRetainedRenderer;
import dev.elifian.chaoslib.platform.ClientOnly;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import org.jetbrains.annotations.Nullable;

/** Client registry of one immutable retained renderer definition per entity type. */
@ClientOnly
public final class ChaosRetainedEntityRenderers {
    private static final Map<EntityType<?>, ChaosRetainedRenderer<?, ?>> RENDERERS = new IdentityHashMap<>();

    private ChaosRetainedEntityRenderers() {
    }

    public static <E extends Entity, S> void register(
            EntityType<E> type, ChaosRetainedRenderer<E, S> renderer) {
        Objects.requireNonNull(renderer, "renderer").definition();
        if (RENDERERS.putIfAbsent(Objects.requireNonNull(type, "type"), renderer) != null) {
            throw new IllegalStateException("Population renderer already registered for " + type);
        }
    }

    @SuppressWarnings("unchecked")
    static <E extends Entity, S> @Nullable ChaosRetainedRenderer<E, S> resolve(EntityType<?> type) {
        return (ChaosRetainedRenderer<E, S>) RENDERERS.get(type);
    }
}
