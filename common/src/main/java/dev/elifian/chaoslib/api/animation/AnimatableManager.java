package dev.elifian.chaoslib.api.animation;

import dev.elifian.chaoslib.api.animatable.GeoAnimatable;

import java.util.ArrayList;
import java.util.List;
import java.util.Collections;

/**
 * Owns the animation controllers registered for one animatable instance and coordinates their
 * per-tick processing.
 *
 * <p>This is the runtime bridge between a {@link GeoAnimatable} and its declared
 * {@link AnimationController} set. It builds the controller list once, exposes playback-oriented
 * views for render backends, and advances every controller against the current
 * {@link AnimationState}.</p>
 */
public final class AnimatableManager<T extends GeoAnimatable> {
    private final List<AnimationController<T>> controllers;
    private final List<AnimationPlaybackController<T>> playbackControllers;
    private final List<AnimationController<T>> controllerView;
    private final List<AnimationPlaybackController<T>> playbackControllerView;
    private final AnimationController<T> triggeredController;
    private boolean triggeredControllerActive;

    private AnimatableManager(T animatable, List<AnimationController<T>> controllers) {
        this.triggeredController = new AnimationController<T>(animatable, 0, state -> PlayState.CONTINUE)
                .priority(Integer.MAX_VALUE)
                .blendMode(AnimationPlaybackController.BlendMode.ADDITIVE);
        this.controllers = new ArrayList<>(controllers);
        ArrayList<AnimationPlaybackController<T>> playbackControllers = new ArrayList<>(this.controllers.size() + 1);
        playbackControllers.addAll(this.controllers);
        this.playbackControllers = playbackControllers;
        this.controllerView = Collections.unmodifiableList(this.controllers);
        this.playbackControllerView = Collections.unmodifiableList(this.playbackControllers);
    }

    public static <T extends GeoAnimatable> AnimatableManager<T> create(T animatable) {
        RegistrarImpl<T> registrar = new RegistrarImpl<>();
        animatable.registerControllers(registrar);
        return new AnimatableManager<>(animatable, registrar.controllers);
    }

    public List<AnimationController<T>> getControllers() {
        return this.controllerView;
    }

    public List<AnimationPlaybackController<T>> getPlaybackControllers() {
        return this.playbackControllerView;
    }

    public void process(AnimationState<T> state) {
        for (AnimationController<T> controller : this.controllers) {
            controller.process(state);
        }
    }

    public void triggerAnimation(RawAnimation animation) {
        triggerAnimation(animation, AnimationPlaybackController.BlendMode.ADDITIVE);
    }

    public void triggerAnimation(RawAnimation animation, AnimationPlaybackController.BlendMode blendMode) {
        if (!this.triggeredControllerActive) {
            this.triggeredControllerActive = true;
            this.controllers.add(this.triggeredController);
            this.playbackControllers.add(this.triggeredController);
        }
        this.triggeredController.blendMode(blendMode).trigger(animation);
    }

    /**
     * Collects controllers declared by an animatable during manager creation.
     */
    public interface ControllerRegistrar {
        <T extends GeoAnimatable> void add(AnimationController<T> controller);
    }

    private static final class RegistrarImpl<T extends GeoAnimatable> implements ControllerRegistrar {
        private final List<AnimationController<T>> controllers = new ArrayList<>();

        @Override
        @SuppressWarnings("unchecked")
        public <A extends GeoAnimatable> void add(AnimationController<A> controller) {
            this.controllers.add((AnimationController<T>) controller);
        }
    }
}
