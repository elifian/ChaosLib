package dev.elifian.chaoslib.common.engine.hitbox;

import dev.elifian.chaoslib.common.api.hitbox.ChaosHitbox;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Parts built during the current tick, so collision, picks and hooks of one tick build each owner once. One memo per
 * side, touched only by that side's main thread; queries from any other thread build without it.
 */
public final class ChaosHitboxMemo {
    private static final ChaosHitboxMemo SERVER = new ChaosHitboxMemo();
    private static final ChaosHitboxMemo CLIENT = new ChaosHitboxMemo();
    private static volatile @Nullable Thread clientThread;
    private static volatile WeakReference<Level> clientLevel = new WeakReference<>(null);

    private final Map<Level, LevelMemo> levels = new WeakHashMap<>();

    private ChaosHitboxMemo() {
    }

    /** Called from the client main thread with the level it plays in, before its first query. */
    public static void bindClient(@Nullable Level level) {
        clientThread = Thread.currentThread();
        if (clientLevel.get() != level) clientLevel = new WeakReference<>(level);
    }

    /**
     * Whether the level is a played world rather than a contraption, schematic or ponder copy of blocks; those keep
     * vanilla shapes because their block positions are not world positions.
     */
    static boolean isWorld(Level level) {
        return level.isClientSide() ? clientLevel.get() == level : level instanceof ServerLevel;
    }

    /** Whether the current thread is the one that ticks the level. */
    static boolean ownsLevel(Level level) {
        if (level.isClientSide()) return Thread.currentThread() == clientThread;
        return level.getServer() != null && level.getServer().isSameThread();
    }

    /** The memo of the level's side when the current thread owns it, otherwise null. */
    static @Nullable LevelMemo of(Level level) {
        if (!ownsLevel(level)) return null;
        ChaosHitboxMemo memo = level.isClientSide() ? CLIENT : SERVER;
        LevelMemo levelMemo = memo.levels.get(level);
        if (levelMemo == null) {
            levelMemo = new LevelMemo();
            memo.levels.put(level, levelMemo);
        }
        levelMemo.advance(level.getGameTime());
        return levelMemo;
    }

    static final class LevelMemo {
        private long gameTime = Long.MIN_VALUE;
        private final Long2ObjectOpenHashMap<BlockEntry> blocks = new Long2ObjectOpenHashMap<>();
        private final Int2ObjectOpenHashMap<EntityEntry> entities = new Int2ObjectOpenHashMap<>();

        private void advance(long time) {
            if (time == this.gameTime) return;
            this.gameTime = time;
            this.blocks.clear();
            this.entities.clear();
        }

        @Nullable
        List<ChaosHitbox> block(long pos, BlockState state) {
            BlockEntry entry = this.blocks.get(pos);
            return entry != null && entry.state() == state ? entry.parts() : null;
        }

        void putBlock(long pos, BlockState state, List<ChaosHitbox> parts) {
            this.blocks.put(pos, new BlockEntry(state, parts));
        }

        /** Parts built this tick at the same pose; an entity that moved or turned since then gets null. */
        @Nullable
        List<ChaosHitbox> entity(int id, Vec3 position, float yaw) {
            EntityEntry entry = this.entities.get(id);
            return entry != null && entry.position().equals(position) && entry.yaw() == yaw ? entry.parts() : null;
        }

        void putEntity(int id, Vec3 position, float yaw, List<ChaosHitbox> parts) {
            this.entities.put(id, new EntityEntry(position, yaw, parts));
        }
    }

    private record BlockEntry(BlockState state, List<ChaosHitbox> parts) {
    }

    private record EntityEntry(Vec3 position, float yaw, List<ChaosHitbox> parts) {
    }
}
