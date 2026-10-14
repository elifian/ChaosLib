package dev.elifian.chaoslib.common.api.event;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.platform.Services;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStageListener;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Global listeners for retained-block events. Listeners are called on the thread that raises the event
 * (server or client main thread, or the render thread for render stages) and must not block.
 */
@ChaosApi.Since("2.2.0")
public final class ChaosRetainedEvents {
    private static final List<PartUse> PART_USE = new CopyOnWriteArrayList<>();
    private static final List<AnimationFinished> ANIMATION_FINISHED = new CopyOnWriteArrayList<>();
    private static final List<ColoredLightChanged> COLORED_LIGHT_CHANGED = new CopyOnWriteArrayList<>();

    private ChaosRetainedEvents() {
    }

    /** A player used a retained block; part is the resolved interaction part or null. */
    @FunctionalInterface
    public interface PartUse {
        /** Returns {@link InteractionResult#PASS} to let other listeners and the block handle the use. */
        InteractionResult onPartUse(Level level, BlockPos pos, BlockState state, Player player, String part,
                BlockHitResult hit);
    }

    /** A triggered retained-block animation reached its target cycle. Client side only. */
    @FunctionalInterface
    public interface AnimationFinished {
        void onAnimationFinished(Level level, BlockPos pos, BlockState state, float cycle);
    }

    /** Coloured light inside the given inclusive block bounds changed. Client side only. */
    @FunctionalInterface
    public interface ColoredLightChanged {
        void onColoredLightChanged(Level level, BlockPos min, BlockPos max);
    }

    public static void onPartUse(PartUse listener) {
        PART_USE.add(listener);
    }

    public static void onAnimationFinished(AnimationFinished listener) {
        ANIMATION_FINISHED.add(listener);
    }

    public static void onColoredLightChanged(ColoredLightChanged listener) {
        COLORED_LIGHT_CHANGED.add(listener);
    }

    /** Registers a listener invoked at each world render stage. Client side only. */
    public static void onRenderStage(ChaosWorldRenderStageListener listener) {
        Services.RENDER_EVENTS.registerWorldRenderStageListener(listener);
    }

    /** Fires {@link PartUse}; returns the first non-PASS result or PASS. */
    public static InteractionResult firePartUse(
            Level level, BlockPos pos, BlockState state, Player player, String part, BlockHitResult hit) {
        for (PartUse listener : PART_USE) {
            InteractionResult result = listener.onPartUse(level, pos, state, player, part, hit);
            if (result != InteractionResult.PASS) {
                return result;
            }
        }
        return InteractionResult.PASS;
    }

    public static void fireAnimationFinished(Level level, BlockPos pos, BlockState state, float cycle) {
        for (AnimationFinished listener : ANIMATION_FINISHED) {
            listener.onAnimationFinished(level, pos, state, cycle);
        }
    }

    public static void fireColoredLightChanged(Level level, BlockPos min, BlockPos max) {
        for (ColoredLightChanged listener : COLORED_LIGHT_CHANGED) {
            listener.onColoredLightChanged(level, min, max);
        }
    }

    public static boolean hasPartUseListeners() {
        return !PART_USE.isEmpty();
    }
}
