package dev.elifian.chaoslib.common.client.animation;

import dev.elifian.chaoslib.common.molang.MolangRuntime;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record GeoAnimationData(Map<String, AnimationClip> animations, Format format) {
    public GeoAnimationData(Map<String, AnimationClip> animations) {
        this(animations, Format.BEDROCK);
    }

    public @Nullable AnimationClip get(String name) {
        return this.animations.get(name);
    }

    public record AnimationClip(boolean loop, float lengthSeconds, Map<String, BoneAnimation> bones) {
    }

    public record BoneAnimation(@Nullable Channel position, @Nullable Channel rotation, @Nullable Channel scale, RelativeTo relativeTo) {
        public BoneAnimation(@Nullable Channel position, @Nullable Channel rotation, @Nullable Channel scale) {
            this(position, rotation, scale, RelativeTo.LOCAL);
        }

        public boolean hasNonLocalRelativeTo() {
            return this.relativeTo.position() != Space.LOCAL
                    || this.relativeTo.rotation() != Space.LOCAL
                    || this.relativeTo.scale() != Space.LOCAL;
        }
    }

    public static final class Channel {
        private final @Nullable VectorExpression constantValue;
        private final List<Keyframe> keyframes;
        private int lastKeyframe = 1;

        private Channel(@Nullable VectorExpression constantValue, List<Keyframe> keyframes) {
            this.constantValue = constantValue;
            this.keyframes = keyframes;
        }

        public static Channel constant(VectorExpression constantValue) {
            return new Channel(constantValue, List.of());
        }

        public static Channel keyframes(List<Keyframe> keyframes) {
            ArrayList<Keyframe> sorted = new ArrayList<>(keyframes);
            sorted.sort(Comparator.comparingDouble(Keyframe::timeSeconds));
            return new Channel(null, List.copyOf(sorted));
        }

        public @Nullable VectorExpression constantValue() {
            return this.constantValue;
        }

        public List<Keyframe> keyframes() {
            return this.keyframes;
        }

        public boolean isConstant() {
            return this.constantValue != null;
        }

        public boolean isEmpty() {
            return this.constantValue == null && this.keyframes.isEmpty();
        }

        int lastKeyframe() {
            return this.lastKeyframe;
        }

        void rememberKeyframe(int index) {
            this.lastKeyframe = index;
        }

        @Override
        public boolean equals(Object other) {
            return this == other || other instanceof Channel channel
                    && Objects.equals(this.constantValue, channel.constantValue)
                    && this.keyframes.equals(channel.keyframes);
        }

        @Override
        public int hashCode() {
            return 31 * Objects.hashCode(this.constantValue) + this.keyframes.hashCode();
        }
    }

    public record Keyframe(
            float timeSeconds,
            VectorExpression pre,
            VectorExpression post,
            VectorExpression leftBezier,
            VectorExpression rightBezier,
            LerpMode lerpMode,
            @Nullable Easing easing
    ) {
    }

    public record Easing(String type, List<MolangRuntime.MolangExpression> args) {
        public Easing {
            args = List.copyOf(args);
        }
    }

    public record RelativeTo(Space position, Space rotation, Space scale) {
        public static final RelativeTo LOCAL = new RelativeTo(Space.LOCAL, Space.LOCAL, Space.LOCAL);
    }

    public static final class VectorExpression {
        private final MolangRuntime.MolangExpression x;
        private final MolangRuntime.MolangExpression y;
        private final MolangRuntime.MolangExpression z;
        private final GeoAnimationRuntime.@Nullable Vector3 constantVector;

        public VectorExpression(MolangRuntime.MolangExpression x, MolangRuntime.MolangExpression y, MolangRuntime.MolangExpression z) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.constantVector = MolangRuntime.isConstant(x) && MolangRuntime.isConstant(y)
                    && MolangRuntime.isConstant(z)
                    ? new GeoAnimationRuntime.Vector3(
                            (float) MolangRuntime.constantValue(x).asNumber(),
                            (float) MolangRuntime.constantValue(y).asNumber(),
                            (float) MolangRuntime.constantValue(z).asNumber())
                    : null;
        }

        public static VectorExpression constant(double x, double y, double z) {
            return new VectorExpression(MolangRuntime.constant(x), MolangRuntime.constant(y), MolangRuntime.constant(z));
        }

        public MolangRuntime.MolangExpression x() {
            return this.x;
        }

        public MolangRuntime.MolangExpression y() {
            return this.y;
        }

        public MolangRuntime.MolangExpression z() {
            return this.z;
        }

        GeoAnimationRuntime.@Nullable Vector3 constantVector() {
            return this.constantVector;
        }

        @Override
        public boolean equals(Object other) {
            return this == other || other instanceof VectorExpression vector && this.x.equals(vector.x) && this.y.equals(vector.y) && this.z.equals(vector.z);
        }

        @Override
        public int hashCode() {
            return 31 * (31 * this.x.hashCode() + this.y.hashCode()) + this.z.hashCode();
        }
    }

    public enum LerpMode {
        LINEAR,
        SMOOTH,
        BEZIER,
        STEP
    }

    public enum Format {
        BEDROCK,
        GECKOLIB
    }

    public enum Space {
        LOCAL,
        ENTITY
    }
}
