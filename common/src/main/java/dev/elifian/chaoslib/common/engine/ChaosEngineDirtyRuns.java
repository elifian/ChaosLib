package dev.elifian.chaoslib.common.engine;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.Arrays;

/**
 * Dirty records of a CPU mirror, handed out as runs of neighbouring records, so a frame that touched thousands of
 * scattered records costs a few uploads instead of one per record or one spanning everything between. Render thread
 * only.
 */
@ClientOnly
final class ChaosEngineDirtyRuns {
    // Clean records between two dirty runs that one upload carries along instead of starting another.
    private static final int MERGE_GAP = 64;

    @FunctionalInterface
    interface Upload {
        void upload(int firstRecord, int endRecord);
    }

    private long[] words;
    private int minWord = Integer.MAX_VALUE;
    private int maxWord = -1;

    ChaosEngineDirtyRuns(int capacity) {
        this.words = new long[wordsFor(capacity)];
    }

    void mark(int firstRecord, int count) {
        int end = firstRecord + count;
        for (int record = firstRecord; record < end; record++) this.words[record >>> 6] |= 1L << record;
        this.minWord = Math.min(this.minWord, firstRecord >>> 6);
        this.maxWord = Math.max(this.maxWord, (end - 1) >>> 6);
    }

    void grow(int capacity) {
        this.words = Arrays.copyOf(this.words, wordsFor(capacity));
    }

    /** Hands every dirty run to upload and forgets them; false when nothing was dirty. */
    boolean flush(Upload upload) {
        if (this.maxWord < 0) return false;
        int runStart = -1;
        int runEnd = -1;
        for (int word = this.minWord; word <= this.maxWord; word++) {
            long bits = this.words[word];
            if (bits == 0L) continue;
            this.words[word] = 0L;
            while (bits != 0L) {
                int record = (word << 6) + Long.numberOfTrailingZeros(bits);
                bits &= bits - 1;
                if (runStart >= 0 && record - runEnd > MERGE_GAP) {
                    upload.upload(runStart, runEnd);
                    runStart = -1;
                }
                if (runStart < 0) runStart = record;
                runEnd = record + 1;
            }
        }
        upload.upload(runStart, runEnd);
        this.minWord = Integer.MAX_VALUE;
        this.maxWord = -1;
        return true;
    }

    void clear() {
        if (this.maxWord >= 0) Arrays.fill(this.words, this.minWord, this.maxWord + 1, 0L);
        this.minWord = Integer.MAX_VALUE;
        this.maxWord = -1;
    }

    private static int wordsFor(int records) {
        return (records + 63) >>> 6;
    }
}
