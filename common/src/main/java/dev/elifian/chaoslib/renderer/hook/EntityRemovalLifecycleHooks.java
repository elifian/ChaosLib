package dev.elifian.chaoslib.renderer.hook;

import dev.elifian.chaoslib.engine.entity.ChaosRetainedEntityManager;
import net.minecraft.world.entity.Entity;

/** Entry points used by the entity removal lifecycle mixin, so every injection stays a single call. */
public final class EntityRemovalLifecycleHooks {
    private EntityRemovalLifecycleHooks() {
    }

    public static void removeRetainedEntity(Entity entity) {
        ChaosRetainedEntityManager.remove(entity);
    }
}
