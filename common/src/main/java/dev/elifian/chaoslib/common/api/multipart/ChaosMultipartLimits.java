package dev.elifian.chaoslib.common.api.multipart;

import dev.elifian.chaoslib.common.api.ChaosApi;

/**
 * Size budgets for multipart definitions synced from server to client. Both sides validate against these,
 * so they must be set identically on client and server, typically during mod initialisation.
 *
 * @param maxDefinitionBytes largest encoded definition, in bytes
 * @param maxParts most parts in one definition, at most 65535
 * @param maxBoxesPerPart most collision boxes in one part, at most 255
 * @param maxTotalBoxes most collision boxes across all parts of one definition
 */
@ChaosApi.Since("2.2.0")
public record ChaosMultipartLimits(int maxDefinitionBytes, int maxParts, int maxBoxesPerPart, int maxTotalBoxes) {
    public static final ChaosMultipartLimits DEFAULT = new ChaosMultipartLimits(512 * 1024, 256, 64, 4096);

    private static volatile ChaosMultipartLimits current = DEFAULT;

    public ChaosMultipartLimits {
        boolean invalidParts = maxParts <= 0 || maxParts > 0xFFFF;
        boolean invalidBoxesPerPart = maxBoxesPerPart <= 0 || maxBoxesPerPart > 0xFF;
        if (maxDefinitionBytes <= 0 || invalidParts || invalidBoxesPerPart || maxTotalBoxes <= 0) {
            throw new IllegalArgumentException("Invalid multipart limits");
        }
    }

    public static ChaosMultipartLimits get() {
        return current;
    }

    public static void set(ChaosMultipartLimits limits) {
        current = limits;
    }
}
