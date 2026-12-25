package dev.elifian.chaoslib.core.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.elifian.chaoslib.common.api.tick.ChaosClock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.util.Mth;

/** Text of the number being typed into a row: caret, selection and the keys of the house number entry. */
public final class ChaosNumberEntry {
    public enum Outcome {
        TYPING,
        APPLY,
        CANCEL
    }

    private static final int MAX_LENGTH = 12;
    private static final long BLINK_MILLIS = 500L;

    private final StringBuilder text = new StringBuilder();
    private Object owner;
    private boolean isDragging;
    private int caret;
    private int anchor;
    private long caretMovedMillis;
    private int left;
    private int top;
    private int right;
    private int bottom;

    public void open(Object owner, String initial) {
        this.owner = owner;
        this.text.setLength(0);
        this.text.append(allowedPrefix(initial, MAX_LENGTH));
        this.anchor = 0;
        this.moveCaret(this.text.length(), false);
    }

    public void close() {
        this.owner = null;
        this.isDragging = false;
    }

    public boolean isDragging() {
        return this.isDragging;
    }

    public void beginDrag() {
        this.isDragging = true;
    }

    public void endDrag() {
        this.isDragging = false;
    }

    public boolean isOpen() {
        return this.owner != null;
    }

    public boolean isOwnedBy(Object row) {
        return this.owner == row;
    }

    public Object owner() {
        return this.owner;
    }

    public String text() {
        return this.text.toString();
    }

    public int caret() {
        return this.caret;
    }

    public int selectionStart() {
        return Math.min(this.caret, this.anchor);
    }

    public int selectionEnd() {
        return Math.max(this.caret, this.anchor);
    }

    public boolean isCaretVisible() {
        return (ChaosClock.millis() - this.caretMovedMillis) / BLINK_MILLIS % 2 == 0;
    }

    public void setBounds(int left, int top, int right, int bottom) {
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
    }

    public boolean contains(double mouseX, double mouseY) {
        return mouseX >= this.left && mouseX < this.right && mouseY >= this.top && mouseY < this.bottom;
    }

    /** Puts the caret at the character boundary nearest to {@code mouseX}, given where the text starts. */
    public void placeCaret(Font font, double mouseX, int textLeft, boolean isExtending) {
        int index = 0;
        while (index < this.text.length() && textLeft + font.width(this.text.substring(0, index + 1)) - font.width(this.text.substring(index, index + 1)) / 2.0 <= mouseX) {
            index++;
        }
        this.moveCaret(index, !isExtending);
    }

    public Outcome key(int keyCode, boolean isShift, boolean isControl) {
        if (keyCode == InputConstants.KEY_ESCAPE) return Outcome.CANCEL;
        if (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER) return Outcome.APPLY;
        if (isControl && this.control(keyCode)) return Outcome.TYPING;
        boolean isCollapsing = !isShift;
        switch (keyCode) {
            case InputConstants.KEY_LEFT -> this.moveCaret(isControl ? 0 : this.caret - 1, isCollapsing);
            case InputConstants.KEY_RIGHT -> this.moveCaret(isControl ? this.text.length() : this.caret + 1, isCollapsing);
            case InputConstants.KEY_HOME -> this.moveCaret(0, isCollapsing);
            case InputConstants.KEY_END -> this.moveCaret(this.text.length(), isCollapsing);
            case InputConstants.KEY_BACKSPACE -> this.erase(-1);
            case InputConstants.KEY_DELETE -> this.erase(1);
            default -> {
            }
        }
        return Outcome.TYPING;
    }

    public void type(int codepoint) {
        if (isAllowed(codepoint)) this.insert(Character.toString(codepoint));
    }

    private boolean control(int keyCode) {
        switch (keyCode) {
            case InputConstants.KEY_A -> {
                this.anchor = 0;
                this.moveCaret(this.text.length(), false);
            }
            case InputConstants.KEY_C -> this.copySelection();
            case InputConstants.KEY_X -> {
                this.copySelection();
                this.deleteSelection();
            }
            case InputConstants.KEY_V -> this.paste();
            default -> {
                return false;
            }
        }
        return true;
    }

    private void copySelection() {
        if (this.selectionStart() != this.selectionEnd()) {
            Minecraft.getInstance().keyboardHandler.setClipboard(this.text.substring(this.selectionStart(), this.selectionEnd()));
        }
    }

    private void paste() {
        String clipboard = Minecraft.getInstance().keyboardHandler.getClipboard().trim();
        if (!clipboard.isEmpty() && clipboard.codePoints().allMatch(ChaosNumberEntry::isAllowed)) this.insert(clipboard);
    }

    private void erase(int direction) {
        if (this.selectionStart() == this.selectionEnd()) {
            int target = Mth.clamp(this.caret + direction, 0, this.text.length());
            this.anchor = target;
        }
        this.deleteSelection();
    }

    private void deleteSelection() {
        int start = this.selectionStart();
        this.text.delete(start, this.selectionEnd());
        this.anchor = start;
        this.moveCaret(start, false);
    }

    private void insert(String inserted) {
        this.deleteSelection();
        String fitted = allowedPrefix(inserted, MAX_LENGTH - this.text.length());
        this.text.insert(this.caret, fitted);
        this.anchor = this.caret + fitted.length();
        this.moveCaret(this.anchor, false);
    }

    private void moveCaret(int index, boolean isCollapsing) {
        this.caret = Mth.clamp(index, 0, this.text.length());
        if (isCollapsing) this.anchor = this.caret;
        this.caretMovedMillis = ChaosClock.millis();
    }

    private static boolean isAllowed(int codepoint) {
        return codepoint >= '0' && codepoint <= '9' || codepoint == '-' || codepoint == '.' || codepoint == ',';
    }

    private static String allowedPrefix(String value, int limit) {
        StringBuilder kept = new StringBuilder();
        value.codePoints().filter(ChaosNumberEntry::isAllowed).limit(Math.max(0, limit)).forEach(kept::appendCodePoint);
        return kept.toString();
    }
}
