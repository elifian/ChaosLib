package dev.elifian.chaoslib.common.engine.render;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.util.IdentifierUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector4f;

/**
 * The vanilla textures and clock the engine's texture mod looks draw with, shared by the engine scene and a shader pack
 * host: the armour glint of an enchanted layer and TheEndPortalRenderer's end gateway.
 */
@ClientOnly
public final class ChaosVanillaLooks {
    // The armour glint an enchanted armour layer draws with, and the scale of its texturing (ARMOR_ENTITY_GLINT_TEXTURING).
//#if MC >= 26.3
    //$$ public static final ResourceLocation GLINT_TEXTURE = IdentifierUtil.id("minecraft", "textures/misc/enchanted_glint_armor.png");
//#else
    public static final ResourceLocation GLINT_TEXTURE = IdentifierUtil.id("minecraft", "textures/misc/enchanted_glint_entity.png");
//#endif
    public static final float GLINT_SCALE = 0.16f;
    /** The end gateway's sky, which the engine draws as the run texture, and its portal layers, the effect mask. */
    public static final ResourceLocation END_SKY = IdentifierUtil.id("minecraft", "textures/environment/end_sky.png");
    public static final ResourceLocation END_PORTAL = IdentifierUtil.id("minecraft", "textures/entity/end_portal.png");

    private ChaosVanillaLooks() {
    }

    /**
     * Fills {@code target} with the glint's scroll in x and y, as RenderStateShard.setupGlintTexturing computes it from
     * Util.getMillis (System.nanoTime) and the glint speed, the glint strength in z and {@link #GLINT_SCALE} in w.
     */
    public static Vector4f glintParams(Vector4f target) {
        Options options = Minecraft.getInstance().options;
        long scroll = (long) (System.nanoTime() / 1_000_000L * options.glintSpeed().get() * 8.0);
        return target.set((scroll % 110000L) / 110000.0f, (scroll % 30000L) / 30000.0f, options.glintStrength().get().floatValue(), GLINT_SCALE);
    }
}
