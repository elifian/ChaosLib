package dev.elifian.chaoslib.core.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
//#if MC >= 26.3
//$$ import net.minecraft.client.input.InputWithModifiers;
//#endif

public final class ChaosFlatButton extends AbstractButton {
    private static final int GLYPH_HEIGHT = 8;
    private static final int TEXT_INSET = 4;

    private final Runnable action;

    public ChaosFlatButton(int x, int y, int width, int height, Component message, Runnable action) {
        super(x, y, width, height, message);
        this.action = action;
    }

    /** The width that shows {@code message} whole, never narrower than {@code minWidth}. */
    public static int widthFor(Font font, Component message, int minWidth) {
        return Math.max(minWidth, font.width(message) + 2 * TEXT_INSET);
    }

    @Override
//#if MC >= 26.3
    //$$ public void onPress(InputWithModifiers input) {
//#else
    public void onPress() {
//#endif
        this.action.run();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        this.defaultButtonNarrationText(output);
    }

    @Override
//#if MC >= 26.3
    //$$ protected void extractContents(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
//#else
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
//#endif
        int left = this.getX();
        int top = this.getY();
        int right = left + this.getWidth();
        int bottom = top + this.getHeight();
        boolean isLit = this.active && this.isHoveredOrFocused();
        ChaosStyledScreen.renderControl(graphics, left, top, right, bottom, isLit, false);
        Font font = Minecraft.getInstance().font;
        int textTop = top + (this.getHeight() - GLYPH_HEIGHT) / 2;
        FormattedCharSequence message = ChaosStyledScreen.fitToWidth(font, this.getMessage(), this.getWidth() - 2 * TEXT_INSET);
        graphics.drawCenteredString(font, message, left + this.getWidth() / 2, textTop, ChaosStyledScreen.controlLabelColor(this.active, isLit));
    }
}
