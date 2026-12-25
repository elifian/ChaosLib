package dev.elifian.chaoslib.forge.mixin.compat.embeddium;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.elifian.chaoslib.common.engine.block.ChaosBlockEntityVisuals;
import me.jellysquid.mods.sodium.client.render.chunk.compile.tasks.ChunkBuilderMeshingTask;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A section mesh lists no renderer for block entities the engine draws whole, so a frame never visits them. */
@Mixin(value = ChunkBuilderMeshingTask.class, remap = false)
abstract class ChunkBuilderMeshingTaskMixin {
    @WrapOperation(method = "execute", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderDispatcher;getRenderer(Lnet/minecraft/world/level/block/entity/BlockEntity;)Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;", remap = true), remap = false)
    private BlockEntityRenderer<BlockEntity> chaoslib$leaveEngineBlockEntities(BlockEntityRenderDispatcher dispatcher, BlockEntity blockEntity, Operation<BlockEntityRenderer<BlockEntity>> original) {
        return ChaosBlockEntityVisuals.replacesRenderer(blockEntity) ? null : original.call(dispatcher, blockEntity);
    }
}
