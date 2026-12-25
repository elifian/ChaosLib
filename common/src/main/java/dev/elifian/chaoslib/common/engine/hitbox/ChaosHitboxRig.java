package dev.elifian.chaoslib.common.engine.hitbox;

import dev.elifian.chaoslib.common.api.hitbox.ChaosHitbox;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxBuilder;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxProvider;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** A provider bound to the owner it describes. */
public record ChaosHitboxRig<O>(O owner, ChaosHitboxProvider<? super O> provider) {
    /**
     * Binds a class that implements the provider itself. Its contract makes the owner the instance (or
     * {@code ChaosHitboxBlock} for a Block), which the type system cannot express for a runtime instanceof.
     */
    @SuppressWarnings("unchecked")
    static <O> ChaosHitboxRig<O> self(O owner, ChaosHitboxProvider<?> provider) {
        return new ChaosHitboxRig<>(owner, (ChaosHitboxProvider<? super O>) provider);
    }

    void build(ChaosHitboxBuilder hitboxes) {
        this.provider.build(this.owner, hitboxes);
    }

    public InteractionResult use(ChaosHitbox part, Player player, InteractionHand hand, Vec3 location) {
        return this.provider.use(this.owner, part, player, hand, location);
    }

    public void hit(ChaosHitbox part, Entity attacker, Vec3 location) {
        this.provider.hit(this.owner, part, attacker, location);
    }
}
