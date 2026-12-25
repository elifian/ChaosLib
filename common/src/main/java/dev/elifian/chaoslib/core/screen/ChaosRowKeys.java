package dev.elifian.chaoslib.core.screen;

import static dev.elifian.chaoslib.core.screen.ChaosStyledScreen.ROW_HEIGHT;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.function.IntPredicate;
import net.minecraft.util.Mth;
//#if MC >= 26.3
//$$ import net.minecraft.client.Minecraft;
//#else
import net.minecraft.client.gui.screens.Screen;
//#endif

/** Keyboard model shared by the row lists: focus order, steps and the scroll that keeps the focused row visible. */
public final class ChaosRowKeys {
    public static final int NO_FOCUS = -1;
    private static final int CTRL_STEPS = 10;

    private ChaosRowKeys() {
    }

    public static boolean isNext(int keyCode, boolean isShift) {
        return keyCode == InputConstants.KEY_DOWN || keyCode == InputConstants.KEY_TAB && !isShift;
    }

    public static boolean isPrevious(int keyCode, boolean isShift) {
        return keyCode == InputConstants.KEY_UP || keyCode == InputConstants.KEY_TAB && isShift;
    }

    public static boolean isActivate(int keyCode) {
        return keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER || keyCode == InputConstants.KEY_SPACE;
    }

    /** -1 for Left, 1 for Right, 0 for any other key. */
    public static int stepDirection(int keyCode) {
        if (keyCode == InputConstants.KEY_LEFT) return -1;
        return keyCode == InputConstants.KEY_RIGHT ? 1 : 0;
    }

    public static int stepCount(boolean isControl) {
        return isControl ? CTRL_STEPS : 1;
    }

    /** The next focusable index in {@code direction}, wrapping; with no focus the first move lands on the first or last row. */
    public static int move(int focused, int count, int direction, IntPredicate isFocusable) {
        for (int offset = 1; offset <= count; offset++) {
            int index = focused == NO_FOCUS ? (direction > 0 ? offset - 1 : count - offset) : Math.floorMod(focused + direction * offset, count);
            if (isFocusable.test(index)) return index;
        }
        return focused;
    }

    public static double scrollToShow(double scroll, int rowTop, int listHeight, double maxScroll) {
        return Mth.clamp(Mth.clamp(scroll, rowTop + ROW_HEIGHT - listHeight, rowTop), 0.0, maxScroll);
    }

    public static double snapHalfUp(double value, double min, double step) {
        return min + Math.floor((value - min) / step + 0.5) * step;
    }

//#if MC >= 26.3
    //$$ public static boolean isShift() {
        //$$ return Minecraft.getInstance().hasShiftDown();
    //$$ }
//$$
    //$$ public static boolean isControl() {
        //$$ return Minecraft.getInstance().hasControlDown();
    //$$ }
//#else
    public static boolean isShift() {
        return Screen.hasShiftDown();
    }

    public static boolean isControl() {
        return Screen.hasControlDown();
    }
//#endif
}
