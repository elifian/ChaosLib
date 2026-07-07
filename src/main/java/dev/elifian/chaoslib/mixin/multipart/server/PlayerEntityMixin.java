package dev.elifian.chaoslib.mixin.multipart.server;

import dev.elifian.chaoslib.multipart.interaction.GeoMultipartServerHitHelper;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntity.class)
abstract class PlayerEntityMixin {
    @Inject(method = "adjustMovementForSneaking", at = @At("RETURN"), cancellable = true)
    private void clipMultipartSneakEdges(Vec3d movement, MovementType type, CallbackInfoReturnable<Vec3d> cir) {
        PlayerEntity self = (PlayerEntity) (Object) this;
        cir.setReturnValue(GeoMultipartServerHitHelper.clipMovementForMultipartSneaking(
                self.getWorld(),
                self,
                self.getBoundingBox(),
                cir.getReturnValue()
        ));
    }
}
