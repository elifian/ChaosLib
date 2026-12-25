package dev.elifian.chaoslib.core.screen;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.function.DoubleConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
//#if MC >= 26.3
//$$ import net.minecraft.client.input.CharacterEvent;
//$$ import net.minecraft.client.input.KeyEvent;
//$$ import net.minecraft.client.input.MouseButtonEvent;
//#endif

/**
 * Base of the flat settings screens: rows, controls, tooltips and the typed number entry in one palette. Escape closes on
 * release so the key that closes a child screen does not also close this one.
 */
public abstract class ChaosStyledScreen extends Screen {
    public static final int MARGIN = 5;
    public static final int ROW_HEIGHT = 16;
    public static final int DETAIL_LINE_HEIGHT = 11;
    public static final int GROUP_GAP = 3;
    public static final int SECTION_GAP = 6;
    public static final int ROW_INSET = 3;
    public static final int BUTTON_WIDTH = 65;
    public static final int BUTTON_HEIGHT = 20;
    public static final int SCROLLBAR_WIDTH = 4;
    public static final int SCROLLBAR_SPACE = MARGIN + SCROLLBAR_WIDTH;
    public static final int SCROLL_STEP = ROW_HEIGHT * 2;
    public static final int TICK_BOX_CONTROL_WIDTH = 30;
    public static final int TICK_BOX_TRIM = 14;
    public static final int SLIDER_WIDTH = 90;
    public static final int NO_SLIDER_TRIM = 0;
    public static final int TEXT_PADDING = 6;
    public static final int TEXT_TOP = 4;
    public static final int LABEL_END_PADDING = 20;
    public static final int LINE_THICKNESS = 1;
    public static final int RGB_MASK = 0x00FFFFFF;
    private static final int SCROLLBAR_HIT_SLOP = 3;
    private static final int MARGINS_AROUND_BUTTON_ROW = 3;
    private static final Component LINK_SUFFIX = Component.literal(" >");
    private static final int DETAIL_TEXT_TOP = 3;
    private static final int TICK_BOX_SIZE = 8;
    private static final int TICK_BOX_CHECK_INSET = 2;
    private static final int TICK_BOX_CORNER_LENGTH = 2;
    private static final int TICK_BOX_HIT_SLOP = 2;
    private static final int SLIDER_HEIGHT = 10;
    private static final int ENTRY_WIDTH = 72;
    private static final int ENTRY_TEXT_MARGIN = 3;
    private static final int ENTRY_SELECTION_ALPHA = 0x66000000;
    private static final int SLIDER_TRACK_HEIGHT = 4;
    private static final int SLIDER_THUMB_WIDTH = 3;
    private static final int CONTROL = 0xEE101010;
    private static final int CONTROL_LIT = 0xEE2A2A2A;
    private static final int CONTROL_BORDER = 0x66555555;
    private static final int CONTROL_BORDER_LIT = 0x99A0A0A0;
    private static final int CONTROL_BORDER_SELECTED = 0xFFE6E6E6;
    private static final int CONTROL_LABEL = 0xFFE6E6E6;
    private static final int CONTROL_LABEL_LIT = 0xFFFFFFFF;
    private static final int CONTROL_LABEL_DISABLED = 0xFF8A8A8A;
    private static final int TOOLTIP_PADDING = ChaosTooltips.PADDING;
    private static final int TOOLTIP_LINE_HEIGHT = ChaosTooltips.LINE_HEIGHT;
    private static final int TOOLTIP_PARAGRAPH_GAP = 8;
    private static final int TOOLTIP_MAX_WIDTH = 300;
    private static final float CLICK_SOUND_PITCH = 1.0F;
    private static final Component ELLIPSIS = Component.literal("...");
    private static final int SECTION_MARK_WIDTH = 4;
    private static final int SECTION_MARK_GAP = 4;

    protected final Screen parent;
    protected final ChaosPalette palette;
    public final ChaosNumberEntry entry = new ChaosNumberEntry();
    private boolean shouldCloseOnEscapeRelease;
    private DoubleConsumer scrollbarDrag;
    private int entryTextLeft;

    protected ChaosStyledScreen(Component title, Screen parent, ChaosPalette palette) {
        super(title);
        this.parent = parent;
        this.palette = palette;
    }

    @Override
//#if MC >= 26.3
    //$$ public final void extractRenderState(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
//#else
    public final void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
//#endif
        if (!this.beginFrame(graphics, mouseX, mouseY)) return;
//#if MC < 1.21.1
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
//#endif
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderContents(graphics, mouseX, mouseY, partialTick);
        this.endFrame(graphics, mouseX, mouseY);
    }

    /** Runs before anything is drawn; false skips the frame, which the caller has drawn itself. */
    protected boolean beginFrame(GuiGraphics graphics, int mouseX, int mouseY) {
        return true;
    }

    /** Runs after the contents, on top of them. */
    protected void endFrame(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    /** Called first for every key press and click; true consumes the input. */
    protected boolean interceptInput() {
        return false;
    }

    @Override
//#if MC >= 26.3
    //$$ public boolean keyPressed(KeyEvent event) {
        //$$ int keyCode = event.key();
//#else
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
//#endif
        if (this.interceptInput()) return true;
        if (this.entry.isOpen()) {
            this.typeKey(keyCode);
            return true;
        }
        if (this.rowKeyPressed(keyCode, ChaosRowKeys.isShift(), ChaosRowKeys.isControl())) return true;
//#if MC >= 26.3
        //$$ if (this.shortcutPressed(event)) return true;
//#else
        if (this.shortcutPressed(keyCode, scanCode)) return true;
//#endif
        if (keyCode == InputConstants.KEY_ESCAPE) {
            this.shouldCloseOnEscapeRelease = true;
            return true;
        }
//#if MC >= 26.3
        //$$ return super.keyPressed(event);
//#else
        return super.keyPressed(keyCode, scanCode, modifiers);
//#endif
    }

    /** Called for keys no row took, before Escape; true when the key was a screen shortcut. */
//#if MC >= 26.3
    //$$ protected boolean shortcutPressed(KeyEvent event) {
//#else
    protected boolean shortcutPressed(int keyCode, int scanCode) {
//#endif
        return false;
    }

    @Override
//#if MC >= 26.3
    //$$ public boolean keyReleased(KeyEvent event) {
        //$$ int keyCode = event.key();
//#else
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
//#endif
        if (keyCode == InputConstants.KEY_ESCAPE && this.shouldCloseOnEscapeRelease) {
            this.shouldCloseOnEscapeRelease = false;
            this.onClose();
            return true;
        }
//#if MC >= 26.3
        //$$ return super.keyReleased(event);
//#else
        return super.keyReleased(keyCode, scanCode, modifiers);
//#endif
    }

    @Override
//#if MC >= 26.3
    //$$ public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        //$$ double mouseX = event.x();
        //$$ double mouseY = event.y();
//#else
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
//#endif
        if (this.interceptInput()) return true;
        if (this.entry.isOpen()) {
            if (this.entry.contains(mouseX, mouseY)) {
                this.entry.placeCaret(this.font, mouseX, this.entryTextLeft, ChaosRowKeys.isShift());
                this.entry.beginDrag();
                return true;
            }
            this.applyTyping();
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** Called for every key while no number is being typed; returns true when the key moved focus or acted on a row. */
    protected boolean rowKeyPressed(int keyCode, boolean isShift, boolean isControl) {
        return false;
    }

    /** Applies the text typed into the row that owned the entry. */
    protected void applyEntry(Object owner, String text) {
    }

    public void openEntry(Object owner, String initialText) {
        this.entry.open(owner, initialText);
    }

    private void typeKey(int keyCode) {
        ChaosNumberEntry.Outcome outcome = this.entry.key(keyCode, ChaosRowKeys.isShift(), ChaosRowKeys.isControl());
        if (outcome == ChaosNumberEntry.Outcome.APPLY) this.applyTyping();
        else if (outcome == ChaosNumberEntry.Outcome.CANCEL) this.entry.close();
    }

    private void applyTyping() {
        Object owner = this.entry.owner();
        String text = this.entry.text();
        this.entry.close();
        this.applyEntry(owner, text);
    }

    private boolean typeCharacter(int codepoint) {
        if (!this.entry.isOpen()) return false;
        this.entry.type(codepoint);
        return true;
    }

    protected boolean startScrollbarDrag(double mouseY, DoubleConsumer scrollToMouseY) {
        this.scrollbarDrag = scrollToMouseY;
        scrollToMouseY.accept(mouseY);
        return true;
    }

    @Override
//#if MC >= 26.3
    //$$ public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        //$$ double mouseX = event.x();
        //$$ double mouseY = event.y();
//#else
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
//#endif
        if (this.entry.isDragging()) {
            this.entry.placeCaret(this.font, mouseX, this.entryTextLeft, true);
            return true;
        }
        if (this.scrollbarDrag != null) {
            this.scrollbarDrag.accept(mouseY);
            return true;
        }
//#if MC >= 26.3
        //$$ return super.mouseDragged(event, dragX, dragY);
//#else
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
//#endif
    }

    @Override
//#if MC >= 26.3
    //$$ public boolean mouseReleased(MouseButtonEvent event) {
//#else
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
//#endif
        this.scrollbarDrag = null;
        this.entry.endDrag();
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }

    protected int listBottom() {
        return this.height - BUTTON_HEIGHT - MARGINS_AROUND_BUTTON_ROW * MARGIN;
    }

    protected int buttonTop() {
        return this.height - MARGIN - BUTTON_HEIGHT;
    }

    public static void renderRowBackground(GuiGraphics graphics, ChaosPalette palette, int x, int y, int width, int height, boolean isHovered) {
        graphics.fill(x, y, x + width, y + height, isHovered ? palette.hover() : palette.row());
    }

    public static void renderRowMarker(GuiGraphics graphics, ChaosPalette palette, int rowLeft, int y, int height) {
        graphics.fill(rowLeft - ROW_INSET, y, rowLeft - LINE_THICKNESS, y + height, palette.accent());
    }

    public void renderTitleHeader(GuiGraphics graphics, int x, int y, int width, Component title, Component detail) {
        graphics.fill(x, y, x + width, y + ROW_HEIGHT, this.palette.title());
        int detailRoom = width - 2 * TEXT_PADDING - this.font.width(title) - LABEL_END_PADDING;
        int detailWidth = detail == null ? 0 : this.renderValue(graphics, x + width, y, detail, Math.max(detailRoom, width / 4), this.palette.muted());
        FormattedCharSequence text = this.fitToWidth(title, width - detailWidth - LABEL_END_PADDING);
        ChaosTextEffects.drawBold(graphics, this.font, text, x + TEXT_PADDING, y + TEXT_TOP, this.palette.accentLight());
    }

    public void renderSectionHeader(GuiGraphics graphics, int x, int y, int width, Component title, boolean isHovered) {
        this.renderSectionHeader(graphics, x, y, width, title, isHovered, false);
    }

    /** The mark points right, or down while {@code isExpanded}, so a collapsible section needs no marker in its title. */
    public void renderSectionHeader(GuiGraphics graphics, int x, int y, int width, Component title, boolean isHovered, boolean isExpanded) {
        graphics.fill(x, y, x + width, y + ROW_HEIGHT, isHovered ? this.palette.hover() : this.palette.header());
        int textColor = isHovered ? this.palette.accentLight() : this.palette.accent();
        int markLeft = x + TEXT_PADDING;
        if (isExpanded) {
            int markTop = y + TEXT_TOP + SECTION_MARK_WIDTH / 2;
            for (int row = 0; row < SECTION_MARK_WIDTH - 1; row++) {
                graphics.fill(markLeft + row, markTop + row, markLeft + 2 * SECTION_MARK_WIDTH - 2 - row, markTop + row + 1, textColor);
            }
        } else {
            int markBottom = y + TEXT_TOP + 2 * SECTION_MARK_WIDTH - 1;
            for (int column = 0; column < SECTION_MARK_WIDTH; column++) {
                graphics.fill(markLeft + column, y + TEXT_TOP + column, markLeft + column + 1, markBottom - column, textColor);
            }
        }
        int textLeft = markLeft + SECTION_MARK_WIDTH + SECTION_MARK_GAP;
        FormattedCharSequence text = this.fitToWidth(title, width - (textLeft - x) - LABEL_END_PADDING);
        graphics.drawString(this.font, text, textLeft, y + TEXT_TOP, textColor);
    }

    public void renderLabel(GuiGraphics graphics, int x, int y, int width, Component label, int color, int controlWidth) {
        FormattedCharSequence text = this.fitToWidth(label, width - controlWidth - LABEL_END_PADDING);
        graphics.drawString(this.font, text, x + TEXT_PADDING, y + TEXT_TOP, color);
    }

    public int renderValue(GuiGraphics graphics, int right, int y, Component value, int maxWidth, int color) {
        boolean isBold = value.getStyle().isBold();
        Component plain = isBold ? value.copy().withStyle(style -> style.withBold(false)) : value;
        if (ChaosTextEffects.isShaking(plain)) {
            int shakingWidth = this.font.width(plain);
            ChaosTextEffects.drawShaking(graphics, this.font, plain, right - TEXT_PADDING - shakingWidth, y + TEXT_TOP, color, isBold);
            return TEXT_PADDING + shakingWidth;
        }
        FormattedCharSequence text = this.fitToWidth(plain, maxWidth);
        int textWidth = this.font.width(text);
        int textLeft = right - TEXT_PADDING - textWidth;
        if (isBold) ChaosTextEffects.drawBold(graphics, this.font, text, textLeft, y + TEXT_TOP, color);
        else graphics.drawString(this.font, text, textLeft, y + TEXT_TOP, color);
        return TEXT_PADDING + textWidth;
    }

    public int renderLink(GuiGraphics graphics, int right, int y, Component label, int maxWidth, boolean isActive) {
        Component link = isActive ? Component.empty().append(label.copy().withStyle(ChatFormatting.UNDERLINE)).append(LINK_SUFFIX.copy().withStyle(style -> style.withColor(this.palette.accent()))) : this.disabledText(label);
        return this.renderValue(graphics, right, y, link, maxWidth, this.palette.text());
    }

    public void renderDetailLine(GuiGraphics graphics, int x, int y, int width, Component text) {
        graphics.drawString(this.font, this.fitToWidth(text, width - 2 * TEXT_PADDING), x + TEXT_PADDING, y + DETAIL_TEXT_TOP, this.palette.muted());
    }

    public static int renderTickBox(GuiGraphics graphics, ChaosPalette palette, int right, int y, boolean isChecked, boolean isEnabled) {
        int left = right - TEXT_PADDING - TICK_BOX_SIZE;
        int top = y + (ROW_HEIGHT - TICK_BOX_SIZE) / 2;
        int boxRight = left + TICK_BOX_SIZE;
        int boxBottom = top + TICK_BOX_SIZE;
        int color = tickBoxColor(palette, isChecked, isEnabled);
        if (isChecked) {
            graphics.fill(left + TICK_BOX_CHECK_INSET, top + TICK_BOX_CHECK_INSET, boxRight - TICK_BOX_CHECK_INSET, boxBottom - TICK_BOX_CHECK_INSET, color);
        }
        if (isEnabled) renderBorder(graphics, left, top, boxRight, boxBottom, color);
        else renderCorners(graphics, left, top, boxRight, boxBottom, color);
        return left;
    }

    public static boolean isOverTickBox(double mouseX, int right) {
        int left = right - TEXT_PADDING - TICK_BOX_SIZE;
        return mouseX >= left - TICK_BOX_HIT_SLOP && mouseX < left + TICK_BOX_SIZE + TICK_BOX_HIT_SLOP;
    }

    private static int tickBoxColor(ChaosPalette palette, boolean isChecked, boolean isEnabled) {
        if (!isEnabled) return palette.muted();
        return isChecked ? palette.accent() : palette.text();
    }

    public static void renderBorder(GuiGraphics graphics, int left, int top, int right, int bottom, int color) {
        graphics.fill(left, top, right, top + LINE_THICKNESS, color);
        graphics.fill(left, bottom - LINE_THICKNESS, right, bottom, color);
        graphics.fill(left, top + LINE_THICKNESS, left + LINE_THICKNESS, bottom - LINE_THICKNESS, color);
        graphics.fill(right - LINE_THICKNESS, top + LINE_THICKNESS, right, bottom - LINE_THICKNESS, color);
    }

    private static void renderCorners(GuiGraphics graphics, int left, int top, int right, int bottom, int color) {
        int corner = TICK_BOX_CORNER_LENGTH;
        int line = LINE_THICKNESS;
        graphics.fill(left, top, left + corner, top + line, color);
        graphics.fill(left, top, left + line, top + corner, color);
        graphics.fill(right - corner, top, right, top + line, color);
        graphics.fill(right - line, top, right, top + corner, color);
        graphics.fill(left, bottom - line, left + corner, bottom, color);
        graphics.fill(left, bottom - corner, left + line, bottom, color);
        graphics.fill(right - corner, bottom - line, right, bottom, color);
        graphics.fill(right - line, bottom - corner, right, bottom, color);
    }

    public static void renderControl(GuiGraphics graphics, int left, int top, int right, int bottom, boolean isLit, boolean isSelected) {
        graphics.fill(left, top, right, bottom, isLit ? CONTROL_LIT : CONTROL);
        int borderColor = isSelected ? CONTROL_BORDER_SELECTED : isLit ? CONTROL_BORDER_LIT : CONTROL_BORDER;
        renderBorder(graphics, left, top, right, bottom, borderColor);
    }

    public static int controlLabelColor(boolean isActive, boolean isLit) {
        if (!isActive) return CONTROL_LABEL_DISABLED;
        return isLit ? CONTROL_LABEL_LIT : CONTROL_LABEL;
    }

    public static void renderSliderControl(GuiGraphics graphics, ChaosPalette palette, int left, int top, int right, int bottom, double position, boolean isActive, boolean isLit) {
        boolean isActiveLit = isActive && isLit;
        int trackTop = (top + bottom - SLIDER_TRACK_HEIGHT) / 2;
        int trackBottom = trackTop + SLIDER_TRACK_HEIGHT;
        renderControl(graphics, left, trackTop, right, trackBottom, isActiveLit, false);
        int thumbLeft = left + (int) Math.round(position * (right - left - SLIDER_THUMB_WIDTH));
        if (isActive) {
            graphics.fill(left + LINE_THICKNESS, trackTop + LINE_THICKNESS, thumbLeft, trackBottom - LINE_THICKNESS, palette.accent());
        }
        graphics.fill(thumbLeft, top, thumbLeft + SLIDER_THUMB_WIDTH, bottom, controlLabelColor(isActive, isActiveLit));
    }

    public int renderSlider(GuiGraphics graphics, int right, int trim, int y, Component value, int maxWidth, double position, boolean isActive, boolean isLit) {
        return this.renderSlider(graphics, right, trim, SLIDER_WIDTH, y, value, maxWidth, position, isActive, isLit);
    }

    /** A slider whose track, trim included, is {@code trackWidth} wide, for rows that need room for a long label. */
    public int renderSlider(GuiGraphics graphics, int right, int trim, int trackWidth, int y, Component value, int maxWidth, double position, boolean isActive, boolean isLit) {
        int sliderLeft = sliderLeft(right, trackWidth);
        int top = y + (ROW_HEIGHT - SLIDER_HEIGHT) / 2;
        renderSliderControl(graphics, this.palette, sliderLeft, top, sliderLeft + trackWidth - trim, top + SLIDER_HEIGHT, position, isActive, isLit);
        return this.renderValue(graphics, sliderLeft, y, value, maxWidth, isActive ? this.palette.text() : this.palette.muted()) + right - sliderLeft;
    }

    public int renderSliderEntry(GuiGraphics graphics, int right, int trim, int y, double position) {
        return this.renderSliderEntry(graphics, right, trim, SLIDER_WIDTH, y, position);
    }

    public int renderSliderEntry(GuiGraphics graphics, int right, int trim, int trackWidth, int y, double position) {
        int sliderWidth = this.renderSlider(graphics, right, trim, trackWidth, y, Component.empty(), 0, position, true, true);
        return sliderWidth + this.renderEntry(graphics, sliderLeft(right, trackWidth) - TEXT_PADDING, y);
    }

    private int renderEntry(GuiGraphics graphics, int fieldRight, int y) {
        int left = fieldRight - ENTRY_WIDTH;
        int top = y + (ROW_HEIGHT - SLIDER_HEIGHT) / 2;
        int bottom = top + SLIDER_HEIGHT;
        int accent = this.palette.accent();
        this.entry.setBounds(left, top, fieldRight, bottom);
        graphics.fill(left, top, fieldRight, bottom, CONTROL_LIT);
        graphics.fill(left, bottom - LINE_THICKNESS, fieldRight, bottom, accent);
        String text = this.entry.text();
        int textWidth = this.font.width(text);
        this.entryTextLeft = textWidth <= ENTRY_WIDTH - 2 * ENTRY_TEXT_MARGIN ? left + (ENTRY_WIDTH - textWidth) / 2 : fieldRight - ENTRY_TEXT_MARGIN - textWidth;
        int textTop = y + TEXT_TOP;
        int start = this.entry.selectionStart();
        int end = this.entry.selectionEnd();
        int selectionLeft = this.entryTextLeft + this.font.width(text.substring(0, start));
        int selectionRight = this.entryTextLeft + this.font.width(text.substring(0, end));
        graphics.enableScissor(left + LINE_THICKNESS, top, fieldRight - LINE_THICKNESS, bottom);
        graphics.fill(selectionLeft - 1, textTop - 1, selectionRight, textTop + this.font.lineHeight, accent & RGB_MASK | ENTRY_SELECTION_ALPHA);
        graphics.drawString(this.font, text, this.entryTextLeft, textTop, accent);
        graphics.drawString(this.font, text.substring(start, end), selectionLeft, textTop, CONTROL_LABEL_LIT);
        if (this.entry.isCaretVisible()) {
            int caretLeft = this.entryTextLeft + this.font.width(text.substring(0, this.entry.caret()));
            graphics.fill(caretLeft - 1, textTop - 1, caretLeft, textTop + this.font.lineHeight, CONTROL_LABEL_LIT);
        }
        graphics.disableScissor();
        return ENTRY_WIDTH;
    }

    public static double sliderPosition(double mouseX, int right, int trim) {
        return sliderPosition(mouseX, right, trim, SLIDER_WIDTH);
    }

    public static double sliderPosition(double mouseX, int right, int trim, int trackWidth) {
        double trackLeft = sliderLeft(right, trackWidth) + SLIDER_THUMB_WIDTH / 2.0;
        return Mth.clamp((mouseX - trackLeft) / (trackWidth - trim - SLIDER_THUMB_WIDTH), 0.0, 1.0);
    }

    public static boolean isOverSlider(double mouseX, int right, int trim) {
        return isOverSlider(mouseX, right, trim, SLIDER_WIDTH);
    }

    public static boolean isOverSlider(double mouseX, int right, int trim, int trackWidth) {
        int sliderLeft = sliderLeft(right, trackWidth);
        return mouseX >= sliderLeft && mouseX < sliderLeft + trackWidth - trim;
    }

    private static int sliderLeft(int right) {
        return sliderLeft(right, SLIDER_WIDTH);
    }

    private static int sliderLeft(int right, int trackWidth) {
        return right - TEXT_PADDING - trackWidth;
    }

    public Component disabledText(Component text) {
        return text.copy().withStyle(style -> style.withStrikethrough(true).withColor(this.palette.muted()));
    }

    public static void renderScrollbar(GuiGraphics graphics, ChaosPalette palette, int x, int top, int bottom, double scroll, int contentHeight) {
        int visibleHeight = bottom - top;
        if (contentHeight <= visibleHeight) return;
        int thumbHeight = scrollThumbLength(visibleHeight, contentHeight);
        double scrolledFraction = scroll / (contentHeight - visibleHeight);
        int thumbTop = top + (int) ((visibleHeight - thumbHeight) * scrolledFraction);
        graphics.fill(x, top, x + SCROLLBAR_WIDTH, bottom, palette.scrollTrack());
        graphics.fill(x, thumbTop, x + SCROLLBAR_WIDTH, thumbTop + thumbHeight, palette.scrollThumb());
    }

    public static void renderHorizontalScrollbar(GuiGraphics graphics, ChaosPalette palette, int y, int left, int right, double scroll, int contentWidth) {
        int visibleWidth = right - left;
        if (contentWidth <= visibleWidth) return;
        int thumbWidth = scrollThumbLength(visibleWidth, contentWidth);
        int thumbLeft = left + (int) ((visibleWidth - thumbWidth) * (scroll / (contentWidth - visibleWidth)));
        graphics.fill(left, y, right, y + SCROLLBAR_WIDTH, palette.scrollTrack());
        graphics.fill(thumbLeft, y, thumbLeft + thumbWidth, y + SCROLLBAR_WIDTH, palette.scrollThumb());
    }

    public static boolean isOverScrollbar(double mouseX, double mouseY, int x, int top, int bottom) {
        return mouseX >= x - SCROLLBAR_HIT_SLOP && mouseX < x + SCROLLBAR_WIDTH + SCROLLBAR_HIT_SLOP && mouseY >= top && mouseY < bottom;
    }

    public static double scrollAt(double mouseY, int top, int bottom, int contentHeight) {
        int visibleHeight = bottom - top;
        if (contentHeight <= visibleHeight) return 0.0;
        int thumbHeight = scrollThumbLength(visibleHeight, contentHeight);
        double fraction = Mth.clamp((mouseY - top - thumbHeight / 2.0) / (visibleHeight - thumbHeight), 0.0, 1.0);
        return fraction * (contentHeight - visibleHeight);
    }

    private static int scrollThumbLength(int visibleLength, int contentLength) {
        return Math.max(ROW_HEIGHT, visibleLength * visibleLength / contentLength);
    }

    public void renderTooltip(GuiGraphics graphics, int rowX, int rowY, int rowWidth, int rowHeight, int listTop, int listBottom, int anchorX, Component description, Component footer) {
        int areaLeft = rowX + ROW_INSET;
        int areaRight = rowX + rowWidth - ROW_INSET;
        int wrapWidth = Math.min(areaRight - areaLeft, TOOLTIP_MAX_WIDTH) - 2 * TOOLTIP_PADDING;
        List<FormattedCharSequence> descriptionLines = this.splitLines(description, wrapWidth);
        List<FormattedCharSequence> footerLines = this.splitLines(footer, wrapWidth);
        int footerWidth = footerLines.size() == 1 ? ChaosTextEffects.widthWithEffects(this.font, footer) : this.widestLine(footerLines);
        int boxWidth = Math.max(this.widestLine(descriptionLines), footerWidth) + 2 * TOOLTIP_PADDING;
        int boxLeft = Mth.clamp(anchorX - boxWidth / 2, areaLeft, areaRight - boxWidth);
        boolean hasBothParagraphs = !descriptionLines.isEmpty() && !footerLines.isEmpty();
        int paragraphGap = hasBothParagraphs ? TOOLTIP_PARAGRAPH_GAP - this.lastLineSpacing() : 0;
        int lineCount = descriptionLines.size() + footerLines.size();
        int boxHeight = 2 * TOOLTIP_PADDING + lineCount * TOOLTIP_LINE_HEIGHT - this.lastLineSpacing() + paragraphGap;
        int boxTop = tooltipTop(rowY, rowHeight, listTop, listBottom, boxHeight);
        int boxBottom = Math.min(listBottom, boxTop + boxHeight);
        ChaosTooltips.begin(graphics, ChaosTooltips.SCREEN_Z);
        graphics.enableScissor(boxLeft, boxTop, boxLeft + boxWidth, boxBottom);
        graphics.fill(boxLeft, boxTop, boxLeft + boxWidth, boxBottom, this.palette.tooltip());
        int textLeft = boxLeft + TOOLTIP_PADDING;
        int textY = this.renderLines(graphics, descriptionLines, textLeft, boxTop + TOOLTIP_PADDING, this.palette.text());
        if (footerLines.size() == 1) {
            ChaosTextEffects.drawWithEffects(graphics, this.font, footer, textLeft, textY + paragraphGap, this.palette.muted());
        } else {
            this.renderLines(graphics, footerLines, textLeft, textY + paragraphGap, this.palette.muted());
        }
        graphics.disableScissor();
        ChaosTooltips.end(graphics);
    }

    private List<FormattedCharSequence> splitLines(Component text, int width) {
        return text == null ? List.of() : this.font.split(text, width);
    }

    private int widestLine(List<FormattedCharSequence> lines) {
        int width = 0;
        for (FormattedCharSequence line : lines) width = Math.max(width, this.font.width(line));
        return width;
    }

    private int lastLineSpacing() {
        return TOOLTIP_LINE_HEIGHT - this.font.lineHeight;
    }

    private static int tooltipTop(int rowY, int rowHeight, int listTop, int listBottom, int boxHeight) {
        int aboveRow = rowY - ROW_INSET - boxHeight;
        int roomAbove = rowY - ROW_INSET - listTop;
        int roomBelow = listBottom - (rowY + rowHeight + ROW_INSET);
        boolean fitsAbove = boxHeight <= roomAbove || roomAbove >= roomBelow;
        return fitsAbove ? Math.max(listTop, aboveRow) : rowY + rowHeight + ROW_INSET;
    }

    private int renderLines(GuiGraphics graphics, List<FormattedCharSequence> lines, int x, int y, int color) {
        int lineY = y;
        for (FormattedCharSequence line : lines) {
            graphics.drawString(this.font, line, x, lineY, color);
            lineY += TOOLTIP_LINE_HEIGHT;
        }
        return lineY;
    }

    public FormattedCharSequence fitToWidth(Component text, int width) {
        return fitToWidth(this.font, text, width);
    }

    public static FormattedCharSequence fitToWidth(Font font, Component text, int width) {
        if (font.width(text) <= width) return text.getVisualOrderText();
        FormattedText head = font.substrByWidth(text, Math.max(0, width - font.width(ELLIPSIS)));
        return Language.getInstance().getVisualOrder(FormattedText.composite(head, ELLIPSIS));
    }

    public void playClickSound() {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, CLICK_SOUND_PITCH));
    }

    public int linkWidth(Component label) {
        return this.font.width(label) + this.font.width(LINK_SUFFIX);
    }

//#if MC >= 26.3
    //$$ @Override
    //$$ public boolean charTyped(CharacterEvent event) {
        //$$ return this.typeCharacter(event.codepoint()) || super.charTyped(event);
    //$$ }
//#else
    @Override
    public boolean charTyped(char character, int modifiers) {
        return this.typeCharacter(character) || super.charTyped(character, modifiers);
    }
//#endif

//#if MC < 1.21.1
    /** The 1.21.1 background hook, so subclasses override one signature on every version. */
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
    }
//#endif
}
