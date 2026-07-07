package dev.elifian.chaoslib.compat.embeddium;

import dev.elifian.chaoslib.config.ChaosLibClientConfig;
import me.jellysquid.mods.sodium.client.gui.options.OptionGroup;
import me.jellysquid.mods.sodium.client.gui.options.OptionPage;
import net.minecraft.text.Text;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.eventbus.api.IEventBus;
import org.embeddedt.embeddium.api.OptionGUIConstructionEvent;
import org.embeddedt.embeddium.client.gui.options.OptionIdentifier;

@OnlyIn(Dist.CLIENT)
public final class ChaosEmbeddiumCompat {
    public static final OptionIdentifier<Void> PAGE_ID = OptionIdentifier.create("chaoslib", "block_entity_rendering");
    public static final OptionIdentifier<Void> INDIVIDUAL_PAGE_ID = OptionIdentifier.create("chaoslib", "block_entity_rendering_individual");

    private ChaosEmbeddiumCompat() {
    }

    public static void register(IEventBus modEventBus) {
        ChaosLibClientConfig.load();
        ChaosEmbeddiumDebugOverlay.register(modEventBus);
        OptionGUIConstructionEvent.BUS.addListener(ChaosEmbeddiumCompat::onOptionGuiConstructed);
    }

    private static void onOptionGuiConstructed(OptionGUIConstructionEvent event) {
        event.addPage(new OptionPage(
                PAGE_ID,
                Text.translatable("chaoslib.embeddium.page.block_entity_rendering"),
                com.google.common.collect.ImmutableList.copyOf(ChaosEmbeddiumOptionGroupFactory.createGlobalGroups())
        ));
        event.addPage(new OptionPage(
                INDIVIDUAL_PAGE_ID,
                Text.translatable("chaoslib.embeddium.page.block_entity_rendering_individual"),
                com.google.common.collect.ImmutableList.copyOf(ChaosEmbeddiumOptionGroupFactory.createIndividualGroups())
        ));
    }
}
