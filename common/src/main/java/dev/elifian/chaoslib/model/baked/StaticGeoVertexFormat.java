package dev.elifian.chaoslib.model.baked;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import dev.elifian.chaoslib.platform.ClientOnly;

import java.util.List;

/**
 * Offsets into the packed vertex data of a {@code BakedQuad}, in ints, derived from the vanilla block
 * format.
 */
@ClientOnly
public final class StaticGeoVertexFormat {
    public static final int STRIDE = DefaultVertexFormat.BLOCK.getVertexSize() / Integer.BYTES;
//#if MC >= 1.21.1
    public static final int POSITION = offsetOf(VertexFormatElement.POSITION);
    public static final int COLOR = offsetOf(VertexFormatElement.COLOR);
    public static final int UV0 = offsetOf(VertexFormatElement.UV0);
    public static final int UV1 = offsetOf(VertexFormatElement.UV1);
    public static final int UV2 = offsetOf(VertexFormatElement.UV2);
    public static final int NORMAL = offsetOf(VertexFormatElement.NORMAL);
//#else
    //$$ public static final int POSITION = offsetOf(DefaultVertexFormat.ELEMENT_POSITION);
    //$$ public static final int COLOR = offsetOf(DefaultVertexFormat.ELEMENT_COLOR);
    //$$ public static final int UV0 = offsetOf(DefaultVertexFormat.ELEMENT_UV0);
    //$$ public static final int UV1 = offsetOf(DefaultVertexFormat.ELEMENT_UV1);
    //$$ public static final int UV2 = offsetOf(DefaultVertexFormat.ELEMENT_UV2);
    //$$ public static final int NORMAL = offsetOf(DefaultVertexFormat.ELEMENT_NORMAL);
//#endif

    private static final int FULL_BRIGHT_LIGHT = 0x00F000F0;

    private StaticGeoVertexFormat() {
    }

    /**
     * Raises every vertex's lightmap to full brightness, the way an emissive bake needs it.
     */
    public static void setMaxEmissivity(int[] vertexData) {
        if (UV2 < 0) {
            return;
        }

        for (int vertex = 0; vertex < 4; vertex++) {
            vertexData[vertex * STRIDE + UV2] = FULL_BRIGHT_LIGHT;
        }
    }

    private static int offsetOf(VertexFormatElement element) {
//#if MC >= 1.21.1
        int offset = DefaultVertexFormat.BLOCK.getOffset(element);
        return offset < 0 ? -1 : offset / Integer.BYTES;
//#else
        //$$ List<VertexFormatElement> elements = DefaultVertexFormat.BLOCK.getElements();
        //$$ int index = elements.indexOf(element);
        //$$ if (index < 0) {
            //$$ return -1;
        //$$ }
        //$$ int offset = 0;
        //$$ for (int i = 0; i < index; i++) {
            //$$ offset += elements.get(i).getByteSize();
        //$$ }
        //$$ return offset / Integer.BYTES;
//#endif
    }
}
