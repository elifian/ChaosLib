package dev.elifian.chaoslib.common.api.example.block;

import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxBuilder;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxProvider;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxRole;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BellBlockEntity;

/**
 * Hitbox for the vanilla bell, attached to its block entity type without subclassing: the bell body swings like the
 * vanilla renderer draws it. It covers ray, outline and projectile only, so the bell keeps its vanilla collision.
 */
public final class BellHitboxExample implements ChaosHitboxProvider<BellBlockEntity> {
    @Override
    public void build(BellBlockEntity bell, ChaosHitboxBuilder hitboxes) {
        float swing = bell.shaking ? Mth.sin(bell.ticks / (float) Math.PI) / (4.0f + bell.ticks / 3.0f) * Mth.RAD_TO_DEG : 0.0f;
        Direction direction = bell.clickDirection == null ? Direction.NORTH : bell.clickDirection;
        float pitch = direction == Direction.NORTH ? -swing : direction == Direction.SOUTH ? swing : 0.0f;
        float roll = direction == Direction.EAST ? -swing : direction == Direction.WEST ? swing : 0.0f;
        hitboxes.box("bell", 4, 4, 4, 12, 13, 12).pivot(8, 12, 8).rotate(pitch, 0, roll).roles(ChaosHitboxRole.RAY, ChaosHitboxRole.OUTLINE, ChaosHitboxRole.PROJECTILE);
    }
}
