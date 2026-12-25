package dev.elifian.chaoslib.common.api.block;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * Holds link stubs of the part queries 3.0 had here, so mods built against it keep loading; the stubs do nothing.
 * Parts of any block come from {@code ChaosHitboxes.of}, and a block gets them from a {@code ChaosHitboxProvider}.
 */
@ChaosApi.Since("2.2.0")
@Deprecated(forRemoval = true)
@ChaosApi.Removed(name = "invalidateCaches", descriptor = "()V", since = "3.1.0", isStatic = true, replacement = "ChaosHitboxes.of and ChaosHitboxProvider")
@ChaosApi.Removed(name = "buildShape", descriptor = "(Ldev/elifian/chaoslib/common/api/block/ChaosRetainedBlock;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/phys/shapes/VoxelShape;", since = "3.1.0", isStatic = true, replacement = "ChaosHitboxes.of and ChaosHitboxProvider")
@ChaosApi.Removed(name = "resolvePart", descriptor = "(Ldev/elifian/chaoslib/common/api/block/ChaosRetainedBlock;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/phys/BlockHitResult;)Ljava/util/Optional;", since = "3.1.0", isStatic = true, replacement = "ChaosHitboxes.of and ChaosHitboxProvider")
@ChaosApi.Removed(name = "resolvePart", descriptor = "(Ldev/elifian/chaoslib/common/api/block/ChaosRetainedBlock;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/core/Direction;)Ljava/util/Optional;", since = "3.1.0", isStatic = true, replacement = "ChaosHitboxes.of and ChaosHitboxProvider")
@ChaosApi.Removed(name = "resolvePartOrNull", descriptor = "(Ldev/elifian/chaoslib/common/api/block/ChaosRetainedBlock;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/phys/BlockHitResult;)Ljava/lang/String;", since = "3.1.0", isStatic = true, replacement = "ChaosHitboxes.of and ChaosHitboxProvider")
@ChaosApi.Removed(name = "resolvePart", descriptor = "(Lnet/minecraft/world/level/Level;Ldev/elifian/chaoslib/common/api/block/ChaosRetainedBlock;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/phys/BlockHitResult;)Ljava/util/Optional;", since = "3.1.0", isStatic = true, replacement = "ChaosHitboxes.of and ChaosHitboxProvider")
@ChaosApi.Removed(name = "resolveLocalFace", descriptor = "(Lnet/minecraft/world/level/Level;Ldev/elifian/chaoslib/common/api/block/ChaosRetainedBlock;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/core/Direction;", since = "3.1.0", isStatic = true, replacement = "ChaosHitboxes.of and ChaosHitboxProvider")
@ChaosApi.Removed(name = "resolvePartBoxes", descriptor = "(Ldev/elifian/chaoslib/common/api/block/ChaosRetainedBlock;Lnet/minecraft/world/level/block/state/BlockState;)Ljava/util/Map;", since = "3.1.0", isStatic = true, replacement = "ChaosHitboxes.of and ChaosHitboxProvider")
@ChaosApi.Removed(name = "animatedBoneDeltas", descriptor = "(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Ldev/elifian/chaoslib/common/api/block/ChaosRetainedBlock;)Ljava/util/Map;", since = "3.1.0", isStatic = true, replacement = "ChaosHitboxes.of and ChaosHitboxProvider")
@ChaosApi.Removed(name = "resolveLocalFace", descriptor = "(Ldev/elifian/chaoslib/common/api/block/ChaosRetainedBlock;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;)Lnet/minecraft/core/Direction;", since = "3.1.0", isStatic = true, replacement = "ChaosHitboxes.of and ChaosHitboxProvider")
@ChaosApi.Removed(name = "resolveWorldFace", descriptor = "(Ldev/elifian/chaoslib/common/api/block/ChaosRetainedBlock;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;)Lnet/minecraft/core/Direction;", since = "3.1.0", isStatic = true, replacement = "ChaosHitboxes.of and ChaosHitboxProvider")
public final class ChaosRetainedBlockInteraction {
    private ChaosRetainedBlockInteraction() {
    }
}
