package dev.elifian.chaoslib.common.engine;

import dev.elifian.chaoslib.common.api.render.ChaosRenderSpaceProvider;
import dev.elifian.chaoslib.common.compat.sable.ChaosSableSpaceProvider;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4d;
import org.joml.Matrix4dc;
import org.joml.Vector3d;

public final class ChaosEngineSpaces {
    public static final int WORLD = 0;
    public static final int VEC4S_PER_SPACE = 4;
    private static final int MAX_SPACES = 1 << 16;
    private static final List<ChaosRenderSpaceProvider> PROVIDERS = new CopyOnWriteArrayList<>();

    static {
        if (ChaosSableSpaceProvider.isAvailable()) PROVIDERS.add(new ChaosSableSpaceProvider());
    }

    private final Map<Object, Space> byKey = new IdentityHashMap<>();
    private final List<@Nullable Space> byIndex = new ArrayList<>();
    private final IntArrayList freeIndices = new IntArrayList();
    private final Vector3d scratch = new Vector3d();

    public ChaosEngineSpaces() {
        this.byIndex.add(null);
    }

    public static void register(ChaosRenderSpaceProvider provider) {
        PROVIDERS.add(provider);
    }

    public static @Nullable Matrix4d storageToWorld(Level level, int sectionX, int sectionY, int sectionZ, float partialTick) {
        Matrix4d transform = new Matrix4d();
        return storageToWorld(level, sectionX, sectionY, sectionZ, partialTick, transform) ? transform : null;
    }

    public static boolean storageToWorld(Level level, int sectionX, int sectionY, int sectionZ, float partialTick, Matrix4d dest) {
        for (ChaosRenderSpaceProvider provider : PROVIDERS) {
            Object key = provider.spaceAt(level, sectionX, sectionY, sectionZ);
            if (key != null) return provider.storageToWorld(key, partialTick, dest);
        }
        ChaosRenderSpaceProvider fallback = sectionFallback();
        if (fallback == null || !level.isClientSide()) return false;
        Object key = fallback.spaceAt(level, sectionX, sectionY, sectionZ);
        if (key == null) return false;
        fallback.storageToWorld(key, partialTick, dest);
        return true;
    }

    public int acquire(@Nullable Level level, int blockX, int blockY, int blockZ) {
        if (level == null) return WORLD;
        int sectionX = blockX >> 4;
        int sectionY = blockY >> 4;
        int sectionZ = blockZ >> 4;
        ChaosRenderSpaceProvider provider = null;
        Object key = null;
        for (ChaosRenderSpaceProvider candidate : PROVIDERS) {
            key = candidate.spaceAt(level, sectionX, sectionY, sectionZ);
            if (key != null) {
                provider = candidate;
                break;
            }
        }
        if (key == null) {
            provider = sectionFallback();
            if (provider == null) return WORLD;
            key = provider.spaceAt(level, sectionX, sectionY, sectionZ);
            if (key == null) return WORLD;
        }
        Space space = this.byKey.get(key);
        if (space == null) {
            int index = this.freeIndices.isEmpty() ? this.byIndex.size() : this.freeIndices.popInt();
            if (index >= MAX_SPACES) return WORLD;
            space = new Space(provider, key, index, blockX, blockY, blockZ);
            if (index == this.byIndex.size()) this.byIndex.add(space);
            else this.byIndex.set(index, space);
            this.byKey.put(key, space);
            provider.storageToWorld(key, 1.0f, space.plotToWorld);
        }
        space.references++;
        return space.index;
    }

    public void release(int index) {
        if (index == WORLD || index >= this.byIndex.size()) return;
        Space space = this.byIndex.get(index);
        if (space == null || --space.references > 0) return;
        this.byKey.remove(space.key);
        this.byIndex.set(index, null);
        this.freeIndices.push(index);
    }

    public void clear() {
        this.byKey.clear();
        this.byIndex.clear();
        this.byIndex.add(null);
        this.freeIndices.clear();
    }

    public boolean isEmpty() {
        return this.byKey.isEmpty();
    }

    public int tableSize() {
        return this.byIndex.size();
    }

    public void update(float partialTick) {
        for (Space space : this.byKey.values()) {
            space.provider.storageToWorld(space.key, partialTick, space.plotToWorld);
        }
    }

    public @Nullable Matrix4dc plotToWorld(int index) {
        Space space = index == WORLD || index >= this.byIndex.size() ? null : this.byIndex.get(index);
        return space == null ? null : space.plotToWorld;
    }

    public void write(FloatBuffer target, double cameraX, double cameraY, double cameraZ) {
        for (int index = 0; index < this.byIndex.size(); index++) {
            Space space = this.byIndex.get(index);
            if (space == null) {
                for (int value = 0; value < VEC4S_PER_SPACE * 4; value++) target.put(0.0f);
                continue;
            }
            Matrix4d matrix = space.plotToWorld;
            Vector3d anchor = matrix.transformPosition(this.scratch.set(space.anchorX, space.anchorY, space.anchorZ));
            target
                    .put((float) matrix.m00())
                    .put((float) matrix.m10())
                    .put((float) matrix.m20())
                    .put((float) (anchor.x - cameraX));
            target
                    .put((float) matrix.m01())
                    .put((float) matrix.m11())
                    .put((float) matrix.m21())
                    .put((float) (anchor.y - cameraY));
            target
                    .put((float) matrix.m02())
                    .put((float) matrix.m12())
                    .put((float) matrix.m22())
                    .put((float) (anchor.z - cameraZ));
            Vector3d scale = matrix.getScale(this.scratch);
            target
                    .put(Float.intBitsToFloat(space.anchorX))
                    .put(Float.intBitsToFloat(space.anchorY))
                    .put(Float.intBitsToFloat(space.anchorZ))
                    .put((float) Math.max(scale.x, Math.max(scale.y, scale.z)));
        }
    }

    private static final class Space {
        private final ChaosRenderSpaceProvider provider;
        private final Object key;
        private final int index;
        private final int anchorX;
        private final int anchorY;
        private final int anchorZ;
        private final Matrix4d plotToWorld = new Matrix4d();
        private int references;

        private Space(ChaosRenderSpaceProvider provider, Object key, int index, int anchorX, int anchorY, int anchorZ) {
            this.provider = provider;
            this.key = key;
            this.index = index;
            this.anchorX = anchorX;
            this.anchorY = anchorY;
            this.anchorZ = anchorZ;
        }
    }

//#if MC >= 26.3
    //$$ private static @Nullable ChaosRenderSpaceProvider sectionFallback() {
        //$$ return null;
    //$$ }
//#else
    private static @Nullable ChaosRenderSpaceProvider sectionFallback() {
        return ChaosSectionTransforms.INSTANCE;
    }
//#endif
}
