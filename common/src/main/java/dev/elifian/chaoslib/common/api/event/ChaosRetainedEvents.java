package dev.elifian.chaoslib.common.api.event;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.platform.ClientServices;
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
@ChaosApi.Removed(name = "onPartUse", descriptor = "(Ldev/elifian/chaoslib/common/api/event/ChaosRetainedEvents$PartUse;)V", since = "3.1.0", isStatic = true, replacement = "ChaosHitboxProvider.use")
@ChaosApi.Removed(name = "firePartUse", descriptor = "(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/player/Player;Ljava/lang/String;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;", since = "3.1.0", isStatic = true, replacement = "ChaosHitboxProvider.use")
@ChaosApi.Removed(name = "hasPartUseListeners", descriptor = "()Z", since = "3.1.0", isStatic = true, replacement = "ChaosHitboxProvider.use")
public final class ChaosRetainedEvents {
    private static final List<AnimationFinished> ANIMATION_FINISHED = new CopyOnWriteArrayList<>();
    private static final List<ColoredLightChanged> COLORED_LIGHT_CHANGED = new CopyOnWriteArrayList<>();

    private ChaosRetainedEvents() {
    }

    /** Link stub for mods built against 3.0; never fired. A block's part use goes to ChaosHitboxProvider.use. */
    @Deprecated(forRemoval = true)
    @FunctionalInterface
    public interface PartUse {
        InteractionResult onPartUse(Level level, BlockPos pos, BlockState state, Player player, String part, BlockHitResult hit);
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

    public static void onAnimationFinished(AnimationFinished listener) {
        ANIMATION_FINISHED.add(listener);
    }

    public static void onColoredLightChanged(ColoredLightChanged listener) {
        COLORED_LIGHT_CHANGED.add(listener);
    }

    /** Registers a listener invoked at each world render stage. Client side only. */
    public static void onRenderStage(ChaosWorldRenderStageListener listener) {
        ClientServices.RENDER_EVENTS.registerWorldRenderStageListener(listener);
    }

    public static void fireAnimationFinished(Level level, BlockPos pos, BlockState state, float cycle) {
        for (AnimationFinished listener : ANIMATION_FINISHED) listener.onAnimationFinished(level, pos, state, cycle);
    }

    public static void fireColoredLightChanged(Level level, BlockPos min, BlockPos max) {
        for (ColoredLightChanged listener : COLORED_LIGHT_CHANGED) listener.onColoredLightChanged(level, min, max);
    }
}
