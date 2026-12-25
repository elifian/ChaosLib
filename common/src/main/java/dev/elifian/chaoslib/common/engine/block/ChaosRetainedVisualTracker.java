package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.api.block.ChaosBlockEntityVisual;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * Live instances of block entities drawn by a {@link ChaosBlockEntityVisual}. Only the moving ones write channels per
 * tick, and only the posed ones that animate or move and are in view pose per frame, so a static block entity costs
 * nothing after admission. Each block entity carries the residual of its live instance
 * ({@link ChaosBlockEntityLiveVisual}), written here only. Render thread only.
 */
@ClientOnly
final class ChaosRetainedVisualTracker {
    // Game ticks a visual a block event woke stays moving: the event comes before the block entity tick that starts the
    // motion, which a frozen game holds back until a step.
    private static final int WAKE_TICKS = 2;
    private final Map<BlockEntity, Visual> visuals = new IdentityHashMap<>();
    // Moving visuals; each knows its index so release and settling remove it in constant time.
    private final List<Visual> moving = new ArrayList<>();
    private final Map<BlockEntity, Posed> posed = new IdentityHashMap<>();
    // Posed visuals that animate or whose inputs move, posed again every frame they are in view; indexed like moving.
    private final List<Posed> posing = new ArrayList<>();
    // Posed visuals whose model picks its variant by rules, asked again every tick they rest in view; indexed like moving.
    private final List<Posed> varying = new ArrayList<>();
    // The view of the last pose, which the variant asks of the next tick reuse; EMF asks only the models it renders.
    private @Nullable Frustum frustum;
    private @Nullable Vec3 camera;
    private double maxDistanceSquared = -1.0;
    private long gameTime;

    private static final class Posed {
        private final BlockEntity blockEntity;
        private final ChaosBlockEntityVisual<BlockEntity> visual;
        private final ChaosPosedDraw<BlockEntity> draw;
        private final Block block;
        private final int poses;
        private final int[] drawSlots;
        private final int[] instanceSlots;
        private final Matrix4f[] bones;
        private final Matrix4f[] uploaded;
        private final AABB bounds;
        private final Vec3 centre;
        private final int[] faceLight;
        private int packedLight;
        private int posingIndex = -1;
        private int varyingIndex = -1;
        private int wakeTicks;

        private Posed(BlockEntity blockEntity, ChaosBlockEntityVisual<BlockEntity> visual, ChaosPosedDraw<BlockEntity> draw, int poses, int[] drawSlots, int[] instanceSlots, int packedLight, int[] faceLight) {
            this.blockEntity = blockEntity;
            this.visual = visual;
            this.draw = draw;
            this.block = blockEntity.getBlockState().getBlock();
            this.poses = poses;
            this.drawSlots = drawSlots;
            this.instanceSlots = instanceSlots;
            int boneCount = draw.rig().boneCount();
            this.bones = new Matrix4f[boneCount];
            this.uploaded = new Matrix4f[boneCount];
            for (int i = 0; i < boneCount; i++) {
                this.bones[i] = new Matrix4f();
                // NaN never equals a pose, so the first pose uploads every bone.
                this.uploaded[i] = new Matrix4f().m00(Float.NaN);
            }
            BlockPos pos = blockEntity.getBlockPos();
            this.centre = Vec3.atCenterOf(pos);
            this.bounds = new AABB(this.centre, this.centre).inflate(draw.boundingRadius());
            this.packedLight = packedLight;
            this.faceLight = faceLight.clone();
        }

        // False when the block entity needs another draw; nothing is written then.
        private boolean pose(ChaosRetainedRenderBackend backend, float partialTick) {
            if (!this.draw.rig().pose(this.blockEntity, partialTick, this.bones)) return false;
            for (int i = 0; i < this.bones.length; i++) {
                if (this.bones[i].equals(this.uploaded[i])) continue;
                backend.writePose(this.poses, i, this.bones[i]);
                this.uploaded[i].set(this.bones[i]);
            }
            return true;
        }

        private boolean moves() {
            return this.draw.rig().animated() || this.visual.moving(this.blockEntity) || this.wakeTicks > 0;
        }

        private void relight(ChaosRetainedRenderBackend backend, int packedLight, int[] faceLight) {
            if (this.packedLight == packedLight && Arrays.equals(this.faceLight, faceLight)) return;
            for (int instanceSlot : this.instanceSlots) backend.relight(instanceSlot, packedLight, faceLight);
            this.packedLight = packedLight;
            System.arraycopy(faceLight, 0, this.faceLight, 0, faceLight.length);
        }
    }

    private static final class Visual {
        private final BlockEntity blockEntity;
        private final ChaosBlockEntityVisual<BlockEntity> visual;
        private final ChaosBlockEntityVisual.Draw draw;
        private final Block block;
        private final int drawSlot;
        private final int instanceSlot;
        private final int channelSlot;
        private final float[] channels;
        private final float[] uploaded;
        private final int[] faceLight;
        private int packedLight;
        private int movingIndex = -1;
        private int wakeTicks;

        private Visual(BlockEntity blockEntity, ChaosBlockEntityVisual<BlockEntity> visual, ChaosBlockEntityVisual.Draw draw, Block block, int drawSlot, int instanceSlot, int channelSlot, float[] channels, int packedLight, int[] faceLight) {
            this.blockEntity = blockEntity;
            this.visual = visual;
            this.draw = draw;
            this.block = block;
            this.drawSlot = drawSlot;
            this.instanceSlot = instanceSlot;
            this.channelSlot = channelSlot;
            this.channels = channels;
            this.uploaded = channels.clone();
            this.packedLight = packedLight;
            this.faceLight = faceLight.clone();
        }

        private void writeChannels(ChaosRetainedRenderBackend backend, int tick) {
            this.visual.writeChannels(this.blockEntity, this.channels);
            if (Arrays.equals(this.channels, this.uploaded)) return;
            backend.writeChannels(this.channelSlot, tick, this.channels);
            System.arraycopy(this.channels, 0, this.uploaded, 0, this.channels.length);
        }
    }

    /**
     * @param faceLight compact light per face bit, see {@link ChaosRetainedWorldIndex#faceBit}
     * @param residual what the usual renderer still draws next to the instance
     */
    void admit(ChaosRetainedRenderBackend backend, BlockEntity blockEntity, ChaosBlockEntityVisual<BlockEntity> visual, ChaosBlockEntityVisual.Draw draw, RenderType renderType, int packedLight, int[] faceLight, ChaosBlockEntityVisual.Residual residual, int tick) {
        BlockPos pos = blockEntity.getBlockPos();
        Block block = blockEntity.getBlockState().getBlock();
        int channelSlot = backend.acquireChannels();
        int drawSlot = backend.registerDraw(draw.model(), null, null, draw.texture(), renderType, draw.effect(), draw.boundingRadius(), draw.modelId(), ChaosRetainedAppearance.IDENTITY_ROOT, block);
        int instanceSlot = backend.addInstance(drawSlot, pos.getX(), pos.getY(), pos.getZ(), 0.5f, 0.5f, 0.5f, 1.0f, 0.0f, 0.0f, ChaosShaderEffect.NO_TINT, packedLight, draw.yawDegrees(), faceLight, 0, false, 0.0f, channelSlot, draw.effectY(), draw.effectZ(), draw.effectW());
        float[] channels = new float[visual.channelCount()];
        visual.writeChannels(blockEntity, channels);
        backend.writeChannels(channelSlot, tick, channels);
        Visual live = new Visual(blockEntity, visual, draw, block, drawSlot, instanceSlot, channelSlot, channels, packedLight, faceLight);
        this.visuals.put(blockEntity, live);
        ((ChaosBlockEntityLiveVisual) blockEntity).chaoslib$setLiveResidual(residual);
        if (channels.length > 0 && visual.moving(blockEntity)) this.startMoving(live);
    }

    /**
     * Keeps the live instance of a block entity whose block state or light changed but whose draw did not, relighting
     * it in place and waking it if it moves; false when it has no live instance or needs a new one.
     */
    boolean keep(ChaosRetainedRenderBackend backend, BlockEntity blockEntity, ChaosBlockEntityVisual.Draw draw, int packedLight, int[] faceLight, ChaosBlockEntityVisual.Residual residual, int tick) {
        Visual live = this.visuals.get(blockEntity);
        if (live == null || !live.draw.equals(draw) || live.block != blockEntity.getBlockState().getBlock()) return false;
        ((ChaosBlockEntityLiveVisual) blockEntity).chaoslib$setLiveResidual(residual);
        if (live.packedLight != packedLight || !Arrays.equals(live.faceLight, faceLight)) {
            backend.relight(live.instanceSlot, packedLight, faceLight);
            live.packedLight = packedLight;
            System.arraycopy(faceLight, 0, live.faceLight, 0, faceLight.length);
        }
        if (live.channels.length == 0) return true;
        live.writeChannels(backend, tick);
        if (live.movingIndex < 0 && live.visual.moving(blockEntity)) this.startMoving(live);
        return true;
    }

    /**
     * Admits a block entity drawn posed: one instance per layer on one shared pose run, posed once now.
     *
     * @param renderType render type of a layer
     */
    void admitPosed(ChaosRetainedRenderBackend backend, BlockEntity blockEntity, ChaosBlockEntityVisual<BlockEntity> visual, ChaosPosedDraw<BlockEntity> draw, Function<ChaosPosedDraw.Layer, RenderType> renderType, int packedLight, int[] faceLight, ChaosBlockEntityVisual.Residual residual, float partialTick) {
        BlockPos pos = blockEntity.getBlockPos();
        Block block = blockEntity.getBlockState().getBlock();
        int boneCount = draw.rig().boneCount();
        int poses = backend.acquirePoses(boneCount);
        int layerCount = draw.layers().size();
        int[] drawSlots = new int[layerCount];
        int[] instanceSlots = new int[layerCount];
        for (int i = 0; i < layerCount; i++) {
            ChaosPosedDraw.Layer layer = draw.layers().get(i);
            drawSlots[i] = backend.registerPosedDraw(layer.model(), layer.texture(), renderType.apply(layer), layer.effect(), layer.modelId(), block);
            instanceSlots[i] = backend.addBonedInstance(drawSlots[i], pos.getX(), pos.getY(), pos.getZ(), poses, draw.yawDegrees(), draw.boundingRadius(), packedLight, faceLight);
        }
        Posed live = new Posed(blockEntity, visual, draw, poses, drawSlots, instanceSlots, packedLight, faceLight);
        this.posed.put(blockEntity, live);
        ((ChaosBlockEntityLiveVisual) blockEntity).chaoslib$setLiveResidual(residual);
        if (!live.pose(backend, partialTick)) ChaosBlockEntityVisual.redraw(blockEntity);
        if (live.moves()) this.startPosing(live);
        if (draw.rig().varies()) {
            live.varyingIndex = this.varying.size();
            this.varying.add(live);
        }
    }

    /** {@link #keep} for a posed block entity. */
    boolean keepPosed(ChaosRetainedRenderBackend backend, BlockEntity blockEntity, ChaosPosedDraw<BlockEntity> draw, int packedLight, int[] faceLight, ChaosBlockEntityVisual.Residual residual) {
        Posed live = this.posed.get(blockEntity);
        if (live == null || !live.draw.equals(draw) || live.block != blockEntity.getBlockState().getBlock()) return false;
        ((ChaosBlockEntityLiveVisual) blockEntity).chaoslib$setLiveResidual(residual);
        live.relight(backend, packedLight, faceLight);
        if (live.posingIndex < 0 && live.moves()) this.startPosing(live);
        return true;
    }

    /**
     * Poses the posing block entities in view for this frame. One whose motion ended takes its last pose wherever it
     * is and leaves the set; one that needs another draw is queued for it.
     *
     * @param frustum the frame's view, null to pose every one in range
     */
    void pose(ChaosRetainedRenderBackend backend, @Nullable Frustum frustum, Vec3 camera, float maxDistance, float partialTick) {
        double maxDistanceSquared = (double) maxDistance * maxDistance;
        this.frustum = frustum;
        this.camera = camera;
        this.maxDistanceSquared = maxDistanceSquared;
        // Descending, so the swap in stopPosing only moves an already handled visual into the current index.
        for (int i = this.posing.size() - 1; i >= 0; i--) {
            Posed live = this.posing.get(i);
            boolean moves = live.moves();
            if (moves && !inView(live, frustum, camera, maxDistanceSquared)) continue;
            if (!live.pose(backend, partialTick)) ChaosBlockEntityVisual.redraw(live.blockEntity);
            if (!moves) this.stopPosing(live);
        }
    }

    void release(ChaosRetainedRenderBackend backend, BlockEntity blockEntity) {
        Posed posed = this.posed.remove(blockEntity);
        if (posed != null) {
            ((ChaosBlockEntityLiveVisual) blockEntity).chaoslib$setLiveResidual(null);
            for (int i = 0; i < posed.instanceSlots.length; i++) backend.removeInstance(posed.drawSlots[i], posed.instanceSlots[i]);
            backend.releasePoses(posed.poses, posed.bones.length);
            if (posed.posingIndex >= 0) this.stopPosing(posed);
            if (posed.varyingIndex >= 0) this.stopVarying(posed);
        }
        Visual live = this.visuals.remove(blockEntity);
        if (live == null) return;
        ((ChaosBlockEntityLiveVisual) blockEntity).chaoslib$setLiveResidual(null);
        backend.removeInstance(live.drawSlot, live.instanceSlot);
        backend.releaseChannels(live.channelSlot);
        if (live.movingIndex >= 0) this.stopMoving(live);
    }

    /**
     * Puts a live visual back into the moving set for changes no block state or light update reports, such as the lid
     * of a chest that a block event opens. Nothing happens to a block entity without a live instance.
     */
    void markMoving(BlockEntity blockEntity) {
        Visual live = this.visuals.get(blockEntity);
        if (live != null && live.channels.length > 0) {
            live.wakeTicks = WAKE_TICKS;
            if (live.movingIndex < 0) this.startMoving(live);
        }
        Posed posed = this.posed.get(blockEntity);
        if (posed != null) {
            posed.wakeTicks = WAKE_TICKS;
            if (posed.posingIndex < 0) this.startPosing(posed);
        }
    }

    /** Writes the channels of every moving visual; the write on the tick moving turns false settles the rest pose. */
    void tick(ChaosRetainedRenderBackend backend, int tick, long gameTime) {
        boolean gameTicked = gameTime != this.gameTime;
        this.gameTime = gameTime;
        // Descending, so the swap in stopMoving only moves an already written visual into the current index.
        for (int i = this.moving.size() - 1; i >= 0; i--) {
            Visual live = this.moving.get(i);
            live.writeChannels(backend, tick);
            if (gameTicked && live.wakeTicks > 0) live.wakeTicks--;
            if (live.wakeTicks == 0 && !live.visual.moving(live.blockEntity)) this.stopMoving(live);
        }
        if (gameTicked) {
            for (Posed live : this.posing) {
                if (live.wakeTicks > 0) live.wakeTicks--;
            }
        }
        // A posing visual asks for its variant every pose.
        if (this.camera == null) return;
        for (Posed live : this.varying) {
            if (live.posingIndex >= 0 || !inView(live, this.frustum, this.camera, this.maxDistanceSquared)) continue;
            if (live.draw.rig().variantChanged(live.blockEntity)) ChaosBlockEntityVisual.redraw(live.blockEntity);
        }
    }

    /** Forgets every instance after the backend dropped its allocations. */
    void clear() {
        for (BlockEntity blockEntity : this.visuals.keySet()) ((ChaosBlockEntityLiveVisual) blockEntity).chaoslib$setLiveResidual(null);
        for (BlockEntity blockEntity : this.posed.keySet()) ((ChaosBlockEntityLiveVisual) blockEntity).chaoslib$setLiveResidual(null);
        this.visuals.clear();
        this.moving.clear();
        this.posed.clear();
        this.posing.clear();
        this.varying.clear();
        this.camera = null;
    }

    private static boolean inView(Posed live, @Nullable Frustum frustum, Vec3 camera, double maxDistanceSquared) {
        return live.centre.distanceToSqr(camera) <= maxDistanceSquared && (frustum == null || frustum.isVisible(live.bounds));
    }

    private void startPosing(Posed live) {
        live.posingIndex = this.posing.size();
        this.posing.add(live);
    }

    private void stopPosing(Posed live) {
        Posed last = this.posing.remove(this.posing.size() - 1);
        if (last != live) {
            this.posing.set(live.posingIndex, last);
            last.posingIndex = live.posingIndex;
        }
        live.posingIndex = -1;
    }

    private void stopVarying(Posed live) {
        Posed last = this.varying.remove(this.varying.size() - 1);
        if (last != live) {
            this.varying.set(live.varyingIndex, last);
            last.varyingIndex = live.varyingIndex;
        }
        live.varyingIndex = -1;
    }

    private void startMoving(Visual live) {
        live.movingIndex = this.moving.size();
        this.moving.add(live);
    }

    private void stopMoving(Visual live) {
        Visual last = this.moving.remove(this.moving.size() - 1);
        if (last != live) {
            this.moving.set(live.movingIndex, last);
            last.movingIndex = live.movingIndex;
        }
        live.movingIndex = -1;
    }
}
