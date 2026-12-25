package dev.elifian.chaoslib.common.client.hitbox;

import dev.elifian.chaoslib.common.api.hitbox.ChaosHitbox;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxRole;
import dev.elifian.chaoslib.common.api.render.ChaosRenderSpaces;
import dev.elifian.chaoslib.common.engine.hitbox.ChaosBlockHitboxIndex;
import dev.elifian.chaoslib.common.engine.hitbox.ChaosBlockHitboxes;
import dev.elifian.chaoslib.common.engine.hitbox.ChaosEntityHitboxes;
import dev.elifian.chaoslib.common.engine.hitbox.ChaosHitboxMemo;
import dev.elifian.chaoslib.common.engine.hitbox.ChaosHitboxRays;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4d;
import org.joml.Vector3d;

/**
 * Crosshair pick over hitbox parts of blocks and entities, run after the vanilla pick. RAY parts nearer than the
 * vanilla target take over; a vanilla target whose owner covers RAY but whose parts the ray misses is dropped.
 */
public final class ChaosHitboxPicking {
    private ChaosHitboxPicking() {
    }

    public static void pick(Minecraft minecraft, float partialTick) {
        ClientLevel level = minecraft.level;
        ChaosHitboxMemo.bindClient(level);
        Entity camera = minecraft.getCameraEntity();
        if (level == null || camera == null || minecraft.hitResult == null) return;
        boolean blocks = !ChaosBlockHitboxIndex.isEmpty();
        boolean entities = ChaosEntityHitboxes.active();
        if (!blocks && !entities) return;
        Vec3 eye = camera.getEyePosition(partialTick);
        Vec3 look = camera.getViewVector(partialTick);
        HitResult vanilla = dropUncoveredTarget(minecraft, level, camera, partialTick);
        double nearest = vanilla.getType() == HitResult.Type.MISS ? Double.MAX_VALUE : eye.distanceToSqr(vanilla.getLocation());
        HitResult picked = vanilla;
        if (blocks) {
            BlockPick block = pickBlock(level, eye, eye.add(look.scale(blockRange(minecraft))), partialTick);
            if (block != null && block.hit().distanceSqr() < nearest) {
                nearest = block.hit().distanceSqr();
                picked = blockResult(block);
            }
        }
        if (entities) {
            Vec3 end = eye.add(look.scale(entityRange(minecraft)));
            AABB searchBox = new AABB(eye, end).inflate(1.0d + ChaosEntityHitboxes.reach());
            for (Entity candidate : level.getEntities(camera, searchBox, entity -> !entity.isSpectator() && entity.isPickable() && ChaosEntityHitboxes.rig(entity) != null)) {
                Optional<ChaosHitboxRays.Hit> hit = ChaosHitboxRays.nearest(ChaosEntityHitboxes.parts(candidate, partialTick), ChaosHitboxRole.RAY, eye, end, 0.0d);
                if (hit.isEmpty() || hit.get().distanceSqr() >= nearest) continue;
                nearest = hit.get().distanceSqr();
                picked = new EntityHitResult(candidate, hit.get().location());
            }
        }
        minecraft.hitResult = picked;
        minecraft.crosshairPickEntity = picked instanceof EntityHitResult entityHit ? entityHit.getEntity() : null;
    }

    // The vanilla target stays unless its owner's parts cover RAY; then only a part hit may target it again.
    private static HitResult dropUncoveredTarget(Minecraft minecraft, ClientLevel level, Entity camera, float partialTick) {
        HitResult vanilla = minecraft.hitResult;
        if (vanilla instanceof EntityHitResult entityHit && ChaosEntityHitboxes.rig(entityHit.getEntity()) != null && ChaosHitboxRays.covers(ChaosEntityHitboxes.parts(entityHit.getEntity(), partialTick), ChaosHitboxRole.RAY)) {
            return camera.pick(blockRange(minecraft), partialTick, false);
        }
        if (vanilla instanceof BlockHitResult blockHit && vanilla.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = blockHit.getBlockPos();
            if (ChaosHitboxRays.covers(ChaosBlockHitboxes.parts(level, pos, level.getBlockState(pos), partialTick), ChaosHitboxRole.RAY)) return BlockHitResult.miss(vanilla.getLocation(), blockHit.getDirection(), pos);
        }
        return vanilla;
    }

    private static @Nullable BlockPick pickBlock(ClientLevel level, Vec3 eye, Vec3 end, float partialTick) {
        BlockPick[] best = new BlockPick[1];
        ChaosBlockHitboxIndex.forEachNear(level, new AABB(eye, end), (pos, state) -> {
            Matrix4d storageToWorld = ChaosRenderSpaces.storageToWorld(level, pos.getX(), pos.getY(), pos.getZ(), partialTick);
            Vec3 from = eye;
            Vec3 to = end;
            if (storageToWorld != null) {
                Matrix4d worldToStorage = new Matrix4d(storageToWorld).invert();
                from = transform(worldToStorage, eye);
                to = transform(worldToStorage, end);
            }
            Optional<ChaosHitboxRays.Hit> hit = ChaosHitboxRays.nearest(ChaosBlockHitboxes.parts(level, pos, state, partialTick), ChaosHitboxRole.RAY, from, to, 0.0d);
            if (hit.isEmpty()) return;
            Vec3 location = storageToWorld == null ? hit.get().location() : transform(storageToWorld, hit.get().location());
            ChaosHitboxRays.Hit worldHit = new ChaosHitboxRays.Hit(hit.get().part(), location, eye.distanceToSqr(location));
            if (best[0] == null || worldHit.distanceSqr() < best[0].hit().distanceSqr()) best[0] = new BlockPick(pos, state, worldHit, hit.get().location());
        });
        return best[0];
    }

    // The server rejects a use whose location lies more than one block from the cell centre, so a part reaching
    // into a neighbour cell reports a location clamped to that range; the server resolves the part from its own ray.
    private static BlockHitResult blockResult(BlockPick pick) {
        Vec3 center = Vec3.atCenterOf(pick.pos());
        Vec3 location = pick.storageLocation();
        Vec3 clamped = new Vec3(Mth.clamp(location.x, center.x - 1.0d, center.x + 1.0d), Mth.clamp(location.y, center.y - 1.0d, center.y + 1.0d), Mth.clamp(location.z, center.z - 1.0d, center.z + 1.0d));
        Direction face = ChaosHitboxRays.face(pick.hit().part(), location);
        return new BlockHitResult(clamped, face, pick.pos(), false);
    }

    /** Parts of the block or entity under the crosshair, for the debug overlay and the outline. */
    public static List<ChaosHitbox> targetedParts(Minecraft minecraft, float partialTick) {
        if (minecraft.level == null || minecraft.hitResult == null) return List.of();
        if (minecraft.hitResult instanceof EntityHitResult entityHit) return ChaosEntityHitboxes.parts(entityHit.getEntity(), partialTick);
        if (!(minecraft.hitResult instanceof BlockHitResult blockHit) || blockHit.getType() != HitResult.Type.BLOCK) return List.of();
        BlockState state = minecraft.level.getBlockState(blockHit.getBlockPos());
        return ChaosBlockHitboxes.parts(minecraft.level, blockHit.getBlockPos(), state, partialTick);
    }

    private static Vec3 transform(Matrix4d matrix, Vec3 position) {
        Vector3d transformed = matrix.transformPosition(new Vector3d(position.x, position.y, position.z));
        return new Vec3(transformed.x, transformed.y, transformed.z);
    }

    private static double entityRange(Minecraft minecraft) {
        //#if MC >= 1.21.1
        //$$ return minecraft.player == null ? 0.0d : minecraft.player.entityInteractionRange();
        //#else
        return minecraft.gameMode == null ? 0.0d : minecraft.gameMode.hasFarPickRange() ? 6.0d : 3.0d;
        //#endif
    }

    private static double blockRange(Minecraft minecraft) {
        //#if MC >= 1.21.1
        //$$ return minecraft.player == null ? 0.0d : minecraft.player.blockInteractionRange();
        //#else
        return minecraft.gameMode == null ? 0.0d : minecraft.gameMode.getPickRange();
        //#endif
    }

    /** storageLocation is the hit in the block's own storage space, which the hit result must carry for contraptions. */
    private record BlockPick(BlockPos pos, BlockState state, ChaosHitboxRays.Hit hit, Vec3 storageLocation) {
    }
}
