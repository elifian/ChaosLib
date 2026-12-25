package dev.elifian.chaoslib.common.api.example.entity;

import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxBuilder;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxProvider;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxRole;
//#if MC >= 26.3
//$$ import net.minecraft.world.entity.animal.cow.Cow;
//#else
import net.minecraft.world.entity.animal.Cow;
//#endif

/**
 * Head of the vanilla cow as a damage zone: hits that land on it deal double damage. It covers DAMAGE only, so the
 * cow keeps its vanilla box for picking, projectiles and collision, and hits elsewhere deal normal damage.
 */
public final class CowHitboxExample implements ChaosHitboxProvider<Cow> {
    private static final float HEAD_DAMAGE = 2.0f;

    @Override
    public void build(Cow cow, ChaosHitboxBuilder hitboxes) {
        double scale = cow.isBaby() ? 0.5d : 1.0d;
        hitboxes.box("head", -4 * scale, 12 * scale, 6 * scale, 4 * scale, 20 * scale, 13 * scale).roles(ChaosHitboxRole.DAMAGE).damage(HEAD_DAMAGE);
    }
}
