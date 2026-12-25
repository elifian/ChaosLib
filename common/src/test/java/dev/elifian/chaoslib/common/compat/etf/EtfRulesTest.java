package dev.elifian.chaoslib.common.compat.etf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTextures.Layer;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTextures.Look;
import dev.elifian.chaoslib.common.util.IdentifierUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

final class EtfRulesTest {
    private static final ResourceLocation NORMAL = IdentifierUtil.id("minecraft", "textures/entity/chest/normal.png");
    private static final ResourceLocation NORMAL2 = IdentifierUtil.id("minecraft", "textures/entity/chest/normal2.png");
    private static final ResourceLocation NORMAL_GLOW = IdentifierUtil.id("minecraft", "textures/entity/chest/normal_e.png");
    private static final ResourceLocation NORMAL_ENCHANT = IdentifierUtil.id("minecraft", "textures/entity/chest/normal_enchant.png");

    @Test
    void aTextureEtfLeavesAloneKeepsTheVanillaLook() {
        assertNull(EtfRules.look(NORMAL, NORMAL, null, false, null, Layer.VANILLA));
    }

    @Test
    void aRandomVariantIsDrawnWithItsOwnTexture() {
        assertEquals(new Look(NORMAL2, null, false, null, Layer.VANILLA), EtfRules.look(NORMAL, NORMAL2, null, false, null, Layer.VANILLA));
    }

    @Test
    void anEmissiveTextureKeepsItsBrightMode() {
        assertEquals(new Look(NORMAL, NORMAL_GLOW, true, null, Layer.VANILLA), EtfRules.look(NORMAL, NORMAL, NORMAL_GLOW, true, null, Layer.VANILLA));
    }

    @Test
    void brightModeWithoutAGlowLayerIsNoLookOfItsOwn() {
        assertNull(EtfRules.look(NORMAL, NORMAL, null, true, null, Layer.VANILLA));
    }

    @Test
    void anEnchantedOrOverriddenTextureIsDrawnWithItsLook() {
        assertEquals(new Look(NORMAL, null, false, NORMAL_ENCHANT, Layer.VANILLA), EtfRules.look(NORMAL, NORMAL, null, false, NORMAL_ENCHANT, Layer.VANILLA));
        assertEquals(new Look(NORMAL, null, false, null, Layer.END_GATEWAY), EtfRules.look(NORMAL, NORMAL, null, false, null, Layer.END_GATEWAY));
    }

    @Test
    void everyRenderLayerOverrideHasALayer() {
        assertEquals(Layer.VANILLA, EtfRules.layer(null));
        assertEquals(Layer.TRANSLUCENT, EtfRules.layer("TRANSLUCENT"));
        assertEquals(Layer.END_GATEWAY, EtfRules.layer("END"));
        assertEquals(Layer.OUTLINE, EtfRules.layer("OUTLINE"));
        //#if MC >= 26.3
        //$$ assertEquals(Layer.TRANSLUCENT, EtfRules.layer("TRANSLUCENT_CULL"));
        //#else
        assertEquals(Layer.TRANSLUCENT_CULL, EtfRules.layer("TRANSLUCENT_CULL"));
        //#endif
    }

    @Test
    void onlyEtf72IsRead() {
        assertTrue(EtfRules.supports("7.2.7"));
        assertTrue(EtfRules.supports("7.2.11"));
        assertFalse(EtfRules.supports("7.1.3"));
        assertFalse(EtfRules.supports("7.20.0"));
        assertFalse(EtfRules.supports("8.0.0"));
    }

    @Test
    void aBlockEntityIsAskedAgainOncePerDelayOnTheTickItsUuidPicks() {
        int delay = 20;
        int uuidHash = -1234567;
        List<Long> dueTicks = new ArrayList<>();
        for (long gameTime = 1000; gameTime < 1000 + 2 * delay; gameTime++) {
            if (EtfRules.expires(gameTime, uuidHash, delay)) dueTicks.add(gameTime);
        }
        assertEquals(2, dueTicks.size());
        assertEquals(delay, dueTicks.get(1) - dueTicks.get(0));
        assertEquals(Math.abs(uuidHash) % delay, dueTicks.get(0) % delay);
    }
}
