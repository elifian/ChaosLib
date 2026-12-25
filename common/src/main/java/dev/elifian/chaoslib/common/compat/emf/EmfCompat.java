package dev.elifian.chaoslib.common.compat.emf;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.engine.ChaosEngine;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.Services;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Entity Model Features: the models it replaced, posed per block entity the way its render hooks pose them. ChaosLib
 * reads EMF 3.3; a root of any other EMF version, or of one whose internals fail to link, counts as
 * {@link Kind#UNREADABLE}. The posing methods take a part {@link #posed} accepts; render thread.
 */
@ClientOnly
public final class EmfCompat {
    private static final String MOD_ID = "entity_model_features";
    private static final boolean LOADED = Services.PLATFORM.isModLoaded(MOD_ID);
    private static final boolean SUPPORTED = LOADED && Services.PLATFORM.modVersion(MOD_ID).startsWith("3.3.");
    // A variant no root has, which makes the posed draw ask for a new one after a failed call.
    private static final int NO_VARIANT = -1;
    private static volatile boolean broken;

    /** What EMF made of a layer's root. */
    public enum Kind {
        /** Not a root EMF built. */
        NONE,
        /** A root EMF built, which ChaosLib bakes per variant and texture and poses through EMF. */
        POSED,
        /** A root of an EMF version ChaosLib cannot read. */
        UNREADABLE
    }

    private EmfCompat() {
    }

    /** Whether EMF's internals failed to link this session, which leaves every root it replaced unreadable. */
    public static boolean failed() {
        return broken;
    }

    /** What EMF made of a root that is not vanilla's own class. */
    public static Kind kind(ModelPart root) {
        if (!LOADED) return Kind.NONE;
        if (!SUPPORTED || broken) return Kind.UNREADABLE;
        try {
            return EmfModels.replaced(root) ? Kind.POSED : Kind.NONE;
        } catch (LinkageError error) {
            fail(error);
            return Kind.UNREADABLE;
        }
    }

    /** Whether EMF built the part, so the posing methods take it. */
    public static boolean posed(ModelPart part) {
        if (!SUPPORTED || broken) return false;
        try {
            return EmfModels.posed(part);
        } catch (LinkageError error) {
            fail(error);
            return false;
        }
    }

    /** Whether the root of the part picks model variants by rules, which a block entity at rest asks again on {@link #variantDue}. */
    public static boolean varies(ModelPart part) {
        try {
            return EmfModels.varies(part);
        } catch (LinkageError error) {
            fail(error);
            return false;
        }
    }

    /** Whether EMF forgets the block entity's model variant this tick and picks it again at its next render. */
    public static boolean variantDue(BlockEntity blockEntity) {
        try {
            return EmfModels.variantDue(blockEntity);
        } catch (LinkageError error) {
            fail(error);
            return false;
        }
    }

    /** Whether the root of the part runs animations of its own, which change its pose while its inputs rest. */
    public static boolean animated(ModelPart part) {
        try {
            return EmfModels.animated(part);
        } catch (LinkageError error) {
            fail(error);
            return false;
        }
    }

    /**
     * The model variant EMF draws the block entity with, picked as its render hook picks it; the root's parts take that
     * variant's shape.
     */
    public static int variant(BlockEntity blockEntity, ModelPart part) {
        try {
            return EmfModels.variant(blockEntity, part);
        } catch (LinkageError error) {
            fail(error);
            return NO_VARIANT;
        }
    }

    /**
     * Poses the root of the part for the block entity as a render of it does: mounts its render state, runs inputs, which
     * set the parts as the vanilla renderer does, then EMF's animation. Returns the model variant posed.
     */
    public static int animate(BlockEntity blockEntity, ModelPart part, Runnable inputs) {
        try {
            return EmfModels.animate(blockEntity, part, inputs);
        } catch (LinkageError error) {
            fail(error);
            return NO_VARIANT;
        }
    }

    /**
     * Poses the root as {@link #animate} does and answers whether the animation of the variant it shows reads only the
     * vanilla inputs, so its pose changes only when they do.
     */
    public static boolean inputsOnly(BlockEntity blockEntity, ModelPart part, Runnable inputs) {
        try {
            return EmfModels.inputsOnly(blockEntity, part, inputs);
        } catch (LinkageError error) {
            fail(error);
            return false;
        }
    }

    /** The root EMF built a part under, for a part {@link #posed} takes. */
    public static ModelPart root(ModelPart part) {
        try {
            return EmfModels.rootPart(part);
        } catch (LinkageError error) {
            fail(error);
            return part;
        }
    }

    /** The texture file the part and its children draw with in place of the renderer's, null for the renderer's. */
    public static @Nullable ResourceLocation texture(ModelPart part) {
        try {
            return EmfModels.texture(part);
        } catch (LinkageError error) {
            fail(error);
            return null;
        }
    }

    /**
     * Turns the integration off for the session after EMF's internals failed to link: replaced roots then count as
     * {@link Kind#UNREADABLE}, and the engine hands every block entity back to be admitted again under that answer.
     */
    private static void fail(LinkageError error) {
        if (broken) return;
        broken = true;
        ChaosLib.LOGGER.error("Entity Model Features {} changed the internals ChaosLib reads; its models keep their renderers", Services.PLATFORM.modVersion(MOD_ID), error);
        ChaosEngine.handBack();
    }
}
