package dev.elifian.chaoslib.engine.blockdata;

import dev.elifian.chaoslib.api.blockdata.DataKey;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Every {@link DataKey} ever constructed, keyed by {@link DataKey#id()}.
 *
 * <p>Needed purely for persistence: a section's saved NBT only stores a key's string id next to its raw
 * bytes, so loading a section has to map that id back to the actual {@link DataKey} instance (and therefore
 * its kind/width/codec) to know how to decode the bytes. Keys must be registered - which happens
 * automatically inside {@link DataKey}'s factory methods - before any section referencing them is loaded.
 */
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
