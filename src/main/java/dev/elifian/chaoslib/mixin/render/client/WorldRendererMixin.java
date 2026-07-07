package dev.elifian.chaoslib.mixin.render.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.elifian.chaoslib.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.api.renderer.GeoBlockRenderer;
import dev.elifian.chaoslib.client.render.StaticOnlyBlockEntityRenderCache;
import dev.elifian.chaoslib.renderer.block.ChaosBlockEntityRenderFrameClock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRenderDispatcher;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Box;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@SuppressWarnings("AddedMixinMembersNamePattern")
@Mixin(WorldRenderer.class)
abstract class WorldRendererMixin {
    @Unique
    private static final Box STATIC_ONLY_BOX = new Box(0.0d, 0.0d, 0.0d, 0.0d, 0.0d, 0.0d);
    @Unique
    private boolean skipNextBlockEntityFrustum;
    @Shadow
    @Final
    private BlockEntityRenderDispatcher blockEntityRenderDispatcher;

    @Inject(method = "render", at = @At("HEAD"))
    private void beginRenderFrame(
            MatrixStack matrices,
            float tickDelta,
            long limitTime,
            boolean renderBlockOutline,
            Camera camera,
            GameRenderer gameRenderer,
            LightmapTextureManager lightmapTextureManager,
            Matrix4f positionMatrix,
            CallbackInfo info
    ) {
        ChaosBlockEntityRenderFrameClock.beginFrame();
    }

    @WrapOperation(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/block/entity/BlockEntity;getRenderBoundingBox()Lnet/minecraft/util/math/Box;"
            )
    )
    private Box skipStaticOnlyBoundingBox(BlockEntity blockEntity, Operation<Box> original) {
        if (isStaticOnlyGeoBlockEntity(blockEntity)) {
            this.skipNextBlockEntityFrustum = true;
            return STATIC_ONLY_BOX;
        }

        this.skipNextBlockEntityFrustum = false;
        return original.call(blockEntity);
    }

    @WrapOperation(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/Frustum;isVisible(Lnet/minecraft/util/math/Box;)Z"
            )
    )
    private boolean skipStaticOnlyFrustum(Frustum frustum, Box box, Operation<Boolean> original) {
        boolean skip = this.skipNextBlockEntityFrustum;
        this.skipNextBlockEntityFrustum = false;
        return !skip && original.call(frustum, box);
    }

    @Unique
    @SuppressWarnings({"rawtypes"})
    private boolean isStaticOnlyGeoBlockEntity(BlockEntity blockEntity) {
        Class<?> blockEntityClass = blockEntity.getClass();
        Boolean cached = StaticOnlyBlockEntityRenderCache.get(blockEntityClass);
        if (cached != null) {
            return cached;
        }

        if (!(blockEntity instanceof GeoBlockEntity)) {
            StaticOnlyBlockEntityRenderCache.put(blockEntityClass, false);
            return false;
        }

        BlockEntityRenderer renderer = this.blockEntityRenderDispatcher.get(blockEntity);
        boolean staticOnly = renderer instanceof GeoBlockRenderer<?> geoRenderer
                && geoRenderer.shouldSkipBlockEntityDispatch(blockEntity);
        StaticOnlyBlockEntityRenderCache.put(blockEntityClass, staticOnly);
        return staticOnly;
    }
}
