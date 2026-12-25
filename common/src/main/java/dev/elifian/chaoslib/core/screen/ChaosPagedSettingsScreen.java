package dev.elifian.chaoslib.core.screen;

import com.google.common.primitives.Doubles;
import com.mojang.blaze3d.platform.InputConstants;
import dev.elifian.chaoslib.core.screen.ChaosSettingsOption.Action;
import dev.elifian.chaoslib.core.screen.ChaosSettingsOption.Cycle;
import dev.elifian.chaoslib.core.screen.ChaosSettingsOption.Impact;
import dev.elifian.chaoslib.core.screen.ChaosSettingsOption.Slider;
import dev.elifian.chaoslib.core.screen.ChaosSettingsOption.Toggle;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
//#if MC >= 26.3
//$$ import net.minecraft.client.input.MouseButtonEvent;
//$$ import net.minecraft.client.renderer.RenderPipelines;
//#endif

/**
 * Settings of one mod: its pages listed on the left under the mod name, every page's rows in one scrolled list on the right.
 * Edits stay pending in {@link ChaosSettingsChanges} until Apply or Done.
 */
public abstract class ChaosPagedSettingsScreen extends ChaosStyledScreen {
    private static final int MAX_PAGE_LIST_WIDTH = 125;
    private static final int PAGE_LIST_TOP_GAP = 2;
    private static final int MOD_HEADER_HEIGHT = 27;
    private static final int PAGE_TEXT_LEFT = 8;
    private static final int MOD_ICON_SIZE = 19;
    private static final int MOD_ICON_TEXTURE_SIZE = 38;
    private static final int MOD_NAME_LEFT = MOD_ICON_SIZE + 5;
    private static final int SELECTION_BAR_WIDTH = 3;
    private static final Component APPLY = Component.translatable("chaoslib.settings.apply");
    private static final Component INTEGRATIONS_TITLE = Component.translatable("chaoslib.settings.integrations");
    private static final Component CYCLE_HINT = Component.translatable("chaoslib.settings.cycle_hint");
    private static final int INTEGRATIONS_DIVIDER_HEIGHT = 16;
    private static final int INTEGRATIONS_LINE_GAP = 4;
    private static final int CYCLE_HINT_GAP = 4;
    private static final int MIN_SLIDER_WIDTH = 40;
    // Slider and value padding plus the label's end padding, the room a slider row keeps besides label, value and track.
    private static final int SLIDER_ROW_PADDING = 2 * TEXT_PADDING + LABEL_END_PADDING;
    private static final int HIGHLIGHT_ALPHA = 0x30000000;
    private static final int HIGHLIGHT_BAR_WIDTH = 2;
    private static final int OPAQUE = 0xFF000000;
    private static final int PREVIEW_ROW_BACKGROUND = 0x80000000;

    private final FormattedCharSequence modName;
    private final ResourceLocation modIcon;
    private final ChaosSettingsChanges changes;
    private final List<Page> pages;
    private final List<Line> lines = new ArrayList<>();
    private final int[] pageOffsets;
    private final Map<Slider, Integer> widestValues = new IdentityHashMap<>();
    private final int integrationStart;
    private int pageIndex;
    private int contentLeft;
    private int contentRight;
    private int contentTop;
    private int contentBottom;
    private int pageListRight;
    private int listLeft;
    private int listRight;
    private int listBottom;
    private double scroll;
    private Slider draggedSlider;
    private double draggedPosition;
    private int focusedLine = ChaosRowKeys.NO_FOCUS;
    private ChaosFlatButton applyButton;
    private ChaosFlatButton doneButton;

    /** @param modIcon a 38x38 texture drawn before the mod name */
    protected ChaosPagedSettingsScreen(Component title, Screen parent, ChaosPalette palette, Component modName, ResourceLocation modIcon, ChaosSettingsChanges changes, List<Page> pages) {
        super(title, parent, palette);
        this.modName = modName.getVisualOrderText();
        this.modIcon = modIcon;
        this.changes = changes;
        this.pages = pages;
        this.pageOffsets = new int[pages.size()];
        int firstIntegration = pages.size();
        for (int i = pages.size() - 1; i >= 0; i--) {
            if (pages.get(i).isIntegration()) firstIntegration = i;
        }
        this.integrationStart = firstIntegration;
    }

    @Override
    protected void init() {
        this.contentLeft = MARGIN;
        this.contentRight = this.width - MARGIN;
        this.contentTop = MARGIN;
        this.contentBottom = this.height - MARGIN;
        this.pageListRight = this.contentLeft + this.pageListWidth();
        this.listLeft = this.pageListRight + MARGIN;
        this.listRight = this.contentRight - SCROLLBAR_SPACE;
        int buttonTop = this.contentBottom - MARGIN - BUTTON_HEIGHT;
        this.listBottom = buttonTop - MARGIN;
        int doneWidth = ChaosFlatButton.widthFor(this.font, CommonComponents.GUI_DONE, BUTTON_WIDTH);
        int applyWidth = ChaosFlatButton.widthFor(this.font, APPLY, BUTTON_WIDTH);
        int doneLeft = this.contentRight - MARGIN - doneWidth;
        this.applyButton = this.addRenderableWidget(new ChaosFlatButton(doneLeft - MARGIN - applyWidth, buttonTop, applyWidth, BUTTON_HEIGHT, APPLY, this.changes::apply));
        this.doneButton = this.addRenderableWidget(new ChaosFlatButton(doneLeft, buttonTop, doneWidth, BUTTON_HEIGHT, CommonComponents.GUI_DONE, this::onClose));
        this.setButtonsVisible(!this.isHoldingPreview());
        this.layOutLines();
    }

    private int pageListWidth() {
        int textWidth = Math.max(MOD_NAME_LEFT + this.font.width(this.modName) + 1, this.pageListMinTextWidth());
        for (Page page : this.pages) textWidth = Math.max(textWidth, this.font.width(page.title()));
        if (this.integrationStart < this.pages.size()) {
            textWidth = Math.max(textWidth, this.font.width(INTEGRATIONS_TITLE) + INTEGRATIONS_LINE_GAP);
        }
        return Math.min(Math.max(MAX_PAGE_LIST_WIDTH, this.width / 3), PAGE_TEXT_LEFT + textWidth + PAGE_TEXT_LEFT + SELECTION_BAR_WIDTH);
    }

    /** The text width the page list keeps for {@link #renderPageListFooter}, within its maximum width. */
    protected int pageListMinTextWidth() {
        return 0;
    }

    protected int pageTextLeft() {
        return this.contentLeft + PAGE_TEXT_LEFT;
    }

    protected int pageTextWidth() {
        return this.pageListRight - this.contentLeft - PAGE_TEXT_LEFT - SELECTION_BAR_WIDTH - PAGE_TEXT_LEFT;
    }

    protected int pageListLeft() {
        return this.contentLeft;
    }

    protected int pageListRight() {
        return this.pageListRight;
    }

    protected int pageListTop() {
        return this.contentTop;
    }

    protected int pageListBottom() {
        return this.contentBottom;
    }

    /** Bottom of the last page entry, the top of the room a footer may use. */
    protected int pagesBottom() {
        return this.pageTop(this.pages.size() - 1) + ROW_HEIGHT;
    }

    private void layOutLines() {
        this.lines.clear();
        int y = 0;
        for (int i = 0; i < this.pages.size(); i++) {
            if (i > 0) y += SECTION_GAP;
            this.pageOffsets[i] = y;
            y += ROW_HEIGHT;
            for (List<ChaosSettingsOption> group : this.pages.get(i).groups()) {
                y += GROUP_GAP;
                for (ChaosSettingsOption option : group) {
                    this.lines.add(new Line(y, option));
                    y += ROW_HEIGHT;
                }
            }
        }
        this.scroll = Mth.clamp(this.scroll, 0.0, this.maxScroll());
    }

    @Override
    protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.applyButton.active = this.changes.hasChanges();
        if (this.isHoldingPreview()) {
            this.renderHeldRow(graphics);
            return;
        }
        this.renderPageList(graphics, mouseX, mouseY);
        Line hovered = this.renderOptions(graphics, mouseX, mouseY);
        renderScrollbar(graphics, this.palette, this.listRight + MARGIN, this.listTop(), this.listBottom, this.scroll, this.contentHeight());
        if (hovered != null && this.draggedSlider == null) this.renderOptionTooltip(graphics, hovered, mouseX);
    }

    private void renderHeldRow(GuiGraphics graphics) {
        int y = this.lineTop(this.lineOf(this.draggedSlider));
        int rowLeft = this.rowLeft();
        graphics.fill(rowLeft, y, this.listRight, y + ROW_HEIGHT, PREVIEW_ROW_BACKGROUND);
        this.renderOptionRow(graphics, this.draggedSlider, rowLeft, y, this.listRight - rowLeft, true);
    }

    private void renderModIcon(GuiGraphics graphics, int x, int y) {
//#if MC >= 26.3
        //$$ graphics.blit(RenderPipelines.GUI_TEXTURED, this.modIcon, x, y, 0, 0, MOD_ICON_SIZE, MOD_ICON_SIZE, MOD_ICON_TEXTURE_SIZE, MOD_ICON_TEXTURE_SIZE, MOD_ICON_TEXTURE_SIZE, MOD_ICON_TEXTURE_SIZE);
//#else
        graphics.blit(this.modIcon, x, y, MOD_ICON_SIZE, MOD_ICON_SIZE, 0, 0, MOD_ICON_TEXTURE_SIZE, MOD_ICON_TEXTURE_SIZE, MOD_ICON_TEXTURE_SIZE, MOD_ICON_TEXTURE_SIZE);
//#endif
    }

    private void renderPageList(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.fillGradient(this.contentLeft, this.contentTop, this.pageListRight, this.contentBottom, this.palette.row(), this.palette.header());
        int headerTop = this.modHeaderTop();
        this.renderModIcon(graphics, this.pageTextLeft(), headerTop + (MOD_HEADER_HEIGHT - MOD_ICON_SIZE) / 2);
        ChaosTextEffects.drawBold(graphics, this.font, this.modName, this.pageTextLeft() + MOD_NAME_LEFT, headerTop + (MOD_HEADER_HEIGHT - this.font.lineHeight + 1) / 2, this.palette.accentLight());
        for (int i = 0; i < this.pages.size(); i++) {
            int top = this.pageTop(i);
            if (i == this.integrationStart) this.renderIntegrationsDivider(graphics, top - INTEGRATIONS_DIVIDER_HEIGHT);
            boolean isSelected = i == this.pageIndex;
            boolean isHovered = isInside(mouseX, mouseY, this.contentLeft, top, this.pageListRight, top + ROW_HEIGHT);
            if (isHovered || isSelected) {
                graphics.fill(this.contentLeft, top, this.pageListRight, top + ROW_HEIGHT, isHovered ? this.palette.hover() : this.palette.header());
            }
            if (isSelected) {
                graphics.fill(this.pageListRight - SELECTION_BAR_WIDTH, top, this.pageListRight, top + ROW_HEIGHT, this.palette.accentLight());
            }
            int textColor = isSelected ? this.palette.accentLight() : isHovered ? this.palette.accent() : this.palette.accentDark();
            graphics.drawString(this.font, this.fitToWidth(this.pages.get(i).title(), this.pageTextWidth()), this.pageTextLeft(), top + (ROW_HEIGHT - this.font.lineHeight + 1) / 2, textColor);
        }
        this.renderPageListFooter(graphics, mouseX, mouseY);
    }

    /** Draws below the page entries, in the page list column. */
    protected void renderPageListFooter(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    /** A click in the page list column that hit no page; true when the footer took it. */
    protected boolean clickPageListFooter(double mouseX, double mouseY) {
        return false;
    }

    private void renderIntegrationsDivider(GuiGraphics graphics, int top) {
        int textLeft = this.pageTextLeft();
        graphics.drawString(this.font, INTEGRATIONS_TITLE, textLeft, top + (INTEGRATIONS_DIVIDER_HEIGHT - this.font.lineHeight) / 2 + 1, this.palette.accentDark());
        int lineLeft = textLeft + this.font.width(INTEGRATIONS_TITLE) + INTEGRATIONS_LINE_GAP;
        int lineY = top + INTEGRATIONS_DIVIDER_HEIGHT / 2;
        graphics.fill(lineLeft, lineY, this.pageListRight - PAGE_TEXT_LEFT, lineY + 1, this.palette.accentDark());
    }

    private int modHeaderTop() {
        return this.contentTop + PAGE_LIST_TOP_GAP;
    }

    private int pageTop(int index) {
        int dividerHeight = index >= this.integrationStart ? INTEGRATIONS_DIVIDER_HEIGHT : 0;
        return this.modHeaderTop() + MOD_HEADER_HEIGHT + index * ROW_HEIGHT + dividerHeight;
    }

    private Line renderOptions(GuiGraphics graphics, int mouseX, int mouseY) {
        int listTop = this.listTop();
        boolean isMouseInList = mouseY >= listTop && mouseY < this.listBottom;
        graphics.enableScissor(this.listLeft, listTop, this.listRight, this.listBottom);
        int rowLeft = this.rowLeft();
        int rowWidth = this.listRight - rowLeft;
        for (int i = 0; i < this.pages.size(); i++) {
            int headerTop = listTop + this.pageOffsets[i] - (int) this.scroll;
            if (headerTop + ROW_HEIGHT > listTop && headerTop < this.listBottom) {
                this.renderSectionHeader(graphics, this.listLeft, headerTop, this.listRight - this.listLeft, this.pages.get(i).title(), false);
            }
        }
        Line hovered = null;
        for (int i = 0; i < this.lines.size(); i++) {
            Line line = this.lines.get(i);
            int y = this.lineTop(line);
            if (y + ROW_HEIGHT <= listTop || y >= this.listBottom) continue;
            if (isMouseInList && isInside(mouseX, mouseY, rowLeft, y, this.listRight, y + ROW_HEIGHT)) hovered = line;
            boolean isFocused = i == this.focusedLine;
            renderRowBackground(graphics, this.palette, rowLeft, y, rowWidth, ROW_HEIGHT, isFocused);
            if (line.option().isChanged()) renderRowMarker(graphics, this.palette, rowLeft, y, ROW_HEIGHT);
            this.renderOptionRow(graphics, line.option(), rowLeft, y, rowWidth, isFocused);
        }
        graphics.disableScissor();
        return hovered;
    }

    private void renderOptionRow(GuiGraphics graphics, ChaosSettingsOption option, int rowLeft, int y, int rowWidth, boolean isHovered) {
        boolean isActive = option.isActive();
        int right = this.listRight;
        int controlWidth;
        if (option instanceof Toggle toggle) {
            renderTickBox(graphics, this.palette, right, y, toggle.value().getAsBoolean(), isActive);
            controlWidth = TICK_BOX_CONTROL_WIDTH;
        } else if (option instanceof Slider slider) {
            double position = this.sliderPositionOf(slider);
            Component value = isActive ? slider.label().apply(position) : this.disabledText(slider.label().apply(position));
            if (this.entry.isOwnedBy(slider)) {
                controlWidth = this.renderSliderEntry(graphics, right, sliderTrim(slider), this.trackWidth(slider), y, position);
            }
            else controlWidth = this.renderSlider(graphics, right, sliderTrim(slider), this.trackWidth(slider), y, value, this.valueMaxWidth(), position, isActive, isHovered || slider == this.draggedSlider);
            if (slider.hasCheckBox()) {
                renderTickBox(graphics, this.palette, right, y, slider.checked().getAsBoolean(), slider.active().getAsBoolean());
                controlWidth = Math.max(controlWidth, TICK_BOX_CONTROL_WIDTH);
            }
        } else if (option instanceof Cycle cycle) {
            controlWidth = this.renderCycle(graphics, cycle, y, isActive, isHovered);
        } else {
            controlWidth = this.renderAction(graphics, (Action) option, rowLeft, y, rowWidth, isActive);
        }
        Component shownName = isActive ? option.name() : this.disabledText(option.name());
        this.renderLabel(graphics, rowLeft, y, rowWidth, shownName, isActive ? this.palette.text() : this.palette.muted(), controlWidth);
    }

    private int renderCycle(GuiGraphics graphics, Cycle cycle, int y, boolean isActive, boolean isHovered) {
        int tickWidth = 0;
        if (cycle.hasCheckBox()) {
            renderTickBox(graphics, this.palette, this.listRight, y, cycle.checked().getAsBoolean(), cycle.active().getAsBoolean());
            tickWidth = TICK_BOX_TRIM;
        }
        int valueRight = this.listRight - tickWidth;
        Component label = cycle.label().get();
        Component shownLabel = isActive ? label : this.disabledText(label);
        int width = this.renderValue(graphics, valueRight, y, shownLabel, this.valueMaxWidth(), isActive ? this.palette.text() : this.palette.muted());
        if (isActive && isHovered) {
            int hintLeft = valueRight - width - CYCLE_HINT_GAP - this.font.width(CYCLE_HINT);
            graphics.drawString(this.font, CYCLE_HINT, hintLeft, y + (ROW_HEIGHT - this.font.lineHeight + 1) / 2, this.palette.muted());
        }
        return width + tickWidth;
    }

    private int renderAction(GuiGraphics graphics, Action action, int rowLeft, int y, int rowWidth, boolean isActive) {
        int right = this.listRight;
        int accent = this.palette.accent();
        if (action.isHighlighted()) {
            graphics.fill(rowLeft, y, right, y + ROW_HEIGHT, accent & RGB_MASK | HIGHLIGHT_ALPHA);
            graphics.fill(rowLeft, y, rowLeft + HIGHLIGHT_BAR_WIDTH, y + ROW_HEIGHT, accent | OPAQUE);
        }
        int tickWidth = 0;
        if (action.hasCheckBox()) {
            renderTickBox(graphics, this.palette, right, y, action.checked().getAsBoolean(), isActive);
            tickWidth = TICK_BOX_TRIM;
        }
        int linkRight = right - tickWidth;
        if (!action.isHighlighted()) {
            return this.renderLink(graphics, linkRight, y, action.label().get(), this.valueMaxWidth(), isActive) + tickWidth;
        }
        Component value = this.highlightedActionValue(action, rowWidth);
        Component shownValue = isActive ? value : this.disabledText(value);
        return this.renderValue(graphics, linkRight, y, shownValue, this.valueMaxWidth(), this.palette.text()) + tickWidth;
    }

    /** The value a highlighted action row shows in place of its link. */
    protected Component highlightedActionValue(Action action, int rowWidth) {
        return action.label().get();
    }

    private double sliderPositionOf(Slider slider) {
        return slider == this.draggedSlider ? this.draggedPosition : Mth.clamp(slider.position().getAsDouble(), 0.0, 1.0);
    }

    private static int sliderTrim(Slider slider) {
        return slider.hasCheckBox() ? TICK_BOX_TRIM : NO_SLIDER_TRIM;
    }

    /** The track gives way first: the label keeps its full width next to the widest value the slider can show. */
    private int trackWidth(Slider slider) {
        int labelAndValue = this.font.width(slider.name()) + this.widestValue(slider);
        return Mth.clamp(this.listRight - this.rowLeft() - labelAndValue - SLIDER_ROW_PADDING, MIN_SLIDER_WIDTH, SLIDER_WIDTH);
    }

    private int widestValue(Slider slider) {
        return this.widestValues.computeIfAbsent(slider, key -> {
            int widest = 0;
            for (int value = key.min(); value <= key.max(); value += key.step()) {
                widest = Math.max(widest, this.font.width(key.label().apply(Slider.positionAt(value, key.min(), key.max()))));
            }
            return widest;
        });
    }

    private int valueMaxWidth() {
        return (this.listRight - this.rowLeft()) / 2;
    }

    private void renderOptionTooltip(GuiGraphics graphics, Line line, int mouseX) {
        Impact impact = line.option().impact();
        this.renderTooltip(graphics, this.rowLeft(), this.lineTop(line), this.listRight - this.rowLeft(), ROW_HEIGHT, this.listTop(), this.listBottom, mouseX, line.option().tooltip(), impact == null ? null : impact.label());
    }

    /** True while a slider with a live preview is held; only its row is drawn then. */
    protected boolean isHoldingPreview() {
        return this.draggedSlider != null && this.draggedSlider.hasPreview();
    }

    /** Runs when a held preview slider is let go, after its value was applied. */
    protected void previewReleased() {
    }

    private void setButtonsVisible(boolean isVisible) {
        this.applyButton.visible = isVisible;
        this.doneButton.visible = isVisible;
    }

    private void startSliderDrag(Slider slider, double position) {
        this.draggedSlider = slider;
        this.moveSlider(position);
        if (slider.hasPreview()) this.setButtonsVisible(false);
    }

    private void moveSlider(double position) {
        this.draggedPosition = position;
        if (this.draggedSlider.hasPreview()) this.draggedSlider.preview().accept(position);
    }

    private void releaseSlider() {
        boolean wasHoldingPreview = this.isHoldingPreview();
        this.draggedSlider.apply().accept(this.draggedPosition);
        this.draggedSlider = null;
        if (wasHoldingPreview) {
            this.previewReleased();
            this.setButtonsVisible(true);
        }
    }

    @Override
//#if MC >= 26.3
    //$$ public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        //$$ double mouseX = event.x();
        //$$ double mouseY = event.y();
        //$$ int button = event.button();
//#else
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
//#endif
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (isOverScrollbar(mouseX, mouseY, this.scrollbarLeft(), this.listTop(), this.listBottom)) {
            return this.startScrollbarDrag(mouseY, this::scrollTo);
        }
        if (mouseX >= this.contentLeft && mouseX < this.pageListRight) return this.clickPageList(mouseY) || this.clickPageListFooter(mouseX, mouseY);
        if (mouseX >= this.rowLeft() && mouseX < this.listRight && mouseY >= this.listTop() && mouseY < this.listBottom) {
            return this.clickOption(mouseX, mouseY, button);
        }
        return false;
    }

    private boolean clickPageList(double mouseY) {
        int headerTop = this.modHeaderTop();
        int selected = mouseY >= headerTop && mouseY < headerTop + MOD_HEADER_HEIGHT ? 0 : -1;
        for (int i = 0; i < this.pages.size(); i++) {
            int top = this.pageTop(i);
            if (mouseY >= top && mouseY < top + ROW_HEIGHT) selected = i;
        }
        if (selected < 0) return false;
        this.playClickSound();
        this.pageIndex = selected;
        this.scroll = Mth.clamp(this.pageOffsets[selected], 0.0, this.maxScroll());
        return true;
    }

    private boolean clickOption(double mouseX, double mouseY, int button) {
        Line line = this.lineAt(mouseY);
        if (line == null) return false;
        int right = this.listRight;
        ChaosSettingsOption option = line.option();
        if (option.isActive()) {
            this.focusedLine = this.lines.indexOf(line);
            this.setFocused(null);
        }
        if (option instanceof Slider slider && slider.hasCheckBox() && slider.active().getAsBoolean() && isOverTickBox(mouseX, right)) {
            slider.check().accept(!slider.checked().getAsBoolean());
        } else if (option instanceof Action action && action.hasCheckBox() && action.isActive() && isOverTickBox(mouseX, right)) {
            action.check().run();
        } else if (option instanceof Cycle cycle && cycle.hasCheckBox() && cycle.active().getAsBoolean() && isOverTickBox(mouseX, right)) {
            cycle.check().accept(!cycle.checked().getAsBoolean());
        } else if (!option.isActive()) {
            return false;
        } else if (option instanceof Toggle toggle) {
            toggle.apply().accept(!toggle.value().getAsBoolean());
        } else if (option instanceof Slider slider) {
            if (!isOverSlider(mouseX, right, sliderTrim(slider), this.trackWidth(slider))) return false;
            this.startSliderDrag(slider, sliderPosition(mouseX, right, sliderTrim(slider), this.trackWidth(slider)));
        } else if (option instanceof Cycle cycle) {
            if (button != InputConstants.MOUSE_BUTTON_LEFT && button != InputConstants.MOUSE_BUTTON_RIGHT) return false;
            cycle.step().accept(button == InputConstants.MOUSE_BUTTON_LEFT ? 1 : -1);
        } else if (option instanceof Action action) {
            action.open().accept(this);
        } else {
            return false;
        }
        this.playClickSound();
        return true;
    }

    @Override
    protected boolean rowKeyPressed(int keyCode, boolean isShift, boolean isControl) {
        boolean isNext = ChaosRowKeys.isNext(keyCode, isShift);
        if (isNext || ChaosRowKeys.isPrevious(keyCode, isShift)) {
            this.moveFocus(isNext ? 1 : -1);
            return true;
        }
        if (this.focusedLine == ChaosRowKeys.NO_FOCUS || this.getFocused() != null) return false;
        ChaosSettingsOption option = this.lines.get(this.focusedLine).option();
        int direction = ChaosRowKeys.stepDirection(keyCode);
        if (direction != 0) return this.stepOption(option, direction, ChaosRowKeys.stepCount(isControl));
        return ChaosRowKeys.isActivate(keyCode) && this.activateOption(option);
    }

    private boolean stepOption(ChaosSettingsOption option, int direction, int count) {
        if (option instanceof Toggle toggle) toggle.apply().accept(!toggle.value().getAsBoolean());
        else if (option instanceof Cycle cycle) cycle.step().accept(direction * count);
        else if (option instanceof Slider slider) this.stepSlider(slider, direction, count);
        else return false;
        this.playClickSound();
        return true;
    }

    private boolean activateOption(ChaosSettingsOption option) {
        if (option instanceof Slider slider) {
            this.openEntry(slider, Integer.toString(slider.currentValue()));
            return true;
        }
        if (option instanceof Action action) {
            this.playClickSound();
            action.open().accept(this);
            return true;
        }
        return this.stepOption(option, 1, 1);
    }

    private void stepSlider(Slider slider, int direction, int count) {
        double stepped = ChaosRowKeys.snapHalfUp(slider.currentValue() + (double) direction * slider.step() * count, slider.min(), slider.step());
        slider.apply().accept(slider.positionOf((int) stepped));
    }

    @Override
    protected void applyEntry(Object owner, String text) {
        Double typed = Doubles.tryParse(text.trim().replace(',', '.'));
        if (typed != null && owner instanceof Slider slider) {
            slider.apply().accept(slider.positionOf((int) Math.round(typed)));
        }
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        boolean isInList = mouseX >= this.rowLeft() && mouseX < this.listRight && mouseY >= this.listTop() && mouseY < this.listBottom;
        Line line = isInList && !this.entry.isOpen() ? this.lineAt(mouseY) : null;
        if (line != null && line.option().isActive()) this.focusedLine = this.lines.indexOf(line);
        super.mouseMoved(mouseX, mouseY);
    }

    private void moveFocus(int direction) {
        this.focusedLine = ChaosRowKeys.move(this.focusedLine, this.lines.size(), direction, index -> this.lines.get(index).option().isActive());
        if (this.focusedLine == ChaosRowKeys.NO_FOCUS) return;
        this.scroll = ChaosRowKeys.scrollToShow(this.scroll, this.lines.get(this.focusedLine).offset(), this.listBottom - this.listTop(), this.maxScroll());
    }

    private Line lineAt(double mouseY) {
        for (Line line : this.lines) {
            int y = this.lineTop(line);
            if (mouseY >= y && mouseY < y + ROW_HEIGHT) return line;
        }
        return null;
    }

    private Line lineOf(ChaosSettingsOption option) {
        for (Line line : this.lines) {
            if (line.option() == option) return line;
        }
        return null;
    }

    private int scrollbarLeft() {
        return this.listRight + MARGIN;
    }

    private void scrollTo(double mouseY) {
        this.scroll = scrollAt(mouseY, this.listTop(), this.listBottom, this.contentHeight());
    }

    @Override
//#if MC >= 26.3
    //$$ public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        //$$ double mouseX = event.x();
//#else
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
//#endif
        if (this.draggedSlider != null) {
            this.moveSlider(sliderPosition(mouseX, this.listRight, sliderTrim(this.draggedSlider), this.trackWidth(this.draggedSlider)));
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
        if (this.draggedSlider != null) {
            this.releaseSlider();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        this.changes.apply();
        super.onClose();
    }

    protected static boolean isInside(double x, double y, int left, int top, int right, int bottom) {
        return x >= left && x < right && y >= top && y < bottom;
    }

    private int listTop() {
        return this.contentTop + MARGIN;
    }

    private int rowLeft() {
        return this.listLeft + ROW_INSET;
    }

    private int lineTop(Line line) {
        return this.listTop() + line.offset() - (int) this.scroll;
    }

    private int contentHeight() {
        return this.lines.isEmpty() ? ROW_HEIGHT : this.lines.get(this.lines.size() - 1).offset() + ROW_HEIGHT;
    }

    private double maxScroll() {
        return Math.max(0, this.contentHeight() - (this.listBottom - this.listTop()));
    }

    /** One entry of the page list; {@code isIntegration} pages follow the others under the integrations divider. */
    public record Page(Component title, List<List<ChaosSettingsOption>> groups, boolean isIntegration) {
    }

    private record Line(int offset, ChaosSettingsOption option) {
    }

//#if MC >= 1.21.1
    //$$ @Override
    //$$ public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        //$$ this.scroll = Mth.clamp(this.scroll - scrollY * SCROLL_STEP, 0.0, this.maxScroll());
        //$$ return true;
    //$$ }
//#else
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        this.scroll = Mth.clamp(this.scroll - delta * SCROLL_STEP, 0.0, this.maxScroll());
        return true;
    }
//#endif
}
