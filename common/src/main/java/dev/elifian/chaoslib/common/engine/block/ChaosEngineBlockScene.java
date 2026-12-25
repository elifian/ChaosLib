package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.common.engine.ChaosEngineConfig;
import dev.elifian.chaoslib.common.engine.ChaosEngineInstanceStorage;
import dev.elifian.chaoslib.common.engine.ChaosEngineRetainedScene;
import dev.elifian.chaoslib.common.engine.ChaosEngineSpaces;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4fc;

@ClientOnly
public final class ChaosEngineBlockScene extends ChaosEngineRetainedScene implements ChaosRetainedRenderBackend {
    private static final String CULL_SHADER = "assets/chaoslib/shaders/internal/engine/cull.comp";
    private static final String DRAW_VERTEX_SHADER = "assets/chaoslib/shaders/internal/engine/draw.vsh";
    private static final String DRAW_FRAGMENT_SHADER = "assets/chaoslib/shaders/internal/engine/draw.fsh";
    private static final int INITIAL_ARENA_VERTICES = 65536;
    private static final int INITIAL_POSE_BANK_CAPACITY = 4096;
    /** Cycles per second of a posed blend: half a cycle, one bucket of two, per 0.05 s tick. */
    private static final float POSE_BLEND_SPEED = 10.0f;

    private final ChaosEngineBlockTable instances;
    private final ChaosEngineSpaces spaces = new ChaosEngineSpaces();
    private int[] instanceSpaces = new int[256];

    public ChaosEngineBlockScene(int initialInstanceCapacity) {
        super(initialInstanceCapacity, INITIAL_ARENA_VERTICES, INITIAL_POSE_BANK_CAPACITY, CULL_SHADER, DRAW_VERTEX_SHADER, DRAW_FRAGMENT_SHADER);
        this.instances = new ChaosEngineBlockTable(initialInstanceCapacity);
    }

    @Override
    protected ChaosEngineInstanceStorage storage() {
        return this.instances;
    }

    @Override
    protected ChaosEngineSpaces spaces() {
        return this.spaces;
    }

    @Override
    protected void onInstanceRemoved(int instanceSlot) {
        if (instanceSlot < this.instanceSpaces.length) {
            this.spaces.release(this.instanceSpaces[instanceSlot]);
            this.instanceSpaces[instanceSlot] = ChaosEngineSpaces.WORLD;
        }
    }

    @Override
    protected boolean usesSectionVisibility() {
        return false;
    }

    // Block entities stand in for casters the host's shadow walk skips and gives dirty bounds; retained blocks have
    // no such bounds there, so a moving one would leave stale shadow texels.
    @Override
    protected boolean castsPackShadow(DrawRun run) {
        return run.blockEntityBlock() != null;
    }

    @Override
    public int addInstance(int drawSlot, int blockX, int blockY, int blockZ, float offsetX, float offsetY, float offsetZ, float scale, float phaseSeconds, float animationSpeed, int tint, int packedLight, float yawDegrees, int[] faceLight, int cullMask, boolean triggered, float restingCycle, float effectX, float effectY, float effectZ, float effectW) {
        DrawSlotInfo info = drawSlotInfo(drawSlot);
        int instanceSlot = this.instances.allocate();
        int yawSteps = Math.round(yawDegrees / 90.0f);
        boolean aligned = Math.abs(yawDegrees - yawSteps * 90.0f) < 1.0e-3f;
        int flags = packFlags(yawSteps, aligned ? cullMask : 0, triggered, restingCycle);
        int faceLightWordA = packFaceLightWordA(faceLight);
        int space = acquireSpace(instanceSlot, blockX, blockY, blockZ);
        int faceLightWordB = packFaceLightWordB(faceLight) | space << ChaosGpuLayout.BLOCK_SPACE_SHIFT;
        this.instances.write(instanceSlot, blockX, blockY, blockZ, drawSlot, offsetX, offsetY, offsetZ, info.boundingRadius(), info.poseBase(), info.bucketCount(), info.boneCount(), phaseSeconds, animationSpeed, tint, packedLight, flags, faceLightWordA, faceLightWordB, restingCycle, ChaosEngineBlockTable.packScaleAndYaw(scale, yawDegrees), effectX, effectY, effectZ, effectW);

        onInstanceAdded(drawSlot);
        return instanceSlot;
    }

    @Override
    public void relight(int instanceSlot, int packedLight, int[] faceLight) {
        this.instances.writeLight(instanceSlot, packedLight, packFaceLightWordA(faceLight), packFaceLightWordB(faceLight));
    }

    @Override
    public int acquirePoses(int count) {
        return poseBank().acquirePoses(count);
    }

    @Override
    public void writePose(int poses, int index, Matrix4fc pose) {
        poseBank().writeMatrix(poses + index, pose);
    }

    @Override
    public void releasePoses(int poses, int count) {
        poseBank().releasePoses(poses, count);
    }

    // A triggered two-bucket animation at rest on bucket 0: draw.vsh lerps the pair as blendPosedInstance moves the target, and
    // more than one bucket makes it light every face with packedLight.
    @Override
    public int addPosedInstance(int drawSlot, int blockX, int blockY, int blockZ, int posePair, float boundingRadius, int packedLight) {
        int instanceSlot = this.instances.allocate();
        int space = acquireSpace(instanceSlot, blockX, blockY, blockZ);
        int flags = packFlags(0, 0, true, 0.0f);
        this.instances.write(instanceSlot, blockX, blockY, blockZ, drawSlot, 0.5f, 0.5f, 0.5f, boundingRadius, posePair, 2, 1, ChaosEngineConfig.currentAnimationSeconds(), POSE_BLEND_SPEED, ChaosRetainedAppearance.NO_TINT, packedLight, flags, 0, space << ChaosGpuLayout.BLOCK_SPACE_SHIFT, 0.0f, ChaosEngineBlockTable.packScaleAndYaw(1.0f, 0.0f), 0.0f, 0.0f, 0.0f, 0.0f);
        onInstanceAdded(drawSlot);
        return instanceSlot;
    }

    // One bucket: draw.vsh reads the run as it stands and lights each face as an addInstance instance.
    @Override
    public int addBonedInstance(int drawSlot, int blockX, int blockY, int blockZ, int poses, float yawDegrees, float boundingRadius, int packedLight, int[] faceLight) {
        int instanceSlot = this.instances.allocate();
        int space = acquireSpace(instanceSlot, blockX, blockY, blockZ);
        int flags = packFlags(Math.round(yawDegrees / 90.0f), 0, false, 0.0f);
        int faceLightWordB = packFaceLightWordB(faceLight) | space << ChaosGpuLayout.BLOCK_SPACE_SHIFT;
        this.instances.write(instanceSlot, blockX, blockY, blockZ, drawSlot, 0.5f, 0.5f, 0.5f, boundingRadius, poses, 1, drawSlotInfo(drawSlot).boneCount(), 0.0f, 0.0f, ChaosRetainedAppearance.NO_TINT, packedLight, flags, packFaceLightWordA(faceLight), faceLightWordB, 0.0f, ChaosEngineBlockTable.packScaleAndYaw(1.0f, yawDegrees), 0.0f, 0.0f, 0.0f, 0.0f);
        onInstanceAdded(drawSlot);
        return instanceSlot;
    }

    @Override
    public void blendPosedInstance(int instanceSlot, int bucket, float boundingRadius) {
        this.instances.retrigger(instanceSlot, ChaosEngineConfig.currentAnimationSeconds(), bucket * 0.5f);
        this.instances.writeRadius(instanceSlot, boundingRadius);
    }

    private int acquireSpace(int instanceSlot, int blockX, int blockY, int blockZ) {
        int space = this.spaces.acquire(Minecraft.getInstance().level, blockX, blockY, blockZ);
        if (instanceSlot >= this.instanceSpaces.length) {
            this.instanceSpaces = Arrays.copyOf(this.instanceSpaces, Math.max(instanceSlot + 1, this.instanceSpaces.length * 2));
        }
        this.instanceSpaces[instanceSlot] = space;
        return space;
    }

    @Override
    public void retrigger(int instanceSlot, float targetCycle) {
        this.instances.retrigger(instanceSlot, ChaosEngineConfig.currentAnimationSeconds(), targetCycle);
    }
    @Override
    public float animationCycle(int instanceSlot) {
        return this.instances.animationCycle(instanceSlot, ChaosEngineConfig.currentAnimationSeconds());
    }

    @Override
    public int acquireChannels() {
        return poseBank().acquireChannelSlot();
    }

    @Override
    public void writeChannels(int slot, float stamp, float[] values) {
        poseBank().writeChannels(slot, stamp, values);
    }

    @Override
    public void releaseChannels(int slot) {
        poseBank().releaseChannelSlot(slot);
    }

    static int packFlags(int yawSteps, int cullMask, boolean triggered, float targetCycle) {
        int flags = ChaosGpuLayout.BLOCK_FLAG_ACTIVE | ((yawSteps & 3) << 1) | ((cullMask & 0x3F) << 3);
        if (triggered) {
            flags |= ChaosGpuLayout.BLOCK_FLAG_ANIM_TRIGGERED | ChaosEngineBlockTable.packTarget(targetCycle);
        }
        return flags;
    }

    static int packFaceLightWordA(int[] faceLight) {
        return (faceLight[0] & 0xFF) | ((faceLight[1] & 0xFF) << 8) | ((faceLight[2] & 0xFF) << 16) | ((faceLight[3] & 0xFF) << 24);
    }

    static int packFaceLightWordB(int[] faceLight) {
        return (faceLight[4] & 0xFF) | ((faceLight[5] & 0xFF) << 8);
    }

    @Override
    protected float maxRenderDistanceBlocks() {
        return ChaosEngineConfig.getBlockRenderDistanceBlocks();
    }

    @Override
    protected void onCleared() {
        this.spaces.clear();
        Arrays.fill(this.instanceSpaces, ChaosEngineSpaces.WORLD);
    }
}
