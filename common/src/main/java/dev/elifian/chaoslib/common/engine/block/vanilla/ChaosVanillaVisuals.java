package dev.elifian.chaoslib.common.engine.block.vanilla;

import dev.elifian.chaoslib.common.api.block.ChaosBlockEntityVisual;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
//#if MC >= 26.3
//$$ import net.minecraft.world.level.block.entity.BlockEntityTypes;
//#endif

/** The built-in visuals of vanilla block entity types and their reload. Render thread only. */
@ClientOnly
public final class ChaosVanillaVisuals {
    private static boolean registered;

    /** Why a built-in visual leaves its whole type to another renderer. */
    public enum Holdout {
        /** Another mod registered its own renderer for the type. */
        RENDERER,
        /** Another mod changed the model. */
        MODEL,
        /** Entity Model Features replaced the model in a version ChaosLib cannot read. */
        EMF_VERSION,
        /** Entity Texture Features is loaded in a version ChaosLib cannot ask for its textures. */
        TEXTURE_MOD
    }

    private ChaosVanillaVisuals() {
    }

    /** Whether {@code visual} is one of the built-in visuals of vanilla types. */
    public static boolean builtIn(@Nullable ChaosBlockEntityVisual<?> visual) {
        return visual instanceof ChaosVanillaVisual<?, ?>;
    }

    /** Why {@code visual} leaves {@code type} to another renderer; null when it takes the type over or is not built in. */
    public static @Nullable Holdout holdout(ChaosBlockEntityVisual<?> visual, BlockEntityType<?> type, BlockState state) {
        if (!(visual instanceof ChaosVanillaVisual<?, ?> vanilla)) return null;
        BlockEntity sample = type.create(BlockPos.ZERO, state);
        return sample == null ? null : vanilla.holdout(sample);
    }

    /** Asks texture mods again for the looks that can change; render thread, once per tick. */
    public static void watchLooks() {
        ChaosVanillaVisual.watchLooks();
    }

    /** Registers every built-in visual once, on the render thread that {@link ChaosBlockEntityVisual#register} asserts. */
    public static void register() {
        if (registered) return;
        registered = true;
        registerTypes();
    }

    /** Drops the baked models after a resource reload moved the atlas sprites; the reload admits the block entities again. */
    public static void clearModels() {
        ChaosVanillaVisual.clearModels();
        ChaosChestVisual.resetCalendar();
    }

    /** Lets go of the looks of the block entities of the level the player left. */
    public static void forgetLevel() {
        ChaosVanillaVisual.forgetLevel();
    }

    //#if MC >= 26.3
    //$$ private static void registerTypes() {
        //$$ ChaosChestVisual.registerVanilla(BlockEntityTypes.CHEST);
        //$$ ChaosChestVisual.registerVanilla(BlockEntityTypes.TRAPPED_CHEST);
        //$$ ChaosChestVisual.registerVanilla(BlockEntityTypes.ENDER_CHEST);
        //$$ ChaosBlockEntityVisual.register(BlockEntityTypes.SHULKER_BOX, new ChaosShulkerBoxVisual());
        //$$ ChaosBlockEntityVisual.register(BlockEntityTypes.BELL, new ChaosBellVisual());
        //$$ ChaosBlockEntityVisual.register(BlockEntityTypes.SKULL, new ChaosSkullVisual());
    //$$ }
    //#else
    private static void registerTypes() {
        ChaosChestVisual.registerVanilla(BlockEntityType.CHEST);
        ChaosChestVisual.registerVanilla(BlockEntityType.TRAPPED_CHEST);
        ChaosChestVisual.registerVanilla(BlockEntityType.ENDER_CHEST);
        ChaosBlockEntityVisual.register(BlockEntityType.SHULKER_BOX, new ChaosShulkerBoxVisual());
        ChaosBlockEntityVisual.register(BlockEntityType.BED, new ChaosBedVisual());
        ChaosBlockEntityVisual.register(BlockEntityType.BELL, new ChaosBellVisual());
        ChaosBlockEntityVisual.register(BlockEntityType.SKULL, new ChaosSkullVisual());
        ChaosBlockEntityVisual.register(BlockEntityType.SIGN, new ChaosSignVisual(ChaosSignVisual.Family.SIGN));
        ChaosBlockEntityVisual.register(BlockEntityType.HANGING_SIGN, new ChaosSignVisual(ChaosSignVisual.Family.HANGING));
    }
    //#endif
}
