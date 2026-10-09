package dev.elifian.chaoslib.common.engine.blockdata;

import dev.elifian.chaoslib.common.api.blockdata.DataKey;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class DataKeyRegistry {
    private static final Map<ResourceLocation, DataKey<?>> BY_ID = new ConcurrentHashMap<>();

    private DataKeyRegistry() {
    }

    public static void register(DataKey<?> key) {
        DataKey<?> existing = BY_ID.putIfAbsent(key.id(), key);
        if (existing != null && existing != key) {
            throw new IllegalStateException("Duplicate DataKey id: " + key.id());
        }
    }

    public static DataKey<?> byId(ResourceLocation id) {
        return BY_ID.get(id);
    }

    public static Collection<DataKey<?>> all() {
        return BY_ID.values();
    }
}
