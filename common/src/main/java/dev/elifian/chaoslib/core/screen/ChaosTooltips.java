package dev.elifian.chaoslib.core.screen;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FormattedCharSequence;

/** The one tooltip box: the layer above everything drawn so far and a plain panel of wrapped lines. */
public final class ChaosTooltips {
    public static final float SCREEN_Z = 400.0F;
    static final int PADDING = 4;
    static final int LINE_HEIGHT = 11;

    private ChaosTooltips() {
    }

    /** Draws {@code lines} in a panel whose top left is {@code left, top}, moved inside the screen. */
    public static void draw(GuiGraphics graphics, Font font, ChaosPalette palette, List<FormattedCharSequence> lines, int left, int top, float z) {
        int textWidth = 0;
        for (FormattedCharSequence line : lines) textWidth = Math.max(textWidth, font.width(line));
        int width = textWidth + 2 * PADDING;
        int height = lines.size() * LINE_HEIGHT + 2 * PADDING - (LINE_HEIGHT - font.lineHeight);
        int boxLeft = Math.max(0, Math.min(left, graphics.guiWidth() - width));
        int boxTop = Math.max(0, Math.min(top, graphics.guiHeight() - height));
        begin(graphics, z);
        graphics.fill(boxLeft, boxTop, boxLeft + width, boxTop + height, palette.tooltip());
        int lineTop = boxTop + PADDING;
        for (FormattedCharSequence line : lines) {
            graphics.drawString(font, line, boxLeft + PADDING, lineTop, palette.text());
            lineTop += LINE_HEIGHT;
        }
        end(graphics);
    }

//#if MC >= 26.3
    //$$ static void begin(GuiGraphics graphics, float z) {
        //$$ graphics.nextStratum();
    //$$ }
//$$
    //$$ static void end(GuiGraphics graphics) {
    //$$ }
//#else
    static void begin(GuiGraphics graphics, float z) {
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, z);
    }

    static void end(GuiGraphics graphics) {
        graphics.pose().popPose();
    }
//#endif
}
