package dev.elifian.chaoslib.common.engine.block.vanilla;

import dev.elifian.chaoslib.common.compat.emf.EmfCompat;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import org.jetbrains.annotations.Nullable;

/**
 * When a built-in visual may take a vanilla type over from its renderer: a mod that replaced the renderer or the model
 * of the type keeps drawing it, since one shared model would drop what that mod changed.
 */
@ClientOnly
final class ChaosVanillaTakeover {
    private ChaosVanillaTakeover() {
    }

    // Exact class: a subclass or wrapper of the vanilla renderer draws something the visual does not.
    static boolean isVanillaRenderer(@Nullable Object renderer, Class<?> vanillaClass) {
        return renderer != null && renderer.getClass() == vanillaClass;
    }

    /** Where a visual takes its models from this reload; later constants win when a visual bakes several layers. */
    enum ModelSource {
        /** Vanilla roots, baked from the layer. */
        LAYER,
        /** Roots Entity Model Features replaced, baked from the renderer's parts and posed through EMF. */
        EMF,
        /** Roots of an Entity Model Features version ChaosLib cannot read. */
        EMF_VERSION,
        /** Another mod changed the model in a way the visual cannot read. */
        FOREIGN_MODEL;

        static ModelSource of(ModelPart root, List<String> partNames) {
            if (root.getClass() != ModelPart.class) {
                return switch (EmfCompat.kind(root)) {
                    case NONE -> FOREIGN_MODEL;
                    case POSED -> EMF;
                    case UNREADABLE -> EMF_VERSION;
                };
            }
            for (String name : partNames) {
                if (!root.hasChild(name)) return FOREIGN_MODEL;
            }
            return LAYER;
        }

        ModelSource and(ModelSource other) {
            return this.compareTo(other) >= 0 ? this : other;
        }
    }
}
