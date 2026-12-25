package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.api.block.ChaosBlockEntityVisual;
import dev.elifian.chaoslib.common.config.ChaosLibRenderingOptions;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.jetbrains.annotations.Nullable;

/**
 * Registered visuals with the config switch resolved per type, so the hot lookup reads one flag. Filled on the render thread
 * before any level loads and read from any thread afterwards.
 */
@ClientOnly
public final class ChaosBlockEntityVisualTable {
    private final Map<BlockEntityType<?>, Entry> byType = new IdentityHashMap<>();
    private final List<Entry> entries = new ArrayList<>();

    void add(BlockEntityType<?> type, String id, ChaosBlockEntityVisual<?> visual, ChaosLibRenderingOptions rendering) {
        Entry entry = new Entry(type, id, visual);
        if (this.byType.putIfAbsent(type, entry) != null) throw new IllegalStateException("Block entity visual already registered for " + type);
        this.entries.add(entry);
        entry.enabled = rendering.blockEntityVisuals && !rendering.disabledBlockEntityVisuals.contains(id);
    }

    /** Applies the switches; returns the types whose switch flipped. */
    Set<BlockEntityType<?>> configure(ChaosLibRenderingOptions rendering) {
        Set<String> disabled = new HashSet<>(rendering.disabledBlockEntityVisuals);
        Set<BlockEntityType<?>> switched = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Entry entry : this.entries) {
            boolean enabled = rendering.blockEntityVisuals && !disabled.contains(entry.id);
            if (enabled != entry.enabled) switched.add(entry.type);
            entry.enabled = enabled;
        }
        return switched;
    }

    @Nullable Entry get(BlockEntityType<?> type) {
        return this.byType.get(type);
    }

    Collection<Entry> entries() {
        return Collections.unmodifiableList(this.entries);
    }

    public static final class Entry {
        private final BlockEntityType<?> type;
        private final String id;
        private final ChaosBlockEntityVisual<BlockEntity> visual;
        // Written by configure on the render thread, read by draws() on chunk builder threads too.
        private volatile boolean enabled;

        @SuppressWarnings("unchecked")
        private Entry(BlockEntityType<?> type, String id, ChaosBlockEntityVisual<?> visual) {
            this.type = type;
            this.id = id;
            // The engine's own erasure: a visual registered for a type only ever receives block entities of that type.
            this.visual = (ChaosBlockEntityVisual<BlockEntity>) visual;
        }

        public BlockEntityType<?> type() {
            return this.type;
        }

        /** The type's registry id, the form the disabled list stores. */
        public String id() {
            return this.id;
        }

        public ChaosBlockEntityVisual<BlockEntity> visual() {
            return this.visual;
        }

        /** Whether the config lets the engine draw this type; the visual may still refuse single block entities. */
        public boolean enabled() {
            return this.enabled;
        }
    }
}
