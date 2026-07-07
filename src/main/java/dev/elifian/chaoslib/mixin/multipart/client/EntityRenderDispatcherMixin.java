package dev.elifian.chaoslib.mixin.multipart.client;

import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraftforge.entity.PartEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
    @Inject(method = "renderHitbox", at = @At("HEAD"), cancellable = true)
    private static void skipVanillaRootDebugHitbox(
            MatrixStack matrices,
            VertexConsumer vertices,
            Entity entity,
            float tickDelta,
            CallbackInfo ci
    ) {
        if (entity instanceof GeoMultipartEntity multipart && !multipart.shouldRenderRootDebugHitbox()) {
            ci.cancel();
        }
    }

    @WrapOperation(
            method = "renderHitbox",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;getParts()[Lnet/minecraftforge/entity/PartEntity;")
    )
    private static PartEntity<?>[] skipVanillaMultipartDebug(Entity entity, Operation<PartEntity<?>[]> original) {
        if (entity instanceof GeoMultipartEntity) {
            return new PartEntity[0];
        }
        return original.call(entity);
    }

    @WrapOperation(
            method = "renderHitbox",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;getBoundingBox()Lnet/minecraft/util/math/Box;")
    )
    private static Box optionallyHideRootDebugHitbox(Entity entity, Operation<Box> original) {
        if (entity instanceof GeoMultipartEntity multipart && !multipart.shouldRenderRootDebugHitbox()) {
            return new Box(entity.getX(), entity.getY(), entity.getZ(), entity.getX(), entity.getY(), entity.getZ());
        }
        return original.call(entity);
    }
}
