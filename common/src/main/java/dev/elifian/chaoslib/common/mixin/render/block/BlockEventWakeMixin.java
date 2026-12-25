package dev.elifian.chaoslib.common.mixin.render.block;

import dev.elifian.chaoslib.common.renderer.hook.BlockEntityHooks;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lids, bells and pots start moving through block events, which no block state change reports, so the event wakes the visual. */
@Mixin({ChestBlockEntity.class, EnderChestBlockEntity.class, ShulkerBoxBlockEntity.class, BellBlockEntity.class})
abstract class BlockEventWakeMixin {
    @Inject(method = "triggerEvent", at = @At("HEAD"))
    private void chaoslib$wakeVisual(int id, int type, CallbackInfoReturnable<Boolean> info) {
        BlockEntityHooks.wakeVisual((BlockEntity) (Object) this);
    }
}
