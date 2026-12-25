package dev.elifian.chaoslib.common.compat.emf;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;
import traben.entity_model_features.EMF;
import traben.entity_model_features.EMFAnimationApi;
import traben.entity_model_features.models.animation.EMFAnimationHandler;
import traben.entity_model_features.models.animation.state.EMFEntityRenderState;
import traben.entity_model_features.models.animation.state.EMFState;
import traben.entity_model_features.models.parts.EMFModelPart;
import traben.entity_model_features.models.parts.EMFModelPartRoot;
import traben.entity_texture_features.config.ETFConfig;
import traben.entity_texture_features.features.state.ETFEntityRenderState;
import traben.entity_texture_features.features.state.ETFState;
import traben.entity_texture_features.utils.ETFEntity;

/** EMF 3.3 roots read for {@link EmfCompat}. */
@ClientOnly
final class EmfModels {
    private static final Pattern NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*(?:\\.[A-Za-z_][A-Za-z0-9_]*)?(\\s*\\()?");
    private static final Pattern PART_VALUE = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*\\.(?:rx|ry|rz|tx|ty|tz|sx|sy|sz|visible|visible_boxes)");
    // Methods of MethodRegistry whose value is not a function of their arguments.
    private static final Set<String> IMPURE_METHODS = Set.of("random", "randomb", "nbt", "print", "printb");
    private static final Set<String> STORES = Set.of("var", "varb", "global_var", "global_varb", "render");
    private static final Set<String> CONSTANTS = Set.of("pi", "true", "false");

    private EmfModels() {
    }

    static boolean replaced(ModelPart root) {
        return root instanceof EMFModelPartRoot;
    }

    static boolean posed(ModelPart part) {
        return part instanceof EMFModelPart;
    }

    static boolean animated(ModelPart part) {
        return root(part).containsCustomAnims;
    }

    static boolean varies(ModelPart part) {
        return root(part).variantTester != null;
    }

    // EMFModelPartRoot.checkIfShouldExpireEntity forgets the variant of an entity on the ticks its uuid hashes to, with
    // EMFMath.getTime's game time.
    static boolean variantDue(BlockEntity blockEntity) {
        ETFConfig.UpdateFrequency frequency = EMF.config().getConfig().modelUpdateFrequency;
        if (frequency == ETFConfig.UpdateFrequency.Never) return false;
        int delay = frequency.getDelay();
        UUID id = ((ETFEntity) blockEntity).etf$getUuid();
        return blockEntity.getLevel().getGameTime() % 27720 % delay == Math.abs(id.hashCode()) % delay;
    }

    // The root registers for variant checks at its first render, after the mount that checks; asked here, a new root
    // checks at once instead of at the next mount.
    static int variant(BlockEntity blockEntity, ModelPart part) {
        EMFModelPartRoot root = root(part);
        ETFEntityRenderState state = mount(blockEntity);
        try {
            root.oneTimeRunnable();
            EMFEntityRenderState emfState = EMFState.state();
            if (emfState != null) root.doVariantCheck(emfState);
            return root.currentModelVariant;
        } finally {
            unmount(state);
        }
    }

    // EMF keeps the handler of a variant inside the runnable it builds, so a hook added around one animation reads it.
    static boolean inputsOnly(BlockEntity blockEntity, ModelPart part, Runnable inputs) {
        EMFModelPartRoot root = root(part);
        EMFAnimationHandler[] handler = new EMFAnimationHandler[1];
        EMFAnimationApi.EMFAnimationHook hook = new EMFAnimationApi.EMFAnimationHook() {
            @Override
            public boolean onAnimationStart(AnimationContext context, boolean isCancelledByHook) {
                if (context.animatingModelRoot() == root) handler[0] = context.animationHandler();
                return true;
            }
        };
        EMFState.animationHooks.add(hook);
        try {
            animate(blockEntity, part, inputs);
        } finally {
            EMFState.animationHooks.remove(hook);
        }
        return handler[0] != null && handler[0].lines().stream().allMatch(EmfModels::inputsOnly);
    }

    // A line reads only constants, methods of their arguments and part values, which the vanilla inputs and lines run
    // before it set; variables keep values between renders and render variables read the world.
    private static boolean inputsOnly(EMFAnimationHandler.AnimLineData line) {
        if (line.isVar) return false;
        Matcher name = NAME.matcher(line.expression);
        while (name.find()) {
            String token = name.group();
            if (name.group(1) != null) {
                if (IMPURE_METHODS.contains(token.substring(0, token.indexOf('(')).strip())) return false;
            } else if (!CONSTANTS.contains(token) && !(PART_VALUE.matcher(token).matches() && !STORES.contains(token.substring(0, token.indexOf('.'))))) {
                return false;
            }
        }
        return true;
    }

    // EMFModelPartWithState.render runs these two calls before a part draws.
    static int animate(BlockEntity blockEntity, ModelPart part, Runnable inputs) {
        EMFModelPartRoot root = root(part);
        ETFEntityRenderState state = mount(blockEntity);
        try {
            inputs.run();
            root.oneTimeRunnable();
            root.animate();
            return root.currentModelVariant;
        } finally {
            unmount(state);
        }
    }

    // ETF's MixinBlockEntityRenderDispatcher mounts the state around BlockEntityRenderDispatcher.tryRender; mounting
    // runs EMF's variant check and counts the render its animation waits for.
    private static @Nullable ETFEntityRenderState mount(BlockEntity blockEntity) {
        ETFEntityRenderState state = ETFEntityRenderState.forEntity((ETFEntity) blockEntity);
        if (state != null) ETFState.mount(state);
        return state;
    }

    private static void unmount(@Nullable ETFEntityRenderState state) {
        if (state == null) return;
        ETFState.stackVerify(state);
        ETFState.unMount();
    }

    static @Nullable ResourceLocation texture(ModelPart part) {
        return part instanceof EMFModelPart emf ? emf.textureOverride : null;
    }

    /** {@link #root} typed as vanilla's part, so EmfCompat links while EMF is absent. */
    static ModelPart rootPart(ModelPart part) {
        return root(part);
    }

    private static EMFModelPartRoot root(ModelPart part) {
        return ((EMFModelPart) part).getRoot();
    }
}
