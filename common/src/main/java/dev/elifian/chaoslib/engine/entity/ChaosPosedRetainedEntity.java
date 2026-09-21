package dev.elifian.chaoslib.engine.entity;

/**
 * A {@link ChaosRetainedEntity} whose animation state is a single {@link ChaosRetainedEntityPose} value, shared
 * verbatim between the retained GPU mesh and the instance's own hitbox controller.
 *
 * <p>This is purely a typed accessor - controller registration stays ordinary GeckoLib-style
 * {@code registerControllers}, migrated as-is. The one adjustment for retained rendering is that the
 * predicate should read {@link #currentPose()} instead of re-deriving the same decision a second time
 * (e.g. {@code state.setAndContinue(this.currentPose().clip())}); otherwise the drawn mesh and the hitbox
 * can end up disagreeing about which pose is active. Exposing {@link #currentPose()} also lets a
 * {@code dev.elifian.chaoslib.engine.render.ChaosPosedRetainedEntityRenderer} pick the state and pose
 * accessors up automatically, instead of the renderer spelling out its own
 * {@code .state(Entity::currentPose)}.
 */
public interface ChaosPosedRetainedEntity extends ChaosRetainedEntity {
    /** The single source of truth for this instance's animation state. */
    ChaosRetainedEntityPose currentPose();
}
