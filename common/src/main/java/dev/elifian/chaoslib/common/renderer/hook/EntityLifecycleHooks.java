package dev.elifian.chaoslib.common.renderer.hook;

import dev.elifian.chaoslib.common.engine.entity.ChaosRetainedEntityManager;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.world.entity.Entity;

@ClientOnly
public final class EntityLifecycleHooks {
    private EntityLifecycleHooks() {
    }

    public static void tickRetainedEntity(Entity entity) {
        ChaosRetainedEntityManager.tick(entity);
    }
}
