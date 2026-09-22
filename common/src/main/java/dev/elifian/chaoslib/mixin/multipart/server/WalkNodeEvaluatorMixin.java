package dev.elifian.chaoslib.mixin.multipart.server;

import dev.elifian.chaoslib.multipart.hook.GeoMultipartNavigationHooks;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
//#if MC >= 1.21.1
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
//#else
//$$ import net.minecraft.world.level.BlockGetter;
//$$ import net.minecraft.world.level.pathfinder.BlockPathTypes;
//#endif
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Makes mob pathfinding treat virtual multipart hitboxes as blocked nodes.
 */
@Mixin(WalkNodeEvaluator.class)
abstract class WalkNodeEvaluatorMixin {
//#if MC >= 1.21.1
    @Inject(method = "getPathTypeOfMob", at = @At("RETURN"), cancellable = true)
    private void blockMultipartPathNodes(
            PathfindingContext context,
            int x,
            int y,
            int z,
            Mob mob,
            CallbackInfoReturnable<PathType> cir
    ) {
        boolean blocked = cir.getReturnValue() == PathType.BLOCKED;
        if (GeoMultipartNavigationHooks.shouldBlockPathNode(mob, x, y, z, blocked)) {
            cir.setReturnValue(PathType.BLOCKED);
        }
    }
//#else
    //$$ @Inject(
    //$$         method = "getBlockPathType(Lnet/minecraft/world/level/BlockGetter;IIILnet/minecraft/world/entity/Mob;)Lnet/minecraft/world/level/pathfinder/BlockPathTypes;",
    //$$         at = @At("RETURN"),
    //$$         cancellable = true
    //$$ )
    //$$ private void blockMultipartPathNodes(
    //$$         BlockGetter level,
    //$$         int x,
    //$$         int y,
    //$$         int z,
    //$$         Mob mob,
    //$$         CallbackInfoReturnable<BlockPathTypes> cir
    //$$ ) {
    //$$     boolean blocked = cir.getReturnValue() == BlockPathTypes.BLOCKED;
    //$$     if (GeoMultipartNavigationHooks.shouldBlockPathNode(mob, x, y, z, blocked)) {
    //$$         cir.setReturnValue(BlockPathTypes.BLOCKED);
    //$$     }
    //$$ }
//#endif
}
