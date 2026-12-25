//#file-if MC < 1.21.1
package dev.elifian.chaoslib.common.compat.sodium;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import me.jellysquid.mods.sodium.client.gui.options.Option;
import me.jellysquid.mods.sodium.client.gui.options.OptionFlag;
import me.jellysquid.mods.sodium.client.gui.options.OptionImpact;
import me.jellysquid.mods.sodium.client.gui.options.control.Control;
import me.jellysquid.mods.sodium.client.gui.options.control.ControlElement;
import me.jellysquid.mods.sodium.client.gui.options.storage.OptionStorage;
import me.jellysquid.mods.sodium.client.util.Dim2i;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.CommonInputs;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * A row of the Sodium 0.5 and Embeddium video settings that opens another screen, which Sodium 0.8 offers as an external
 * button option. Holds no value, so it never marks its storage dirty.
 */
@ClientOnly
public final class ChaosSodiumScreenButtonOption implements Option<Boolean> {
    private static final int BUTTON_WIDTH = 60;
    private static final int TEXT_INSET = 6;
    private static final int GLYPH_HEIGHT = 8;
    private static final int BUTTON_COLOR = 0x90000000;
    private static final int BUTTON_COLOR_LIT = 0xE0000000;
    private static final int LABEL_COLOR = 0xFFFFFFFF;

    private final Component name;
    private final Component tooltip;
    private final OptionStorage<?> storage;
    private final Function<Screen, Screen> screen;
    private final Control<Boolean> control = new ButtonControl();

    public ChaosSodiumScreenButtonOption(Component name, Component tooltip, OptionStorage<?> storage, Function<Screen, Screen> screen) {
        this.name = name;
        this.tooltip = tooltip;
        this.storage = storage;
        this.screen = screen;
    }

    @Override
    public Component getName() {
        return this.name;
    }

    @Override
    public Component getTooltip() {
        return this.tooltip;
    }

    // Null leaves the impact line out of the tooltip; opening a screen costs nothing.
    @Override
    public OptionImpact getImpact() {
        return null;
    }

    @Override
    public Control<Boolean> getControl() {
        return this.control;
    }

    @Override
    public Boolean getValue() {
        return Boolean.FALSE;
    }

    @Override
    public void setValue(Boolean value) {
    }

    @Override
    public void reset() {
    }

    @Override
    public OptionStorage<?> getStorage() {
        return this.storage;
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public boolean hasChanged() {
        return false;
    }

    @Override
    public void applyChanges() {
    }

    @Override
    public Collection<OptionFlag> getFlags() {
        return List.of();
    }

    private void open() {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(this.screen.apply(minecraft.screen));
    }

    private final class ButtonControl implements Control<Boolean> {
        @Override
        public Option<Boolean> getOption() {
            return ChaosSodiumScreenButtonOption.this;
        }

        @Override
        public ControlElement<Boolean> createElement(Dim2i dim) {
            return new ButtonElement(dim);
        }

        @Override
        public int getMaxWidth() {
            return BUTTON_WIDTH;
        }
    }

    private final class ButtonElement extends ControlElement<Boolean> {
        private static final Component LABEL = Component.translatable("chaoslib.sodium.option.open");

        ButtonElement(Dim2i dim) {
            super(ChaosSodiumScreenButtonOption.this, dim);
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            super.render(graphics, mouseX, mouseY, delta);
            int right = this.dim.getLimitX() - TEXT_INSET / 2;
            int left = right - this.getStringWidth(LABEL) - 2 * TEXT_INSET;
            int top = this.dim.y() + 2;
            int bottom = this.dim.getLimitY() - 2;
            this.drawRect(graphics, left, top, right, bottom, this.hovered || this.isFocused() ? BUTTON_COLOR_LIT : BUTTON_COLOR);
            this.drawString(graphics, LABEL, left + TEXT_INSET, this.dim.getCenterY() - GLYPH_HEIGHT / 2, LABEL_COLOR);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button != 0 || !this.dim.containsCursor(mouseX, mouseY)) return false;
            this.playClickSound();
            ChaosSodiumScreenButtonOption.this.open();
            return true;
        }

        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            if (!this.isFocused() || !CommonInputs.selected(keyCode)) return false;
            this.playClickSound();
            ChaosSodiumScreenButtonOption.this.open();
            return true;
        }
    }
}
