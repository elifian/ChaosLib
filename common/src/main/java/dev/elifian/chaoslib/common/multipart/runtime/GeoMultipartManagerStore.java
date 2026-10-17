package dev.elifian.chaoslib.common.multipart.runtime;

import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class GeoMultipartManagerStore {
    public interface ManagedEntity {
        @Nullable
        GeoMultipartPartManager<?> chaoslib$multipartManager();

        void chaoslib$setMultipartManager(@Nullable GeoMultipartPartManager<?> manager);
    }

    private static final Map<Level, GeoMultipartSpatialIndex> SERVER_INDICES = new ConcurrentHashMap<>();
    private static volatile @Nullable GeoMultipartSpatialIndex clientIndex;

    private GeoMultipartManagerStore() {
    }

    @SuppressWarnings("unchecked")
    public static <T extends Entity & GeoMultipartEntity> GeoMultipartPartManager<T> get(T entity) {
        ManagedEntity managed = (ManagedEntity) entity;
        GeoMultipartPartManager<?> existing = managed.chaoslib$multipartManager();
        if (existing != null) {
            return (GeoMultipartPartManager<T>) existing;
        }

        GeoMultipartPartManager<T> manager = new GeoMultipartPartManager<>(entity);
        entity.registerMultipartParts(manager);
        managed.chaoslib$setMultipartManager(manager);
        if (!entity.isRemoved()) {
            indexFor(entity.level()).add(manager);
        }
        return manager;
    }

    public static void refresh(Entity entity, GeoMultipartPartManager<?> manager) {
        GeoMultipartSpatialIndex index = manager.spatialIndex();
        if (index != null && index.level() == entity.level() || entity.isRemoved()) {
            return;
        }
        if (index != null) {
            detach(index, manager);
        }
        indexFor(entity.level()).add(manager);
    }

    public static void moved(Entity entity, double x, double y, double z) {
        GeoMultipartPartManager<?> manager = ((ManagedEntity) entity).chaoslib$multipartManager();
        if (manager != null && manager.spatialIndex() != null) {
            manager.spatialIndex().move(manager, x, y, z);
        }
    }

    public static void remove(Entity entity) {
        GeoMultipartPartManager<?> manager = ((ManagedEntity) entity).chaoslib$multipartManager();
        if (manager != null && manager.spatialIndex() != null) {
            detach(manager.spatialIndex(), manager);
        }
    }

    public static @Nullable GeoMultipartSpatialIndex index(CollisionGetter world) {
        if (!(world instanceof Level level)) {
            return null;
        }
        if (level.isClientSide) {
            GeoMultipartSpatialIndex index = clientIndex;
            return index != null && index.level() == level && !index.isEmpty() ? index : null;
        }
        GeoMultipartSpatialIndex index = SERVER_INDICES.get(level);
        return index != null && !index.isEmpty() ? index : null;
    }

    public static List<GeoMultipartEntity> entitiesIn(Level level) {
        GeoMultipartSpatialIndex index = index(level);
        return index == null ? List.of() : index.entities();
    }

    private static GeoMultipartSpatialIndex indexFor(Level level) {
        if (level.isClientSide) {
            GeoMultipartSpatialIndex index = clientIndex;
            if (index == null || index.level() != level) {
                index = new GeoMultipartSpatialIndex(level);
                clientIndex = index;
            }
            return index;
        }
        return SERVER_INDICES.computeIfAbsent(level, GeoMultipartSpatialIndex::new);
    }

    private static void detach(GeoMultipartSpatialIndex index, GeoMultipartPartManager<?> manager) {
        index.remove(manager);
        if (index.isEmpty() && !index.level().isClientSide) {
            SERVER_INDICES.remove(index.level(), index);
        }
    }
}
