package dev.elifian.chaoslib.common.cache.object;

import net.minecraft.core.Direction;

import dev.elifian.chaoslib.common.platform.ClientOnly;

@ClientOnly
public record GeoQuad(GeoVertex[] vertices, float normalX, float normalY, float normalZ, Direction direction) {
    /** Pulls face UVs inside their rectangle so edge pixels never sample the neighbouring texture island, as vanilla block quads do. */
    private static final float UV_INSET_TEXELS = 1.0f / 256.0f;

    public static GeoQuad build(GeoVertex[] vertices, double[] uvCoords, double[] uvSize, float texWidth, float texHeight, boolean mirror, Direction direction) {
        return build(vertices, uvCoords, uvSize, texWidth, texHeight, mirror, direction, 0);
    }

    public static GeoQuad build(GeoVertex[] vertices, double[] uvCoords, double[] uvSize, float texWidth, float texHeight, boolean mirror, Direction direction, int uvRotationDegrees) {
        float u = (float) uvCoords[0];
        float v = (float) uvCoords[1];
        float uSize = (float) uvSize[0];
        float vSize = (float) uvSize[1];
        return build(vertices, u, v, uSize, vSize, texWidth, texHeight, mirror, direction, uvRotationDegrees);
    }

    public static GeoQuad build(GeoVertex[] vertices, float u, float v, float uSize, float vSize, float texWidth, float texHeight, boolean mirror, Direction direction) {
        return build(vertices, u, v, uSize, vSize, texWidth, texHeight, mirror, direction, 0);
    }

    public static GeoQuad build(GeoVertex[] vertices, float u, float v, float uSize, float vSize, float texWidth, float texHeight, boolean mirror, Direction direction, int uvRotationDegrees) {
        float uInset = Math.copySign(Math.min(UV_INSET_TEXELS, Math.abs(uSize) / 2.0f), uSize);
        float vInset = Math.copySign(Math.min(UV_INSET_TEXELS, Math.abs(vSize) / 2.0f), vSize);
        float uWidth = (u + uSize - uInset) / texWidth;
        float vHeight = (v + vSize - vInset) / texHeight;
        u = (u + uInset) / texWidth;
        v = (v + vInset) / texHeight;
        float normalX = direction.getStepX();
        float normalY = direction.getStepY();
        float normalZ = direction.getStepZ();

        if (!mirror) {
            float tempWidth = uWidth;
            uWidth = u;
            u = tempWidth;
        } else {
            normalX *= -1.0f;
        }

        float[] rotatedUvs = rotateUvs(u, v, uWidth, vHeight, uvRotationDegrees);

        for (int i = 0; i < vertices.length; i++) {
            vertices[i] = vertices[i].withUVs(rotatedUvs[i * 2], rotatedUvs[i * 2 + 1]);
        }

        return new GeoQuad(vertices, normalX, normalY, normalZ, direction);
    }

    private static float[] rotateUvs(float u0, float v0, float u1, float v1, int uvRotationDegrees) {
        return switch (normalizeGeckoRotation(uvRotationDegrees)) {
            case 0 -> new float[]{u0, v0, u1, v0, u1, v1, u0, v1};
            case 90 -> new float[]{u1, v0, u1, v1, u0, v1, u0, v0};
            case 180 -> new float[]{u1, v1, u0, v1, u0, v0, u1, v0};
            case 270 -> new float[]{u0, v1, u0, v0, u1, v0, u1, v1};
            default -> throw new IllegalStateException("Unexpected normalized UV rotation");
        };
    }

    private static int normalizeGeckoRotation(int uvRotationDegrees) {
        int normalized = uvRotationDegrees % 360;

        if (normalized >= 0 && normalized % 90 == 0) return normalized;

        int snappedRotation = (int) Math.floor(Math.abs(uvRotationDegrees) / 90.0f) * 90;

        return normalizeGeckoRotation(snappedRotation);
    }
}
