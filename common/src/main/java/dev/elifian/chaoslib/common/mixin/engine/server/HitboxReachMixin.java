package dev.elifian.chaoslib.common.mixin.engine.server;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.elifian.chaoslib.common.engine.hitbox.ChaosBlockHitboxes;
import dev.elifian.chaoslib.common.engine.hitbox.ChaosEntityHitboxes;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Measures the reach check of attacks and entity interactions to the hitbox part under the player's eye ray, and lets
 * a block use land on a part past the block's cell.
 */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class HitboxReachMixin {
    @Shadow
    public ServerPlayer player;

    @WrapOperation(method = "handleUseItemOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;subtract(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 chaoslib$partUseOffset(Vec3 location, Vec3 centre, Operation<Vec3> original, @Local(argsOnly = true) ServerboundUseItemOnPacket packet) {
        return ChaosBlockHitboxes.useCheckOffset(this.player.level(), hitResult(packet), original.call(location, centre));
    }

//#if MC >= 26.3
    //$$ @WrapOperation(method = {"handleInteract", "handleAttack"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getBoundingBox()Lnet/minecraft/world/phys/AABB;"))
    //$$ private AABB chaoslib$partReachBox(Entity target, Operation<AABB> original) {
        //$$ return ChaosEntityHitboxes.reachBox(this.player, target, original.call(target));
    //$$ }
//$$
    //$$ private static BlockHitResult hitResult(ServerboundUseItemOnPacket packet) {
        //$$ return packet.hitResult();
    //$$ }
//#else
    @WrapOperation(method = "handleInteract", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getBoundingBox()Lnet/minecraft/world/phys/AABB;"))
    private AABB chaoslib$partReachBox(Entity target, Operation<AABB> original) {
        return ChaosEntityHitboxes.reachBox(this.player, target, original.call(target));
    }

    private static BlockHitResult hitResult(ServerboundUseItemOnPacket packet) {
        return packet.getHitResult();
    }
//#endif
}
