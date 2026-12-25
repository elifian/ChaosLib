package dev.elifian.chaoslib.common.engine.hitbox;

import dev.elifian.chaoslib.common.api.block.ChaosRetainedCollisionSettings;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitbox;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxBlock;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxProvider;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxRole;
import dev.elifian.chaoslib.common.multipart.collision.GeoMultipartCollisionSolver;
import dev.elifian.chaoslib.common.multipart.interaction.GeoMultipartHitboxMath;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Block side of the hitbox runtime: resolves owners, builds their parts and answers the vanilla shape hooks. */
public final class ChaosBlockHitboxes {
    /** How far the server lets a use ray miss a part, for the rotation lag between the client's click and its view. */
    public static final double USE_TOLERANCE = 0.1d;
    private static final Map<Entity, RiderState> RIDERS = Collections.synchronizedMap(new WeakHashMap<>());

    private ChaosBlockHitboxes() {
    }

    @Nullable
    public static ChaosHitboxRig<?> rig(Level level, BlockPos pos, BlockState state) {
        ChaosBlockHitboxIndex.StateRule rule = ChaosBlockHitboxIndex.rule(state);
        if (rule == null) return null;
        if (rule.blockEntity()) {
            ChaosHitboxRig<?> rig = blockEntityRig(level, pos);
            if (rig != null) return rig;
        }
        ChaosHitboxProvider<?> provider = rule.blockProvider();
        return provider == null ? null : ChaosHitboxRig.self(new ChaosHitboxBlock(level, pos.immutable(), state), provider);
    }

    private static @Nullable ChaosHitboxRig<?> blockEntityRig(Level level, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity == null) return null;
        if (blockEntity instanceof ChaosHitboxProvider<?> provider) return ChaosHitboxRig.self(blockEntity, provider);
        ChaosHitboxRegistry.BlockEntityBinding<?> binding = ChaosHitboxRegistry.BLOCK_ENTITIES.get(blockEntity.getType());
        return binding == null ? null : binding.rig(level, pos);
    }

    /** Parts of the block at pos; empty when no provider covers it. */
    public static List<ChaosHitbox> parts(Level level, BlockPos pos, BlockState state, float partialTick) {
        if (!ChaosBlockHitboxIndex.covers(state) || !ChaosHitboxMemo.isWorld(level)) return List.of();
        ChaosHitboxMemo.LevelMemo memo = partialTick == 0.0f ? ChaosHitboxMemo.of(level) : null;
        long key = pos.asLong();
        if (memo != null) {
            List<ChaosHitbox> cached = memo.block(key, state);
            if (cached != null) return cached;
        }
        ChaosHitboxRig<?> rig = rig(level, pos, state);
        List<ChaosHitbox> parts = List.of();
        if (rig != null) {
            ChaosHitboxCollector collector = ChaosHitboxCollector.forBlock(level, pos, state, level.getGameTime() + partialTick);
            rig.build(collector);
            parts = collector.finish();
        }
        if (memo != null) memo.putBlock(key, state, parts);
        return parts;
    }

    /**
     * Collision shape replacing the vanilla one, or null to keep vanilla; see {@link ChaosHitboxRole} for the rule. A
     * thread other than the level's own gets vanilla, since colliding parts reach movement only on that thread.
     */
    public static @Nullable VoxelShape collisionShape(BlockState state, BlockGetter getter, BlockPos pos, CollisionContext context) {
        if (!(getter instanceof Level level) || !ChaosBlockHitboxIndex.covers(state)) return null;
        List<ChaosHitbox> parts = parts(level, pos, state, 0.0f);
        if (context instanceof EntityCollisionContext entityContext && entityContext.getEntity() instanceof Projectile) {
            return ChaosHitboxRays.covers(parts, ChaosHitboxRole.PROJECTILE) ? cellShape(pos, parts, ChaosHitboxRole.PROJECTILE) : null;
        }
        // Colliding parts may reach into other cells, so they enter movement through appendCollisionShapes instead.
        return ChaosHitboxRays.covers(parts, ChaosHitboxRole.COLLISION) && ChaosHitboxMemo.ownsLevel(level) ? Shapes.empty() : null;
    }

    /** Selection shape replacing the vanilla one, or null to keep vanilla. */
    public static @Nullable VoxelShape outlineShape(BlockState state, BlockGetter getter, BlockPos pos) {
        if (!(getter instanceof Level level) || !ChaosBlockHitboxIndex.covers(state)) return null;
        List<ChaosHitbox> parts = parts(level, pos, state, 0.0f);
        return ChaosHitboxRays.covers(parts, ChaosHitboxRole.OUTLINE) ? cellShape(pos, parts, ChaosHitboxRole.OUTLINE) : null;
    }

    private static VoxelShape cellShape(BlockPos pos, List<ChaosHitbox> parts, ChaosHitboxRole role) {
        List<ChaosHitbox> selected = new ArrayList<>(parts.size());
        AABB bounds = null;
        for (ChaosHitbox part : parts) {
            if (!part.has(role)) continue;
            selected.add(part);
            bounds = bounds == null ? part.enclosingBox() : bounds.minmax(part.enclosingBox());
        }
        return new ChaosHitboxShape(List.copyOf(selected), bounds.move(-pos.getX(), -pos.getY(), -pos.getZ()));
    }

    /** Parts with the role whose enclosing box touches the search box, across every owner within reach. */
    public static List<Located> collect(Level level, AABB searchBox, ChaosHitboxRole role) {
        if (ChaosBlockHitboxIndex.isEmpty()) return List.of();
        ArrayList<Located> result = new ArrayList<>(0);
        ChaosBlockHitboxIndex.forEachNear(level, searchBox, (pos, state) -> {
            for (ChaosHitbox part : parts(level, pos, state, 0.0f)) {
                if (part.has(role) && part.enclosingBox().intersects(searchBox)) result.add(new Located(pos, part));
            }
        });
        return result.isEmpty() ? List.of() : result;
    }

    public static List<VoxelShape> appendCollisionShapes(Level level, Entity entity, AABB searchBox, List<VoxelShape> vanillaShapes) {
        List<Located> parts = collect(level, searchBox, ChaosHitboxRole.COLLISION);
        List<VoxelShape> entityShapes = ChaosEntityHitboxes.collisionShapes(level, entity, searchBox);
        if (parts.isEmpty() && entityShapes.isEmpty()) return vanillaShapes;
        ArrayList<VoxelShape> result = new ArrayList<>(vanillaShapes.size() + parts.size() + entityShapes.size());
        result.addAll(vanillaShapes);
        for (Located located : parts) result.add(new ChaosHitboxShape(List.of(located.part()), located.part().enclosingBox()));
        result.addAll(entityShapes);
        return result;
    }

    public static boolean isOccupied(Level level, AABB box) {
        Vec3 center = box.getCenter();
        Vec3 half = new Vec3((box.maxX - box.minX) * 0.5d, (box.maxY - box.minY) * 0.5d, (box.maxZ - box.minZ) * 0.5d);
        double margin = ChaosRetainedCollisionSettings.get().seamMargin() * 2.0d;
        for (Located located : collect(level, box, ChaosHitboxRole.COLLISION)) {
            ChaosHitbox part = located.part();
            if (GeoMultipartHitboxMath.intersectsAabbAndOrientedBox(part.pose(), part.width() + margin, part.height() + margin, part.depth() + margin, center, half.x, half.y, half.z)) return true;
        }
        return false;
    }

    /**
     * Moves an entity standing on a colliding part along with it. Each side carries the entities it moves: the server
     * every entity but players, the client its own player.
     */
    public static void carry(Entity entity) {
        Level level = entity.level();
        if (ChaosBlockHitboxIndex.isEmpty() || (level.isClientSide() ? !(entity instanceof Player) || !entity.isControlledByLocalInstance() : entity instanceof Player) || entity.isPassenger() || entity.noPhysics || entity.isSpectator()) return;
        RiderState previous = RIDERS.get(entity);
        Located support = null;
        if (previous != null) support = resolve(level, previous.pos(), previous.partName()).filter(located -> GeoMultipartCollisionSolver.hasSupportFootprint(entity.getBoundingBox(), located.part().enclosingBox())).orElse(null);
        if (support == null) support = findSupport(level, entity.getBoundingBox());
        if (support == null) {
            if (previous != null) RIDERS.remove(entity);
            return;
        }
        Vec3 position = support.part().pose().position();
        if (previous != null && previous.pos().equals(support.pos()) && previous.partName().equals(support.part().name())) {
            Vec3 delta = position.subtract(previous.position());
            if (delta.lengthSqr() > 1.0E-9d) entity.move(MoverType.PISTON, delta);
        }
        RIDERS.put(entity, new RiderState(support.pos(), support.part().name(), position));
    }

    private static Optional<Located> resolve(Level level, BlockPos pos, String partName) {
        for (ChaosHitbox part : parts(level, pos, level.getBlockState(pos), 0.0f)) {
            if (part.name().equals(partName) && part.has(ChaosHitboxRole.COLLISION)) return Optional.of(new Located(pos, part));
        }
        return Optional.empty();
    }

    /** The colliding part right under the box, used for carrying and for multipart support checks. */
    public static @Nullable Located findSupport(Level level, AABB entityBox) {
        double tolerance = ChaosRetainedCollisionSettings.get().supportTolerance();
        Located best = null;
        double bestGap = Double.MAX_VALUE;
        for (Located located : collect(level, entityBox.inflate(tolerance), ChaosHitboxRole.COLLISION)) {
            AABB box = located.part().enclosingBox();
            double gap = Math.abs(entityBox.minY - box.maxY);
            if (gap > tolerance || gap >= bestGap || !GeoMultipartCollisionSolver.hasSupportFootprint(entityBox, box)) continue;
            bestGap = gap;
            best = located;
        }
        return best;
    }

    /**
     * Runs the provider's use for the part the player's own eye ray meets. The hit location from the client is not
     * trusted: the server replays the ray, so a forged location cannot pick a part the player does not look at.
     * Returns null to let vanilla handle the use.
     */
    public static @Nullable InteractionResult use(BlockState state, Level level, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!ChaosBlockHitboxIndex.covers(state)) return null;
        BlockPos pos = hit.getBlockPos();
        List<ChaosHitbox> parts = parts(level, pos, state, 0.0f);
        if (!ChaosHitboxRays.covers(parts, ChaosHitboxRole.RAY)) return null;
        ChaosHitboxRig<?> rig = rig(level, pos, state);
        Optional<ChaosHitboxRays.Hit> target = usedPart(parts, player.getEyePosition(), player.getViewVector(1.0f), interactionRange(player) + ChaosBlockHitboxIndex.reach());
        if (target.isEmpty()) return InteractionResult.FAIL;
        InteractionResult result = rig.use(target.get().part(), player, hand, target.get().location());
        return result == InteractionResult.PASS ? null : result;
    }

    /**
     * Offset of a use packet's hit location from the block centre as vanilla's one-block check sees it: shortened by up
     * to {@link ChaosBlockHitboxIndex#reach()} on each axis, so a click on a part past the cell passes. The distance
     * check keeps the true centre, and which part was used is still replayed by {@link #use}.
     */
    public static Vec3 useCheckOffset(Level level, BlockHitResult hit, Vec3 offset) {
        BlockPos pos = hit.getBlockPos();
        if (ChaosBlockHitboxIndex.isEmpty() || !level.isLoaded(pos) || !ChaosBlockHitboxIndex.covers(level.getBlockState(pos))) return offset;
        return shorten(offset, ChaosBlockHitboxIndex.reach());
    }

    /** Each axis moved toward zero by up to reach. */
    static Vec3 shorten(Vec3 offset, double reach) {
        return new Vec3(offset.x - Mth.clamp(offset.x, -reach, reach), offset.y - Mth.clamp(offset.y, -reach, reach), offset.z - Mth.clamp(offset.z, -reach, reach));
    }

    /** Tells the provider which PROJECTILE part a projectile landed on; server side, before vanilla handles the hit. */
    public static void projectileHit(Projectile projectile, BlockHitResult hit) {
        Level level = projectile.level();
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (level.isClientSide() || !ChaosBlockHitboxIndex.covers(state)) return;
        List<ChaosHitbox> parts = parts(level, pos, state, 0.0f);
        // Replays this tick's move up to the hit: 26.3 has already moved the projectile onto the hit location here, older versions have not.
        Vec3 motion = projectile.getDeltaMovement();
        Optional<ChaosHitboxRays.Hit> target = ChaosHitboxRays.nearest(parts, ChaosHitboxRole.PROJECTILE, hit.getLocation().subtract(motion), hit.getLocation().add(motion.scale(0.05d)), USE_TOLERANCE);
        if (target.isPresent()) rig(level, pos, state).hit(target.get().part(), projectile, target.get().location());
    }

    /**
     * A projectile's block hit over one move: the nearest PROJECTILE part met before vanilla's hit, else vanilla's.
     * Vanilla walks only the cells the move crosses, so it never meets a part reaching out of its own cell.
     */
    public static BlockHitResult projectileClip(Level level, ClipContext context, BlockHitResult vanilla) {
        if (ChaosBlockHitboxIndex.isEmpty()) return vanilla;
        Vec3 from = context.getFrom();
        Vec3 to = vanilla.getType() == HitResult.Type.MISS ? context.getTo() : vanilla.getLocation();
        ChaosHitboxRays.Hit[] best = new ChaosHitboxRays.Hit[1];
        BlockPos[] bestPos = new BlockPos[1];
        ChaosBlockHitboxIndex.forEachNear(level, new AABB(from, to), (pos, state) -> {
            Optional<ChaosHitboxRays.Hit> hit = ChaosHitboxRays.nearest(parts(level, pos, state, 0.0f), ChaosHitboxRole.PROJECTILE, from, to, 0.0d);
            if (hit.isEmpty() || best[0] != null && hit.get().distanceSqr() >= best[0].distanceSqr()) return;
            best[0] = hit.get();
            bestPos[0] = pos.immutable();
        });
        if (best[0] == null) return vanilla;
        return new BlockHitResult(best[0].location(), ChaosHitboxRays.face(best[0].part(), best[0].location()), bestPos[0], false);
    }

    /** The part a use from the eye along look meets, within range blocks and {@link #USE_TOLERANCE}. */
    public static Optional<ChaosHitboxRays.Hit> usedPart(List<ChaosHitbox> parts, Vec3 eye, Vec3 look, double range) {
        return ChaosHitboxRays.nearest(parts, ChaosHitboxRole.RAY, eye, eye.add(look.scale(range)), USE_TOLERANCE);
    }

    private static double interactionRange(Player player) {
        //#if MC >= 1.21.1
        //$$ return player.blockInteractionRange();
        //#else
        return player.isCreative() ? 5.0d : 4.5d;
        //#endif
    }

    /** A part with the block it belongs to. */
    public record Located(BlockPos pos, ChaosHitbox part) {
    }

    private record RiderState(BlockPos pos, String partName, Vec3 position) {
    }
}
