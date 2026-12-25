package dev.elifian.chaoslib.common.engine.binding;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import net.minecraft.tags.TagKey;
import org.jetbrains.annotations.Nullable;

/**
 * Providers registered per key (block, block entity type, entity type) and per tag of the key's registry, the one
 * lookup every "register for any block or type" API reads. Registration swaps an immutable snapshot, so readers on any
 * thread take no lock. A later registration for the same key replaces the earlier one; tags are tried in registration
 * order.
 */
public final class ChaosBindings<K, P> {
    private volatile Snapshot<K, P> snapshot = new Snapshot<>(Map.of(), List.of());

    public synchronized void put(K key, P provider) {
        Map<K, P> keys = new HashMap<>(this.snapshot.keys());
        keys.put(key, provider);
        this.snapshot = new Snapshot<>(Map.copyOf(keys), this.snapshot.tags());
    }

    public synchronized void put(TagKey<K> tag, P provider) {
        List<Tagged<K, P>> tags = new ArrayList<>(this.snapshot.tags());
        tags.add(new Tagged<>(tag, provider));
        this.snapshot = new Snapshot<>(this.snapshot.keys(), List.copyOf(tags));
    }

    public boolean isEmpty() {
        Snapshot<K, P> current = this.snapshot;
        return current.keys().isEmpty() && current.tags().isEmpty();
    }

    public boolean hasTags() {
        return !this.snapshot.tags().isEmpty();
    }

    public Map<K, P> keys() {
        return this.snapshot.keys();
    }

    public @Nullable P get(K key) {
        return this.snapshot.keys().get(key);
    }

    /** The key's own provider, else the provider of the first tag that contains the key. */
    public @Nullable P find(K key, BiPredicate<K, TagKey<K>> inTag) {
        Snapshot<K, P> current = this.snapshot;
        P provider = current.keys().get(key);
        if (provider != null) return provider;
        for (Tagged<K, P> tagged : current.tags()) {
            if (inTag.test(key, tagged.tag())) return tagged.provider();
        }
        return null;
    }

    private record Snapshot<K, P>(Map<K, P> keys, List<Tagged<K, P>> tags) {
    }

    private record Tagged<K, P>(TagKey<K> tag, P provider) {
    }
}
