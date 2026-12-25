package dev.elifian.chaoslib.common.api.hitbox;

import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Hitboxes of one owner: a {@link ChaosHitboxBlock} for blocks and block tags, the block entity for block entity
 * types, the entity for entity types and tags. Register it through {@link ChaosHitboxes}, or implement it on your own
 * Block (owner {@link ChaosHitboxBlock}), BlockEntity or Entity class (owner the instance itself).
 * <p>
 * {@link #build} runs on the client and on the dedicated server, without any model or renderer. Both sides must
 * produce the same parts from the same inputs: block state, synced block entity or entity data and
 * {@link ChaosHitboxBuilder#time()}, otherwise they disagree on collisions and hits. It may run on other threads
 * (async pathfinding, chunk workers) and must not change the world.
 */
@ChaosApi.Since("3.1.0")
@FunctionalInterface
public interface ChaosHitboxProvider<O> {
    /** Writes the owner's parts for the moment {@link ChaosHitboxBuilder#time()}. */
    void build(O owner, ChaosHitboxBuilder hitboxes);

    /**
     * Farthest distance in blocks any part reaches outside the owner: past the block cell, or past the entity's
     * bounding box. Searches grow by it, so it must hold for every pose.
     */
    default double reach() {
        return 1.0d;
    }

    /**
     * A player used a part with {@link ChaosHitboxRole#RAY}. Runs on both sides like a vanilla use; the server
     * resolves the part from its own view of the player's eye ray, never from the client. Return PASS to let the
     * vanilla use run.
     */
    default InteractionResult use(O owner, ChaosHitbox part, Player player, InteractionHand hand, Vec3 location) {
        return InteractionResult.PASS;
    }

    /**
     * A projectile landed on the part, or for an entity a player's melee attack did. Server side only, before vanilla handles the hit.
     */
    default void hit(O owner, ChaosHitbox part, Entity attacker, Vec3 location) {
    }
}
