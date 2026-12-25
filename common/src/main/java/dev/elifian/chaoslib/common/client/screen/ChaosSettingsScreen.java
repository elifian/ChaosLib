package dev.elifian.chaoslib.common.client.screen;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.common.config.ChaosLibClientOptions;
import dev.elifian.chaoslib.common.config.ChaosLibSettings;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.core.config.ChaosCoreConfig;
import dev.elifian.chaoslib.core.config.ChaosCoreSettings;
import dev.elifian.chaoslib.core.config.ChaosSetting;
import dev.elifian.chaoslib.core.screen.ChaosPagedSettingsScreen;
import dev.elifian.chaoslib.core.screen.ChaosPalette;
import dev.elifian.chaoslib.core.screen.ChaosSettingsChanges;
import dev.elifian.chaoslib.core.screen.ChaosSettingsOption;
import dev.elifian.chaoslib.core.screen.ChaosSettingsOption.Slider;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** ChaosLib's own settings, opened from the mod list; shows the same settings as its Sodium pages, without needing Sodium. */
@ClientOnly
public final class ChaosSettingsScreen extends ChaosPagedSettingsScreen {
    static final ChaosPalette PALETTE = new ChaosPalette.Accents(0xFFE85A4A, 0xFFF2877A, 0xFFC9473A);
    private static final Component TITLE = Component.translatable("chaoslib.settings.title");
    private static final Component MOD_NAME = Component.literal("ChaosLib");
    private static final ResourceLocation ICON = ChaosLib.id("icon/38.png");
    private static final Component OPEN = Component.translatable("chaoslib.sodium.option.open");

    public ChaosSettingsScreen(Screen parent) {
        this(parent, new LinkedHashSet<>());
    }

    // Values write into their page's options on Apply; only the pages they touched are saved, so an unchanged page never reloads the renderer.
    private ChaosSettingsScreen(Screen parent, Set<Runnable> pendingSaves) {
        this(parent, pendingSaves, new ChaosSettingsChanges(() -> runSaves(pendingSaves)));
    }

    private ChaosSettingsScreen(Screen parent, Set<Runnable> pendingSaves, ChaosSettingsChanges changes) {
        super(TITLE, parent, PALETTE, MOD_NAME, ICON, changes, pages(changes, pendingSaves));
    }

    private static void runSaves(Set<Runnable> pendingSaves) {
        for (Runnable save : pendingSaves) save.run();
        pendingSaves.clear();
    }

    private static List<Page> pages(ChaosSettingsChanges changes, Set<Runnable> pendingSaves) {
        ChaosLibClientOptions options = ChaosLibClientConfig.get().copy();
        Runnable saveOptions = () -> ChaosLibSettings.save(options);
        List<Page> pages = new ArrayList<>();
        pages.add(page(ChaosLibSettings.generalPage(), options, saveOptions, changes, pendingSaves));
//#if MC < 26.3
        pages.add(page(ChaosCoreSettings.shaderPage(), ChaosCoreConfig.get(), ChaosCoreConfig::save, changes, pendingSaves));
//#endif
//#if MC >= 1.21.1
        //$$ pages.add(page(ChaosCoreSettings.additionalPage(), ChaosCoreConfig.get().additional, ChaosCoreConfig::save, changes, pendingSaves));
//#endif
        ChaosSetting.Page<ChaosLibClientOptions> individual = ChaosLibSettings.individualPage();
        if (!individual.groups().isEmpty()) pages.add(page(individual, options, saveOptions, changes, pendingSaves));
        return pages;
    }

    private static <D> Page page(ChaosSetting.Page<D> page, D data, Runnable save, ChaosSettingsChanges changes, Set<Runnable> pendingSaves) {
        Binder<D> binder = new Binder<>(data, save, changes, pendingSaves);
        List<List<ChaosSettingsOption>> groups = new ArrayList<>();
        for (ChaosSetting.Group<D> group : page.groups()) {
            List<ChaosSettingsOption> options = new ArrayList<>();
            for (ChaosSetting<D> setting : group.settings()) options.add(binder.option(setting));
            groups.add(options);
        }
        return new Page(page.title(), groups, false);
    }

    /** Turns the settings of one options object into rows whose edits stay pending until Apply. */
    private record Binder<D>(D data, Runnable save, ChaosSettingsChanges changes, Set<Runnable> pendingSaves) {
        ChaosSettingsOption option(ChaosSetting<D> setting) {
            if (setting instanceof ChaosSetting.Toggle<D> toggle) return this.toggle(toggle);
            if (setting instanceof ChaosSetting.Whole<D> whole) return this.slider(whole);
            if (setting instanceof ChaosSetting.Choice<D, ?> choice) return this.cycle(choice);
            ChaosSetting.Link<D> link = (ChaosSetting.Link<D>) setting;
            return new ChaosSettingsOption.Action(link.name(), link.tooltip(), null, () -> true, () -> OPEN, parent -> Minecraft.getInstance().setScreen(link.open().apply(parent)), null, null, false, () -> false);
        }

        private ChaosSettingsOption toggle(ChaosSetting.Toggle<D> toggle) {
            ChaosSettingsChanges.Value<Boolean> value = this.track(toggle.get().test(this.data), edited -> toggle.set().accept(this.data, edited));
            return new ChaosSettingsOption.Toggle(toggle.name(), toggle.tooltip(), toggle.impact(), value::get, value::set, value::isChanged);
        }

        private ChaosSettingsOption slider(ChaosSetting.Whole<D> whole) {
            int min = whole.min();
            int max = whole.max();
            int step = whole.step();
            ChaosSettingsChanges.Value<Integer> value = this.track(whole.get().applyAsInt(this.data), edited -> whole.set().accept(this.data, edited));
            return new Slider(whole.name(), whole.tooltip(), whole.impact(), () -> true, () -> Slider.positionAt(value.get(), min, max), position -> whole.format().apply(Slider.valueAt(position, min, max, step)), min, max, step, position -> value.set(Slider.valueAt(position, min, max, step)), null, null, null, value::isChanged);
        }

        private <E extends Enum<E>> ChaosSettingsOption cycle(ChaosSetting.Choice<D, E> choice) {
            E[] values = choice.type().getEnumConstants();
            ChaosSettingsChanges.Value<E> value = this.track(choice.get().apply(this.data), edited -> choice.set().accept(this.data, edited));
            return new ChaosSettingsOption.Cycle(choice.name(), choice.tooltip(), choice.impact(), choice::enabled, () -> choice.format().apply(value.get()), step -> value.set(values[Math.floorMod(value.get().ordinal() + step, values.length)]), null, null, value::isChanged);
        }

        private <T> ChaosSettingsChanges.Value<T> track(T loaded, Consumer<T> write) {
            return this.changes.track(loaded, edited -> {
                write.accept(edited);
                this.pendingSaves.add(this.save);
            });
        }
    }
}
