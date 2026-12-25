package dev.elifian.chaoslib.common.engine.hitbox;

import dev.elifian.chaoslib.common.api.hitbox.ChaosHitbox;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxProvider;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxRole;
import dev.elifian.chaoslib.common.api.multipart.GeoEntityPart;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Entity side of the hitbox runtime: owner lookup, parts in the body frame, damage factors, projectiles and use. */
public final class ChaosEntityHitboxes {
    // Entity types whose parts were seen to collide, and the farthest reach seen; learned from builds so the movement
    // path scans for entities only after a colliding provider has shown up.
    private static volatile Set<EntityType<?>> collidingTypes = Set.of();
    private static volatile double reach;

    private ChaosEntityHitboxes() {
    }

    /** Instance provider, then entity type, then entity type tag. */
    public static @Nullable ChaosHitboxRig<?> rig(Entity entity) {
        if (entity instanceof ChaosHitboxProvider<?> provider) return ChaosHitboxRig.self(entity, provider);
        Function<Entity, @Nullable ChaosHitboxRig<?>> binding = ChaosHitboxRegistry.ENTITIES.find(entity.getType());
        return binding == null ? null : binding.apply(entity);
    }

    /** Parts of the entity: its provider's, else the virtual parts of a {@link GeoMultipartEntity}, else none. */
    public static List<ChaosHitbox> parts(Entity entity, float partialTick) {
        ChaosHitboxRig<?> rig = rig(entity);
        if (rig == null) return entity instanceof GeoMultipartEntity multipart ? multipartParts(multipart, partialTick) : List.of();
        Vec3 position = partialTick == 0.0f ? entity.position() : entity.getPosition(partialTick);
        float yaw = entity instanceof LivingEntity living ? Mth.rotLerp(partialTick, living.yBodyRotO, living.yBodyRot) : entity.getViewYRot(partialTick);
        ChaosHitboxMemo.LevelMemo memo = partialTick == 0.0f ? ChaosHitboxMemo.of(entity.level()) : null;
        if (memo != null) {
            List<ChaosHitbox> cached = memo.entity(entity.getId(), position, yaw);
            if (cached != null) return cached;
        }
        ChaosHitboxCollector collector = ChaosHitboxCollector.forEntity(entity.level(), position, yaw, entity.level().getGameTime() + partialTick);
        rig.build(collector);
        List<ChaosHitbox> parts = collector.finish();
        learn(entity.getType(), rig, parts);
        if (memo != null) memo.putEntity(entity.getId(), position, yaw, parts);
        return parts;
    }

    private static void learn(EntityType<?> type, ChaosHitboxRig<?> rig, List<ChaosHitbox> parts) {
        if (rig.provider().reach() > reach) reach = rig.provider().reach();
        if (collidingTypes.contains(type) || !ChaosHitboxRays.covers(parts, ChaosHitboxRole.COLLISION)) return;
        synchronized (ChaosEntityHitboxes.class) {
            Set<EntityType<?>> grown = new HashSet<>(collidingTypes);
            grown.add(type);
            collidingTypes = Set.copyOf(grown);
        }
    }

    private static List<ChaosHitbox> multipartParts(GeoMultipartEntity multipart, float partialTick) {
        List<? extends GeoEntityPart<?>> virtualParts = multipart.getMultipartParts();
        List<ChaosHitbox> parts = new ArrayList<>(virtualParts.size());
        Set<ChaosHitboxRole> roles = Set.of(ChaosHitboxRole.RAY, ChaosHitboxRole.PROJECTILE, ChaosHitboxRole.DAMAGE);
        for (GeoEntityPart<?> part : virtualParts) {
            if (part.isHitboxEnabled()) parts.add(new ChaosHitbox(part.getTrackedBoneName(), part.getInterpolatedPose(partialTick), part.getBoxWidth(), part.getBoxHeight(), part.getBoxDepth(), part.hasCollision() ? Set.of(ChaosHitboxRole.values()) : roles, 1.0f));
        }
        return parts;
    }

    /**
     * Builds a provider entity at the start of its tick on both sides, so its reach and colliding parts are known before
     * anything walks into, picks or shoots at it; the tick's later queries reuse the memoised parts.
     */
    public static void tick(Entity entity) {
        if (rig(entity) != null) parts(entity, 0.0f);
    }

    /** Whether any entity may carry provider parts: registered types or tags, or a self-providing entity seen. */
    public static boolean active() {
        return !ChaosHitboxRegistry.ENTITIES.isEmpty() || reach > 0.0d;
    }

    static List<VoxelShape> collisionShapes(Level level, Entity mover, AABB searchBox) {
        Set<EntityType<?>> types = collidingTypes;
        if (types.isEmpty()) return List.of();
        List<VoxelShape> shapes = new ArrayList<>(0);
        for (Entity owner : level.getEntities(mover, searchBox.inflate(reach), candidate -> types.contains(candidate.getType()))) {
            for (ChaosHitbox part : parts(owner, 0.0f)) {
                if (part.has(ChaosHitboxRole.COLLISION) && part.enclosingBox().intersects(searchBox)) shapes.add(new ChaosHitboxShape(List.of(part), part.enclosingBox()));
            }
        }
        return shapes;
    }

    /** How far beyond its bounding box any provider entity seen so far reaches. */
    public static double reach() {
        return reach;
    }

    /**
     * Applies the replacement rule to a projectile's entity hit: a provider entity covering PROJECTILE is hit only on
     * its parts, a nearer part hit of an entity whose bounding box the projectile missed takes over.
     */
    public static @Nullable EntityHitResult projectileHit(Level level, Entity projectile, Vec3 from, Vec3 to, AABB searchBox, Predicate<Entity> filter, @Nullable EntityHitResult vanillaHit) {
        EntityHitResult best = vanillaHit;
        double bestDistance = Double.POSITIVE_INFINITY;
        if (vanillaHit != null) {
            List<ChaosHitbox> parts = parts(vanillaHit.getEntity(), 0.0f);
            if (ChaosHitboxRays.covers(parts, ChaosHitboxRole.PROJECTILE) && !(vanillaHit.getEntity() instanceof GeoMultipartEntity)) best = null;
            else bestDistance = from.distanceToSqr(vanillaHit.getLocation());
        }
        for (Entity candidate : level.getEntities(projectile, searchBox.inflate(Math.max(reach, 1.0d)), filter)) {
            if (candidate instanceof GeoMultipartEntity) continue;
            Optional<ChaosHitboxRays.Hit> hit = ChaosHitboxRays.nearest(parts(candidate, 0.0f), ChaosHitboxRole.PROJECTILE, from, to, 0.0d);
            if (hit.isEmpty() || hit.get().distanceSqr() >= bestDistance) continue;
            bestDistance = hit.get().distanceSqr();
            best = new EntityHitResult(candidate, hit.get().location());
        }
        return best;
    }

    /**
     * Damage after the factor of the DAMAGE part the hit landed on, found from the projectile's path or the attacking
     * player's eye ray; also runs the provider's hit. Damage without a part hit keeps factor 1.
     */
    public static float damage(LivingEntity target, DamageSource source, float amount) {
        if (target.level().isClientSide()) return amount;
        ChaosHitboxRig<?> rig = rig(target);
        if (rig == null) return amount;
        Entity direct = source.getDirectEntity();
        Optional<ChaosHitboxRays.Hit> hit = Optional.empty();
        if (direct instanceof Projectile projectile) {
            Vec3 motion = projectile.getDeltaMovement();
            hit = ChaosHitboxRays.nearest(parts(target, 0.0f), ChaosHitboxRole.DAMAGE, projectile.position().subtract(motion.scale(0.5d)), projectile.position().add(motion.scale(1.5d)), 0.0d);
        } else if (direct instanceof Player player && source.getEntity() == player) {
            hit = ChaosHitboxRays.nearest(parts(target, 0.0f), ChaosHitboxRole.DAMAGE, player.getEyePosition(), player.getEyePosition().add(player.getViewVector(1.0f).scale(8.0d + reach)), 0.0d);
        }
        if (hit.isEmpty()) return amount;
        rig.hit(hit.get().part(), direct, hit.get().location());
        return amount * hit.get().part().damageFactor();
    }

    /**
     * Box the server measures a player's attack or interaction reach to. For a target whose parts cover RAY it is the
     * point where the eye ray meets a part, so a part outside the bounding box is in reach exactly as far as vanilla
     * reaches the box. When the ray misses every part, which the server's look direction lagging a tick behind the
     * client's causes, the bounding box stays.
     */
    public static AABB reachBox(Player player, Entity target, AABB boundingBox) {
        if (rig(target) == null) return boundingBox;
        List<ChaosHitbox> parts = parts(target, 0.0f);
        if (!ChaosHitboxRays.covers(parts, ChaosHitboxRole.RAY)) return boundingBox;
        Optional<ChaosHitboxRays.Hit> hit = ChaosHitboxRays.nearest(parts, ChaosHitboxRole.RAY, player.getEyePosition(), player.getEyePosition().add(player.getViewVector(1.0f).scale(8.0d + reach)), ChaosBlockHitboxes.USE_TOLERANCE);
        return hit.map(found -> new AABB(found.location(), found.location())).orElse(boundingBox);
    }

    /** Runs the provider's use for the RAY part the player's eye ray meets; null lets vanilla handle the interaction. */
    public static @Nullable InteractionResult use(Player player, Entity target, InteractionHand hand) {
        ChaosHitboxRig<?> rig = rig(target);
        if (rig == null) return null;
        Optional<ChaosHitboxRays.Hit> hit = ChaosHitboxRays.nearest(parts(target, 0.0f), ChaosHitboxRole.RAY, player.getEyePosition(), player.getEyePosition().add(player.getViewVector(1.0f).scale(8.0d + reach)), ChaosBlockHitboxes.USE_TOLERANCE);
        if (hit.isEmpty()) return null;
        InteractionResult result = rig.use(hit.get().part(), player, hand, hit.get().location());
        return result == InteractionResult.PASS ? null : result;
    }
}
