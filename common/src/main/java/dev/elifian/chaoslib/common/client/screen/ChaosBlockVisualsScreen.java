package dev.elifian.chaoslib.common.client.screen;

import dev.elifian.chaoslib.common.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.common.config.ChaosLibClientOptions;
import dev.elifian.chaoslib.common.engine.block.ChaosBlockEntityVisualTable;
import dev.elifian.chaoslib.common.engine.block.ChaosBlockEntityVisuals;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaVisuals;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.Services;
import dev.elifian.chaoslib.core.screen.ChaosFlatButton;
import dev.elifian.chaoslib.core.screen.ChaosStyledScreen;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;
//#if MC >= 26.3
//$$ import net.minecraft.client.input.InputWithModifiers;
//$$ import net.minecraft.client.input.MouseButtonEvent;
//#endif

/**
 * Per type switches of the block entities ChaosLib draws on its engine, grouped by mod. Edits a working copy and applies it once on close.
 */
@ClientOnly
public final class ChaosBlockVisualsScreen extends ChaosStyledScreen {
    private static final String VANILLA_NAMESPACE = "minecraft";
    private static final String TYPE_NAME_KEY = "chaoslib.block_visuals.type.";
    private static final int BUTTON_GAP = 4;
    private static final int ICON_SIZE = 16;
    private static final int ICON_GAP = 4;

    private final List<Group> groups;
    // Ids the player switched off, unknown ones included so ids of removed mods survive the edit.
    private final Set<String> disabled;
    private final List<Row> rows = new ArrayList<>();
    private final List<ChaosFlatButton> buttons = new ArrayList<>();
    private @Nullable EditBox search;
    private String query = "";
    private int contentHeight;
    private int listTop;
    private int listBottom;
    private double scroll;

    public ChaosBlockVisualsScreen(Screen parent) {
        super(Component.translatable("chaoslib.block_visuals.title"), parent, ChaosSettingsScreen.PALETTE);
        this.groups = groups();
        this.disabled = new LinkedHashSet<>(ChaosLibClientConfig.rendering().disabledBlockEntityVisuals);
    }

    private static List<Group> groups() {
        Collection<ChaosBlockEntityVisualTable.Entry> entries = ChaosBlockEntityVisuals.registered();
        Map<ChaosBlockEntityVisualTable.Entry, Block> firstBlocks = new LinkedHashMap<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            for (ChaosBlockEntityVisualTable.Entry entry : entries) {
                if (!firstBlocks.containsKey(entry) && entry.type().isValid(block.defaultBlockState())) firstBlocks.put(entry, block);
            }
        }
        Map<String, List<Kind>> kindsByMod = new LinkedHashMap<>();
        for (ChaosBlockEntityVisualTable.Entry entry : entries) {
            String namespace = entry.id().substring(0, entry.id().indexOf(':'));
            kindsByMod.computeIfAbsent(namespace, key -> new ArrayList<>()).add(kind(entry, firstBlocks.get(entry)));
        }
        List<Group> groups = new ArrayList<>();
        kindsByMod.forEach((namespace, kinds) -> groups.add(new Group(namespace, Component.literal(Services.PLATFORM.modName(namespace)), kinds)));
        groups.sort(Comparator.comparing((Group group) -> !group.namespace.equals(VANILLA_NAMESPACE)).thenComparing(group -> group.name.getString().toLowerCase(Locale.ROOT)));
        return groups;
    }

    private static Kind kind(ChaosBlockEntityVisualTable.Entry entry, @Nullable Block firstBlock) {
        String nameKey = TYPE_NAME_KEY + entry.id().replace(':', '.');
        Component name;
        if (Language.getInstance().has(nameKey)) name = Component.translatable(nameKey);
        else if (firstBlock != null) name = firstBlock.getName();
        else name = Component.literal(entry.id());
        ItemStack icon = firstBlock == null || firstBlock.asItem() == Items.AIR ? ItemStack.EMPTY : new ItemStack(firstBlock);
        ChaosVanillaVisuals.Holdout holdout = firstBlock == null ? null : ChaosVanillaVisuals.holdout(entry.visual(), entry.type(), firstBlock.defaultBlockState());
        Component heldBy = holdout == null ? null : Component.translatable("chaoslib.block_visuals.held." + holdout.name().toLowerCase(Locale.ROOT));
        return new Kind(entry.id(), name, icon, heldBy);
    }

    @Override
    protected void init() {
        this.buttons.clear();
        int buttonTop = this.buttonTop();
        ChaosFlatButton allOn = this.addButton(buttonTop, Component.translatable("chaoslib.block_visuals.all_on"), () -> this.setShown(true));
        ChaosFlatButton allOff = this.addButton(buttonTop, Component.translatable("chaoslib.block_visuals.all_off"), () -> this.setShown(false));
        ChaosFlatButton done = this.addButton(buttonTop, CommonComponents.GUI_DONE, this::onClose);
        allOn.setX(MARGIN);
        allOff.setX(MARGIN + allOn.getWidth() + BUTTON_GAP);
        done.setX(this.width - MARGIN - done.getWidth());
        this.listBottom = buttonTop - MARGIN;
        int titleBottom = MARGIN + ROW_HEIGHT;
        this.listTop = titleBottom + GROUP_GAP;
        this.search = null;
        if (this.fullHeight() > this.listBottom - this.listTop) {
            EditBox search = new EditBox(this.font, MARGIN + 1, this.listTop + 1, this.rowsRight() - MARGIN - 2, ROW_HEIGHT - 2, Component.translatable("chaoslib.block_visuals.search"));
            search.setHint(Component.translatable("chaoslib.block_visuals.search").withStyle(ChatFormatting.DARK_GRAY));
            search.setValue(this.query);
            search.setResponder(this::onSearch);
            this.search = this.addRenderableWidget(search);
            this.listTop += ROW_HEIGHT + GROUP_GAP;
        }
        this.rebuildRows();
    }

    private ChaosFlatButton addButton(int y, Component label, Runnable action) {
        ChaosFlatButton button = this.addRenderableWidget(new ChaosFlatButton(0, y, ChaosFlatButton.widthFor(this.font, label, BUTTON_WIDTH), BUTTON_HEIGHT, label, action));
        this.buttons.add(button);
        return button;
    }

    private void onSearch(String text) {
        this.query = text.trim().toLowerCase(Locale.ROOT);
        this.scroll = 0.0;
        this.rebuildRows();
    }

    private void rebuildRows() {
        for (Row row : this.rows) this.removeWidget(row);
        this.rows.clear();
        int y = 0;
        for (Group group : this.groups) {
            List<Kind> shown = this.matching(group);
            if (shown.isEmpty()) continue;
            if (y > 0) y += SECTION_GAP;
            this.rows.add(new GroupRow(group, shown, y));
            y += ROW_HEIGHT + GROUP_GAP;
            for (Kind kind : shown) {
                this.rows.add(new KindRow(kind, y));
                y += ROW_HEIGHT;
            }
        }
        this.contentHeight = y;
        for (Row row : this.rows) this.addWidget(row);
        this.scroll = Mth.clamp(this.scroll, 0.0, this.maxScroll());
    }

    // Height of the unfiltered list, which decides whether the search field is needed at all.
    private int fullHeight() {
        int height = Math.max(0, this.groups.size() - 1) * SECTION_GAP;
        for (Group group : this.groups) height += ROW_HEIGHT + GROUP_GAP + group.kinds.size() * ROW_HEIGHT;
        return height;
    }

    private List<Kind> matching(Group group) {
        if (this.query.isEmpty() || group.name.getString().toLowerCase(Locale.ROOT).contains(this.query)) return group.kinds;
        List<Kind> shown = new ArrayList<>();
        for (Kind kind : group.kinds) {
            if (kind.name.getString().toLowerCase(Locale.ROOT).contains(this.query) || kind.id.contains(this.query)) shown.add(kind);
        }
        return shown;
    }

    private void setShown(boolean on) {
        for (Group group : this.groups) this.setAll(this.matching(group), on);
    }

    private void setAll(List<Kind> kinds, boolean on) {
        for (Kind kind : kinds) {
            if (kind.heldBy != null) continue;
            if (on) this.disabled.remove(kind.id);
            else this.disabled.add(kind.id);
        }
    }

    private boolean isOn(Kind kind) {
        return !this.disabled.contains(kind.id);
    }

    private static boolean masterOn() {
        return ChaosLibClientConfig.rendering().blockEntityVisuals;
    }

    @Override
    public void removed() {
        if (new HashSet<>(ChaosLibClientConfig.rendering().disabledBlockEntityVisuals).equals(this.disabled)) return;
        ChaosLibClientOptions next = ChaosLibClientConfig.get().copy();
        next.rendering.disabledBlockEntityVisuals = new ArrayList<>(this.disabled);
        ChaosLibClientConfig.apply(next);
    }

    @Override
    public void setFocused(@Nullable GuiEventListener focused) {
        super.setFocused(focused);
        if (focused instanceof Row row) this.scrollToShow(row);
    }

    private void scrollToShow(Row row) {
        double visible = this.listBottom - this.listTop;
        if (row.contentTop < this.scroll) this.scroll = row.contentTop;
        else if (row.contentTop + ROW_HEIGHT > this.scroll + visible) this.scroll = row.contentTop + ROW_HEIGHT - visible;
    }

    private int rowsRight() {
        return this.width - MARGIN - SCROLLBAR_SPACE;
    }

    private double maxScroll() {
        return Math.max(0, this.contentHeight - (this.listBottom - this.listTop));
    }

    private void positionRows() {
        for (Row row : this.rows) {
            int y = this.listTop + row.contentTop - (int) this.scroll;
            row.setY(y);
            row.visible = y + ROW_HEIGHT > this.listTop && y < this.listBottom;
        }
    }

    @Override
    protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.positionRows();
        int right = this.rowsRight();
        this.renderTitleHeader(graphics, MARGIN, MARGIN, right - MARGIN, this.title, this.summary());
        boolean isOverList = mouseY >= this.listTop && mouseY < this.listBottom;
        int rowMouseX = isOverList ? mouseX : -1;
        int rowMouseY = isOverList ? mouseY : -1;
        graphics.enableScissor(MARGIN, this.listTop, right, this.listBottom);
        for (Row row : this.rows) {
            if (!row.visible) continue;
//#if MC >= 26.3
            //$$ row.extractRenderState(graphics, rowMouseX, rowMouseY, partialTick);
//#else
            row.render(graphics, rowMouseX, rowMouseY, partialTick);
//#endif
        }
        if (this.rows.isEmpty()) {
            Component nothing = Component.translatable("chaoslib.block_visuals.no_results");
            graphics.drawString(this.font, nothing, (MARGIN + right - this.font.width(nothing)) / 2, this.listTop + TEXT_TOP, this.palette.muted());
        }
        graphics.disableScissor();
        renderScrollbar(graphics, this.palette, this.scrollbarLeft(), this.listTop, this.listBottom, this.scroll, this.contentHeight);
        Row hovered = this.hoveredRow(rowMouseX, rowMouseY);
        if (hovered != null) this.renderTooltip(graphics, hovered.getX(), hovered.getY(), hovered.getWidth(), ROW_HEIGHT, this.listTop, this.listBottom, mouseX, hovered.description(), hovered.footer());
    }

    private Component summary() {
        if (!masterOn()) return Component.translatable("chaoslib.block_visuals.master_off").withStyle(style -> style.withColor(this.palette.accentLight() & RGB_MASK));
        return Component.translatable("chaoslib.block_visuals.summary", this.onCount(), this.switchableCount());
    }

    private int onCount() {
        int count = 0;
        for (Group group : this.groups) {
            for (Kind kind : group.kinds) {
                if (kind.heldBy == null && this.isOn(kind)) count++;
            }
        }
        return count;
    }

    private int switchableCount() {
        int count = 0;
        for (Group group : this.groups) {
            for (Kind kind : group.kinds) {
                if (kind.heldBy == null) count++;
            }
        }
        return count;
    }

    private int scrollbarLeft() {
        return this.rowsRight() + MARGIN;
    }

    private void scrollTo(double mouseY) {
        this.scroll = scrollAt(mouseY, this.listTop, this.listBottom, this.contentHeight);
    }

    private @Nullable Row hoveredRow(int mouseX, int mouseY) {
        for (Row row : this.rows) {
            if (row.visible && mouseX >= row.getX() && mouseX < row.getX() + row.getWidth() && mouseY >= row.getY() && mouseY < row.getY() + ROW_HEIGHT) return row;
        }
        return null;
    }

    private boolean isOverControl(double mouseX, double mouseY) {
        if (this.search != null && this.search.isMouseOver(mouseX, mouseY)) return true;
        for (ChaosFlatButton button : this.buttons) {
            if (button.isMouseOver(mouseX, mouseY)) return true;
        }
        return false;
    }

    private boolean clickList(double mouseX, double mouseY, int button) {
        boolean scrolls = this.contentHeight > this.listBottom - this.listTop;
        if (button == 0 && scrolls && isOverScrollbar(mouseX, mouseY, this.scrollbarLeft(), this.listTop, this.listBottom)) {
            return this.startScrollbarDrag(mouseY, this::scrollTo);
        }
        // Rows keep their bounds past the list edges, where only the search field and buttons take clicks.
        boolean isOutsideList = mouseY < this.listTop || mouseY >= this.listBottom;
        return isOutsideList && mouseX < this.rowsRight() && !this.isOverControl(mouseX, mouseY);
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
        return this.clickList(mouseX, mouseY, button) || super.mouseClicked(mouseX, mouseY, button);
    }

    private void scrollBy(double amount) {
        this.scroll = Mth.clamp(this.scroll - amount * SCROLL_STEP, 0.0, this.maxScroll());
    }

    private record Kind(String id, Component name, ItemStack icon, @Nullable Component heldBy) {
    }

    private record Group(String namespace, Component name, List<Kind> kinds) {
    }

    private abstract class Row extends AbstractButton {
        final int contentTop;

        Row(int inset, int contentTop, Component name) {
            super(MARGIN + inset, 0, ChaosBlockVisualsScreen.this.rowsRight() - MARGIN - inset, ROW_HEIGHT, name);
            this.contentTop = contentTop;
        }

        abstract boolean isOn();

        /** Tooltip text over the muted footer; null when the footer says everything. */
        abstract @Nullable Component description();

        abstract Component footer();

        abstract void toggle();

        // Rows scrolled out of the list stay reachable from the keyboard; focusing one scrolls it in.
        @Override
        public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event) {
            return this.active && !this.isFocused() ? ComponentPath.leaf(this) : null;
        }

        @Override
//#if MC >= 26.3
        //$$ public void onPress(InputWithModifiers input) {
//#else
        public void onPress() {
//#endif
            this.toggle();
        }

        @Override
        protected MutableComponent createNarrationMessage() {
            Component state = this.active ? CommonComponents.optionStatus(this.isOn()) : Component.translatable("chaoslib.block_visuals.held");
            return AbstractWidget.wrapDefaultNarrationMessage(CommonComponents.optionNameValue(this.getMessage(), state));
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
            this.draw(graphics, this.isHoveredOrFocused());
        }

        abstract void draw(GuiGraphics graphics, boolean isLit);
    }

    private final class GroupRow extends Row {
        private final String namespace;
        private final List<Kind> kinds;

        GroupRow(Group group, List<Kind> kinds, int contentTop) {
            super(0, contentTop, group.name);
            this.namespace = group.namespace;
            this.kinds = kinds;
            this.active = kinds.stream().anyMatch(kind -> kind.heldBy == null);
        }

        @Override
        boolean isOn() {
            for (Kind kind : this.kinds) {
                if (kind.heldBy == null && !ChaosBlockVisualsScreen.this.isOn(kind)) return false;
            }
            return true;
        }

        @Override
        Component description() {
            return Component.translatable("chaoslib.block_visuals.group.tooltip");
        }

        @Override
        Component footer() {
            return Component.literal(this.namespace);
        }

        @Override
        void toggle() {
            ChaosBlockVisualsScreen.this.setAll(this.kinds, !this.isOn());
        }

        @Override
        void draw(GuiGraphics graphics, boolean isLit) {
            ChaosBlockVisualsScreen screen = ChaosBlockVisualsScreen.this;
            screen.renderSectionHeader(graphics, this.getX(), this.getY(), this.getWidth(), this.getMessage(), isLit);
            if (this.active) renderTickBox(graphics, screen.palette, this.getX() + this.getWidth(), this.getY(), this.isOn(), masterOn());
        }
    }

    private final class KindRow extends Row {
        private final Kind kind;

        KindRow(Kind kind, int contentTop) {
            super(ROW_INSET, contentTop, kind.name);
            this.kind = kind;
            this.active = kind.heldBy == null;
        }

        @Override
        boolean isOn() {
            return ChaosBlockVisualsScreen.this.isOn(this.kind);
        }

        @Override
        @Nullable Component description() {
            if (this.kind.heldBy != null) return this.kind.heldBy;
            if (!masterOn()) return Component.translatable("chaoslib.block_visuals.master_off.tooltip", Component.translatable("chaoslib.sodium.option.block_entity_visuals"));
            return null;
        }

        @Override
        Component footer() {
            return Component.literal(this.kind.id);
        }

        @Override
        void toggle() {
            Set<String> disabled = ChaosBlockVisualsScreen.this.disabled;
            if (!disabled.remove(this.kind.id)) disabled.add(this.kind.id);
        }

        @Override
        void draw(GuiGraphics graphics, boolean isLit) {
            ChaosBlockVisualsScreen screen = ChaosBlockVisualsScreen.this;
            int x = this.getX();
            int y = this.getY();
            int right = x + this.getWidth();
            renderRowBackground(graphics, screen.palette, x, y, this.getWidth(), ROW_HEIGHT, isLit);
            graphics.renderItem(this.kind.icon, x + ROW_INSET, y);
            int textLeft = x + ROW_INSET + ICON_SIZE + ICON_GAP;
            int controlWidth = TICK_BOX_CONTROL_WIDTH;
            if (this.active) {
                renderTickBox(graphics, screen.palette, right, y, this.isOn(), masterOn());
            } else {
                FormattedCharSequence held = screen.fitToWidth(Component.translatable("chaoslib.block_visuals.held"), (right - textLeft) / 2);
                controlWidth = TEXT_PADDING + screen.font.width(held);
                graphics.drawString(screen.font, held, right - controlWidth, y + TEXT_TOP, screen.palette.muted());
            }
            int labelColor = this.active && masterOn() ? screen.palette.text() : screen.palette.muted();
            graphics.drawString(screen.font, screen.fitToWidth(this.getMessage(), right - textLeft - controlWidth - TEXT_PADDING), textLeft, y + TEXT_TOP, labelColor);
        }
    }

//#if MC >= 1.21.1
    //$$ @Override
    //$$ public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        //$$ this.scrollBy(scrollY);
        //$$ return true;
    //$$ }
//#else
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        this.scrollBy(delta);
        return true;
    }
//#endif
}
