package dev.elifian.chaoslib.common.gpu.backend;

import dev.elifian.chaoslib.common.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuLayout;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.shaders.Uniform;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.lighting.LayerLightEventListener;
import net.minecraft.world.level.lighting.LevelLightEngine;

import dev.elifian.chaoslib.common.engine.ChaosEngine;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBarrier;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuComputePass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuFeature;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipelineDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuShaderSource;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTexture;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureBufferFormat;
import dev.elifian.chaoslib.common.engine.block.ChaosColoredLightVolume;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.renderer.block.ChaosBlockEntityRenderFrameClock;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import org.lwjgl.system.MemoryUtil;
import org.joml.Matrix4f;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.Arrays;
import java.util.BitSet;

@ClientOnly
public final class ChaosGpuWorldLightVolumeStorage {
    private static final int LIGHT_MASK_BLOCK = 1;
    private static final int LIGHT_MASK_SKY = 1 << 1;
    private static int sectionRadiusXZ = 6;
    private static int sectionDiameterXZ = sectionRadiusXZ * 2 + 1;
    private static final int BLOCKS_PER_SECTION = 16;
    private static final int VOXELS_PER_SECTION = ChaosGpuLayout.LIGHT_VOLUME_SECTION_VOXELS;
    private static final String COLOR_SCATTER_SHADER =
            "assets/chaoslib/shaders/internal/light_volume/color_scatter.comp";
    private static final byte INVALID_LIGHT = (byte) -1;
    private static final Matrix4f VIEW_INVERSE = new Matrix4f();
    private static final ThreadLocal<ByteUploadBuffer> BLOCK_UPLOAD_BUFFER =
            ThreadLocal.withInitial(ByteUploadBuffer::new);
    private static final ThreadLocal<ByteUploadBuffer> SKY_UPLOAD_BUFFER =
            ThreadLocal.withInitial(ByteUploadBuffer::new);
    private static final ChaosGpuBindings BINDINGS = new ChaosGpuBindings();
    private static ClientLevel currentWorld;
    private static int currentCameraSectionX = Integer.MIN_VALUE;
    private static int currentCameraSectionZ = Integer.MIN_VALUE;
    private static ChaosGpuBuffer blockLightBuffer;
    private static ChaosGpuTexture blockLightTexture;
    private static ChaosGpuBuffer skyLightBuffer;
    private static ChaosGpuTexture skyLightTexture;
    private static ChaosGpuBuffer colorLightBuffer;
    private static ChaosGpuTexture colorLightTexture;
    private static ChaosGpuBuffer colorChangesBuffer;
    private static ChaosGpuPipeline colorScatterProgram;
    private static IntBuffer colorChanges = MemoryUtil.memAllocInt(64);
    private static final IntArrayList colorClears = new IntArrayList();
    private static final IntArrayList colorWrites = new IntArrayList();
    private static boolean colorVolumeReset;
    private static final ChaosGpuColoredLightPropagation COLOR_PROPAGATION = new ChaosGpuColoredLightPropagation();
    private static boolean propagatedOnGpu;
    private static final int NO_PREPARED_FRAME = 0;
    private static int preparedFrameId = NO_PREPARED_FRAME;
    private static boolean isPreparedColorVolumeReady;
    private static int uploadedVoxelCapacity = -1;
    private static byte[] blockLightVolume = new byte[0];
    private static byte[] skyLightVolume = new byte[0];
    private static Long2IntOpenHashMap syncedColorVoxels;
    private static int blockOriginX;
    private static int blockOriginY;
    private static int blockOriginZ;
    private static int sizeX;
    private static int sizeY;
    private static int sizeZ;
    private static int sectionsY;
    private static final BitSet lightDirtySections = new BitSet();
    private static final BitSet slotsWithColorVoxels = new BitSet();
    private static final Object PENDING_SECTION_UPDATES_LOCK = new Object();
    private static final Long2IntOpenHashMap pendingSectionUpdates = new Long2IntOpenHashMap();
    private static final Long2IntOpenHashMap pendingColumnUpdates = new Long2IntOpenHashMap();
    private static final Long2IntOpenHashMap sectionBacklog = new Long2IntOpenHashMap();
    private static final BlockPos.MutableBlockPos SAMPLE_POS = new BlockPos.MutableBlockPos();
    private static boolean lightUpdateListenerRegistered;
    private static Vec3 lastCameraPos = Vec3.ZERO;

    private ChaosGpuWorldLightVolumeStorage() {
    }

    public static boolean isSupported() {
        return ChaosGpuRuntimePolicy.isTextureBufferSupported();
    }

    public static boolean shouldUseVolume(int fallbackPackedLight) {
        if (!isSupported() || fallbackPackedLight == LightTexture.FULL_BRIGHT) {
            return false;
        }

        Minecraft client = Minecraft.getInstance();
        return client.level != null && client.gameRenderer.getMainCamera() != null;
    }

    public static boolean ensureColorVolumeReady() {
        if (!isSupported()) {
            return false;
        }

        int frameId = ChaosBlockEntityRenderFrameClock.frameId();
        if (frameId != preparedFrameId) {
            preparedFrameId = frameId;
            isPreparedColorVolumeReady = prepareColorVolume();
        }
        return isPreparedColorVolumeReady;
    }

    private static boolean prepareColorVolume() {
        Minecraft client = Minecraft.getInstance();
        ClientLevel world = client.level;
        if (world == null || client.gameRenderer.getMainCamera() == null) {
            return false;
        }

        lastCameraPos = client.gameRenderer.getMainCamera().getPosition();
        ChaosColoredLightVolume lightVolume = ChaosEngine.getColoredLightVolume();
        if (lightVolume != null) {
            //#if MC >= 1.21.1
            lightVolume.update(world, client.gameRenderer.getMainCamera().getPartialTickTime());
            //#else
            //$$ lightVolume.update(world, client.getFrameTime());
            //#endif
        }
        ensureCurrentVolume(world, lastCameraPos);
        if (sizeX < 1 || sizeY < 1 || sizeZ < 1) {
            return false;
        }

        ensureInitialized();
        applyPendingSectionUpdates();
        uploadIfNeeded();
        return true;
    }

    public static Vec3 getLastCameraPos() {
        return lastCameraPos;
    }

    public static int getBlockOriginX() {
        return blockOriginX;
    }

    public static int getBlockOriginY() {
        return blockOriginY;
    }

    public static int getBlockOriginZ() {
        return blockOriginZ;
    }

    public static int getVolumeSizeX() {
        return sizeX;
    }

    public static int getVolumeSizeY() {
        return sizeY;
    }

    public static int getVolumeSizeZ() {
        return sizeZ;
    }

    public static boolean hasColorVoxels() {
        if (propagatedOnGpu) {
            return COLOR_PROPAGATION.hasLight();
        }
        return syncedColorVoxels != null && !syncedColorVoxels.isEmpty() && !slotsWithColorVoxels.isEmpty();
    }

    public static ChaosGpuTexture getColorTexture() {
        return colorLightTexture;
    }

    public static void bindColorTexture(int textureUnit) {
        bindColorTexture(null, textureUnit);
    }

    public static void bindColorTexture(ChaosGpuPass pass, int textureUnit) {
        apply(pass, BINDINGS.clear().textureBuffer(textureUnit, colorLightTexture));
    }

    public static void invalidateAll() {
        closeTextureAndBuffer(blockLightTexture, blockLightBuffer);
        closeTextureAndBuffer(skyLightTexture, skyLightBuffer);
        closeTextureAndBuffer(colorLightTexture, colorLightBuffer);
        if (colorChangesBuffer != null) {
            colorChangesBuffer.close();
        }
        if (colorScatterProgram != null) {
            colorScatterProgram.close();
        }
        COLOR_PROPAGATION.close();
        propagatedOnGpu = false;
        preparedFrameId = NO_PREPARED_FRAME;
        blockLightTexture = null;
        blockLightBuffer = null;
        skyLightTexture = null;
        skyLightBuffer = null;
        colorLightTexture = null;
        colorLightBuffer = null;
        colorChangesBuffer = null;
        colorScatterProgram = null;
        uploadedVoxelCapacity = -1;
        currentWorld = null;
        currentCameraSectionX = Integer.MIN_VALUE;
        currentCameraSectionZ = Integer.MIN_VALUE;
        sectionsY = 0;
        blockLightVolume = new byte[0];
        skyLightVolume = new byte[0];
        colorClears.clear();
        colorWrites.clear();
        colorVolumeReset = false;
        slotsWithColorVoxels.clear();
        syncedColorVoxels = null;
        blockOriginX = 0;
        blockOriginY = 0;
        blockOriginZ = 0;
        sizeX = 0;
        sizeY = 0;
        sizeZ = 0;
        clearDirtyRanges();
        synchronized (PENDING_SECTION_UPDATES_LOCK) {
            pendingSectionUpdates.clear();
            pendingColumnUpdates.clear();
            sectionBacklog.clear();
        }
    }

    public static void registerLightUpdateListener() {
        if (lightUpdateListenerRegistered) {
            return;
        }

        lightUpdateListenerRegistered = true;
        ChaosGpuWorldLightUpdateDispatcher.registerSectionListener(
                ChaosGpuWorldLightVolumeStorage::onSectionLightDirty);
        ChaosGpuWorldLightUpdateDispatcher.registerColumnListener(ChaosGpuWorldLightVolumeStorage::onColumnLightDirty);
    }

    public static void unbindSamplers(ChaosGpuPass pass, int blockLightTextureUnit, int skyLightTextureUnit) {
        pass.bind(BINDINGS.clear()
                .textureBuffer(blockLightTextureUnit, null)
                .textureBuffer(skyLightTextureUnit, null));
    }

    public static void unbindSamplers() {
        unbindSamplers(null);
    }

    public static void unbindSamplers(ChaosGpuPass pass) {
        apply(pass, BINDINGS.clear()
                .textureBuffer(ChaosGpuLayout.UNIT_BLOCK_LIGHT_VOLUME, null)
                .textureBuffer(ChaosGpuLayout.UNIT_SKY_LIGHT_VOLUME, null)
                .textureBuffer(ChaosGpuLayout.UNIT_COLOR_LIGHT_VOLUME, null));
    }

    public static boolean bindColorVolume(ShaderInstance shader) {
        Uniform originUniform = shader.getUniform("ColoredLightVolumeOrigin");
        Uniform sizeUniform = shader.getUniform("ColoredLightVolumeSize");
        Uniform samplerUniform = shader.getUniform("ColoredLightVolumeSampler");
        Uniform cameraWorldPosUniform = shader.getUniform("CameraWorldPos");
        if (originUniform == null || sizeUniform == null || samplerUniform == null || cameraWorldPosUniform == null) {
            return false;
        }

        if (!ensureColorVolumeReady()) {
            sizeUniform.set(0, 0, 0);
            return false;
        }

        Vec3 cameraPos = getLastCameraPos();
        cameraWorldPosUniform.set((float) cameraPos.x, (float) cameraPos.y, (float) cameraPos.z);
        Uniform viewInverseUniform = shader.getUniform("ChaosViewInverse");
        if (viewInverseUniform != null && shader.MODEL_VIEW_MATRIX != null) {
            viewInverseUniform.set(VIEW_INVERSE.set(0, shader.MODEL_VIEW_MATRIX.getFloatBuffer()).invert());
        }
        originUniform.set(blockOriginX, blockOriginY, blockOriginZ);
        sizeUniform.set(sizeX, sizeY, sizeZ);
        samplerUniform.set(ChaosGpuLayout.UNIT_COLOR_LIGHT_VOLUME);
        bindColorTexture(ChaosGpuLayout.UNIT_COLOR_LIGHT_VOLUME);
        return true;
    }

    public static boolean bindCurrentVolumeRaw(
            ChaosGpuPass pass,
            int fallbackPackedLight,
            int useWorldLightVolumeUniformLocation,
            int lightVolumeBlockOriginUniformLocation,
            int lightVolumeSizeUniformLocation,
            int cameraWorldPosUniformLocation,
            int blockLightVolumeSamplerUniformLocation,
            int skyLightVolumeSamplerUniformLocation
    ) {
        return bindCurrentVolumeRaw(
                pass,
                fallbackPackedLight,
                useWorldLightVolumeUniformLocation,
                lightVolumeBlockOriginUniformLocation,
                lightVolumeSizeUniformLocation,
                cameraWorldPosUniformLocation,
                blockLightVolumeSamplerUniformLocation,
                skyLightVolumeSamplerUniformLocation,
                ChaosGpuLayout.UNIT_BLOCK_LIGHT_VOLUME,
                ChaosGpuLayout.UNIT_SKY_LIGHT_VOLUME
        );
    }

    public static boolean bindCurrentVolumeRaw(
            ChaosGpuPass pass,
            int fallbackPackedLight,
            int useWorldLightVolumeUniformLocation,
            int lightVolumeBlockOriginUniformLocation,
            int lightVolumeSizeUniformLocation,
            int cameraWorldPosUniformLocation,
            int blockLightVolumeSamplerUniformLocation,
            int skyLightVolumeSamplerUniformLocation,
            int blockLightTextureUnit,
            int skyLightTextureUnit
    ) {
        if (useWorldLightVolumeUniformLocation < 0
                || lightVolumeBlockOriginUniformLocation < 0
                || lightVolumeSizeUniformLocation < 0
                || cameraWorldPosUniformLocation < 0
                || blockLightVolumeSamplerUniformLocation < 0
                || skyLightVolumeSamplerUniformLocation < 0) {
            if (useWorldLightVolumeUniformLocation >= 0) {
                pass.uniformInt(useWorldLightVolumeUniformLocation, 0);
            }
            return false;
        }

        if (!shouldUseVolume(fallbackPackedLight)) {
            pass.uniformInt(useWorldLightVolumeUniformLocation, 0);
            return false;
        }

        Minecraft client = Minecraft.getInstance();
        ClientLevel world = client.level;
        if (world == null || client.gameRenderer.getMainCamera() == null) {
            pass.uniformInt(useWorldLightVolumeUniformLocation, 0);
            return false;
        }

        Vec3 cameraPos = client.gameRenderer.getMainCamera().getPosition();
        if (world != currentWorld || blockLightTexture == null || skyLightTexture == null
                || sizeX < 1 || sizeY < 1 || sizeZ < 1) {
            pass.uniformInt(useWorldLightVolumeUniformLocation, 0);
            return false;
        }

        pass.bind(BINDINGS.clear()
                .textureBuffer(blockLightTextureUnit, blockLightTexture)
                .textureBuffer(skyLightTextureUnit, skyLightTexture));
        pass.uniformInt(useWorldLightVolumeUniformLocation, 1);
        pass.uniformInt3(lightVolumeBlockOriginUniformLocation, blockOriginX, blockOriginY, blockOriginZ);
        pass.uniformInt3(lightVolumeSizeUniformLocation, sizeX, sizeY, sizeZ);
        pass.uniformFloat3(cameraWorldPosUniformLocation, (float) cameraPos.x, (float) cameraPos.y,
                (float) cameraPos.z);
        pass.uniformInt(blockLightVolumeSamplerUniformLocation, blockLightTextureUnit);
        pass.uniformInt(skyLightVolumeSamplerUniformLocation, skyLightTextureUnit);
        return true;
    }

    private static void ensureCurrentVolume(ClientLevel world, Vec3 cameraPos) {
        int cameraSectionX = SectionPos.blockToSectionCoord(cameraPos.x);
        int cameraSectionZ = SectionPos.blockToSectionCoord(cameraPos.z);
        LevelLightEngine lightingProvider = world.getLightEngine();
        int deltaX = cameraSectionX - currentCameraSectionX;
        int deltaZ = cameraSectionZ - currentCameraSectionZ;
        if (world != currentWorld
                || ChaosLibClientConfig.rendering().lightVolumeRadiusSections != sectionRadiusXZ
                || SectionPos.sectionToBlockCoord(lightingProvider.getMinLightSection()) != blockOriginY
                || lightingProvider.getMaxLightSection() - lightingProvider.getMinLightSection() != sectionsY
                || Math.abs(deltaX) >= sectionDiameterXZ
                || Math.abs(deltaZ) >= sectionDiameterXZ
                || propagatesOnGpu() != propagatedOnGpu) {
            rebuildVolume(world, cameraSectionX, cameraSectionZ);
            return;
        }

        if (deltaX != 0 || deltaZ != 0) {
            shiftVolume(world, cameraSectionX, cameraSectionZ);
        }
        syncColorVolumeIfChanged();
    }

    private static boolean propagatesOnGpu() {
        ChaosColoredLightVolume colorVolume = ChaosEngine.getColoredLightVolume();
        return colorVolume != null && colorVolume.onGpu();
    }

    public static void propagate() {
        ChaosColoredLightVolume colorVolume = ChaosEngine.getColoredLightVolume();
        if (!propagatedOnGpu || colorVolume == null || !colorVolume.onGpu() || currentWorld == null
                || colorLightBuffer == null || uploadedVoxelCapacity != sizeX * sizeY * sizeZ) {
            return;
        }
        COLOR_PROPAGATION.update(currentWorld, colorVolume, colorLightBuffer);
    }

    private static void syncColorVolumeIfChanged() {
        if (propagatedOnGpu) {
            return;
        }
        ChaosColoredLightVolume colorVolume = ChaosEngine.getColoredLightVolume();
        Long2IntOpenHashMap voxels = colorVolume == null ? null : colorVolume.voxelSnapshot();
        if (voxels == syncedColorVoxels) {
            return;
        }

        Long2IntOpenHashMap previous = syncedColorVoxels;
        if (previous != null) {
            for (Long2IntMap.Entry entry : previous.long2IntEntrySet()) {
                if (voxels == null || !voxels.containsKey(entry.getLongKey())) {
                    writeColorVoxel(entry.getLongKey(), 0, 0);
                }
            }
        }
        syncedColorVoxels = voxels;
        if (voxels == null) {
            return;
        }
        for (Long2IntMap.Entry entry : voxels.long2IntEntrySet()) {
            long posLong = entry.getLongKey();
            int packed = entry.getIntValue();
            boolean isUnchanged = previous != null && previous.containsKey(posLong) && previous.get(posLong) == packed;
            if (!isUnchanged) {
                writeColorVoxel(posLong, ChaosColoredLightVolume.unpackColor(packed), 0xFF);
            }
        }
    }

    private static void writeColorVoxel(long posLong, int rgb, int alpha) {
        int worldX = BlockPos.getX(posLong);
        int worldY = BlockPos.getY(posLong);
        int worldZ = BlockPos.getZ(posLong);
        int localX = worldX - blockOriginX;
        int localY = worldY - blockOriginY;
        int localZ = worldZ - blockOriginZ;
        if (localX < 0 || localY < 0 || localZ < 0 || localX >= sizeX || localY >= sizeY || localZ >= sizeZ) {
            return;
        }

        int slot = sectionSlot(worldX >> 4, worldY >> 4, worldZ >> 4);
        colorWrites.add(slot * VOXELS_PER_SECTION + innerIndex(worldX, worldY, worldZ));
        colorWrites.add(((rgb >> 16) & 0xFF) | (rgb & 0xFF00) | ((rgb & 0xFF) << 16) | ((alpha & 0xFF) << 24));
        slotsWithColorVoxels.set(slot);
    }

    private static int sectionSlot(int sectionX, int sectionY, int sectionZ) {
        int ringX = Math.floorMod(sectionX, sectionDiameterXZ);
        int ringY = Math.floorMod(sectionY, sectionsY);
        int ringZ = Math.floorMod(sectionZ, sectionDiameterXZ);
        return ringY + sectionsY * (ringX + sectionDiameterXZ * ringZ);
    }

    private static int innerIndex(int worldX, int worldY, int worldZ) {
        return (worldX & 15) | ((worldZ & 15) << 4) | ((worldY & 15) << 8);
    }

    private static void rebuildVolume(ClientLevel world, int cameraSectionX, int cameraSectionZ) {
        LevelLightEngine lightingProvider = world.getLightEngine();
        sectionRadiusXZ = ChaosLibClientConfig.rendering().lightVolumeRadiusSections;
        sectionDiameterXZ = sectionRadiusXZ * 2 + 1;
        int originSectionY = lightingProvider.getMinLightSection();
        sectionsY = Math.max(1, lightingProvider.getMaxLightSection() - originSectionY);
        blockOriginX = SectionPos.sectionToBlockCoord(cameraSectionX - sectionRadiusXZ);
        blockOriginY = SectionPos.sectionToBlockCoord(originSectionY);
        blockOriginZ = SectionPos.sectionToBlockCoord(cameraSectionZ - sectionRadiusXZ);
        sizeX = sectionDiameterXZ * BLOCKS_PER_SECTION;
        sizeY = sectionsY * BLOCKS_PER_SECTION;
        sizeZ = sectionDiameterXZ * BLOCKS_PER_SECTION;
        int voxelCount = sizeX * sizeY * sizeZ;
        ensureCapacity(voxelCount);
        colorClears.clear();
        colorWrites.clear();
        colorVolumeReset = true;
        slotsWithColorVoxels.clear();

        currentWorld = world;
        currentCameraSectionX = cameraSectionX;
        currentCameraSectionZ = cameraSectionZ;
        propagatedOnGpu = propagatesOnGpu();
        synchronized (PENDING_SECTION_UPDATES_LOCK) {
            pendingSectionUpdates.clear();
            pendingColumnUpdates.clear();
            sectionBacklog.clear();
        }

        int originSectionX = SectionPos.blockToSectionCoord(blockOriginX);
        int originSectionZ = SectionPos.blockToSectionCoord(blockOriginZ);
        for (int sectionZ = 0; sectionZ < sectionDiameterXZ; sectionZ++) {
            for (int sectionX = 0; sectionX < sectionDiameterXZ; sectionX++) {
                copyLightColumn(lightingProvider, originSectionX + sectionX, originSectionZ + sectionZ);
            }
        }
        COLOR_PROPAGATION.reset(originSectionX, originSectionY, originSectionZ, sectionDiameterXZ, sectionsY);
        if (propagatedOnGpu) {
            COLOR_PROPAGATION.prepareProgram();
        }

        syncedColorVoxels = null;
        syncColorVolumeIfChanged();
        lightDirtySections.set(0, sectionsY * sectionDiameterXZ * sectionDiameterXZ);
    }

    private static void shiftVolume(ClientLevel world, int cameraSectionX, int cameraSectionZ) {
        int oldOriginX = SectionPos.blockToSectionCoord(blockOriginX);
        int oldOriginZ = SectionPos.blockToSectionCoord(blockOriginZ);
        int newOriginX = cameraSectionX - sectionRadiusXZ;
        int newOriginZ = cameraSectionZ - sectionRadiusXZ;
        blockOriginX = SectionPos.sectionToBlockCoord(newOriginX);
        blockOriginZ = SectionPos.sectionToBlockCoord(newOriginZ);
        currentCameraSectionX = cameraSectionX;
        currentCameraSectionZ = cameraSectionZ;
        COLOR_PROPAGATION.moveTo(newOriginX, SectionPos.blockToSectionCoord(blockOriginY), newOriginZ);

        LevelLightEngine lightingProvider = world.getLightEngine();
        for (int sectionZ = newOriginZ; sectionZ < newOriginZ + sectionDiameterXZ; sectionZ++) {
            for (int sectionX = newOriginX; sectionX < newOriginX + sectionDiameterXZ; sectionX++) {
                if (!isInColumnRange(sectionX, sectionZ, oldOriginX, oldOriginZ)) {
                    copyLightColumn(lightingProvider, sectionX, sectionZ);
                }
            }
        }

        if (syncedColorVoxels == null) {
            return;
        }
        for (Long2IntMap.Entry entry : syncedColorVoxels.long2IntEntrySet()) {
            long posLong = entry.getLongKey();
            if (!isInColumnRange(BlockPos.getX(posLong) >> 4, BlockPos.getZ(posLong) >> 4, oldOriginX, oldOriginZ)) {
                writeColorVoxel(posLong, ChaosColoredLightVolume.unpackColor(entry.getIntValue()), 0xFF);
            }
        }
    }

    private static boolean isInColumnRange(int sectionX, int sectionZ, int originX, int originZ) {
        return sectionX >= originX && sectionX < originX + sectionDiameterXZ
                && sectionZ >= originZ && sectionZ < originZ + sectionDiameterXZ;
    }

    private static void copyLightColumn(LevelLightEngine lightingProvider, int sectionX, int sectionZ) {
        int originSectionY = SectionPos.blockToSectionCoord(blockOriginY);
        for (int sectionY = originSectionY; sectionY < originSectionY + sectionsY; sectionY++) {
            int slot = sectionSlot(sectionX, sectionY, sectionZ);
            int start = slot * VOXELS_PER_SECTION;
            clearColorSlot(slot);
            if (propagatedOnGpu) {
                COLOR_PROPAGATION.sectionReplaced(sectionX, sectionY, sectionZ);
            }
            Arrays.fill(blockLightVolume, start, start + VOXELS_PER_SECTION, INVALID_LIGHT);
            Arrays.fill(skyLightVolume, start, start + VOXELS_PER_SECTION, INVALID_LIGHT);
            long sectionKey = SectionPos.asLong(sectionX, sectionY, sectionZ);
            if (lightingProvider.lightOnInSection(SectionPos.of(sectionX, sectionY, sectionZ))) {
                sectionBacklog.put(sectionKey, LIGHT_MASK_BLOCK | LIGHT_MASK_SKY);
            } else {
                sectionBacklog.remove(sectionKey);
            }
            lightDirtySections.set(slot);
        }
    }

    private static void clearColorSlot(int slot) {
        if (!slotsWithColorVoxels.get(slot)) {
            return;
        }
        slotsWithColorVoxels.clear(slot);
        colorClears.add(slot);
        int kept = 0;
        for (int write = 0; write < colorWrites.size(); write += 2) {
            int voxel = colorWrites.getInt(write);
            if (voxel / VOXELS_PER_SECTION != slot) {
                colorWrites.set(kept++, voxel);
                colorWrites.set(kept++, colorWrites.getInt(write + 1));
            }
        }
        colorWrites.size(kept);
    }

    public static void onSectionLightDirty(ClientLevel world, long sectionPos, int lightMask) {
        if (world == null || lightMask == 0 || world != currentWorld) {
            return;
        }

        synchronized (PENDING_SECTION_UPDATES_LOCK) {
            pendingSectionUpdates.put(sectionPos, pendingSectionUpdates.get(sectionPos) | lightMask);
        }
    }

    public static void onColumnLightDirty(ClientLevel world, long chunkPos, int lightMask) {
        if (world == null || lightMask == 0 || world != currentWorld) {
            return;
        }

        synchronized (PENDING_SECTION_UPDATES_LOCK) {
            pendingColumnUpdates.put(chunkPos, pendingColumnUpdates.get(chunkPos) | lightMask);
        }
    }

    private static void copyLightSection(
            LayerLightEventListener lightView,
            SectionPos sectionPos,
            int start,
            byte[] target,
            BlockPos.MutableBlockPos samplePos
    ) {
        if (lightView == null) {
            Arrays.fill(target, start, start + VOXELS_PER_SECTION, (byte) 0);
            return;
        }

        DataLayer section = lightView.getDataLayerData(sectionPos);
        if (section != null) {
            if (section.isEmpty()) {
                Arrays.fill(target, start, start + VOXELS_PER_SECTION, (byte) section.get(0, 0, 0));
                return;
            }
            byte[] nibbles = section.getData();
            for (int pair = 0; pair < VOXELS_PER_SECTION / 2; pair++) {
                int packed = nibbles[pair];
                target[start + pair * 2] = (byte) (packed & 15);
                target[start + pair * 2 + 1] = (byte) ((packed >> 4) & 15);
            }
            return;
        }

        int minX = sectionPos.minBlockX();
        int minY = sectionPos.minBlockY();
        int minZ = sectionPos.minBlockZ();
        for (int column = 0; column < BLOCKS_PER_SECTION * BLOCKS_PER_SECTION; column++) {
            samplePos.set(minX + (column & 15), minY, minZ + (column >> 4));
            byte value = (byte) lightView.getLightValue(samplePos);
            for (int y = 0; y < BLOCKS_PER_SECTION; y++) {
                target[start + (y << 8) + column] = value;
            }
        }
    }

    private static void ensureCapacity(int voxelCount) {
        if (blockLightVolume.length < voxelCount) {
            blockLightVolume = new byte[voxelCount];
        }
        if (skyLightVolume.length < voxelCount) {
            skyLightVolume = new byte[voxelCount];
        }
    }

    private static void applyPendingSectionUpdates() {
        synchronized (PENDING_SECTION_UPDATES_LOCK) {
            if (!pendingSectionUpdates.isEmpty() || !pendingColumnUpdates.isEmpty()) {
                for (Long2IntMap.Entry entry : pendingSectionUpdates.long2IntEntrySet()) {
                    sectionBacklog.put(entry.getLongKey(),
                            sectionBacklog.get(entry.getLongKey()) | entry.getIntValue());
                }
                if (!pendingColumnUpdates.isEmpty()) {
                    mergeColumnUpdatesIntoSections(pendingColumnUpdates, sectionBacklog);
                }
                pendingSectionUpdates.clear();
                pendingColumnUpdates.clear();
            }
        }
        if (sectionBacklog.isEmpty()) {
            return;
        }

        LevelLightEngine lightingProvider = currentWorld.getLightEngine();
        LayerLightEventListener blockView = lightingProvider.getLayerListener(LightLayer.BLOCK);
        LayerLightEventListener skyView = lightingProvider.getLayerListener(LightLayer.SKY);
        long deadline = System.nanoTime() + ChaosLibClientConfig.rendering().lightVolumeUpdateBudgetMicros * 1_000L;

        ObjectIterator<Long2IntMap.Entry> iterator = sectionBacklog.long2IntEntrySet().fastIterator();
        while (iterator.hasNext() && System.nanoTime() < deadline) {
            Long2IntMap.Entry entry = iterator.next();
            long sectionKey = entry.getLongKey();
            int lightMask = entry.getIntValue();
            iterator.remove();
            int sectionX = SectionPos.x(sectionKey);
            int sectionY = SectionPos.y(sectionKey);
            int sectionZ = SectionPos.z(sectionKey);
            int baseX = (sectionX << 4) - blockOriginX;
            int baseY = (sectionY << 4) - blockOriginY;
            int baseZ = (sectionZ << 4) - blockOriginZ;
            if (baseX < 0 || baseY < 0 || baseZ < 0 || baseX >= sizeX || baseY >= sizeY || baseZ >= sizeZ) {
                continue;
            }

            SectionPos sectionPos = SectionPos.of(sectionX, sectionY, sectionZ);
            int slot = sectionSlot(sectionX, sectionY, sectionZ);
            int start = slot * VOXELS_PER_SECTION;
            if ((lightMask & LIGHT_MASK_BLOCK) != 0) {
                copyLightSection(blockView, sectionPos, start, blockLightVolume, SAMPLE_POS);
                lightDirtySections.set(slot);
            }
            if ((lightMask & LIGHT_MASK_SKY) != 0) {
                copyLightSection(skyView, sectionPos, start, skyLightVolume, SAMPLE_POS);
                lightDirtySections.set(slot);
            }
        }
    }

    private static void mergeColumnUpdatesIntoSections(Long2IntOpenHashMap columnUpdates,
            Long2IntOpenHashMap sectionUpdates) {
        int minSectionY = SectionPos.blockToSectionCoord(blockOriginY);
        int maxSectionY = minSectionY + sectionsY - 1;
        int minSectionX = SectionPos.blockToSectionCoord(blockOriginX);
        int maxSectionX = minSectionX + sectionDiameterXZ - 1;
        int minSectionZ = SectionPos.blockToSectionCoord(blockOriginZ);
        int maxSectionZ = minSectionZ + sectionDiameterXZ - 1;

        for (Long2IntMap.Entry entry : columnUpdates.long2IntEntrySet()) {
            long chunkPosLong = entry.getLongKey();
            int sectionX = ChunkPos.getX(chunkPosLong);
            int sectionZ = ChunkPos.getZ(chunkPosLong);
            if (sectionX < minSectionX || sectionX > maxSectionX || sectionZ < minSectionZ || sectionZ > maxSectionZ) {
                continue;
            }

            int lightMask = entry.getIntValue();
            for (int sectionY = minSectionY; sectionY <= maxSectionY; sectionY++) {
                long sectionPos = SectionPos.of(sectionX, sectionY, sectionZ).asLong();
                sectionUpdates.put(sectionPos, sectionUpdates.get(sectionPos) | lightMask);
            }
        }
    }

    private static void ensureInitialized() {
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        if (blockLightBuffer == null) {
            blockLightBuffer = gpu.createBuffer("ChaosGpuWorldLightVolumeStorage.block", 0L,
                    ChaosGpuBufferUsage.DYNAMIC);
        }
        if (skyLightBuffer == null) {
            skyLightBuffer = gpu.createBuffer("ChaosGpuWorldLightVolumeStorage.sky", 0L, ChaosGpuBufferUsage.DYNAMIC);
        }
        if (colorLightBuffer != null) {
            return;
        }

        colorLightBuffer = gpu.createBuffer("ChaosGpuWorldLightVolumeStorage.color", 0L, ChaosGpuBufferUsage.DYNAMIC);
        colorChangesBuffer = gpu.createBuffer("ChaosGpuWorldLightVolumeStorage.colorChanges", 0L,
                ChaosGpuBufferUsage.DYNAMIC);
    }

    private static void uploadIfNeeded() {
        int voxelCount = sizeX * sizeY * sizeZ;
        if (uploadedVoxelCapacity != voxelCount) {
            ByteBuffer blockBuffer = BLOCK_UPLOAD_BUFFER.get().prepare(blockLightVolume, 0, voxelCount);
            blockLightTexture = allocateTextureBuffer(blockLightBuffer, blockLightTexture,
                    ChaosGpuTextureBufferFormat.R8I, blockBuffer);
            ByteBuffer skyBuffer = SKY_UPLOAD_BUFFER.get().prepare(skyLightVolume, 0, voxelCount);
            skyLightTexture = allocateTextureBuffer(skyLightBuffer, skyLightTexture, ChaosGpuTextureBufferFormat.R8I,
                    skyBuffer);
            ChaosGpu.executor().resizeBuffer(colorLightBuffer, voxelCount * 4L, 0L);
            colorLightTexture = attachTextureBuffer(colorLightBuffer, colorLightTexture,
                    ChaosGpuTextureBufferFormat.RGBA8);
            colorVolumeReset = true;
            uploadedVoxelCapacity = voxelCount;
            clearDirtyRanges();
            flushColorChanges();
            return;
        }

        for (int start = lightDirtySections.nextSetBit(0); start >= 0; start = lightDirtySections.nextSetBit(start)) {
            int end = lightDirtySections.nextClearBit(start);
            int offset = start * VOXELS_PER_SECTION;
            int length = (end - start) * VOXELS_PER_SECTION;
            uploadRange(blockLightBuffer, BLOCK_UPLOAD_BUFFER.get().prepare(blockLightVolume, offset, length), offset);
            uploadRange(skyLightBuffer, SKY_UPLOAD_BUFFER.get().prepare(skyLightVolume, offset, length), offset);
            start = end;
        }
        clearDirtyRanges();
        flushColorChanges();
    }

    private static void flushColorChanges() {
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        if (colorVolumeReset) {
            gpu.clearBuffer(colorLightBuffer);
            colorClears.clear();
            colorVolumeReset = false;
        }
        if (colorClears.isEmpty() && colorWrites.isEmpty()) {
            return;
        }
        int values = colorClears.size() + colorWrites.size();
        if (colorChanges.capacity() < values) {
            MemoryUtil.memFree(colorChanges);
            colorChanges = MemoryUtil.memAllocInt(values * 2);
        }
        colorChanges.clear();
        colorChanges.put(colorClears.elements(), 0, colorClears.size());
        colorChanges.put(colorWrites.elements(), 0, colorWrites.size());
        colorChanges.flip();
        if (gpu.supports(ChaosGpuFeature.COMPUTE)) {
            scatterColorChanges(gpu);
        } else {
            writeColorChanges(gpu);
        }
        colorClears.clear();
        colorWrites.clear();
    }

    private static void scatterColorChanges(ChaosGpuExecutor gpu) {
        long bytes = (long) colorChanges.remaining() * Integer.BYTES;
        if (colorChangesBuffer.size() < bytes) {
            gpu.resizeBuffer(colorChangesBuffer, bytes * 2L, 0L);
        }
        gpu.writeBuffer(colorChangesBuffer, 0L, colorChanges);
        if (colorScatterProgram == null) {
            colorScatterProgram = gpu.createPipeline(ChaosGpuPipelineDescriptor.compute(
                    "ChaosGpuWorldLightVolumeStorage.colorScatter",
                    ChaosGpuShaderSource.resource(COLOR_SCATTER_SHADER)));
        }
        int clears = colorClears.size();
        int writes = colorWrites.size() / 2;
        try (ChaosGpuComputePass pass = gpu.beginComputePass("ChaosGpuWorldLightVolumeStorage.colorScatter")) {
            pass.async();
            pass.setPipeline(colorScatterProgram);
            pass.bind(BINDINGS.clear()
                    .storage(ChaosGpuLayout.BINDING_LIGHT_VOLUME_COLOR, colorLightBuffer)
                    .storage(ChaosGpuLayout.BINDING_LIGHT_VOLUME_CHANGES, colorChangesBuffer));
            pass.uniformInt(colorScatterProgram.uniform("ClearCount"), clears);
            pass.uniformInt(colorScatterProgram.uniform("WriteCount"), writes);
            if (clears > 0) {
                pass.uniformInt(colorScatterProgram.uniform("Phase"), 0);
                pass.dispatch(VOXELS_PER_SECTION / ChaosGpuLayout.WORKGROUP_LIGHT_VOLUME, clears, 1);
                pass.barrier(ChaosGpuBarrier.SHADER_STORAGE);
            }
            if (writes > 0) {
                pass.uniformInt(colorScatterProgram.uniform("Phase"), 1);
                int workgroup = ChaosGpuLayout.WORKGROUP_LIGHT_VOLUME;
                pass.dispatch((writes + workgroup - 1) / workgroup, 1, 1);
            }
            pass.barrier(ChaosGpuBarrier.SHADER_STORAGE | ChaosGpuBarrier.TEXTURE_FETCH);
        }
    }

    private static void writeColorChanges(ChaosGpuExecutor gpu) {
        int clears = colorClears.size();
        IntBuffer section = MemoryUtil.memCallocInt(VOXELS_PER_SECTION);
        for (int clear = 0; clear < clears; clear++) {
            gpu.writeBuffer(colorLightBuffer, (long) colorClears.getInt(clear) * VOXELS_PER_SECTION * Integer.BYTES,
                    section);
            section.rewind();
        }
        MemoryUtil.memFree(section);
        for (int write = clears; write < colorChanges.limit(); write += 2) {
            colorChanges.limit(write + 2).position(write + 1);
            gpu.writeBuffer(colorLightBuffer, (long) colorChanges.get(write) * Integer.BYTES, colorChanges);
        }
    }

    private static void clearDirtyRanges() {
        lightDirtySections.clear();
    }

    private static ChaosGpuTexture allocateTextureBuffer(ChaosGpuBuffer buffer, ChaosGpuTexture texture,
                                                         ChaosGpuTextureBufferFormat internalFormat, ByteBuffer data) {
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        gpu.resizeBuffer(buffer, data.remaining(), 0L);
        gpu.writeBuffer(buffer, 0L, data);
        return attachTextureBuffer(buffer, texture, internalFormat);
    }

    private static ChaosGpuTexture attachTextureBuffer(ChaosGpuBuffer buffer, ChaosGpuTexture texture,
                                                       ChaosGpuTextureBufferFormat internalFormat) {
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        if (texture == null) {
            return gpu.createTextureBuffer(buffer.label(), buffer, internalFormat);
        }
        gpu.retargetTextureBuffer(texture, buffer, internalFormat);
        return texture;
    }

    private static void uploadRange(ChaosGpuBuffer buffer, ByteBuffer data, long byteOffset) {
        ChaosGpu.executor().writeBuffer(buffer, byteOffset, data);
    }

    private static void apply(ChaosGpuPass pass, ChaosGpuBindings bindings) {
        if (pass == null) {
            ChaosGpu.executor().bindHost(bindings);
        } else {
            pass.bind(bindings);
        }
    }

    private static void closeTextureAndBuffer(ChaosGpuTexture texture, ChaosGpuBuffer buffer) {
        if (texture != null) {
            texture.close();
        }
        if (buffer != null) {
            buffer.close();
        }
    }

    private static final class ByteUploadBuffer {
        private ByteBuffer buffer = MemoryUtil.memAlloc(16);

        private ByteBuffer prepare(byte[] source, int offset, int length) {
            if (this.buffer.capacity() < length) {
                MemoryUtil.memFree(this.buffer);
                this.buffer = MemoryUtil.memAlloc(length);
            }

            this.buffer.clear();
            this.buffer.put(source, offset, length);
            this.buffer.flip();
            return this.buffer;
        }
    }
}
