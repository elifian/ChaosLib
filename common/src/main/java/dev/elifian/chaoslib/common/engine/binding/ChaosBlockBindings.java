package dev.elifian.chaoslib.common.engine.binding;

import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Block providers resolved per block state: the block itself when it implements the provider, else the block's
 * registration, else its first tag. The per-state index is immutable and rebuilt lazily after a registration or a tag
 * reload, so a lookup is one map read on any thread and costs nothing for a type nobody registered.
 */
public final class ChaosBlockBindings<P> {
    private static final List<ChaosBlockBindings<?>> ALL = new CopyOnWriteArrayList<>();

    private final Function<Block, @Nullable P> self;
    private final ChaosBindings<Block, P> bindings = new ChaosBindings<>();
    private final ChaosLazyIndex<Map<BlockState, P>> index = new ChaosLazyIndex<>(this::build);

    /** @param self the block as its own provider, null when its class does not implement it */
    public ChaosBlockBindings(Function<Block, @Nullable P> self) {
        this.self = self;
        ALL.add(this);
    }

    /** Tags were rebound; only indexes holding tag registrations depend on them. */
    public static void onTagsBound() {
        for (ChaosBlockBindings<?> bindings : ALL) {
            if (bindings.bindings.hasTags()) bindings.index.invalidate();
        }
    }

    public void put(Block block, P provider) {
        this.bindings.put(block, provider);
        this.index.invalidate();
    }

    public void put(TagKey<Block> tag, P provider) {
        this.bindings.put(tag, provider);
        this.index.invalidate();
    }

    public @Nullable P of(BlockState state) {
        Map<BlockState, P> current = this.index.get();
        return current.isEmpty() ? null : current.get(state);
    }

    public boolean isEmpty() {
        return this.index.get().isEmpty();
    }

    public boolean hasTags() {
        return this.bindings.hasTags();
    }

    /** Every state with a provider; the instance stays the same until the next rebuild. */
    public Map<BlockState, P> states() {
        return this.index.get();
    }

    /** The provider of the state by the lookup order, without the index; for building other indexes. */
    public @Nullable P resolve(BlockState state) {
        P own = this.self.apply(state.getBlock());
        return own != null ? own : this.bindings.find(state.getBlock(), (block, tag) -> state.is(tag));
    }

    private Map<BlockState, P> build() {
        Map<BlockState, P> states = new Reference2ObjectOpenHashMap<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                P provider = this.resolve(state);
                if (provider != null) states.put(state, provider);
            }
        }
        return states.isEmpty() ? Map.of() : states;
    }
}
