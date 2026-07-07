package dev.elifian.chaoslib.api.renderer;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.animatable.state.GeoRenderStateAccess;
import dev.elifian.chaoslib.animatable.state.GeoRenderStateTracker;
import dev.elifian.chaoslib.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.api.animatable.GeoBoneTrackingAnimatable;
import dev.elifian.chaoslib.api.animation.AnimationState;
import dev.elifian.chaoslib.api.model.GeoModel;
import dev.elifian.chaoslib.api.model.render.GeoRenderColor;
import dev.elifian.chaoslib.api.model.render.GeoRenderPass;
import dev.elifian.chaoslib.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.cache.object.GeoBone;
import dev.elifian.chaoslib.client.animation.GeoBoneTrackingHelper;
import dev.elifian.chaoslib.client.texture.AnimatedTextureSupport;
import dev.elifian.chaoslib.compat.embeddium.ChaosEmbeddiumBlockEntitySettings;
import dev.elifian.chaoslib.compat.embeddium.ChaosEmbeddiumDebugOverlay;
import dev.elifian.chaoslib.compat.embeddium.ChaosEmbeddiumGpuSkinningMode;
import dev.elifian.chaoslib.compat.oculus.OculusCompat;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuAnimationPoseStorage;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuBoneResolveDispatcher;
import dev.elifian.chaoslib.gpu.backend.ChaosGpuRuntimePolicy;
import dev.elifian.chaoslib.gpu.mesh.ChaosGpuGeoMesh;
import dev.elifian.chaoslib.gpu.render.*;
import dev.elifian.chaoslib.model.AnimatedBoneSelection;
import dev.elifian.chaoslib.model.GeoBlockRenderMode;
import dev.elifian.chaoslib.model.baked.StaticGeoRenderMode;
import dev.elifian.chaoslib.renderer.block.GeoBlockFrozenRenderHelper;
import dev.elifian.chaoslib.util.RenderUtils;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.minecraft.world.BlockRenderView;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.*;
import java.util.function.Consumer;

@OnlyIn(Dist.CLIENT)
/**
 * Default block-entity renderer for {@link GeoBlockEntity} implementations backed by a
 * {@link GeoModel}.
 *
 * <p>This renderer coordinates live animation playback, static baked rendering, emissive passes,
 * tracked bone export, and GPU backend selection for block entities implementing
 * {@link GeoBlockEntity}. Extend it when a block entity needs custom transforms or additional
 * render-time hooks on top of the default ChaosLib block pipeline.</p>
 *
 * @param <T> block entity type rendered by this renderer
 */
public class GeoBlockRenderer<T extends BlockEntity & GeoBlockEntity> implements BlockEntityRenderer<T> {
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
    private final GeoBlockFrozenRenderHelper<T> frozenRenderHelper = new GeoBlockFrozenRenderHelper<>();
    private BakedGeoModel currentRenderModel;
    private final Map<BakedGeoModel, Set<String>> autoAnimatedBoneCache = new WeakHashMap<>();
    private final Map<BlockState, Boolean> visibleBlockRenderTypeCache = new WeakHashMap<>();
    private Boolean staticResourceFallback;
    private BlockState lastInvisibleRenderTypeState;
    private boolean lastInvisibleRenderTypeValue;
    private Double cachedExtendedRenderDistance;

    /**
     * Creates a renderer backed by the supplied geo model.
     */
    public GeoBlockRenderer(GeoModel<T> model) {
        this.model = model;
    }

    /**
     * Returns the geo model used by this renderer.
     */
    public GeoModel<T> getGeoModel() {
        return this.model;
    }

    /**
     * Returns the stable render-instance id used for animation caching.
     */
    public long getInstanceId(T animatable) {
        long identity = (long) System.identityHashCode(animatable) & 0xFFFFFFFFL;
        return (identity << 32) ^ animatable.getPos().hashCode();
    }

    /**
     * Returns a reusable {@link AnimationState} for the current block entity render, avoiding a fresh
     * allocation per visible block entity each frame. Safe because block-entity rendering runs on the
     * render thread one entity at a time and the live and frozen render paths never nest, and the state is
     * only read transiently during the render call.
     */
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

    /**
     * Resolves the primary texture used for rendering the given block entity.
     */
    public Identifier getTextureLocation(T animatable) {
        return this.model.getResourceSet().getTextureResource(animatable);
    }

    /**
     * Resolves the render layer used for the primary pass of the given block entity.
     */
    protected RenderLayer getRenderType(T animatable, Identifier texture) {
        return OculusCompat.wrapBlockEntityRenderLayer(this.model.getRenderPolicy().getRenderType(animatable, texture));
    }

    /**
     * Returns whether the block entity dispatcher can skip this instance before any BER culling or
     * render work. Used by ChaosLib's dispatcher mixin for fully static block entities.
     */
    @SuppressWarnings("unchecked")
    public final boolean shouldSkipBlockEntityDispatch(BlockEntity blockEntity) {
        try {
            return isStaticOnly((T) blockEntity);
        } catch (ClassCastException exception) {
            return false;
        }
    }

    /**
     * Returns whether ChaosLib should dispatch this renderer directly instead of letting Minecraft's
     * block entity dispatcher call it. Override only for renderers that depend on a third-party BER
     * wrapper and must stay on the vanilla path.
     */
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

    /**
     * Returns whether the given block entity should still be rendered from the supplied camera
     * position.
     */
    @Override
    public boolean isInRenderDistance(T animatable, Vec3d cameraPos) {
        if (isStaticOnly(animatable)) {
            validateStaticOnlyConfiguration(animatable);
            return false;
        }

        double centerX = animatable.getPos().getX() + 0.5d;
        double centerY = animatable.getPos().getY() + 0.5d;
        double centerZ = animatable.getPos().getZ() + 0.5d;
        double dx = centerX - cameraPos.x;
        double dy = centerY - cameraPos.y;
        double dz = centerZ - cameraPos.z;
        double distanceSquared = dx * dx + dy * dy + dz * dz;

        if (updateModelDataOnlyState(animatable, distanceSquared)) {
            return false;
        }

        if (!shouldRunRenderer(animatable)) {
            return false;
        }

        double renderDistance = resolveRenderDistance(animatable);
        return distanceSquared < renderDistance * renderDistance;
    }

    /**
     * Renders the given block entity through ChaosLib's live/static rendering pipeline.
     */
    @Override
    public void render(T animatable, float partialTick, MatrixStack poseStack, VertexConsumerProvider bufferSource, int packedLight, int packedOverlay) {
        if (animatable == null) {
            throw new IllegalStateException("GeoBlockRenderer requires BlockEntity instances to implement GeoBlockEntity");
        }

        validateVisibleBlockRenderType(animatable);
        if (isStaticOnly(animatable)) {
            validateStaticOnlyConfiguration(animatable);
            return;
        }

        if (shouldSkipEnclosedRender(animatable)) {
            return;
        }

        if (shouldSkipForeignContextGpuRender(animatable)) {
            return;
        }

        this.animatable = animatable;
        this.renderThroughPipeline(partialTick, poseStack, bufferSource, packedLight, packedOverlay);
        this.dynamicRenderBones = null;
        this.emissiveRenderBones = null;
        this.currentRenderModel = null;
        this.animatable = null;
    }

    public void renderThroughPipeline(float partialTick, MatrixStack poseStack, VertexConsumerProvider bufferSource, int packedLight, int packedOverlay) {
        int renderLight = resolveRenderLight(animatable, packedLight);
        boolean shouldRenderLiveModel = shouldRenderLiveModel(animatable);
        if (shouldRenderLiveModel) {
            if (this.frozenRenderHelper.shouldRenderFrozen(this, animatable)) {
                if (!this.frozenRenderHelper.renderFrozen(this, poseStack, animatable, bufferSource, partialTick, renderLight, packedOverlay)) {
                    defaultRender(poseStack, animatable, bufferSource, partialTick, renderLight, packedOverlay);
                    renderAdditions(poseStack, animatable, bufferSource, partialTick, renderLight, packedOverlay, false);
                }
            } else {
                this.frozenRenderHelper.onReturnToLive(animatable);
                defaultRender(poseStack, animatable, bufferSource, partialTick, renderLight, packedOverlay);
                renderAdditions(poseStack, animatable, bufferSource, partialTick, renderLight, packedOverlay, false);
            }
        } else {
            this.frozenRenderHelper.clear(animatable);
            if (hasStaticAdditionsToRender(animatable)) {
                renderStaticAdditionsOnly(poseStack, animatable, bufferSource, partialTick, renderLight, packedOverlay);
            }
        }

        this.dynamicRenderBones = null;
        this.emissiveRenderBones = null;
        this.currentRenderModel = null;
        this.animatable = null;
    }

    /**
     * Returns whether rendering should be skipped because the block entity is fully enclosed.
     */
    protected boolean shouldSkipEnclosedRender(T animatable) {
        if (!this.model.useEnclosedVisibilityCulling()) {
            return false;
        }

        if (MinecraftClient.getInstance().player != null && MinecraftClient.getInstance().player.isSpectator()) {
            return false;
        }

        if (animatable.getWorld() == null) {
            return false;
        }

        BlockState state = animatable.getCachedState();
        BlockPos pos = animatable.getPos();
        GeoRenderStateAccess access = (GeoRenderStateAccess) animatable;
        BlockPos cachedPos = access.getGeoEnclosedCullPos();
        if (access.getGeoEnclosedCullState() == state
                && cachedPos != null
                && cachedPos.equals(pos)) {
            return access.getGeoEnclosedCullValue();
        }

        boolean enclosed = isFullyEnclosed(animatable.getWorld(), animatable.getRenderBoundingBox());
        access.setGeoEnclosedCullPos(pos.toImmutable());
        access.setGeoEnclosedCullState(state);
        access.setGeoEnclosedCullValue(enclosed);
        return enclosed;
    }

    /**
     * Whether the animated GPU pass must be skipped because we are rendering outside ChaosLib's own
     * world render pass.
     *
     * <p>The block-entity pass issues an immediate, raw-GL draw with a custom shader and its own GL
     * state. That is only safe inside the world render, where ChaosLib controls the surrounding draws.
     * When a foreign immediate-mode context renders the BER instead - GuideME's in-world guidebook
     * scene, or any GUI block preview - the leftover GL state corrupts that context's own buffer flush;
     * AMD/ATI drivers then NULL-deref in {@code glDrawElements} ({@code atio6axx.dll}) while other
     * vendors tolerate it. A foreign context is detected by the block entity's level differing from the
     * client level (GuideME builds its scene in a separate {@code GuidebookLevel}).</p>
     *
     * <p>Gated by the same {@link ChaosGpuRuntimePolicy#shouldUseAmdSafeBackend() AMD safety policy} as
     * the rest of the GPU backend, so only affected adapters change behavior ({@code FORCE_DEFAULT}
     * and non-AMD GPUs keep the animated render everywhere). When skipped, the block's static model
     * still renders normally through the block dispatcher, so the block stays visible - just without
     * the animated overlay - instead of crashing.</p>
     */
    private boolean shouldSkipForeignContextGpuRender(T animatable) {
        if (!ChaosGpuRuntimePolicy.shouldUseAmdSafeBackend()) {
            return false;
        }
        net.minecraft.world.World world = animatable.getWorld();
        return world != null && world != MinecraftClient.getInstance().world;
    }

    private boolean isFullyEnclosed(BlockRenderView world, Box box) {
        int minX = MathHelper.floor(box.minX + ANIMATION_EPSILON);
        int minY = MathHelper.floor(box.minY + ANIMATION_EPSILON);
        int minZ = MathHelper.floor(box.minZ + ANIMATION_EPSILON);
        int maxX = MathHelper.floor(box.maxX - ANIMATION_EPSILON);
        int maxY = MathHelper.floor(box.maxY - ANIMATION_EPSILON);
        int maxZ = MathHelper.floor(box.maxZ - ANIMATION_EPSILON);

        int sizeX = maxX - minX + 1;
        int sizeY = maxY - minY + 1;
        int sizeZ = maxZ - minZ + 1;
        if (sizeX <= 0 || sizeY <= 0 || sizeZ <= 0) {
            return false;
        }

        int shellBlocks = 2 * (sizeX * sizeY + sizeX * sizeZ + sizeY * sizeZ);
        if (shellBlocks > MAX_ENCLOSED_CULL_SHELL_BLOCKS) {
            return false;
        }

        BlockPos.Mutable mutablePos = new BlockPos.Mutable();
        return isFaceClosed(world, mutablePos, minX - 1, minY, maxY, minZ, maxZ, AxisPlane.YZ)
                && isFaceClosed(world, mutablePos, maxX + 1, minY, maxY, minZ, maxZ, AxisPlane.YZ)
                && isFaceClosed(world, mutablePos, minY - 1, minX, maxX, minZ, maxZ, AxisPlane.XZ)
                && isFaceClosed(world, mutablePos, maxY + 1, minX, maxX, minZ, maxZ, AxisPlane.XZ)
                && isFaceClosed(world, mutablePos, minZ - 1, minX, maxX, minY, maxY, AxisPlane.XY)
                && isFaceClosed(world, mutablePos, maxZ + 1, minX, maxX, minY, maxY, AxisPlane.XY);
    }

    private boolean isFaceClosed(BlockRenderView world, BlockPos.Mutable mutablePos, int fixed, int minA, int maxA, int minB, int maxB, AxisPlane plane) {
        for (int a = minA; a <= maxA; a++) {
            for (int b = minB; b <= maxB; b++) {
                switch (plane) {
                    case XY -> mutablePos.set(a, b, fixed);
                    case XZ -> mutablePos.set(a, fixed, b);
                    case YZ -> mutablePos.set(fixed, a, b);
                }

                if (!world.getBlockState(mutablePos).isOpaqueFullCube(world, mutablePos)) {
                    return false;
                }
            }
        }

        return true;
    }

    /**
     * Performs the default live render path for the given block entity.
     */
    protected void defaultRender(MatrixStack poseStack, T animatable, VertexConsumerProvider bufferSource, float partialTick, int packedLight, int packedOverlay) {
        poseStack.push();
        BakedGeoModel bakedModel = this.model.getBakedModel(this.model.getResourceSet().getModelResource(animatable));
        this.currentRenderModel = bakedModel;
        Identifier texture = getTextureLocation(animatable);

        preRender(poseStack, animatable, bakedModel, bufferSource, null, false, partialTick, packedLight, packedOverlay, 1.0f, 1.0f, 1.0f, 1.0f);
        actuallyRender(poseStack, animatable, bakedModel, null, bufferSource, null, false, partialTick, packedLight, packedOverlay, 1.0f, 1.0f, 1.0f, 1.0f, texture);
        postRender(poseStack, animatable, bakedModel, bufferSource, null, false, partialTick, packedLight, packedOverlay, 1.0f, 1.0f, 1.0f, 1.0f);
        poseStack.pop();
    }

    /**
     * Renders custom additions that should appear only while the frozen render path is active.
     */
    protected void renderFrozenAdditions(MatrixStack poseStack, T animatable, VertexConsumerProvider bufferSource, float partialTick, int packedLight, int packedOverlay) {
    }

    /**
     * Renders custom additions associated with the current model data state.
     */
    protected void renderModelDataAdditions(MatrixStack poseStack, T animatable, VertexConsumerProvider bufferSource, float partialTick, int packedLight, int packedOverlay, boolean frozen) {
        if (frozen) {
            renderFrozenAdditions(poseStack, animatable, bufferSource, partialTick, packedLight, packedOverlay);
        }
    }

    /**
     * Returns whether this renderer exposes additions beyond the geo model mesh itself.
     */
    protected boolean hasStaticAdditionsToRender(T animatable) {
        return true;
    }

    /**
     * Renders only the custom additions path when the main model is handled statically elsewhere.
     */
    protected void renderStaticAdditionsOnly(MatrixStack poseStack, T animatable, VertexConsumerProvider bufferSource, float partialTick, int packedLight, int packedOverlay) {
        this.currentRenderModel = this.model.getBakedModel(this.model.getModelResource(animatable));
        renderAdditions(poseStack, animatable, bufferSource, partialTick, packedLight, packedOverlay, false);
    }

    /**
     * Renders a fixed-display item at the current block-entity location.
     */
    protected final void renderFixedDisplayItem(MatrixStack poseStack, VertexConsumerProvider bufferSource, BlockEntity blockEntity, ItemStack stack, float x, float y, float z, float scale, int packedLight, int packedOverlay) {
        if (stack.isEmpty()) {
            return;
        }

        ItemRenderer itemRenderer = MinecraftClient.getInstance().getItemRenderer();
        poseStack.push();
        poseStack.translate(x, y, z);
        poseStack.scale(scale, scale, scale);
        itemRenderer.renderItem(stack, ModelTransformationMode.FIXED, packedLight, packedOverlay, poseStack, bufferSource, blockEntity.getWorld(), 0);
        poseStack.pop();
    }

    /**
     * Invokes a renderer callback with the transform of the named bone applied.
     */
    protected final void renderForBone(MatrixStack poseStack, String boneName, Consumer<GeoBone> renderer) {
        if (renderer == null) {
            return;
        }

        getCurrentRenderBone(boneName).ifPresent(bone -> {
            poseStack.push();
            applyBoneTransform(poseStack, bone);
            renderer.accept(bone);
            poseStack.pop();
        });
    }

    /**
     * Returns the currently active render bone with the given name.
     */
    protected final Optional<GeoBone> getCurrentRenderBone(String boneName) {
        if (boneName == null || this.currentRenderModel == null) {
            return Optional.empty();
        }

        return this.currentRenderModel.getBone(boneName);
    }

    private void renderAdditions(MatrixStack poseStack, T animatable, VertexConsumerProvider bufferSource, float partialTick, int packedLight, int packedOverlay, boolean frozen) {
        poseStack.push();
        applyBlockEntityRenderTransform(poseStack, animatable);
        renderModelDataAdditions(poseStack, animatable, bufferSource, partialTick, packedLight, packedOverlay, frozen);
        poseStack.pop();
    }

    private void applyBoneTransform(MatrixStack poseStack, GeoBone bone) {
        if (bone.getParent() != null) {
            applyBoneTransform(poseStack, bone.getParent());
        }

        RenderUtils.prepMatrixForBone(poseStack, bone);
    }

    private Set<String> resolveDynamicBones(BakedGeoModel model, AnimatedBoneSelection selection) {
        if (this.model.getStaticRenderModeSelector().select(this.animatable.getCachedState()) == StaticGeoRenderMode.NONE) {
            return null;
        }

        if (selection.isNone()) {
            return Set.of();
        }

        if (selection.isAuto()) {
            Set<String> autoBones = autoDetectAnimatedBones(model);
            return autoBones.isEmpty() ? Set.of() : autoBones;
        }

        Set<String> resolved = selection.resolve(model);
        if (!resolved.isEmpty() || selection.isAll()) {
            return resolved.isEmpty() ? null : resolved;
        }

        return Set.of();
    }

    public Set<String> resolveDynamicRenderBones(T animatable, BakedGeoModel model) {
        this.animatable = animatable;
        try {
            return resolveDynamicBones(model, this.model.getLiveRenderBones(animatable));
        } finally {
            this.animatable = null;
        }
    }

    public Set<String> resolveFrozenLiveRenderBones(T animatable, BakedGeoModel model) {
        this.animatable = animatable;
        try {
            return resolveDynamicBones(model, this.model.getFrozenRenderBones(animatable));
        } finally {
            this.animatable = null;
        }
    }

    public Set<String> resolveFrozenEmissiveBones(T animatable, BakedGeoModel model, Set<String> dynamicBones) {
        return this.model.getResolvedEmissiveBones(animatable, model, dynamicBones);
    }

    private Set<String> autoDetectAnimatedBones(BakedGeoModel model) {
        Set<String> cached = this.autoAnimatedBoneCache.get(model);
        if (cached != null) {
            return cached;
        }

        Set<String> result = new HashSet<>();
        for (GeoBone bone : model.orderedBones()) {
            if (isBoneAnimated(bone)) {
                result.add(bone.getName());
            }
        }

        Set<String> resolved = result.isEmpty() ? Set.of() : Set.copyOf(result);
        this.autoAnimatedBoneCache.put(model, resolved);
        return resolved;
    }

    private boolean isBoneAnimated(GeoBone bone) {
        return differs(bone.getPosX(), 0.0f)
                || differs(bone.getPosY(), 0.0f)
                || differs(bone.getPosZ(), 0.0f)
                || differs(bone.getScaleX(), 1.0f)
                || differs(bone.getScaleY(), 1.0f)
                || differs(bone.getScaleZ(), 1.0f)
                || differs(bone.getPivotX(), bone.getInitialPivotX())
                || differs(bone.getPivotY(), bone.getInitialPivotY())
                || differs(bone.getPivotZ(), bone.getInitialPivotZ())
                || differs(bone.getRotX(), bone.getInitialRotX())
                || differs(bone.getRotY(), bone.getInitialRotY())
                || differs(bone.getRotZ(), bone.getInitialRotZ())
                || bone.isHidden()
                || bone.isHidingChildren();
    }

    private boolean differs(float a, float b) {
        return Math.abs(a - b) > ANIMATION_EPSILON;
    }

    /**
     * Hook invoked before the main recursive geo render starts.
     */
    public void preRender(MatrixStack poseStack, T animatable, BakedGeoModel model, VertexConsumerProvider bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        this.blockRenderTranslations.set(poseStack.peek().getPositionMatrix());
    }

    /**
     * Hook invoked after the main recursive geo render completes.
     */
    public void postRender(MatrixStack poseStack, T animatable, BakedGeoModel model, VertexConsumerProvider bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
    }

    /**
     * Renders the baked model using the animatable's default texture.
     */
    public void actuallyRender(MatrixStack poseStack, T animatable, BakedGeoModel model, RenderLayer renderType, VertexConsumerProvider bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        actuallyRender(poseStack, animatable, model, renderType, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha, getTextureLocation(animatable));
    }

    /**
     * Renders the baked model using the supplied texture resource.
     */
    public void actuallyRender(MatrixStack poseStack, T animatable, BakedGeoModel model, RenderLayer renderType, VertexConsumerProvider bufferSource, VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, float red, float green, float blue, float alpha, Identifier texture) {
        Object poseCacheKey = animatable.getPoseKey();
        AnimationState<T> animationState = acquireAnimationState(animatable, partialTick);
        if (!isReRender) {
            applyBlockEntityRenderTransform(poseStack, animatable);
            BerAnimationPreparationDecision decision = determineBerAnimationPreparation(animatable, model);
            if (decision.path() == BerAnimationPreparationPath.GPU_LIVE) {
                this.model.prepareLiveRenderAnimations(animatable, getInstanceId(animatable), animationState);
            } else if (decision.path() == BerAnimationPreparationPath.CPU) {
                this.model.prepareCpuRenderAnimations(animatable, getInstanceId(animatable), animationState);
                this.frozenRenderHelper.applyThawTransitionIfActive(this, animatable, partialTick);
            }
        }

        this.modelRenderTranslations.set(poseStack.peek().getPositionMatrix());
        AnimatedBoneSelection dynamicSelection = this.model.getLiveRenderBones(animatable);
        this.dynamicRenderBones = resolveDynamicBones(model, dynamicSelection);
        if (this.dynamicRenderBones != null) {
            Set<String> splitBones = this.model.getDynamicStaticSplitBones(model);
            this.dynamicRenderBones = mergeDynamicBones(this.dynamicRenderBones, splitBones);
        }
        MatrixStack lightPoseStack = createBlockLightPoseStack(animatable);
        Vec3d worldOrigin = Vec3d.of(animatable.getPos());
        if (this.model.usesCustomRenderPasses()) {
            renderCustomPasses(poseStack, lightPoseStack, worldOrigin, animatable, model, animationState, poseCacheKey, bufferSource, packedLight, packedOverlay, partialTick, red, green, blue, alpha);
            captureTrackedBonePositions(poseStack, animatable, model, null, null);
            return;
        }
        Identifier emissiveTexture = resolveEmissiveTexture(animatable);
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
        Identifier renderTexture = AnimatedTextureSupport.resolveRenderTexture(texture);
        if (renderType == null) {
            renderType = getRenderType(animatable, renderTexture);
        }
        Matrix4f previousTextureMatrix = AnimatedTextureSupport.pushTextureMatrix(renderTexture);
        try {
            renderWorldLitPass(
                    model,
                    poseStack,
                    lightPoseStack,
                    animatable,
                    animationState,
                    poseCacheKey,
                    bufferSource,
                    renderType,
                    renderTexture,
                    null,
                    0.0f,
                    animatable.getWorld(),
                    worldOrigin,
                    packedLight,
                    packedOverlay,
                    dynamicSelection.isAll() ? null : this.dynamicRenderBones,
                    red,
                    green,
                    blue,
                    alpha
            );
        } finally {
            AnimatedTextureSupport.popTextureMatrix(previousTextureMatrix);
        }
        if (emissiveTexture != null && emissiveBones != null && !emissiveBones.isEmpty()) {
            Identifier renderEmissiveTexture = AnimatedTextureSupport.resolveRenderTexture(emissiveTexture);
            RenderLayer emissiveRenderType = OculusCompat.wrapBlockEntityRenderLayer(this.model.getEmissiveRenderType(animatable, renderEmissiveTexture));
            previousTextureMatrix = AnimatedTextureSupport.pushTextureMatrix(renderEmissiveTexture);
            try {
                renderWorldLitPass(
                        model,
                        poseStack,
                        lightPoseStack,
                        animatable,
                        animationState,
                        poseCacheKey,
                        bufferSource,
                        emissiveRenderType,
                        renderEmissiveTexture,
                        null,
                        0.0f,
                        animatable.getWorld(),
                        worldOrigin,
                        LightmapTextureManager.MAX_LIGHT_COORDINATE,
                        packedOverlay,
                        emissiveBones,
                        emissiveStrength,
                        emissiveStrength,
                        emissiveStrength,
                        alpha
                );
            } finally {
                AnimatedTextureSupport.popTextureMatrix(previousTextureMatrix);
            }
        }

        captureTrackedBonePositions(poseStack, animatable, model, null, null);
    }

    public void renderFrozenLiveBones(MatrixStack poseStack, T animatable, VertexConsumerProvider bufferSource, float partialTick, int packedLight, int packedOverlay, Set<String> liveBones) {
        if (liveBones == null || liveBones.isEmpty()) {
            return;
        }

        T previousAnimatable = this.animatable;
        Set<String> previousDynamicRenderBones = this.dynamicRenderBones;
        Set<String> previousEmissiveRenderBones = this.emissiveRenderBones;
        BakedGeoModel previousRenderModel = this.currentRenderModel;
        try {
            this.animatable = animatable;
            poseStack.push();
            try {
                BakedGeoModel bakedModel = this.model.getBakedModel(this.model.getModelResource(animatable));
                this.currentRenderModel = bakedModel;
                Identifier texture = getTextureLocation(animatable);
                Object poseCacheKey = animatable.getPoseKey();

                applyBlockEntityRenderTransform(poseStack, animatable);
                AnimationState<T> animationState = acquireAnimationState(animatable, partialTick);
                BerAnimationPreparationDecision decision = determineBerAnimationPreparation(animatable, bakedModel);
                if (decision.path() == BerAnimationPreparationPath.GPU_LIVE) {
                    this.model.prepareLiveRenderAnimations(animatable, getInstanceId(animatable), animationState);
                } else if (decision.path() == BerAnimationPreparationPath.CPU) {
                    this.model.prepareCpuRenderAnimations(animatable, getInstanceId(animatable), animationState);
                }
                this.modelRenderTranslations.set(poseStack.peek().getPositionMatrix());

                Set<String> splitBones = this.model.getDynamicStaticSplitBones(bakedModel);
                this.dynamicRenderBones = mergeDynamicBones(liveBones, splitBones);
                this.emissiveRenderBones = null;

                if (this.model.usesCustomRenderPasses()) {
                    MatrixStack lightPoseStack = createBlockLightPoseStack(animatable);
                    Vec3d worldOrigin = Vec3d.of(animatable.getPos());
                    renderCustomPasses(
                            poseStack,
                            lightPoseStack,
                            worldOrigin,
                            animatable,
                            bakedModel,
                            animationState,
                            poseCacheKey,
                            bufferSource,
                            packedLight,
                            packedOverlay,
                            partialTick,
                            1.0f,
                            1.0f,
                            1.0f,
                            1.0f
                    );
                    captureTrackedBonePositions(poseStack, animatable, bakedModel, null, null);
                    return;
                }

                Identifier emissiveTexture = resolveEmissiveTexture(animatable);
                Set<String> emissiveBones = emissiveTexture == null
                        ? Set.of()
                        : resolveFrozenEmissiveBones(animatable, bakedModel, this.dynamicRenderBones);
                this.emissiveRenderBones = emissiveBones;
                float emissiveStrength = this.model.getBlockEntityEmissiveStrength(animatable);
                RenderLayer renderType = getRenderType(animatable, texture);
                RenderLayer emissiveRenderType = emissiveTexture == null || emissiveBones.isEmpty()
                        ? null
                        : OculusCompat.wrapBlockEntityRenderLayer(this.model.getEmissiveRenderType(animatable, emissiveTexture));
                boolean rendered;
                if (ChaosGpuRenderRuntime.isShaderPackPipelineActive()) {
                    rendered = ChaosGpuShaderPackRenderer.render(
                            poseStack,
                            animatable,
                            this.model,
                            animationState,
                            texture,
                            emissiveTexture,
                            bakedModel,
                            packedLight,
                            null,
                            this.dynamicRenderBones,
                            emissiveBones,
                            emissiveStrength,
                            packedOverlay,
                            renderType,
                            emissiveRenderType,
                            ChaosShaderRenderPhase.BLOCK_ENTITIES,
                            poseCacheKey
                    );
                    if (!rendered) {
                        return;
                    }
                } else {
                    rendered = ChaosGpuGeoRenderer.render(
                            poseStack,
                            animatable,
                            this.model,
                            animationState,
                            bufferSource,
                            renderType,
                            texture,
                            emissiveTexture,
                            bakedModel,
                            packedLight,
                            null,
                            this.dynamicRenderBones,
                            emissiveBones,
                            emissiveStrength,
                            poseCacheKey
                    );
                }
                if (!rendered) {
                    MatrixStack lightPoseStack = createBlockLightPoseStack(animatable);
                    Vec3d worldOrigin = Vec3d.of(animatable.getPos());
                    renderWorldLitPass(
                            bakedModel,
                            poseStack,
                            lightPoseStack,
                            animatable,
                            animationState,
                            poseCacheKey,
                            bufferSource,
                            renderType,
                            texture,
                            null,
                            0.0f,
                            animatable.getWorld(),
                            worldOrigin,
                            packedLight,
                            packedOverlay,
                            this.dynamicRenderBones,
                            1.0f,
                            1.0f,
                            1.0f,
                            1.0f
                    );
                    if (emissiveTexture != null && !emissiveBones.isEmpty()) {
                        RenderLayer fallbackEmissiveRenderType = emissiveRenderType != null
                                ? emissiveRenderType
                                : OculusCompat.wrapBlockEntityRenderLayer(this.model.getEmissiveRenderType(animatable, emissiveTexture));
                        renderWorldLitPass(
                                bakedModel,
                                poseStack,
                                lightPoseStack,
                                animatable,
                                animationState,
                                poseCacheKey,
                                bufferSource,
                                fallbackEmissiveRenderType,
                                emissiveTexture,
                                null,
                                0.0f,
                                animatable.getWorld(),
                                worldOrigin,
                                LightmapTextureManager.MAX_LIGHT_COORDINATE,
                                packedOverlay,
                                emissiveBones,
                                emissiveStrength,
                                emissiveStrength,
                                emissiveStrength,
                                1.0f
                        );
                    }
                }
                captureTrackedBonePositions(poseStack, animatable, bakedModel, null, null);
            } finally {
                poseStack.pop();
            }
        } finally {
            this.currentRenderModel = previousRenderModel;
            this.emissiveRenderBones = previousEmissiveRenderBones;
            this.dynamicRenderBones = previousDynamicRenderBones;
            this.animatable = previousAnimatable;
        }
    }

    private void captureTrackedBonePositions(MatrixStack poseStack, T animatable, BakedGeoModel model, ChaosGpuGeoMesh mesh, Object poseToken) {
        if (!(animatable instanceof GeoBoneTrackingAnimatable trackedAnimatable)) {
            return;
        }

        if (trackedAnimatable.getTrackedBones().isEmpty()) {
            return;
        }

        float[] resolvedMatrices = trackedAnimatable.requiresGpuBoneTrackingReadback() && mesh != null && poseToken != null
                ? ChaosGpuBoneResolveDispatcher.resolveAndRead(mesh, poseToken)
                : null;
        if (resolvedMatrices != null) {
            GeoBoneTrackingHelper.updateTrackedBonePoses(
                    trackedAnimatable,
                    mesh.getIndexedBones(),
                    resolvedMatrices,
                    poseStack.peek().getPositionMatrix(),
                    Vec3d.of(animatable.getPos())
            );
            return;
        }

        if (!(poseToken instanceof ChaosGpuAnimationPoseStorage.LocalPoseHandle)) {
            GeoBoneTrackingHelper.captureTrackedBoneMatrices(
                    model.topLevelBones(),
                    trackedAnimatable.getTrackedBones(),
                    poseStack.peek().getPositionMatrix(),
                    Vec3d.of(animatable.getPos())
            );
            GeoBoneTrackingHelper.updateTrackedBonePoses(trackedAnimatable, this.model::getBone);
        }
    }

    /**
     * Resolves the emissive texture resource for the given block entity, or {@code null} if
     * emissive rendering is disabled or the texture is missing.
     */
    public Identifier resolveEmissiveTexture(T animatable) {
        if (!this.model.shouldRenderEmissive(animatable)) {
            return null;
        }

        Identifier emissiveTexture = this.model.getEmissiveTextureResource(animatable);
        return emissiveTexture != null && this.model.hasClientResource(emissiveTexture) ? emissiveTexture : null;
    }

    private Set<String> resolveEmissiveBones(BakedGeoModel model, T animatable) {
        return this.model.getResolvedEmissiveBones(animatable, model, this.dynamicRenderBones);
    }

    private Set<String> mergeDynamicBones(Set<String> dynamicBones, Set<String> splitBones) {
        if (splitBones.isEmpty()) {
            return dynamicBones;
        }

        if (dynamicBones.isEmpty()) {
            return splitBones;
        }

        if (dynamicBones.containsAll(splitBones)) {
            return dynamicBones;
        }

        if (splitBones.containsAll(dynamicBones)) {
            return splitBones;
        }

        HashSet<String> combined = new HashSet<>(dynamicBones);
        combined.addAll(splitBones);
        return Set.copyOf(combined);
    }

    /**
     * Applies block-facing rotation to the matrix stack before rendering.
     */
    public void rotateBlock(Direction facing, MatrixStack poseStack) {
        switch (facing) {
            case SOUTH -> poseStack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0f));
            case WEST -> poseStack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90.0f));
            case NORTH -> poseStack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(0.0f));
            case EAST -> poseStack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(270.0f));
            case UP -> poseStack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90.0f));
            case DOWN -> poseStack.multiply(RotationAxis.NEGATIVE_X.rotationDegrees(90.0f));
        }
    }

    protected final void applyBlockEntityRenderTransform(MatrixStack poseStack, T animatable) {
        poseStack.translate(0.5d, 0.0d, 0.5d);
        rotateBlock(getFacing(animatable), poseStack);
        poseStack.multiplyPositionMatrix(this.model.getBlockEntityRootTransform(animatable));
    }

    private enum AxisPlane {
        XY,
        XZ,
        YZ
    }

    private record LivePassBatchKey(RenderLayer renderLayer, Identifier texture, @Nullable Identifier emissiveTexture,
                                    int packedLight, int color, float emissiveStrength) {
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

            if (!includedBones.isEmpty()) {
                this.includedBones.addAll(includedBones);
            }
        }

        private Set<String> includedBones() {
            return this.includedBones;
        }
    }

    /**
     * Resolves the facing used for block rotation, with per-state caching.
     */
    public Direction getFacing(T block) {
        GeoRenderStateAccess access = (GeoRenderStateAccess) block;
        BlockState state = block.getCachedState();
        if (access.getGeoCachedFacingState() == state) {
            return (Direction) access.getGeoCachedFacingValue();
        }

        Direction facing = resolveFacing(state);
        access.setGeoCachedFacingState(state);
        access.setGeoCachedFacingValue(facing);
        return facing;
    }

    private static Direction resolveFacing(BlockState blockState) {
        if (blockState.contains(HorizontalFacingBlock.FACING)) {
            return blockState.get(HorizontalFacingBlock.FACING);
        }

        if (blockState.contains(Properties.FACING)) {
            return blockState.get(Properties.FACING);
        }

        return Direction.NORTH;
    }

    /**
     * Resolves packed light across the render bounding box of the block entity.
     */
    protected int resolveRenderLight(T animatable, int fallbackLight) {
        return fallbackLight;
    }

    private boolean updateModelDataOnlyState(T animatable, double distanceSquared) {
        if (!hasStaticModelFallback()) {
            return false;
        }

        BlockEntity blockEntity = animatable;
        if (blockEntity.getWorld() == null || !blockEntity.getWorld().isClient()) {
            return false;
        }

        GeoRenderStateAccess state = (GeoRenderStateAccess) blockEntity;
        boolean previous = state.isGeoModelDataOnly();
        boolean current = shouldUseModelDataOnly(animatable, distanceSquared);
        if (previous != current) {
            state.setGeoModelDataOnly(current);
            state.setGeoShouldRenderLastFrameId(0);
            GeoRenderStateTracker.refreshClientStaticState(blockEntity);
        }
        return current;
    }

    private boolean shouldUseModelDataOnly(T animatable, double distanceSquared) {
        if (ChaosEmbeddiumBlockEntitySettings.shouldKeepFrozenLiveBonesOnBer(this.model, animatable)) {
            return false;
        }

        double transitionDistance = ChaosEmbeddiumBlockEntitySettings.resolveModelDataTransitionDistance(animatable, animatable.getStaticHandoffDistance());
        if (transitionDistance <= 0.0d) {
            return false;
        }

        return distanceSquared > transitionDistance * transitionDistance;
    }

    private boolean hasStaticModelFallback() {
        try {
            if (this.animatable != null && isInvisibleBlockRenderType(this.animatable)) {
                return false;
            }

            Boolean cached = this.staticResourceFallback;
            if (cached != null) {
                return cached;
            }

            boolean resolved = this.model.getStaticModelId() != null
                    && this.model.getStaticGeoModelResource() != null
                    && this.model.getStaticTextureResource() != null;
            this.staticResourceFallback = resolved;
            return resolved;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    private boolean isStaticOnly(T animatable) {
        return this.model.getBlockRenderMode(animatable) == GeoBlockRenderMode.STATIC_ONLY;
    }

    private void validateStaticOnlyConfiguration(T animatable) {
        if (animatable.getCachedState().getRenderType() != BlockRenderType.MODEL) {
            throw new IllegalStateException(
                    "GeoBlockRenderMode.STATIC_ONLY requires BlockRenderType.MODEL: " +
                            animatable.getClass().getName()
            );
        }

        if (!hasStaticModelFallback()) {
            throw new IllegalStateException(
                    "GeoBlockRenderMode.STATIC_ONLY requires static model, geo model, and texture resources: " +
                            animatable.getClass().getName()
            );
        }
    }

    private double resolveRenderDistance(T animatable) {
        double renderDistance = this.getRenderDistance();
        double frozenRenderRadius = this.model.getFrozenBlockEntityRenderRadius();
        boolean hasStaticAdditions = hasStaticAdditionsToRender(animatable);
        if (frozenRenderRadius <= 0.0d && !hasStaticAdditions) {
            return renderDistance;
        }

        Double cached = this.cachedExtendedRenderDistance;
        if (cached != null) {
            return cached;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) {
            return renderDistance;
        }

        double worldVisibilityRadius = client.options.getViewDistance().getValue() * 16.0d;
        double configuredFrozenVisibility = this.model.getFrozenBlockEntityVisibilityRadius();
        double frozenVisibilityRadius = Double.isFinite(configuredFrozenVisibility)
                ? Math.min(configuredFrozenVisibility, worldVisibilityRadius)
                : worldVisibilityRadius;
        double resolved = Math.max(renderDistance, frozenVisibilityRadius);
        this.cachedExtendedRenderDistance = resolved;
        return resolved;
    }

    private boolean shouldRunRenderer(T animatable) {
        return !hasStaticModelFallback() || animatable.shouldRunBlockEntityRenderer();
    }

    private boolean shouldRenderLiveModel(T animatable) {
        return !hasStaticModelFallback() || animatable.isGeoRenderActive() || animatable.isGeoRenderDeactivateGraceActive();
    }

    private void validateVisibleBlockRenderType(T animatable) {
        BlockState state = animatable.getCachedState();
        Boolean cached = this.visibleBlockRenderTypeCache.get(state);
        if (cached != null) {
            if (cached) {
                return;
            }
            throw invisibleBlockRenderException(animatable);
        }

        if (!isInvisibleBlockRenderType(state) || this.model.allowInvisibleBlockRender(animatable)) {
            this.visibleBlockRenderTypeCache.put(state, true);
            return;
        }

        this.visibleBlockRenderTypeCache.put(state, false);
        throw invisibleBlockRenderException(animatable);
    }

    private IllegalStateException invisibleBlockRenderException(T animatable) {
        return new IllegalStateException(
                "ChaosLib blocks must not use BlockRenderType.INVISIBLE by default. " +
                        "Switch the block to MODEL or explicitly opt in via GeoModel.allowInvisibleBlockRender(...): " +
                        animatable.getClass().getName()
        );
    }

    private boolean isInvisibleBlockRenderType(T animatable) {
        return isInvisibleBlockRenderType(animatable.getCachedState());
    }

    private boolean isInvisibleBlockRenderType(BlockState state) {
        if (state == this.lastInvisibleRenderTypeState) {
            return this.lastInvisibleRenderTypeValue;
        }

        boolean invisible = state.getRenderType() == BlockRenderType.INVISIBLE;
        this.lastInvisibleRenderTypeState = state;
        this.lastInvisibleRenderTypeValue = invisible;
        return invisible;
    }

    private void renderCustomPasses(
            MatrixStack poseStack,
            MatrixStack lightPoseStack,
            Vec3d worldOrigin,
            T animatable,
            BakedGeoModel model,
            @Nullable AnimationState<T> animationState,
            @Nullable Object poseCacheKey,
            VertexConsumerProvider bufferSource,
            int packedLight,
            int packedOverlay,
            float partialTick,
            float red,
            float green,
            float blue,
            float alpha
    ) {
        LinkedHashMap<LivePassBatchKey, LivePassBatch> batches = this.reusableLivePassBatches;
        batches.clear();

        for (GeoRenderPass<T> pass : this.model.getRenderPasses()) {
            if (!pass.shouldRenderLive(animatable)) {
                continue;
            }

            Identifier texture = pass.getLiveTexture(animatable);
            if (texture == null || !this.model.hasClientResource(texture)) {
                continue;
            }
            Identifier renderTexture = AnimatedTextureSupport.resolveRenderTexture(texture);

            Set<String> includedBones = this.model.resolveLiveRenderPassBones(pass, model, animatable, this.dynamicRenderBones);
            if (includedBones != null && includedBones.isEmpty()) {
                continue;
            }

            RenderLayer renderLayer = OculusCompat.wrapBlockEntityRenderLayer(pass.getLiveRenderLayer(animatable, renderTexture));
            int passPackedLight = pass.resolvePackedLight(animatable, packedLight);
            int passColor = pass.getLiveColor(animatable, partialTick);
            Identifier passEmissiveTexture = pass.getLiveEmissiveTexture(animatable, texture);
            if (passEmissiveTexture != null && !this.model.hasClientResource(passEmissiveTexture)) {
                passEmissiveTexture = null;
            }
            if (passEmissiveTexture != null) {
                passEmissiveTexture = AnimatedTextureSupport.resolveRenderTexture(passEmissiveTexture);
            }
            float passEmissiveStrength = passEmissiveTexture != null ? pass.getLiveEmissiveStrength(animatable) : 0.0f;
            LivePassBatchKey key = new LivePassBatchKey(renderLayer, renderTexture, passEmissiveTexture, passPackedLight, passColor, passEmissiveStrength);
            LivePassBatch batch = batches.get(key);
            if (batch == null) {
                batches.put(key, new LivePassBatch(includedBones));
            } else {
                batch.include(includedBones);
            }
        }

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
                renderWorldLitPass(
                        model,
                        poseStack,
                        lightPoseStack,
                        animatable,
                        animationState,
                        poseCacheKey,
                        bufferSource,
                        key.renderLayer(),
                        key.texture(),
                        key.emissiveTexture(),
                        key.emissiveStrength(),
                        animatable.getWorld(),
                        worldOrigin,
                        key.packedLight(),
                        packedOverlay,
                        includedBones,
                        red * passRed,
                        green * passGreen,
                        blue * passBlue,
                        alpha * passAlpha
                );
            } finally {
                AnimatedTextureSupport.popTextureMatrix(previousTextureMatrix);
                RenderSystem.setShaderColor(shaderRed, shaderGreen, shaderBlue, shaderAlpha);
            }

            if (includedBones == null) {
                renderedAllBones = true;
            } else {
                renderedBones.addAll(includedBones);
            }
        }

        this.dynamicRenderBones = renderedAllBones ? null : (renderedBones.isEmpty() ? Set.of() : Set.copyOf(renderedBones));
    }

    private MatrixStack createBlockLightPoseStack(T animatable) {
        MatrixStack lightPoseStack = new MatrixStack();
        applyBlockEntityRenderTransform(lightPoseStack, animatable);
        return lightPoseStack;
    }

    private BerAnimationPreparationDecision determineBerAnimationPreparation(T animatable, BakedGeoModel model) {
        ChaosEmbeddiumGpuSkinningMode gpuSkinningMode = ChaosEmbeddiumBlockEntitySettings.resolveGpuSkinningMode(animatable);
        if (this.frozenRenderHelper.hasActiveThawTransition(animatable)) {
            return recordBerDecision(animatable, gpuSkinningMode, BerAnimationPreparationPath.CPU, false, false, "thaw_transition");
        }
        if (gpuSkinningMode == ChaosEmbeddiumGpuSkinningMode.FORCE_CPU) {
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

    private BerAnimationPreparationDecision recordBerDecision(T animatable, ChaosEmbeddiumGpuSkinningMode gpuSkinningMode, BerAnimationPreparationPath path, boolean gpuPathSupported, boolean gpuLiveCapable, String reasonKey) {
        ChaosEmbeddiumDebugOverlay.recordBlockEntityDecision(animatable, gpuSkinningMode, path.name(), gpuPathSupported, gpuLiveCapable, reasonKey);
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

    private void renderWorldLitPass(
            BakedGeoModel model,
            MatrixStack poseStack,
            MatrixStack lightPoseStack,
            T animatable,
            @Nullable AnimationState<T> animationState,
            @Nullable Object poseCacheKey,
            VertexConsumerProvider bufferSource,
            RenderLayer renderLayer,
            Identifier texture,
            @Nullable Identifier emissiveTexture,
            float emissiveStrength,
            net.minecraft.world.BlockRenderView world,
            Vec3d worldOrigin,
            int packedLight,
            int packedOverlay,
            Set<String> includedBones,
            float red,
            float green,
            float blue,
            float alpha
    ) {
        if (animationState != null && poseCacheKey != null) {
            if (ChaosGpuRenderRuntime.isShaderPackPipelineActive()) {
                ChaosGpuShaderPackRenderer.render(
                        poseStack,
                        animatable,
                        this.model,
                        animationState,
                        texture,
                        emissiveTexture,
                        model,
                        packedLight,
                        null,
                        includedBones,
                        emissiveTexture != null && emissiveStrength > 0.0f ? null : Set.of(),
                        emissiveStrength,
                        packedOverlay,
                        renderLayer,
                        emissiveTexture != null && emissiveStrength > 0.0f ? renderLayer : null,
                        ChaosShaderRenderPhase.BLOCK_ENTITIES,
                        poseCacheKey
                );
                return;
            }

            if (ChaosGpuGeoRenderer.render(
                    poseStack,
                    animatable,
                    this.model,
                    animationState,
                    bufferSource,
                    renderLayer,
                    texture,
                    emissiveTexture,
                    model,
                    packedLight,
                    null,
                    includedBones,
                    emissiveTexture != null && emissiveStrength > 0.0f ? null : Set.of(),
                    emissiveStrength,
                    poseCacheKey
            )) {
                return;
            }
        }
    }

    public int[] resolveBoneLightData(T animatable, ChaosGpuGeoMesh mesh, Object bonePoseData, Matrix4f rootTransform, int fallbackLight) {
        if (fallbackLight == LightmapTextureManager.MAX_LIGHT_COORDINATE) {
            return ChaosGpuBoneLightSampler.fullBright(mesh.getIndexedBones().size());
        }

        if (animatable.getWorld() == null) {
            return null;
        }

        BlockPos.Mutable samplePos = new BlockPos.Mutable();
        return ChaosGpuBoneLightSampler.sampleBlockEntityBoneLights(
                mesh,
                bonePoseData,
                rootTransform,
                Vec3d.of(animatable.getPos()),
                fallbackLight,
                (worldX, worldY, worldZ) -> {
                    samplePos.set(MathHelper.floor(worldX), MathHelper.floor(worldY), MathHelper.floor(worldZ));
                    return WorldRenderer.getLightmapCoordinates(animatable.getWorld(), animatable.getWorld().getBlockState(samplePos), samplePos);
                }
        );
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
}
