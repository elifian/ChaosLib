package dev.elifian.chaoslib.common.client.animation;

import dev.elifian.chaoslib.common.api.render.ChaosRetainedRenderSettings;
import dev.elifian.chaoslib.common.api.animation.AnimationState;
import dev.elifian.chaoslib.common.api.animation.RawAnimation;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.molang.MolangQueryNames;
import dev.elifian.chaoslib.common.molang.MolangQueryProvider;
import dev.elifian.chaoslib.common.molang.MolangQueryProviders;
import dev.elifian.chaoslib.common.molang.MolangQueryResolvers;
import dev.elifian.chaoslib.common.molang.MolangRuntime;
import dev.elifian.chaoslib.common.molang.query.animation.MolangAnimationQueryProvider;
import dev.elifian.chaoslib.common.molang.query.animation.MolangAnimationQuerySource;
import dev.elifian.chaoslib.common.molang.query.block.MolangBlockQueryProvider;
import dev.elifian.chaoslib.common.molang.query.block.MolangPropertyAccess;
import dev.elifian.chaoslib.common.molang.query.bone.MolangBoneQueryProvider;
import dev.elifian.chaoslib.common.molang.query.entity.MolangEntityQueryProvider;
import dev.elifian.chaoslib.common.molang.query.item.MolangItemQueryProvider;
import dev.elifian.chaoslib.common.molang.query.player.MolangPlayerQueryProvider;
import dev.elifian.chaoslib.common.molang.query.scoreboard.MolangScoreboardQueryProvider;
import dev.elifian.chaoslib.common.molang.query.world.MolangWorldQueryProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

final class GeoAnimationMolangContext extends MolangRuntime.MutableContext
        implements MolangQueryProvider, MolangAnimationQuerySource {
    private static Function<Entity, MolangQueryProvider> renderQueryProviderFactory = ignored -> null;
    private static final List<String> BONE_QUERY_VALUES = List.of(
            MolangQueryNames.BONE_ORIGIN,
            MolangQueryNames.BONE_ROTATION,
            MolangQueryNames.BONE_ORIENTATION_MATRIX,
            MolangQueryNames.BONE_ORIENTATION_TRS,
            MolangQueryNames.BONE_AABB
    );
    private static final List<String> BONE_QUERY_CALLS = List.of(
            MolangQueryNames.GET_DEFAULT_BONE_PIVOT,
            MolangQueryNames.GET_LOCATOR_OFFSET,
            MolangQueryNames.GET_ROOT_LOCATOR_OFFSET
    );
    private MolangRuntime.MolangValue animTime = MolangRuntime.MolangValue.NULL;
    private MolangRuntime.MolangValue lifeTime = MolangRuntime.MolangValue.NULL;
    private @Nullable AnimationState<?> animationState;
    private @Nullable GeoAnimationData animationData;
    private @Nullable GeoBone currentBone;
    private Function<String, Optional<GeoBone>> boneResolver = ignored -> Optional.empty();
    private MolangQueryProvider sharedQueryProvider = MolangQueryProviders.composite();
    private MolangQueryProvider boneQueryProvider = MolangQueryProviders.composite();

    GeoAnimationMolangContext() {
        withQueryResolver(MolangQueryResolvers.standard());
    }

    GeoAnimationMolangContext reset(float animTimeSeconds, double lifeTimeSeconds,
            @Nullable AnimationState<?> animationState, @Nullable GeoAnimationData animationData, Function<String,
            Optional<GeoBone>> boneResolver) {
        clearLocalState();
        this.animTime = MolangRuntime.MolangValue.number(animTimeSeconds);
        this.lifeTime = MolangRuntime.MolangValue.number(lifeTimeSeconds);
        this.animationState = animationState;
        this.animationData = animationData;
        this.currentBone = null;
        this.boneResolver = boneResolver;
        this.sharedQueryProvider = MolangQueryProviders.composite(
                new MolangAnimationQueryProvider(this),
                createEntityProvider(animationState),
                createWorldProvider(animationState),
                createPlayerProvider(animationState),
                createItemProvider(animationState),
                createRenderProvider(animationState),
                createScoreboardProvider(animationState),
                createBlockProvider(animationState)
        );
        this.boneQueryProvider = MolangQueryProviders.composite();
        seedScalarFrameQueries();
        return this;
    }

    GeoAnimationMolangContext withCurrentBone(@Nullable GeoBone currentBone) {
        this.currentBone = currentBone;
        this.boneQueryProvider = new MolangBoneQueryProvider(this.currentBone, this.boneResolver);
        return this;
    }

    @Override
    public MolangRuntime.MolangValue getQueryValue(String normalizedPath) {
        MolangRuntime.MolangValue boneValue = this.boneQueryProvider.getQueryValue(normalizedPath);
        return boneValue != null ? boneValue : this.sharedQueryProvider.getQueryValue(normalizedPath);
    }

    @Override
    public @Nullable MolangRuntime.MolangValue callQuery(String normalizedName, List<MolangRuntime.MolangValue> args) {
        MolangRuntime.MolangValue boneValue = this.boneQueryProvider.callQuery(normalizedName, args);
        return boneValue != null ? boneValue : this.sharedQueryProvider.callQuery(normalizedName, args);
    }

    @Override
    protected boolean shouldCacheQueryValue(String normalizedPath) {
        return !BONE_QUERY_VALUES.contains(normalizedPath);
    }

    @Override
    protected boolean shouldCacheQueryCall(String normalizedName, List<MolangRuntime.MolangValue> args) {
        return !BONE_QUERY_CALLS.contains(normalizedName);
    }

    @Override
    public double animTimeSeconds() {
        return this.animTime.asNumber();
    }

    @Override
    public double lifeTimeSeconds() {
        return this.lifeTime.asNumber();
    }

    @Override
    public double deltaTimeSeconds() {
        return ChaosRetainedRenderSettings.get().animationTickSeconds();
    }

    @Override
    public boolean allAnimationsFinished() {
        return animationCompletion().allFinished();
    }

    @Override
    public boolean anyAnimationFinished() {
        return animationCompletion().anyFinished();
    }

    @Override
    public double stateTimeSeconds() {
        if (this.animationState == null || this.animationState.getController() == null) {
            return 0.0d;
        }
        double elapsedTicks = this.animationState.getController().getAccumulatedAnimationTick()
                - this.animationState.getController().getAnimationStartedTick();
        return Math.max(0.0d, elapsedTicks / 20.0d);
    }

    private CompletionState animationCompletion() {
        if (this.animationState == null || this.animationState.getController() == null || this.animationData == null) {
            return CompletionState.NOT_FINISHED;
        }

        RawAnimation animation = this.animationState.getController().getCurrentAnimation();
        if (animation == null || animation.isEmpty()) {
            return CompletionState.NOT_FINISHED;
        }

        double remainingSeconds = stateTimeSeconds();
        boolean anyFinished = false;
        for (RawAnimation.Stage stage : animation.getStages()) {
            GeoAnimationData.AnimationClip clip = this.animationData.get(stage.animationName());
            if (clip == null) {
                continue;
            }

            double length = Math.max(clip.lengthSeconds(), 0.0f);
            if (stage.playbackMode() == RawAnimation.PlaybackMode.LOOP || clip.loop()) {
                return new CompletionState(anyFinished, false);
            }
            if (remainingSeconds >= length) {
                anyFinished = true;
                remainingSeconds -= length;
                continue;
            }
            return new CompletionState(anyFinished, false);
        }

        return new CompletionState(anyFinished, true);
    }

    private void seedScalarFrameQueries() {
        cacheQueryValueNormalized(MolangQueryNames.ANIM_TIME, this.animTime);
        cacheQueryValueNormalized(MolangQueryNames.LIFE_TIME, this.lifeTime);
        cacheQueryValueNormalized(MolangQueryNames.DELTA_TIME,
                MolangRuntime.MolangValue.number(ChaosRetainedRenderSettings.get().animationTickSeconds()));
    }

    private static @Nullable MolangQueryProvider createEntityProvider(@Nullable AnimationState<?> animationState) {
        if (animationState == null) {
            return null;
        }
        Object animatable = animationState.getAnimatable();
        return animatable instanceof Entity entity ? new MolangEntityQueryProvider<>(entity, animationState) : null;
    }

    private static @Nullable MolangQueryProvider createWorldProvider(@Nullable AnimationState<?> animationState) {
        if (animationState == null) {
            return null;
        }
        Object animatable = animationState.getAnimatable();
        if (animatable instanceof Entity entity) {
            return new MolangWorldQueryProvider(entity.level());
        }
        if (animatable instanceof BlockEntity blockEntity) {
            return new MolangWorldQueryProvider(blockEntity.getLevel());
        }
        return null;
    }

    private static @Nullable MolangQueryProvider createPlayerProvider(@Nullable AnimationState<?> animationState) {
        if (animationState == null) {
            return null;
        }
        Object animatable = animationState.getAnimatable();
        return animatable instanceof Player player ? new MolangPlayerQueryProvider(player) : null;
    }

    private static @Nullable MolangQueryProvider createItemProvider(@Nullable AnimationState<?> animationState) {
        if (animationState == null) {
            return null;
        }
        Object animatable = animationState.getAnimatable();
        return animatable instanceof LivingEntity living ? new MolangItemQueryProvider(living) : null;
    }

    private static @Nullable MolangQueryProvider createRenderProvider(@Nullable AnimationState<?> animationState) {
        if (animationState == null) {
            return null;
        }
        Object animatable = animationState.getAnimatable();
        return animatable instanceof Entity entity ? renderQueryProviderFactory.apply(entity) : null;
    }

    private static @Nullable MolangQueryProvider createScoreboardProvider(@Nullable AnimationState<?> animationState) {
        if (animationState == null) {
            return null;
        }
        Object animatable = animationState.getAnimatable();
        return animatable instanceof Entity entity ? new MolangScoreboardQueryProvider(entity) : null;
    }

    private static @Nullable MolangQueryProvider createBlockProvider(@Nullable AnimationState<?> animationState) {
        if (animationState == null) {
            return null;
        }
        Object animatable = animationState.getAnimatable();
        if (!(animatable instanceof BlockEntity blockEntity)) {
            return null;
        }
        return new MolangBlockQueryProvider(blockEntity, animatable instanceof MolangPropertyAccess access ? access
                : null);
    }

    static void setRenderQueryProviderFactory(Function<Entity, MolangQueryProvider> factory) {
        renderQueryProviderFactory = factory == null ? ignored -> null : factory;
    }

    private record CompletionState(boolean anyFinished, boolean allFinished) {
        private static final CompletionState NOT_FINISHED = new CompletionState(false, false);
    }
}
