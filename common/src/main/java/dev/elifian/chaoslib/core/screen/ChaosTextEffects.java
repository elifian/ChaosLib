package dev.elifian.chaoslib.core.screen;

import dev.elifian.chaoslib.common.api.tick.ChaosClock;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;

public final class ChaosTextEffects {
    private static final String SHAKE_MARKER = "chaoslib:shake";
    private static final long SHAKE_FRAME_MILLIS = 60;
    private static final long SHAKE_FRAME_PRIME = 7919;
    private static final long SHAKE_GLYPH_PRIME = 0x9E3779B97F4A7C15L;
    private static final int SHAKE_X_SHIFT = 29;
    private static final int SHAKE_Y_SHIFT = 41;
    private static final int SHAKE_SPAN = 3;
    private static final int SHAKE_CENTER = 1;
    private static final String CHIP_MARKER = "chaoslib:chip";
    private static final int CHIP_PADDING = 2;
    private static final int CHIP_DEFAULT_RGB = 0xFFFFFF;
    private static final int CHIP_FILL_ALPHA = 0x33000000;
    private static final int CHIP_BORDER_ALPHA = 0xAA000000;
    private static final int CHIP_PIN_SPACING = 2;
    private static final int CHIP_SIGNAL_LENGTH = 4;
    private static final long CHIP_SIGNAL_STEP_MILLIS = 45;

    private ChaosTextEffects() {
    }

    public static MutableComponent shaking(Component text) {
        return text.copy().withStyle(style -> style.withInsertion(SHAKE_MARKER));
    }

    public static boolean isShaking(Component text) {
        return SHAKE_MARKER.equals(text.getStyle().getInsertion());
    }

    public static void drawBold(GuiGraphics graphics, Font font, FormattedCharSequence text, int x, int y, int color) {
        graphics.drawString(font, text, x, y, color, true);
        float pixel = 1.0F / (float) Minecraft.getInstance().getWindow().getGuiScale();
        pushShifted(graphics, pixel);
        graphics.drawString(font, text, x, y, color, false);
        pop(graphics);
    }

    public static void drawShaking(GuiGraphics graphics, Font font, Component text, int x, int y, int color, boolean isBold) {
        Style style = text.getStyle();
        String characters = text.getString();
        long frame = ChaosClock.millis() / SHAKE_FRAME_MILLIS;
        int glyphX = x;
        for (int i = 0; i < characters.length(); i++) {
            Component glyph = Component.literal(String.valueOf(characters.charAt(i))).withStyle(style);
            long seed = (frame * SHAKE_FRAME_PRIME + i) * SHAKE_GLYPH_PRIME;
            int dx = (int) Math.floorMod(seed >> SHAKE_X_SHIFT, SHAKE_SPAN) - SHAKE_CENTER;
            int dy = (int) Math.floorMod(seed >> SHAKE_Y_SHIFT, SHAKE_SPAN) - SHAKE_CENTER;
            if (isBold) drawBold(graphics, font, glyph.getVisualOrderText(), glyphX + dx, y + dy, color);
            else graphics.drawString(font, glyph, glyphX + dx, y + dy, color);
            glyphX += font.width(glyph);
        }
    }

    public static MutableComponent chip(Component text) {
        return text.copy().withStyle(style -> style.withInsertion(CHIP_MARKER));
    }

    public static int widthWithEffects(Font font, Component text) {
        int[] width = {0};
        text.visit((style, part) -> addPartWidth(font, Component.literal(part).withStyle(style), width), Style.EMPTY);
        return width[0];
    }

    public static void drawWithEffects(GuiGraphics graphics, Font font, Component text, int x, int y, int color) {
        int[] partX = {x};
        text.visit((style, part) -> drawPart(graphics, font, Component.literal(part).withStyle(style), partX, y, color), Style.EMPTY);
    }

    private static Optional<Object> addPartWidth(Font font, Component part, int[] width) {
        width[0] += font.width(part) + (isChip(part) ? 2 * CHIP_PADDING : 0);
        return Optional.empty();
    }

    private static Optional<Object> drawPart(GuiGraphics graphics, Font font, Component part, int[] partX, int y, int color) {
        boolean isBold = part.getStyle().isBold();
        Component plain = isBold ? part.copy().withStyle(style -> style.withBold(false)) : part;
        int textX = partX[0];
        if (isChip(plain)) {
            textX += CHIP_PADDING;
            drawChipBackground(graphics, font, plain, partX[0], y);
            partX[0] += 2 * CHIP_PADDING;
        }
        if (isShaking(plain)) drawShaking(graphics, font, plain, textX, y, color, isBold);
        else if (isBold) drawBold(graphics, font, plain.getVisualOrderText(), textX, y, color);
        else graphics.drawString(font, plain, textX, y, color);
        partX[0] += font.width(plain);
        return Optional.empty();
    }

    private static boolean isChip(Component text) {
        return CHIP_MARKER.equals(text.getStyle().getInsertion());
    }

    private static void drawChipBackground(GuiGraphics graphics, Font font, Component text, int x, int y) {
        TextColor textColor = text.getStyle().getColor();
        int rgb = textColor == null ? CHIP_DEFAULT_RGB : textColor.getValue();
        int top = y - CHIP_PADDING;
        int right = x + font.width(text) + 2 * CHIP_PADDING;
        int bottom = y + font.lineHeight;
        graphics.fill(x, top, right, bottom, CHIP_FILL_ALPHA | rgb);
        graphics.fill(x, top, right, top + 1, CHIP_BORDER_ALPHA | rgb);
        graphics.fill(x, bottom - 1, right, bottom, CHIP_BORDER_ALPHA | rgb);
        graphics.fill(x, top + 1, x + 1, bottom - 1, CHIP_BORDER_ALPHA | rgb);
        graphics.fill(right - 1, top + 1, right, bottom - 1, CHIP_BORDER_ALPHA | rgb);
        for (int pinX = x + CHIP_PIN_SPACING; pinX < right - 1; pinX += CHIP_PIN_SPACING) {
            graphics.fill(pinX, top - 1, pinX + 1, top, CHIP_BORDER_ALPHA | rgb);
            graphics.fill(pinX, bottom, pinX + 1, bottom + 1, CHIP_BORDER_ALPHA | rgb);
        }
        drawChipSignal(graphics, x, top, right, bottom, rgb);
    }

    private static void drawChipSignal(GuiGraphics graphics, int left, int top, int right, int bottom, int rgb) {
        int perimeter = 2 * (right - left - 1) + 2 * (bottom - top - 1);
        int head = (int) (ChaosClock.millis() / CHIP_SIGNAL_STEP_MILLIS % perimeter);
        int glow = (((rgb >> 16 & 0xFF) + 0xFF) / 2) << 16 | (((rgb >> 8 & 0xFF) + 0xFF) / 2) << 8 | ((rgb & 0xFF) + 0xFF) / 2;
        for (int i = 0; i < CHIP_SIGNAL_LENGTH; i++) {
            int alpha = 0xFF * (CHIP_SIGNAL_LENGTH - i) / CHIP_SIGNAL_LENGTH;
            drawPerimeterPixel(graphics, Math.floorMod(head - i, perimeter), left, top, right, bottom, alpha << 24 | glow);
        }
    }

    private static void drawPerimeterPixel(GuiGraphics graphics, int position, int left, int top, int right, int bottom, int color) {
        int width = right - left - 1;
        int height = bottom - top - 1;
        int pixelX;
        int pixelY;
        if (position < width) {
            pixelX = left + position;
            pixelY = top;
        } else if (position < width + height) {
            pixelX = right - 1;
            pixelY = top + position - width;
        } else if (position < 2 * width + height) {
            pixelX = right - 1 - (position - width - height);
            pixelY = bottom - 1;
        } else {
            pixelX = left;
            pixelY = bottom - 1 - (position - 2 * width - height);
        }
        graphics.fill(pixelX, pixelY, pixelX + 1, pixelY + 1, color);
    }

//#if MC >= 26.3
    //$$ private static void pushShifted(GuiGraphics graphics, float x) {
        //$$ graphics.pose().pushMatrix();
        //$$ graphics.pose().translate(x, 0.0F);
    //$$ }
//$$
    //$$ private static void pop(GuiGraphics graphics) {
        //$$ graphics.pose().popMatrix();
    //$$ }
//#else
    private static void pushShifted(GuiGraphics graphics, float x) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, 0.0F, 0.0F);
    }

    private static void pop(GuiGraphics graphics) {
        graphics.pose().popPose();
    }
//#endif
}
