package dev.elifian.chaoslib.common.engine.entity;

import dev.elifian.chaoslib.common.engine.render.ChaosRetainedDefinition;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedRenderer;
import dev.elifian.chaoslib.common.engine.render.ChaosRenderPass;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

@ClientOnly
public final class ChaosRetainedEntityAppearanceRegistry {
    private ChaosRetainedEntityAppearanceRegistry() {
    }

    @Nullable
    public static ChaosRetainedEntityAppearance resolve(Entity entity) {
        List<ChaosRetainedEntityAppearance> appearances = resolveAll(entity);
        return appearances.isEmpty() ? null : appearances.get(0);
    }

    public static List<ChaosRetainedEntityAppearance> resolveAll(Entity entity) {
        ChaosRetainedRenderer<Entity, Object> renderer =
                ChaosRetainedEntityRenderers.resolve(entity.getType());
        if (renderer == null) {
            return List.of();
        }
        ChaosRetainedDefinition<Entity, Object> definition = renderer.definition();
        return resolveAll(definition, definition.state().apply(entity));
    }

    static List<ChaosRetainedEntityAppearance> resolveAll(
            ChaosRetainedDefinition<Entity, Object> definition,
            Object state
    ) {
        ArrayList<ChaosRetainedEntityAppearance> appearances = new ArrayList<>(definition.passes().size());
        for (ChaosRenderPass<Object> pass : definition.passes()) {
            if (pass.enabled().test(state)) {
                appearances.add(definition.appearance(state, pass));
            }
        }
        return List.copyOf(appearances);
    }
}
