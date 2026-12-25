package dev.elifian.chaoslib.common.engine.binding;

import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import org.jetbrains.annotations.Nullable;

/**
 * An immutable index built on first read and dropped by {@link #invalidate()} from any thread. Each build carries the
 * generation it started from, so a build that an invalidation overtook is never served; the reader builds again.
 */
public final class ChaosLazyIndex<T> {
    private final Supplier<T> builder;
    private final AtomicLong generation = new AtomicLong();
    private volatile @Nullable Built<T> built;

    public ChaosLazyIndex(Supplier<T> builder) {
        this.builder = builder;
    }

    public void invalidate() {
        this.generation.incrementAndGet();
    }

    public T get() {
        while (true) {
            long current = this.generation.get();
            Built<T> snapshot = this.built;
            if (snapshot != null && snapshot.generation() == current) return snapshot.value();
            T value = this.builder.get();
            if (this.generation.get() != current) continue;
            this.built = new Built<>(current, value);
            return value;
        }
    }

    private record Built<T>(long generation, T value) {
    }
}
