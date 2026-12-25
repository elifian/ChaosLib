package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.api.block.ChaosBlockEntityVisual;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationData;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosChestVisual;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import org.joml.Matrix4fc;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
//#if MC >= 26.3
//$$ import net.minecraft.world.level.block.entity.BlockEntityTypes;
//#else
import net.minecraft.world.level.block.entity.BlockEntityType;
//#endif

final class ChaosRetainedVisualTrackerTest {
    private static final ChaosBlockEntityVisual.Draw DRAW = new ChaosBlockEntityVisual.Draw(null, null, null, null, 1.0f, 0.0f, 0.0f, 0.0f);

    private final FakeBackend backend = new FakeBackend();
    private final ChaosRetainedVisualTracker tracker = new ChaosRetainedVisualTracker();

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void releasedBlockEntityFreesItsSlots() {
        TestChest chest = new TestChest(0);
        this.admit(chest, new TestVisual(1));

        this.tracker.release(this.backend, chest);

        assertFalse(this.keep(chest, 0));
        assertTrue(this.backend.instances.isEmpty());
        assertTrue(this.backend.channelSlots.isEmpty());
        assertNull(chest.chaoslib$liveResidual());
    }

    // A residual left on a block entity after its instance went would make its usual renderer skip it with nothing drawn.
    @Test
    void liveResidualFollowsTheInstance() {
        TestChest kept = new TestChest(0);
        TestChest cleared = new TestChest(1);
        this.admit(kept, new TestVisual(1));
        this.admit(cleared, new TestVisual(1));
        assertEquals(ChaosBlockEntityVisual.Residual.NONE, kept.chaoslib$liveResidual());

        assertTrue(this.tracker.keep(this.backend, kept, DRAW, 0, new int[6], ChaosBlockEntityVisual.Residual.VANILLA, 0));
        assertEquals(ChaosBlockEntityVisual.Residual.VANILLA, kept.chaoslib$liveResidual());

        this.tracker.clear();
        assertNull(kept.chaoslib$liveResidual());
        assertNull(cleared.chaoslib$liveResidual());
    }

    @Test
    void refreshKeepsOneLiveInstance() {
        TestChest chest = new TestChest(0);
        TestVisual visual = new TestVisual(1);
        this.admit(chest, visual);

        this.tracker.release(this.backend, chest);
        this.admit(chest, visual);

        assertEquals(1, this.backend.instances.size());
        assertEquals(1, this.backend.channelSlots.size());
    }

    @Test
    void keepRelightsTheLiveInstanceInPlace() {
        TestChest chest = new TestChest(0);
        this.admit(chest, new TestVisual(1));

        assertTrue(this.keep(chest, 0));
        assertTrue(this.keep(chest, 7));

        assertEquals(1, this.backend.instances.size());
        assertEquals(List.of(7), this.backend.relights);
    }

    @Test
    void keepRefusesAChangedDraw() {
        TestChest chest = new TestChest(0);
        this.admit(chest, new TestVisual(1));
        ChaosBlockEntityVisual.Draw turned = new ChaosBlockEntityVisual.Draw(null, null, null, null, 1.0f, 0.0f, 0.0f, 0.0f, 90.0f);

        assertFalse(this.tracker.keep(this.backend, chest, turned, 0, new int[6], ChaosBlockEntityVisual.Residual.NONE, 0));
    }

    @Test
    void keepWakesAVisualThatMovesAgain() {
        TestChest chest = new TestChest(0);
        TestVisual visual = new TestVisual(1);
        visual.moving = false;
        this.admit(chest, visual);

        visual.moving = true;
        assertTrue(this.keep(chest, 0));
        visual.value = 3.0f;
        this.tracker.tick(this.backend, 1, 1);

        assertEquals(List.of(0.0f, 3.0f), this.backend.writtenValues());
    }

    @Test
    void clearForgetsInstancesTheBackendDropped() {
        TestChest chest = new TestChest(0);
        this.admit(chest, new TestVisual(1));

        this.tracker.clear();
        this.tracker.release(this.backend, chest);

        assertFalse(this.keep(chest, 0));
        assertEquals(1, this.backend.instances.size());
    }

    @Test
    void staticVisualWritesOnlyAtAdmission() {
        TestChest chest = new TestChest(0);
        TestVisual visual = new TestVisual(1);
        visual.moving = false;
        this.admit(chest, visual);

        for (int tick = 1; tick <= 3; tick++) {
            visual.value = tick;
            this.tracker.tick(this.backend, tick, tick);
        }

        assertEquals(1, this.backend.writes.size());
    }

    @Test
    void movingVisualWritesEachTickAndSettlesOnce() {
        TestChest chest = new TestChest(0);
        TestVisual visual = new TestVisual(1);
        this.admit(chest, visual);

        visual.value = 1.0f;
        this.tracker.tick(this.backend, 1, 1);
        visual.value = 2.0f;
        this.tracker.tick(this.backend, 2, 2);
        visual.moving = false;
        visual.value = 0.0f;
        this.tracker.tick(this.backend, 3, 3);
        visual.value = 5.0f;
        this.tracker.tick(this.backend, 4, 4);

        assertEquals(List.of(0.0f, 1.0f, 2.0f, 0.0f), this.backend.writtenValues());
    }

    @Test
    void unchangedChannelsUploadNothing() {
        TestChest chest = new TestChest(0);
        this.admit(chest, new TestVisual(1));

        this.tracker.tick(this.backend, 1, 1);
        this.tracker.tick(this.backend, 2, 2);

        assertEquals(1, this.backend.writes.size());
    }

    @Test
    void visualWithoutChannelsNeverTicks() {
        TestChest chest = new TestChest(0);
        TestVisual visual = new TestVisual(0);
        this.admit(chest, visual);
        int admissionWrites = visual.ticks;

        this.tracker.tick(this.backend, 1, 1);

        assertEquals(admissionWrites, visual.ticks);
    }

    @Test
    void releaseInsideTheMovingSetKeepsTheOthersMoving() {
        TestChest first = new TestChest(0);
        TestChest second = new TestChest(1);
        TestChest third = new TestChest(2);
        TestVisual visual = new TestVisual(1);
        this.admit(first, visual);
        this.admit(second, visual);
        this.admit(third, visual);
        this.tracker.release(this.backend, first);
        this.backend.writes.clear();

        visual.value = 1.0f;
        this.tracker.tick(this.backend, 1, 1);

        assertEquals(2, this.backend.writes.size());
        assertFalse(this.backend.writes.containsKey(this.backend.channelOf(first)));
    }

    @Test
    void budgetedDrainKeepsTheRestPending() {
        Set<BlockEntity> pending = Collections.newSetFromMap(new IdentityHashMap<>());
        for (int i = 0; i < 5; i++) pending.add(new TestChest(i));
        Set<BlockEntity> all = new HashSet<>(pending);

        BlockEntity[] first = ChaosRetainedBlockEntityManager.drain(pending, 2);
        BlockEntity[] second = ChaosRetainedBlockEntityManager.drain(pending, 2);
        BlockEntity[] third = ChaosRetainedBlockEntityManager.drain(pending, 2);

        assertEquals(2, first.length);
        assertEquals(2, second.length);
        assertEquals(1, third.length);
        assertTrue(pending.isEmpty());
        Set<BlockEntity> drained = new HashSet<>(Arrays.asList(first));
        drained.addAll(Arrays.asList(second));
        drained.addAll(Arrays.asList(third));
        assertEquals(all, drained);
    }

    @Test
    void blockEntityOverBudgetKeepsItsInstance() {
        TestVisual visual = new TestVisual(1);
        TestChest live = new TestChest(0);
        this.admit(live, visual);
        Set<BlockEntity> dirty = Collections.newSetFromMap(new IdentityHashMap<>());
        for (int i = 1; i <= 3; i++) dirty.add(new TestChest(i));
        dirty.add(live);

        for (BlockEntity blockEntity : ChaosRetainedBlockEntityManager.drain(dirty, 2)) {
            this.tracker.release(this.backend, blockEntity);
            this.admit((TestChest) blockEntity, visual);
        }

        for (BlockEntity blockEntity : dirty) assertEquals(blockEntity == live, this.keep(blockEntity, 0));
        assertTrue(this.keep(live, 0));
    }

    @Test
    void chestWakesOnItsLidEventAndRestsAfterTheLidStops() {
        LidChest chest = new LidChest();
        this.tracker.admit(this.backend, chest, chestVisual(), DRAW, null, 0, new int[6], ChaosBlockEntityVisual.Residual.NONE, 0);
        int tick = 0;
        for (int i = 0; i < 3; i++) tick = this.lidTick(chest, tick);
        assertEquals(1, this.backend.writeCount());

        chest.triggerEvent(1, 1);
        this.tracker.markMoving(chest);
        for (int i = 0; i < 15; i++) tick = this.lidTick(chest, tick);
        int opened = this.backend.writeCount();
        float open = (float) (Math.PI / 2);
        assertTrue(opened > 10);
        assertArrayEquals(new float[]{open, open}, this.backend.lastWrite(), 1.0e-6f);

        // Resting: a lid change nobody reports writes nothing until the next event wakes the chest.
        chest.triggerEvent(1, 0);
        for (int i = 0; i < 3; i++) tick = this.lidTick(chest, tick);
        assertEquals(opened, this.backend.writeCount());
        this.tracker.markMoving(chest);
        this.lidTick(chest, tick);
        assertEquals(opened + 1, this.backend.writeCount());
    }

    @Test
    void frozenGameKeepsAWokenChestUntilTheStepThatOpensIt() {
        LidChest chest = new LidChest();
        this.tracker.admit(this.backend, chest, chestVisual(), DRAW, null, 0, new int[6], ChaosBlockEntityVisual.Residual.NONE, 0);
        this.tracker.tick(this.backend, 1, 1);
        int rested = this.backend.writeCount();

        chest.triggerEvent(1, 1);
        this.tracker.markMoving(chest);
        // Frozen: the render ticks go on, the game time and the lid stand still.
        for (int tick = 2; tick < 10; tick++) this.tracker.tick(this.backend, tick, 1);
        ChestBlockEntity.lidAnimateTick(null, chest.getBlockPos(), chest.getBlockState(), chest);
        this.tracker.tick(this.backend, 10, 2);
        assertTrue(this.backend.writeCount() > rested);
        assertTrue(this.backend.lastWrite()[1] > 0.0f);
    }

    private int lidTick(LidChest chest, int tick) {
        ChestBlockEntity.lidAnimateTick(null, chest.getBlockPos(), chest.getBlockState(), chest);
        this.tracker.tick(this.backend, tick + 1, tick + 1);
        return tick + 1;
    }

    // The engine's own erasure: visuals are stored and called as visuals of BlockEntity, see ChaosBlockEntityVisuals.resolve.
    @SuppressWarnings("unchecked")
    private static ChaosBlockEntityVisual<BlockEntity> chestVisual() {
        return (ChaosBlockEntityVisual<BlockEntity>) (ChaosBlockEntityVisual<?>) new ChaosChestVisual<ChestBlockEntity>(chest -> null);
    }

    private void admit(TestChest chest, TestVisual visual) {
        this.tracker.admit(this.backend, chest, visual, DRAW, null, 0, new int[6], ChaosBlockEntityVisual.Residual.NONE, 0);
    }

    private boolean keep(BlockEntity blockEntity, int packedLight) {
        return this.tracker.keep(this.backend, blockEntity, DRAW, packedLight, new int[6], ChaosBlockEntityVisual.Residual.NONE, 0);
    }

    // Unit tests run without mixins, so the test block entities carry the field BlockEntityMixin adds.
    private static final class TestChest extends BlockEntity implements ChaosBlockEntityLiveVisual {
        private ChaosBlockEntityVisual.Residual liveResidual;

        private TestChest(int x) {
            //#if MC >= 26.3
            //$$ super(BlockEntityTypes.CHEST, new BlockPos(x, 0, 0), Blocks.CHEST.defaultBlockState());
            //#else
            super(BlockEntityType.CHEST, new BlockPos(x, 0, 0), Blocks.CHEST.defaultBlockState());
            //#endif
        }

        @Override
        public ChaosBlockEntityVisual.Residual chaoslib$liveResidual() {
            return this.liveResidual;
        }

        @Override
        public void chaoslib$setLiveResidual(ChaosBlockEntityVisual.Residual residual) {
            this.liveResidual = residual;
        }
    }

    private static final class LidChest extends ChestBlockEntity implements ChaosBlockEntityLiveVisual {
        private ChaosBlockEntityVisual.Residual liveResidual;

        private LidChest() {
            super(BlockPos.ZERO, Blocks.CHEST.defaultBlockState());
        }

        @Override
        public ChaosBlockEntityVisual.Residual chaoslib$liveResidual() {
            return this.liveResidual;
        }

        @Override
        public void chaoslib$setLiveResidual(ChaosBlockEntityVisual.Residual residual) {
            this.liveResidual = residual;
        }
    }

    private static final class TestVisual implements ChaosBlockEntityVisual<BlockEntity> {
        private final int channelCount;
        private boolean moving = true;
        private float value;
        private int ticks;

        private TestVisual(int channelCount) {
            this.channelCount = channelCount;
        }

        @Override
        public boolean accepts(BlockEntity blockEntity) {
            return true;
        }

        @Override
        public Draw draw(BlockEntity blockEntity) {
            return DRAW;
        }

        @Override
        public int channelCount() {
            return this.channelCount;
        }

        @Override
        public void writeChannels(BlockEntity blockEntity, float[] channels) {
            this.ticks++;
            Arrays.fill(channels, this.value);
        }

        @Override
        public boolean moving(BlockEntity blockEntity) {
            return this.moving;
        }
    }

    private static final class FakeBackend implements ChaosRetainedRenderBackend {
        private final Set<Integer> instances = new HashSet<>();
        private final Set<Integer> channelSlots = new HashSet<>();
        private final Map<Integer, Integer> channelByX = new HashMap<>();
        // Channel slot to the values of every write, in order.
        private final Map<Integer, List<float[]>> writes = new HashMap<>();
        private final List<Integer> relights = new ArrayList<>();
        private int nextInstance;
        private int nextChannel;
        private int lastChannel;

        private int channelOf(BlockEntity blockEntity) {
            return this.channelByX.get(blockEntity.getBlockPos().getX());
        }

        private List<Float> writtenValues() {
            return this.writes.values().stream().flatMap(List::stream).map(values -> values[0]).toList();
        }

        private int writeCount() {
            return this.writes.values().stream().mapToInt(List::size).sum();
        }

        private float[] lastWrite() {
            List<float[]> slot = this.writes.get(this.lastChannel);
            return slot.get(slot.size() - 1);
        }

        @Override
        public int registerDraw(BakedGeoModel model, GeoAnimationData animationData, String clipName, ResourceLocation texture, RenderType renderType, ChaosShaderEffect effect, float boundingRadius, ResourceLocation modelId, Matrix4fc root, Block blockEntityBlock) {
            return 0;
        }

        @Override
        public int addInstance(int drawSlot, int blockX, int blockY, int blockZ, float offsetX, float offsetY, float offsetZ, float scale, float phaseSeconds, float animationSpeed, int tint, int packedLight, float yawDegrees, int[] faceLight, int cullMask, boolean triggered, float restingCycle, float effectX, float effectY, float effectZ, float effectW) {
            this.channelByX.put(blockX, this.lastChannel);
            this.instances.add(this.nextInstance);
            return this.nextInstance++;
        }

        @Override
        public void removeInstance(int drawSlot, int instanceSlot) {
            this.instances.remove(instanceSlot);
        }

        @Override
        public void relight(int instanceSlot, int packedLight, int[] faceLight) {
            this.relights.add(packedLight);
        }

        @Override
        public void retrigger(int instanceSlot, float targetCycle) {
            throw new UnsupportedOperationException();
        }

        @Override
        public float animationCycle(int instanceSlot) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int acquireChannels() {
            this.lastChannel = this.nextChannel++;
            this.channelSlots.add(this.lastChannel);
            return this.lastChannel;
        }

        @Override
        public void writeChannels(int slot, float stamp, float[] values) {
            this.writes.computeIfAbsent(slot, ignored -> new ArrayList<>()).add(values.clone());
        }

        @Override
        public void releaseChannels(int slot) {
            this.channelSlots.remove(slot);
        }

        @Override
        public int registerPosedDraw(BakedGeoModel model, ResourceLocation texture, RenderType renderType, ChaosShaderEffect effect, ResourceLocation modelId, Block blockEntityBlock) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int acquirePoses(int count) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void writePose(int poses, int index, Matrix4fc pose) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void releasePoses(int poses, int count) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int addPosedInstance(int drawSlot, int blockX, int blockY, int blockZ, int posePair, float boundingRadius, int packedLight) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int addBonedInstance(int drawSlot, int blockX, int blockY, int blockZ, int poses, float yawDegrees, float boundingRadius, int packedLight, int[] faceLight) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void blendPosedInstance(int instanceSlot, int bucket, float boundingRadius) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void clear() {
        }

        @Override
        public void prepare(ChaosWorldRenderContext context) {
        }

        @Override
        public void render(ChaosWorldRenderContext context) {
        }

        @Override
        public void renderOutlines(ChaosWorldRenderContext context) {
        }

        @Override
        public void close() {
        }
    }
}
