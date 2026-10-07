package dev.elifian.chaoslib.common.engine.gpu.gl;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTimer;
import java.util.Arrays;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;

final class ChaosGlTimer extends ChaosGlResource implements ChaosGpuTimer {
    private static final int FRAMES_IN_FLIGHT = 4;
    private static final long NO_BEGIN = Long.MIN_VALUE;

    private final int scopeCount;
    private final FrameSlot[] slots = new FrameSlot[FRAMES_IN_FLIGHT];
    private final long[] openBeginNanos;
    private FrameSlot recording;
    private int nextWriteSlot;
    private int nextReadSlot;

    ChaosGlTimer(ChaosGlExecutor owner, String label, int scopeCount, int markersPerFrame) {
        super(owner, label, 0, false);
        this.scopeCount = scopeCount;
        this.openBeginNanos = new long[scopeCount];
        Arrays.fill(this.openBeginNanos, NO_BEGIN);
        for (int i = 0; i < FRAMES_IN_FLIGHT; i++) {
            this.slots[i] = new FrameSlot(markersPerFrame);
        }
    }

    @Override
    public int scopeCount() {
        return this.scopeCount;
    }

    @Override
    public boolean beginFrame() {
        if (this.recording != null) {
            endFrame();
        }
        FrameSlot slot = this.slots[this.nextWriteSlot];
        if (isClosed() || slot.isPending) {
            return false;
        }
        slot.markerCount = 0;
        this.recording = slot;
        this.nextWriteSlot = (this.nextWriteSlot + 1) % FRAMES_IN_FLIGHT;
        return true;
    }

    @Override
    public void begin(int scope) {
        mark(scope, false);
    }

    @Override
    public void end(int scope) {
        mark(scope, true);
    }

    @Override
    public void endFrame() {
        if (this.recording != null) {
            this.recording.isPending = true;
            this.recording = null;
        }
    }

    @Override
    public boolean collect(long[] elapsedNanos) {
        while (!isClosed()) {
            FrameSlot slot = this.slots[this.nextReadSlot];
            boolean hasMarkers = slot.markerCount > 0;
            if (!slot.isPending || (hasMarkers && !slot.areResultsAvailable())) {
                return false;
            }
            if (hasMarkers) {
                addElapsed(slot, elapsedNanos);
            }
            slot.isPending = false;
            this.nextReadSlot = (this.nextReadSlot + 1) % FRAMES_IN_FLIGHT;
            if (hasMarkers) {
                return true;
            }
        }
        return false;
    }

    @Override
    void onClose() {
        for (FrameSlot slot : this.slots) {
            for (int query : slot.queries) {
                this.owner.deletions.enqueue(ChaosGlDeletionQueue.Kind.QUERY, query);
            }
        }
        this.recording = null;
    }

    @Override
    ChaosGlDeletionQueue.Kind kind() {
        return ChaosGlDeletionQueue.Kind.QUERY;
    }

    private void mark(int scope, boolean isEnd) {
        FrameSlot slot = this.recording;
        if (slot == null || slot.markerCount == slot.queries.length || scope < 0 || scope >= this.scopeCount) {
            return;
        }
        int index = slot.markerCount++;
        slot.scopes[index] = scope;
        slot.isEnd[index] = isEnd;
        GL33.glQueryCounter(slot.queries[index], GL33.GL_TIMESTAMP);
    }

    private void addElapsed(FrameSlot slot, long[] elapsedNanos) {
        for (int i = 0; i < slot.markerCount; i++) {
            int scope = slot.scopes[i];
            long nanos = GL33.glGetQueryObjecti64(slot.queries[i], GL15.GL_QUERY_RESULT);
            if (!slot.isEnd[i]) {
                this.openBeginNanos[scope] = nanos;
            } else if (this.openBeginNanos[scope] != NO_BEGIN) {
                elapsedNanos[scope] += nanos - this.openBeginNanos[scope];
                this.openBeginNanos[scope] = NO_BEGIN;
            }
        }
        for (int i = 0; i < slot.markerCount; i++) {
            this.openBeginNanos[slot.scopes[i]] = NO_BEGIN;
        }
    }

    private static final class FrameSlot {
        final int[] queries;
        final int[] scopes;
        final boolean[] isEnd;
        int markerCount;
        boolean isPending;

        FrameSlot(int markers) {
            this.queries = new int[markers];
            this.scopes = new int[markers];
            this.isEnd = new boolean[markers];
            GL15.glGenQueries(this.queries);
        }

        boolean areResultsAvailable() {
            int lastQuery = this.queries[this.markerCount - 1];
            return GL15.glGetQueryObjecti(lastQuery, GL15.GL_QUERY_RESULT_AVAILABLE) != GL15.GL_FALSE;
        }
    }
}
