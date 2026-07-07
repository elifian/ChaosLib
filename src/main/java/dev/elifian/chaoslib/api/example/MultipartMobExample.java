package dev.elifian.chaoslib.api.example;

import dev.elifian.chaoslib.api.animatable.GeoLivingEntity;
import dev.elifian.chaoslib.api.animation.*;
import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.api.multipart.GeoMultipartPartRegistrar;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

/**
 * Living entity with animation-driven hitboxes attached to model bones.
 * Bone names must exist in the geo model. Damage and interaction are forwarded to this owner by
 * the default {@link GeoMultipartEntity} implementation.
 */
public class MultipartMobExample extends HostileEntity implements GeoLivingEntity, GeoMultipartEntity {
    private static final Identifier MODEL = new Identifier("example_mod", "geo/multipart_mob.geo.json");

    public MultipartMobExample(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, 5, state -> state.setAndContinue(
                RawAnimation.begin().thenLoop(this.getVelocity().horizontalLengthSquared() > 0.002d
                        ? "animation.example.walk"
                        : "animation.example.idle"))));
    }

    @Override
    public void registerMultipartParts(GeoMultipartPartRegistrar registrar) {
        registrar.track("head");
        registrar.trackDetailed("left_arm");
        registrar.trackDetailed("right_arm");
    }

    @Override
    public Identifier getMultipartModelResource() {
        return MODEL;
    }
}
