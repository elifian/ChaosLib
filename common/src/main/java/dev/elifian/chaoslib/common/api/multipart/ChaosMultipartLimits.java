package dev.elifian.chaoslib.common.api.multipart;

/**
 * Size budgets for multipart definitions synced from server to client. Both sides validate against these,
 * so they must be set identically on client and server, typically during mod initialisation.
 *
 * @param maxDefinitionBytes largest encoded definition, in bytes
 * @param maxParts most parts in one definition, at most 65535
 * @param maxBoxesPerPart most collision boxes in one part, at most 255
 * @param maxTotalBoxes most collision boxes across all parts of one definition
 */
public record ChaosMultipartLimits(int maxDefinitionBytes, int maxParts, int maxBoxesPerPart, int maxTotalBoxes) {
    /** The library defaults. */
    public static final ChaosMultipartLimits DEFAULT = new ChaosMultipartLimits(512 * 1024, 256, 64, 4096);

    private static volatile ChaosMultipartLimits current = DEFAULT;

    public ChaosMultipartLimits {
        if (maxDefinitionBytes <= 0 || maxParts <= 0 || maxParts > 0xFFFF
                || maxBoxesPerPart <= 0 || maxBoxesPerPart > 0xFF || maxTotalBoxes <= 0) {
            throw new IllegalArgumentException("Invalid multipart limits");
        }
    }

    /** The limits currently in effect. */
    public static ChaosMultipartLimits get() {
        return current;
    }

    /** Replaces the limits in effect. */
    public static void set(ChaosMultipartLimits limits) {
        current = limits;
    }
}
