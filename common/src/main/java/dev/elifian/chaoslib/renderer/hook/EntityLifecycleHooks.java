package dev.elifian.chaoslib.renderer.hook;

import dev.elifian.chaoslib.engine.entity.ChaosRetainedEntityManager;
import dev.elifian.chaoslib.platform.ClientOnly;
import net.minecraft.world.entity.Entity;

/** Entry points used by the client entity lifecycle mixin, so every injection stays a single call. */
@ClientOnly
public final class EntityLifecycleHooks {
    private EntityLifecycleHooks() {
    }

    public static void tickRetainedEntity(Entity entity) {
        ChaosRetainedEntityManager.tick(entity);
    }
}
