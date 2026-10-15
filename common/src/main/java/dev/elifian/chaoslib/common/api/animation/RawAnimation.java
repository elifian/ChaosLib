package dev.elifian.chaoslib.common.api.animation;

import dev.elifian.chaoslib.common.api.ChaosApi;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Immutable sequence of animation clips. */
@ChaosApi.Since("2.2.0")
public final class RawAnimation {
    private static final Map<Stage, RawAnimation> SINGLE_STAGE_CACHE = new ConcurrentHashMap<>();
    private final List<Stage> stages;
    private final int hashCode;

    private RawAnimation(List<Stage> stages) {
        this.stages = List.copyOf(stages);
        this.hashCode = Objects.hash(this.stages);
    }

    public static Builder begin() {
        return new Builder();
    }

    public static RawAnimation fromStages(Collection<Stage> stages) {
        return new RawAnimation(List.copyOf(stages));
    }

    public RawAnimation thenLoop(String animationName) {
        if (this.stages.isEmpty()) {
            return singleStage(animationName, PlaybackMode.LOOP);
        }
        ArrayList<Stage> combinedStages = new ArrayList<>(this.stages);
        combinedStages.add(new Stage(animationName, PlaybackMode.LOOP));
        return new RawAnimation(combinedStages);
    }

    public RawAnimation thenPlay(String animationName) {
        if (this.stages.isEmpty()) {
            return singleStage(animationName, PlaybackMode.PLAY_ONCE);
        }
        ArrayList<Stage> combinedStages = new ArrayList<>(this.stages);
        combinedStages.add(new Stage(animationName, PlaybackMode.PLAY_ONCE));
        return new RawAnimation(combinedStages);
    }

    public RawAnimation thenPlayAndHold(String animationName) {
        if (this.stages.isEmpty()) {
            return singleStage(animationName, PlaybackMode.PLAY_AND_HOLD);
        }
        ArrayList<Stage> combinedStages = new ArrayList<>(this.stages);
        combinedStages.add(new Stage(animationName, PlaybackMode.PLAY_AND_HOLD));
        return new RawAnimation(combinedStages);
    }

    public List<Stage> getStages() {
        return this.stages;
    }

    public boolean isEmpty() {
        return this.stages.isEmpty();
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof RawAnimation rawAnimation)) {
            return false;
        }
        if (this.hashCode != rawAnimation.hashCode) {
            return false;
        }
        return this.stages.equals(rawAnimation.stages);
    }

    @Override
    public int hashCode() {
        return this.hashCode;
    }

    public record Stage(String animationName, PlaybackMode playbackMode) {
    }

    public enum PlaybackMode {
        LOOP,
        PLAY_ONCE,
        PLAY_AND_HOLD
    }

    private static RawAnimation singleStage(String animationName, PlaybackMode playbackMode) {
        Stage stage = new Stage(animationName, playbackMode);
        RawAnimation cached = SINGLE_STAGE_CACHE.get(stage);
        return cached != null
                ? cached
                : SINGLE_STAGE_CACHE.computeIfAbsent(stage, key -> new RawAnimation(List.of(key)));
    }

    public static final class Builder {
        private final List<Stage> stages = new ArrayList<>();

        public RawAnimation thenLoop(String animationName) {
            if (this.stages.isEmpty()) {
                return singleStage(animationName, PlaybackMode.LOOP);
            }
            this.stages.add(new Stage(animationName, PlaybackMode.LOOP));
            return new RawAnimation(this.stages);
        }

        public RawAnimation thenPlay(String animationName) {
            if (this.stages.isEmpty()) {
                return singleStage(animationName, PlaybackMode.PLAY_ONCE);
            }
            this.stages.add(new Stage(animationName, PlaybackMode.PLAY_ONCE));
            return new RawAnimation(this.stages);
        }

        public RawAnimation thenPlayAndHold(String animationName) {
            if (this.stages.isEmpty()) {
                return singleStage(animationName, PlaybackMode.PLAY_AND_HOLD);
            }
            this.stages.add(new Stage(animationName, PlaybackMode.PLAY_AND_HOLD));
            return new RawAnimation(this.stages);
        }
    }
}
