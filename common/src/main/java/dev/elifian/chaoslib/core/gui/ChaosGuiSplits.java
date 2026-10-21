//#file-if MC >= 26.3
package dev.elifian.chaoslib.core.gui;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;

@ClientOnly
public final class ChaosGuiSplits {
    private static final IntArrayList SPLIT_DRAWS = new IntArrayList();
    private static final List<Runnable> SPLIT_JOBS = new ArrayList<>();
    private static int executedSplits;

    private ChaosGuiSplits() {
    }

    public static void insert(Runnable job) {
        GuiRenderState state = Minecraft.getInstance().gameRenderer.gameRenderState().guiRenderState;
        state.nextStratum();
        state.addGuiElement(new ChaosGuiSplitMarker(job));
        state.nextStratum();
    }

    public static void beginFrame() {
        SPLIT_DRAWS.clear();
        SPLIT_JOBS.clear();
        executedSplits = 0;
    }

    public static boolean captureSplit(GuiElementRenderState element, int drawIndex) {
        if (!(element instanceof ChaosGuiSplitMarker marker)) return false;

        SPLIT_DRAWS.add(drawIndex);
        SPLIT_JOBS.add(marker.job());
        return true;
    }

    public static int nextSplit(int endDrawIndex) {
        return executedSplits < SPLIT_DRAWS.size() && SPLIT_DRAWS.getInt(executedSplits) < endDrawIndex ? SPLIT_DRAWS.getInt(executedSplits) : -1;
    }

    public static void runSplits(int drawIndex) {
        while (executedSplits < SPLIT_DRAWS.size() && SPLIT_DRAWS.getInt(executedSplits) <= drawIndex) {
            SPLIT_JOBS.get(executedSplits++).run();
        }
    }

    public static void runRemainingSplits() {
        runSplits(Integer.MAX_VALUE);
    }
}
