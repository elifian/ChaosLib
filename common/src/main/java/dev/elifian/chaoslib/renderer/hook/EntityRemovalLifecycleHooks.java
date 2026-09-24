package dev.elifian.chaoslib.renderer.hook;

import dev.elifian.chaoslib.engine.entity.ChaosRetainedEntityManager;
import net.minecraft.world.entity.Entity;

public final class EntityRemovalLifecycleHooks {
    private EntityRemovalLifecycleHooks() {
    }

    public static void removeRetainedEntity(Entity entity) {
        ChaosRetainedEntityManager.remove(entity);
    }
}
