package dev.elifian.chaoslib.common.api.renderer;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.elifian.chaoslib.common.animatable.state.GeoRenderStateAccess;
import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.common.api.animatable.GeoBoneTrackingAnimatable;
import dev.elifian.chaoslib.common.api.animation.AnimationState;
import dev.elifian.chaoslib.common.api.model.GeoModel;
import dev.elifian.chaoslib.common.api.model.render.GeoRenderColor;
import dev.elifian.chaoslib.common.api.model.render.GeoRenderPass;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.client.animation.GeoBoneTrackingHelper;
import dev.elifian.chaoslib.common.client.texture.AnimatedTextureSupport;
import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumBlockEntitySettings;
import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumGpuSkinningMode;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuAnimationPoseStorage;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuBoneResolveDispatcher;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuRuntimePolicy;
import dev.elifian.chaoslib.common.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.common.gpu.render.*;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.util.RenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.*;
import java.util.function.Consumer;
//#if MC < 26.3
import dev.elifian.chaoslib.common.compat.iris.IrisCompatInternal;
//#endif
//#if MC >= 1.21.1
//$$ import dev.elifian.chaoslib.common.compat.sodium.ChaosSodiumDebugOverlay;
//#else
import dev.elifian.chaoslib.common.compat.sodium.ChaosGpuSkinningDebugLog;
//#endif
//#if MC >= 26.3
//$$ import dev.elifian.chaoslib.common.engine.gpu.host.ChaosShaderColor;
//$$ import dev.elifian.chaoslib.common.util.GeoSubmitRenderer;
//$$ import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
//$$ import net.minecraft.client.renderer.item.ItemStackRenderState;
//$$ import net.minecraft.client.renderer.rendertype.RenderTypes;
//$$ import net.minecraft.client.renderer.state.level.CameraRenderState;
//$$ import net.minecraft.client.renderer.texture.OverlayTexture;
//#else
import net.minecraft.client.renderer.entity.ItemRenderer;
//#endif

@ClientOnly
/**
 * Immediate-mode renderer for a {@link GeoBlockEntity}, costing CPU per visible block entity. Block entities can move to
 * the retained engine through ChaosRetainedBlockEntity and keep their game state.
 */
@ChaosApi.Since("2.2.0")
//#if MC >= 26.3
//$$ public class GeoBlockRenderer<T extends BlockEntity & GeoBlockEntity> implements BlockEntityRenderer<T, GeoBlockRenderState<T>> {
//#else
public class GeoBlockRenderer<T extends BlockEntity & GeoBlockEntity> implements BlockEntityRenderer<T> {
//#endif
    private static final float ANIMATION_EPSILON = 1.0e-4f;
    private static final int MAX_ENCLOSED_CULL_SHELL_BLOCKS = 64;
    protected final GeoModel<T> model;
    protected T animatable;
    protected Set<String> dynamicRenderBones;
    protected Set<String> emissiveRenderBones;
    protected Matrix4f blockRenderTranslations = new Matrix4f();
    protected Matrix4f modelRenderTranslations = new Matrix4f();
    private final LinkedHashMap<LivePassBatchKey, LivePassBatch> reusableLivePassBatches = new LinkedHashMap<>();
    private AnimationState<T> reusableAnimationState;
    private BakedGeoModel currentRenderModel;

    public GeoBlockRenderer(GeoModel<T> model) {
        this.model = model;
    }

    public GeoModel<T> getGeoModel() {
        return this.model;
    }

    /** Stable instance id that keys the animation caches. */
    public long getInstanceId(T animatable) {
        long identity = (long) System.identityHashCode(animatable) & 0xFFFFFFFFL;
        return (identity << 32) ^ animatable.getBlockPos().hashCode();
    }

    private AnimationState<T> acquireAnimationState(T animatable, float partialTick) {
        AnimationState<T> state = this.reusableAnimationState;
        if (state == null) {
            state = new AnimationState<>(animatable, partialTick);
            this.reusableAnimationState = state;
            return state;
        }
        state.reset(animatable, partialTick);
        return state;
    }

    public ResourceLocation getTextureLocation(T animatable) {
        return this.model.getResourceSet().getTextureResource(animatable);
    }

    protected RenderType getRenderType(T animatable, ResourceLocation texture) {
//#if MC >= 26.3
        //$$ return this.model.getRenderPolicy().getRenderType(animatable, texture);
//#else
        return IrisCompatInternal.wrapBlockEntityRenderLayer(this.model.getRenderPolicy().getRenderType(animatable, texture));
//#endif
    }

    @SuppressWarnings("unchecked")
    public final boolean shouldUseChaosBlockEntityDispatch(BlockEntity blockEntity) {
        try {
            return shouldUseChaosBlockEntityDispatchFor((T) blockEntity);
        } catch (ClassCastException exception) {
            return false;
        }
    }

    protected boolean shouldUseChaosBlockEntityDispatchFor(T animatable) {
        return true;
    }

    @Override
    public boolean shouldRender(T animatable, Vec3 cameraPos) {
        double centerX = animatable.getBlockPos().getX() + 0.5d;
        double centerY = animatable.getBlockPos().getY() + 0.5d;
        double centerZ = animatable.getBlockPos().getZ() + 0.5d;
        double dx = centerX - cameraPos.x;
        double dy = centerY - cameraPos.y;
        double dz = centerZ - cameraPos.z;
        double renderDistance = this.getViewDistance();
        return dx * dx + dy * dy + dz * dz < renderDistance * renderDistance;
    }

//#if MC < 26.3
    @Override
//#endif
    public void render(T animatable, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        if (animatable == null) {
            throw new IllegalStateException("GeoBlockRenderer requires BlockEntity instances to implement GeoBlockEntity");
        }

        if (shouldSkipEnclosedRender(animatable)) return;

        if (shouldSkipForeignContextGpuRender(animatable)) return;

        this.animatable = animatable;
        this.renderThroughPipeline(partialTick, poseStack, bufferSource, packedLight, packedOverlay);
        this.dynamicRenderBones = null;
        this.emissiveRenderBones = null;
        this.currentRenderModel = null;
        this.animatable = null;
    }

    public void renderThroughPipeline(float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        int renderLight = resolveRenderLight(this.animatable, packedLight);
        defaultRender(poseStack, this.animatable, bufferSource, partialTick, renderLight, packedOverlay);
        renderAdditions(poseStack, this.animatable, bufferSource, partialTick, renderLight, packedOverlay);
        this.dynamicRenderBones = null;
        this.emissiveRenderBones = null;
        this.currentRenderModel = null;
        this.animatable = null;
    }

    public AABB getRenderBoundingBox(T animatable) {
        return new AABB(animatable.getBlockPos());
    }

    protected boolean shouldSkipEnclosedRender(T animatable) {
        if (!this.model.useEnclosedVisibilityCulling()) return false;

        if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.isSpectator()) return false;

        if (animatable.getLevel() == null) return false;

        BlockState state = animatable.getBlockState();
        BlockPos pos = animatable.getBlockPos();
        GeoRenderStateAccess access = (GeoRenderStateAccess) animatable;
        BlockPos cachedPos = access.getGeoEnclosedCullPos();
        if (access.getGeoEnclosedCullState() == state && cachedPos != null && cachedPos.equals(pos)) {
            return access.getGeoEnclosedCullValue();
        }

        boolean enclosed = isFullyEnclosed(animatable.getLevel(), this.getRenderBoundingBox(animatable));
        access.setGeoEnclosedCullPos(pos.immutable());
        access.setGeoEnclosedCullState(state);
        access.setGeoEnclosedCullValue(enclosed);
        return enclosed;
    }

    private boolean shouldSkipForeignContextGpuRender(T animatable) {
        if (!ChaosGpuRuntimePolicy.shouldUseAmdSafeBackend()) return false;
        Level world = animatable.getLevel();
        return world != null && world != Minecraft.getInstance().level;
    }

    private boolean isFullyEnclosed(BlockGetter world, AABB box) {
        int minX = Mth.floor(box.minX + ANIMATION_EPSILON);
        int minY = Mth.floor(box.minY + ANIMATION_EPSILON);
        int minZ = Mth.floor(box.minZ + ANIMATION_EPSILON);
        int maxX = Mth.floor(box.maxX - ANIMATION_EPSILON);
        int maxY = Mth.floor(box.maxY - ANIMATION_EPSILON);
        int maxZ = Mth.floor(box.maxZ - ANIMATION_EPSILON);

        int sizeX = maxX - minX + 1;
        int sizeY = maxY - minY + 1;
        int sizeZ = maxZ - minZ + 1;
        if (sizeX <= 0 || sizeY <= 0 || sizeZ <= 0) return false;

        int shellBlocks = 2 * (sizeX * sizeY + sizeX * sizeZ + sizeY * sizeZ);
        if (shellBlocks > MAX_ENCLOSED_CULL_SHELL_BLOCKS) return false;

        BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();
        return isFaceClosed(world, mutablePos, minX - 1, minY, maxY, minZ, maxZ, AxisPlane.YZ) && isFaceClosed(world, mutablePos, maxX + 1, minY, maxY, minZ, maxZ, AxisPlane.YZ) && isFaceClosed(world, mutablePos, minY - 1, minX, maxX, minZ, maxZ, AxisPlane.XZ) && isFaceClosed(world, mutablePos, maxY + 1, minX, maxX, minZ, maxZ, AxisPlane.XZ) && isFaceClosed(world, mutablePos, minZ - 1, minX, maxX, minY, maxY, AxisPlane.XY) && isFaceClosed(world, mutablePos, maxZ + 1, minX, maxX, minY, maxY, AxisPlane.XY);
    }

    private boolean isFaceClosed(BlockGetter world, BlockPos.MutableBlockPos mutablePos, int fixed, int minA, int maxA, int minB, int maxB, AxisPlane plane) {
        for (int a = minA; a <= maxA; a++) {
            for (int b = minB; b <= maxB; b++) {
                switch (plane) {
                    case XY -> mutablePos.set(a, b, fixed);
                    case XZ -> mutablePos.set(a, fixed, b);
                    case YZ -> mutablePos.set(fixed, a, b);
                }

//#if MC >= 26.3
                //$$ if (!world.getBlockState(mutablePos).isSolidRender()) {
//#else
                if (!world.getBlockState(mutablePos).isSolidRender(world, mutablePos)) {
//#endif
                    return false;
                }
            }
        }

        return true;
    }

    protected void defaultRender(PoseStack poseStack, T animatable, MultiBufferSource bufferSource, float partialTick, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        BakedGeoModel bakedModel = this.model.getBakedModel(this.model.getResourceSet().getModelResource(animatable));
        this.currentRenderModel = bakedModel;
        ResourceLocation texture = getTextureLocation(animatable);

        preRender(poseStack, animatable, bakedModel, bufferSource, null, false, partialTick, packedLight, packedOverlay, 1.0f, 1.0f, 1.0f, 1.0f);
        actuallyRender(poseStack, animatable, bakedModel, null, bufferSource, null, false, partialTick, packedLight, packedOverlay, 1.0f, 1.0f, 1.0f, 1.0f, texture);
        postRender(poseStack, animatable, bakedModel, bufferSource, null, false, partialTick, packedLight, packedOverlay, 1.0f, 1.0f, 1.0f, 1.0f);
        poseStack.popPose();
    }

    /** Immediate-mode additions drawn after the model, such as inventory contents and overlays. */
    protected void renderCustomAdditions(PoseStack poseStack, T animatable, MultiBufferSource bufferSource, float partialTick, int packedLight, int packedOverlay) {
    }

    /** Called once after the live model; the retained path never calls it. */
    protected void renderModelDataAdditions(PoseStack poseStack, T animatable, MultiBufferSource bufferSource, float partialTick, int packedLight, int packedOverlay, boolean frozen) {
        renderCustomAdditions(poseStack, animatable, bufferSource, partialTick, packedLight, packedOverlay);
    }

    /** Whether a block handed off to static rendering still needs this renderer for extra geometry. */
    protected boolean hasStaticAdditionsToRender(T animatable) {
        return true;
    }

    /** Item in fixed display mode, at a position relative to the block entity. */

    /** Runs the callback with the transform of the named bone applied. */
    protected final void renderForBone(PoseStack poseStack, String boneName, Consumer<GeoBone> renderer) {
        if (renderer == null) return;

        getCurrentRenderBone(boneName).ifPresent(bone -> {
            poseStack.pushPose();
            applyBoneTransform(poseStack, bone);
            renderer.accept(bone);
            poseStack.popPose();
        });
    }

    protected final Optional<GeoBone> getCurrentRenderBone(String boneName) {
        if (boneName == null || this.currentRenderModel == null) return Optional.empty();

        return this.currentRenderModel.getBone(boneName);
    }

    private void renderAdditions(PoseStack poseStack, T animatable, MultiBufferSource bufferSource, float partialTick, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        applyBlockEntityRenderTransform(poseStack, animatable);
        renderModelDataAdditions(poseStack, animatable, bufferSource, partialTick, packedLight, packedOverlay, false);
        poseStack.popPose();
    }

    private void applyBoneTransform(PoseStack poseStack, GeoBone bone) {
        if (bone.getParent() != null) applyBoneTransform(poseStack, bone.getParent());

        RenderUtils.prepMatrixForBone(poseStack, bone);
    }

    public void preRender(PoseStack poseStack, T animatable, BakedGeoModel model, MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        this.blockRenderTranslations.set(poseStack.last().pose());
    }

    public void postRender(PoseStack poseStack, T animatable, BakedGeoModel model, MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
    }

    public void actuallyRender(PoseStack poseStack, T animatable, BakedGeoModel model, RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        actuallyRender(poseStack, animatable, model, renderType, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha, getTextureLocation(animatable));
    }

    public void actuallyRender(PoseStack poseStack, T animatable, BakedGeoModel model, RenderType renderType, MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, float red, float green, float blue, float alpha, ResourceLocation texture) {
        Object poseCacheKey = animatable.getPoseKey();
        AnimationState<T> animationState = acquireAnimationState(animatable, partialTick);
        if (!isReRender) {
            applyBlockEntityRenderTransform(poseStack, animatable);
            BerAnimationPreparationDecision decision = determineBerAnimationPreparation(animatable, model);
            if (decision.path() == BerAnimationPreparationPath.GPU_LIVE) {
                this.model.prepareLiveRenderAnimations(animatable, getInstanceId(animatable), animationState);
            } else if (decision.path() == BerAnimationPreparationPath.CPU) {
                this.model.prepareCpuRenderAnimations(animatable, getInstanceId(animatable), animationState);
            }
        }

        PoseStack lightPoseStack = createBlockLightPoseStack(animatable);
        Vec3 worldOrigin = Vec3.atLowerCornerOf(animatable.getBlockPos());
        if (this.model.usesCustomRenderPasses()) {
            renderCustomPasses(poseStack, lightPoseStack, worldOrigin, animatable, model, animationState, poseCacheKey, bufferSource, packedLight, packedOverlay, partialTick, red, green, blue, alpha);
            captureTrackedBonePositions(poseStack, animatable, model, null, null);
            return;
        }
        ResourceLocation emissiveTexture = resolveEmissiveTexture(animatable);
        Set<String> emissiveBones = this.emissiveRenderBones;
        if (emissiveBones == null && emissiveTexture != null) {
            emissiveBones = resolveEmissiveBones(model, animatable);
            this.emissiveRenderBones = emissiveBones;
        }
        if (emissiveBones == null) {
            emissiveBones = Set.of();
            this.emissiveRenderBones = emissiveBones;
        }
        float emissiveStrength = this.model.getBlockEntityEmissiveStrength(animatable);
        ResourceLocation renderTexture = AnimatedTextureSupport.resolveRenderTexture(texture);
        if (renderType == null) renderType = getRenderType(animatable, renderTexture);
        Matrix4f previousTextureMatrix = AnimatedTextureSupport.pushTextureMatrix(renderTexture);
        try {
            renderWorldLitPass(model, poseStack, lightPoseStack, animatable, animationState, poseCacheKey, bufferSource, renderType, renderTexture, emissiveTexture != null ? AnimatedTextureSupport.resolveRenderTexture(emissiveTexture) : null, emissiveStrength, emissiveBones, worldOrigin, packedLight, packedOverlay, null, red, green, blue, alpha);
        } finally {
            AnimatedTextureSupport.popTextureMatrix(previousTextureMatrix);
        }
        captureTrackedBonePositions(poseStack, animatable, model, null, null);
    }

    private void captureTrackedBonePositions(PoseStack poseStack, T animatable, BakedGeoModel model, ChaosGpuGeoMesh mesh, Object poseToken) {
        if (!(animatable instanceof GeoBoneTrackingAnimatable trackedAnimatable)) return;

        if (trackedAnimatable.getTrackedBones().isEmpty()) return;

        float[] resolvedMatrices = trackedAnimatable.requiresGpuBoneTrackingReadback() && mesh != null && poseToken != null ? ChaosGpuBoneResolveDispatcher.resolveAndRead(mesh, poseToken) : null;
        if (resolvedMatrices != null) {
            GeoBoneTrackingHelper.updateTrackedBonePoses(trackedAnimatable, mesh.getIndexedBones(), resolvedMatrices, poseStack.last().pose(), Vec3.atLowerCornerOf(animatable.getBlockPos()));
            return;
        }

        if (!(poseToken instanceof ChaosGpuAnimationPoseStorage.LocalPoseHandle)) {
            GeoBoneTrackingHelper.captureTrackedBoneMatrices(model.topLevelBones(), trackedAnimatable.getTrackedBones(), poseStack.last().pose(), Vec3.atLowerCornerOf(animatable.getBlockPos()));
            GeoBoneTrackingHelper.updateTrackedBonePoses(trackedAnimatable, this.model::getBone);
        }
    }

    /** Emissive texture, null when emissive rendering is off or the texture is missing. */
    public ResourceLocation resolveEmissiveTexture(T animatable) {
        if (!this.model.shouldRenderEmissive(animatable)) return null;

        ResourceLocation emissiveTexture = this.model.getEmissiveTextureResource(animatable);
        return emissiveTexture != null && this.model.hasClientResource(emissiveTexture) ? emissiveTexture : null;
    }

    private Set<String> resolveEmissiveBones(BakedGeoModel model, T animatable) {
        return this.model.getResolvedEmissiveBones(animatable, model, this.dynamicRenderBones);
    }

    public void rotateBlock(Direction facing, PoseStack poseStack) {
        switch (facing) {
            case SOUTH -> rotate(poseStack, Axis.YP.rotationDegrees(180.0f));
            case WEST -> rotate(poseStack, Axis.YP.rotationDegrees(90.0f));
            case NORTH -> rotate(poseStack, Axis.YP.rotationDegrees(0.0f));
            case EAST -> rotate(poseStack, Axis.YP.rotationDegrees(270.0f));
            case UP -> rotate(poseStack, Axis.XP.rotationDegrees(90.0f));
            case DOWN -> rotate(poseStack, Axis.XN.rotationDegrees(90.0f));
        }
    }

    private static void rotate(PoseStack poseStack, Quaternionf rotation) {
//#if MC >= 26.3
        //$$ poseStack.rotate(rotation);
//#else
        poseStack.mulPose(rotation);
//#endif
    }

    protected final void applyBlockEntityRenderTransform(PoseStack poseStack, T animatable) {
        poseStack.translate(0.5d, 0.0d, 0.5d);
        rotateBlock(getFacing(animatable), poseStack);
//#if MC >= 1.21.1
        //$$ poseStack.mulPose(this.model.getBlockEntityRootTransform(animatable));
//#else
        poseStack.mulPoseMatrix(this.model.getBlockEntityRootTransform(animatable));
//#endif
    }

    private enum AxisPlane {
        XY,
        XZ,
        YZ
    }

    private record LivePassBatchKey(RenderType renderLayer, ResourceLocation texture, @Nullable ResourceLocation emissiveTexture, int packedLight, int color, float emissiveStrength) {
    }

    private static final class LivePassBatch {
        private Set<String> includedBones;

        private LivePassBatch(Set<String> includedBones) {
            this.includedBones = includedBones == null ? null : new LinkedHashSet<>(includedBones);
        }

        private void include(Set<String> includedBones) {
            if (this.includedBones == null || includedBones == null) {
                this.includedBones = null;
                return;
            }

            if (!includedBones.isEmpty()) this.includedBones.addAll(includedBones);
        }

        private Set<String> includedBones() {
            return this.includedBones;
        }
    }

    /** Facing used for the block rotation, cached per state. */
    public Direction getFacing(T block) {
        GeoRenderStateAccess access = (GeoRenderStateAccess) block;
        BlockState state = block.getBlockState();
        if (access.getGeoCachedFacingState() == state) return (Direction) access.getGeoCachedFacingValue();

        Direction facing = resolveFacing(state);
        access.setGeoCachedFacingState(state);
        access.setGeoCachedFacingValue(facing);
        return facing;
    }

    private static Direction resolveFacing(BlockState blockState) {
        if (blockState.hasProperty(HorizontalDirectionalBlock.FACING)) {
            return blockState.getValue(HorizontalDirectionalBlock.FACING);
        }

        if (blockState.hasProperty(BlockStateProperties.FACING)) {
            return blockState.getValue(BlockStateProperties.FACING);
        }

        return Direction.NORTH;
    }

    /** Packed light of the draw; override to sample light across a model larger than its block. */
    protected int resolveRenderLight(T animatable, int fallbackLight) {
        return fallbackLight;
    }

    private void renderCustomPasses(PoseStack poseStack, PoseStack lightPoseStack, Vec3 worldOrigin, T animatable, BakedGeoModel model, @Nullable AnimationState<T> animationState, @Nullable Object poseCacheKey, MultiBufferSource bufferSource, int packedLight, int packedOverlay, float partialTick, float red, float green, float blue, float alpha) {
        LinkedHashMap<LivePassBatchKey, LivePassBatch> batches = collectLivePassBatches(animatable, model, packedLight, partialTick);
        LinkedHashSet<String> renderedBones = new LinkedHashSet<>();
        boolean renderedAllBones = false;
        for (Map.Entry<LivePassBatchKey, LivePassBatch> entry : batches.entrySet()) {
            LivePassBatchKey key = entry.getKey();
            Set<String> includedBones = entry.getValue().includedBones();
            int passColor = key.color();
            float passRed = GeoRenderColor.red(passColor);
            float passGreen = GeoRenderColor.green(passColor);
            float passBlue = GeoRenderColor.blue(passColor);
            float passAlpha = GeoRenderColor.alpha(passColor);
            float[] shaderColor = RenderSystem.getShaderColor();
            float shaderRed = shaderColor[0];
            float shaderGreen = shaderColor[1];
            float shaderBlue = shaderColor[2];
            float shaderAlpha = shaderColor[3];
            Matrix4f previousTextureMatrix = AnimatedTextureSupport.pushTextureMatrix(key.texture());
            RenderSystem.setShaderColor(shaderRed * passRed, shaderGreen * passGreen, shaderBlue * passBlue, shaderAlpha * passAlpha);
            try {
                renderWorldLitPass(model, poseStack, lightPoseStack, animatable, animationState, poseCacheKey, bufferSource, key.renderLayer(), key.texture(), key.emissiveTexture(), key.emissiveStrength(), null, worldOrigin, key.packedLight(), packedOverlay, includedBones, red * passRed, green * passGreen, blue * passBlue, alpha * passAlpha);
            } finally {
                AnimatedTextureSupport.popTextureMatrix(previousTextureMatrix);
                RenderSystem.setShaderColor(shaderRed, shaderGreen, shaderBlue, shaderAlpha);
            }

            if (includedBones == null) renderedAllBones = true;
            else renderedBones.addAll(includedBones);
        }

        this.dynamicRenderBones = renderedAllBones ? null : (renderedBones.isEmpty() ? Set.of() : Set.copyOf(renderedBones));
    }

    private LinkedHashMap<LivePassBatchKey, LivePassBatch> collectLivePassBatches(T animatable, BakedGeoModel model, int packedLight, float partialTick) {
        LinkedHashMap<LivePassBatchKey, LivePassBatch> batches = this.reusableLivePassBatches;
        batches.clear();

        for (GeoRenderPass<T> pass : this.model.getRenderPasses()) {
            if (!pass.shouldRenderLive(animatable)) continue;

            ResourceLocation texture = pass.getLiveTexture(animatable);
            if (texture == null || !this.model.hasClientResource(texture)) continue;
            ResourceLocation renderTexture = AnimatedTextureSupport.resolveRenderTexture(texture);

            Set<String> includedBones = this.model.resolveLiveRenderPassBones(pass, model, animatable, this.dynamicRenderBones);
            if (includedBones != null && includedBones.isEmpty()) continue;

//#if MC >= 26.3
            //$$ RenderType renderLayer = pass.getLiveRenderLayer(animatable, renderTexture);
//#else
            RenderType renderLayer = IrisCompatInternal.wrapBlockEntityRenderLayer(pass.getLiveRenderLayer(animatable, renderTexture));
//#endif
            int passPackedLight = pass.resolvePackedLight(animatable, packedLight);
            int passColor = pass.getLiveColor(animatable, partialTick);
            ResourceLocation passEmissiveTexture = pass.getLiveEmissiveTexture(animatable, texture);
            if (passEmissiveTexture != null && !this.model.hasClientResource(passEmissiveTexture)) {
                passEmissiveTexture = null;
            }
            if (passEmissiveTexture != null) {
                passEmissiveTexture = AnimatedTextureSupport.resolveRenderTexture(passEmissiveTexture);
            }
            float passEmissiveStrength = passEmissiveTexture != null ? pass.getLiveEmissiveStrength(animatable) : 0.0f;
            LivePassBatchKey key = new LivePassBatchKey(renderLayer, renderTexture, passEmissiveTexture, passPackedLight, passColor, passEmissiveStrength);
            LivePassBatch batch = batches.get(key);
            if (batch == null) batches.put(key, new LivePassBatch(includedBones));
            else batch.include(includedBones);
        }
        return batches;
    }

    private PoseStack createBlockLightPoseStack(T animatable) {
        PoseStack lightPoseStack = new PoseStack();
        applyBlockEntityRenderTransform(lightPoseStack, animatable);
        return lightPoseStack;
    }

    private BerAnimationPreparationDecision determineBerAnimationPreparation(T animatable, BakedGeoModel model) {
        ChaosSodiumGpuSkinningMode gpuSkinningMode = ChaosSodiumBlockEntitySettings.resolveGpuSkinningMode(animatable);
//#if MC >= 26.3
        //$$ if (this.itemForm) return new BerAnimationPreparationDecision(BerAnimationPreparationPath.CPU);
//#endif
        if (gpuSkinningMode == ChaosSodiumGpuSkinningMode.FORCE_CPU) {
            return recordBerDecision(animatable, gpuSkinningMode, BerAnimationPreparationPath.CPU, false, false, "forced_cpu");
        }
        if (!model.properties().gpuPipeline()) {
            return recordBerDecision(animatable, gpuSkinningMode, BerAnimationPreparationPath.CPU, false, false, "model_gpu_pipeline_disabled");
        }
        if (!ChaosGpuRenderRuntime.isGpuPathSupported(model)) {
            return recordBerDecision(animatable, gpuSkinningMode, BerAnimationPreparationPath.CPU, false, false, "gpu_backend_unavailable");
        }

        ChaosGpuGeoMesh mesh = ChaosGpuGeoMesh.getOrCreate(model);
        GeoModel.GpuLiveRenderAnimationSupport gpuLiveSupport = this.model.getGpuLiveRenderAnimationSupport(animatable, mesh);
        if (gpuLiveSupport.hasNoLiveAnimationWork()) {
            return recordBerDecision(animatable, gpuSkinningMode, BerAnimationPreparationPath.NONE, true, false, "no_animation");
        }
        if (!gpuLiveSupport.isGpuLiveCapable()) {
            return recordBerDecision(animatable, gpuSkinningMode, BerAnimationPreparationPath.CPU, true, false, gpuLiveSupportReason(gpuLiveSupport));
        }

        return recordBerDecision(animatable, gpuSkinningMode, BerAnimationPreparationPath.GPU_LIVE, true, true, "gpu_animation");
    }

    private BerAnimationPreparationDecision recordBerDecision(T animatable, ChaosSodiumGpuSkinningMode gpuSkinningMode, BerAnimationPreparationPath path, boolean gpuPathSupported, boolean gpuLiveCapable, String reasonKey) {
//#if MC >= 1.21.1
        //$$ ChaosSodiumDebugOverlay.recordBlockEntityDecision(animatable, gpuSkinningMode, path.name(), gpuPathSupported, gpuLiveCapable, reasonKey);
//#else
        ChaosGpuSkinningDebugLog.recordBlockEntityDecision(animatable, gpuSkinningMode, path.name(), gpuPathSupported, gpuLiveCapable, reasonKey);
//#endif
        return new BerAnimationPreparationDecision(path);
    }

    private String gpuLiveSupportReason(GeoModel.GpuLiveRenderAnimationSupport gpuLiveSupport) {
        return switch (gpuLiveSupport) {
            case CUSTOM_CPU_POSE -> "custom_cpu_pose";
            case ANIMATION_RESOURCE_REQUIRES_CPU -> "animation_requires_cpu";
            case NO_ANIMATION_DATA_AND_NO_GPU_PROCEDURAL -> "no_animation";
            case GPU_PROCEDURAL_ONLY, GPU_LIVE_SAFE -> "gpu_animation";
        };
    }

    private void renderWorldLitPass(BakedGeoModel model, PoseStack poseStack, PoseStack lightPoseStack, T animatable, @Nullable AnimationState<T> animationState, @Nullable Object poseCacheKey, MultiBufferSource bufferSource, RenderType renderLayer, ResourceLocation texture, @Nullable ResourceLocation emissiveTexture, float emissiveStrength, @Nullable Set<String> emissiveBones, Vec3 worldOrigin, int packedLight, int packedOverlay, Set<String> includedBones, float red, float green, float blue, float alpha) {
        if (this.rendersWithoutGpuGeo(model, poseStack, animatable, animationState, poseCacheKey, bufferSource, renderLayer, texture, emissiveTexture, emissiveStrength, emissiveBones, packedLight, packedOverlay, includedBones, red, green, blue, alpha)) return;
        if (animationState != null && poseCacheKey != null) {
            ChaosGpuGeoRenderer.render(poseStack, animatable, this.model, animationState, bufferSource, renderLayer, texture, emissiveTexture, model, packedLight, null, includedBones, emissiveTexture != null && emissiveStrength > 0.0f ? emissiveBones : Set.of(), emissiveStrength, poseCacheKey);
        }
    }

    public int[] resolveBoneLightData(T animatable, ChaosGpuGeoMesh mesh, Object bonePoseData, Matrix4f rootTransform, int fallbackLight) {
        if (fallbackLight == LightTexture.FULL_BRIGHT) {
            return ChaosGpuBoneLightSampler.fullBright(mesh.getIndexedBones().size());
        }

        if (animatable.getLevel() == null) return null;

        BlockPos.MutableBlockPos samplePos = new BlockPos.MutableBlockPos();
        return ChaosGpuBoneLightSampler.sampleBlockEntityBoneLights(mesh, bonePoseData, rootTransform, Vec3.atLowerCornerOf(animatable.getBlockPos()), fallbackLight, (worldX, worldY, worldZ) -> {
                    samplePos.set(Mth.floor(worldX), Mth.floor(worldY), Mth.floor(worldZ));
//#if MC >= 26.3
                    //$$ return LevelRenderer.getLightColor(animatable.getLevel(), samplePos);
//#else
                    return LevelRenderer.getLightColor(animatable.getLevel(), animatable.getLevel().getBlockState(samplePos), samplePos);
//#endif
                });
    }

    private enum BerAnimationPreparationPath {
        NONE("none"),
        CPU("cpu"),
        GPU_LIVE("gpu-live");

        private final String logName;

        BerAnimationPreparationPath(String logName) {
            this.logName = logName;
        }

        public String logName() {
            return this.logName;
        }
    }

    private record BerAnimationPreparationDecision(BerAnimationPreparationPath path) {
    }

//#if MC >= 26.3
    //$$ private boolean itemForm;
//$$
    //$$ @SuppressWarnings("unchecked")
    //$$ public final void submitItem(BlockEntity blockEntity, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        //$$ this.animatable = (T) blockEntity;
        //$$ this.itemForm = true;
        //$$ try {
            //$$ this.renderThroughPipeline(0.0f, poseStack, bufferSource, packedLight, packedOverlay);
        //$$ } finally {
            //$$ this.itemForm = false;
        //$$ }
    //$$ }
//$$
    //$$ private void submitItemPass(PoseStack poseStack, MultiBufferSource bufferSource, BakedGeoModel model, RenderType renderLayer, @Nullable ResourceLocation emissiveTexture, float emissiveStrength, @Nullable Set<String> emissiveBones, @Nullable Set<String> includedBones, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        //$$ GeoSubmitRenderer.submitModel(bufferSource, poseStack, renderLayer, model, includedBones, packedLight, packedOverlay, packTint(red, green, blue, alpha));
        //$$ if (emissiveTexture == null || emissiveStrength <= 0.0f) return;
//$$
        //$$ Set<String> glowBones = emissiveBones;
        //$$ if (glowBones == null) {
            //$$ glowBones = includedBones;
        //$$ } else if (includedBones != null) {
            //$$ glowBones = new HashSet<>(glowBones);
            //$$ glowBones.retainAll(includedBones);
        //$$ }
        //$$ if (glowBones != null && glowBones.isEmpty()) return;
//$$
        //$$ int glowTint = packTint(red, green, blue, alpha * Math.min(emissiveStrength, 1.0f));
        //$$ GeoSubmitRenderer.submitModel(bufferSource, poseStack, RenderTypes.entityTranslucentEmissive(emissiveTexture), model, glowBones, LightTexture.FULL_BRIGHT, packedOverlay, glowTint);
    //$$ }
//$$
    //$$ private static int packTint(float red, float green, float blue, float alpha) {
        //$$ return (Math.round(Mth.clamp(red, 0.0f, 1.0f) * 255.0f) << 24)
                //$$ | (Math.round(Mth.clamp(green, 0.0f, 1.0f) * 255.0f) << 16)
                //$$ | (Math.round(Mth.clamp(blue, 0.0f, 1.0f) * 255.0f) << 8)
                //$$ | Math.round(Mth.clamp(alpha, 0.0f, 1.0f) * 255.0f);
    //$$ }
//$$
    //$$ protected final void renderFixedDisplayItem(PoseStack poseStack, MultiBufferSource bufferSource, BlockEntity blockEntity, ItemStack stack, float x, float y, float z, float scale, int packedLight, int packedOverlay) {
        //$$ if (stack.isEmpty()) return;
//$$
        //$$ ItemStackRenderState itemState = new ItemStackRenderState();
        //$$ Minecraft.getInstance().getItemModelResolver().updateForTopItem(itemState, stack, ItemDisplayContext.FIXED, blockEntity.getLevel(), null, 0);
        //$$ poseStack.pushPose();
        //$$ poseStack.translate(x, y, z);
        //$$ poseStack.scale(scale, scale, scale);
        //$$ itemState.submit(poseStack, bufferSource, packedLight, packedOverlay, 0);
        //$$ poseStack.popPose();
    //$$ }
//$$
    //$$ private boolean rendersWithoutGpuGeo(BakedGeoModel model, PoseStack poseStack, T animatable, @Nullable AnimationState<T> animationState, @Nullable Object poseCacheKey, MultiBufferSource bufferSource, RenderType renderLayer, ResourceLocation texture, @Nullable ResourceLocation emissiveTexture, float emissiveStrength, @Nullable Set<String> emissiveBones, int packedLight, int packedOverlay, Set<String> includedBones, float red, float green, float blue, float alpha) {
        //$$ if (!this.itemForm) return false;
        //$$ submitItemPass(poseStack, bufferSource, model, renderLayer, emissiveTexture, emissiveStrength, emissiveBones, includedBones, packedLight, packedOverlay, red, green, blue, alpha);
        //$$ return true;
    //$$ }
//$$
    //$$ @Override
    //$$ public GeoBlockRenderState<T> createRenderState() {
        //$$ return new GeoBlockRenderState<>();
    //$$ }
//$$
    //$$ @Override
    //$$ public void extractRenderState(T blockEntity, GeoBlockRenderState<T> state, float partialTick, Vec3 cameraPosition, @Nullable ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        //$$ BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTick, cameraPosition, breakProgress);
        //$$ state.blockEntity = blockEntity;
        //$$ state.partialTick = partialTick;
    //$$ }
//$$
    //$$ @Override
    //$$ public void submit(GeoBlockRenderState<T> state, PoseStack poseStack, MultiBufferSource bufferSource, CameraRenderState camera) {
        //$$ this.render(state.blockEntity, state.partialTick, poseStack, bufferSource, state.lightCoords, OverlayTexture.NO_OVERLAY);
    //$$ }
//#else
    protected final void renderFixedDisplayItem(PoseStack poseStack, MultiBufferSource bufferSource, BlockEntity blockEntity, ItemStack stack, float x, float y, float z, float scale, int packedLight, int packedOverlay) {
        if (stack.isEmpty()) return;

        ItemRenderer itemRenderer = Minecraft.getInstance().getItemRenderer();
        poseStack.pushPose();
        poseStack.translate(x, y, z);
        poseStack.scale(scale, scale, scale);
        itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED, packedLight, packedOverlay, poseStack, bufferSource, blockEntity.getLevel(), 0);
        poseStack.popPose();
    }

    private boolean rendersWithoutGpuGeo(BakedGeoModel model, PoseStack poseStack, T animatable, @Nullable AnimationState<T> animationState, @Nullable Object poseCacheKey, MultiBufferSource bufferSource, RenderType renderLayer, ResourceLocation texture, @Nullable ResourceLocation emissiveTexture, float emissiveStrength, @Nullable Set<String> emissiveBones, int packedLight, int packedOverlay, Set<String> includedBones, float red, float green, float blue, float alpha) {
        if (animationState == null || poseCacheKey == null || !ChaosGpuRenderRuntime.isShaderPackPipelineActive()) return false;
        ChaosGpuShaderPackRenderer.render(poseStack, animatable, this.model, animationState, texture, emissiveTexture, model, packedLight, null, includedBones, emissiveTexture != null && emissiveStrength > 0.0f ? emissiveBones : Set.of(), emissiveStrength, packedOverlay, renderLayer, emissiveTexture != null && emissiveStrength > 0.0f ? renderLayer : null, ChaosShaderRenderPhase.BLOCK_ENTITIES, poseCacheKey);
        return true;
    }
//#endif
}
