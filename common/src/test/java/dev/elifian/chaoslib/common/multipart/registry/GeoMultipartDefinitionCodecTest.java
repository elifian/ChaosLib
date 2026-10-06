package dev.elifian.chaoslib.common.multipart.registry;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartDefinition;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartLocalBox;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class GeoMultipartDefinitionCodecTest {
    @AfterEach
    void clearRegistry() {
        GeoMultipartDefinitionRegistry.clear();
    }

    @Test
    void encodedLength() {
        GeoMultipartDefinition rig = rig(3, part("head", 1.0f, 1));

        assertEquals(115, GeoMultipartDefinitionCodec.encode(rig).length);
    }

    @Test
    void decodeRestoresRig() {
        GeoMultipartDefinition rig = rig(3, part("head", 0.5f, 1), part("tail", 1.5f, 0));

        assertEquals(rig, GeoMultipartDefinitionCodec.decode(GeoMultipartDefinitionCodec.encode(rig)));
    }

    @Test
    void compactHashTakesFirstEightBytes() {
        byte[] hash = GeoMultipartDefinitionCodec.hash("abc".getBytes(StandardCharsets.UTF_8));

        assertEquals(0xba7816bf8f01cfeaL, GeoMultipartDefinitionCodec.compactHash(hash));
    }

    @Test
    void truncatedRejected() {
        byte[] encoded = GeoMultipartDefinitionCodec.encode(rig(0, part("head", 1.0f, 1)));

        assertThrows(IllegalArgumentException.class,
                () -> GeoMultipartDefinitionCodec.decode(Arrays.copyOf(encoded, encoded.length - 1)));
    }

    @Test
    void trailingByteRejected() {
        byte[] encoded = GeoMultipartDefinitionCodec.encode(rig(0, part("head", 1.0f, 1)));

        assertThrows(IllegalArgumentException.class,
                () -> GeoMultipartDefinitionCodec.decode(Arrays.copyOf(encoded, encoded.length + 1)));
    }

    @Test
    void nanWidthRejected() {
        GeoMultipartDefinition rig = rig(0, part("bad", Float.NaN, 0));

        assertThrows(IllegalArgumentException.class, () -> GeoMultipartDefinitionCodec.encode(rig));
    }

    @Test
    void partCountOverLimitRejected() {
        ByteBuffer malformed = ByteBuffer.allocate(24);
        malformed.putInt(0x43484D50);
        malformed.put((byte) 1);
        malformed.put((byte) 12);
        malformed.put("chaoslib:bad".getBytes(StandardCharsets.UTF_8));
        malformed.putInt(0);
        malformed.putShort((short) 257);

        assertThrows(IllegalArgumentException.class, () -> GeoMultipartDefinitionCodec.decode(malformed.array()));
    }

    @Test
    void oversizedRejected() {
        assertThrows(IllegalArgumentException.class, () -> GeoMultipartDefinitionCodec.decode(new byte[512 * 1024 + 1]));
    }

    @Test
    void wrongHashRejected() {
        byte[] encoded = GeoMultipartDefinitionCodec.encode(rig(0, part("head", 1.0f, 1)));
        byte[] hash = GeoMultipartDefinitionCodec.hash(encoded);
        hash[0] ^= 1;

        assertThrows(IllegalArgumentException.class, () -> GeoMultipartDefinitionRegistry.registerClientEncoded(encoded, hash));
    }

    @Test
    void sameIdKeepsBothRigs() {
        GeoMultipartDefinitionRegistry.Entry small = GeoMultipartDefinitionRegistry.registerServer(rig(1, part("head", 1.0f, 0)));
        GeoMultipartDefinitionRegistry.Entry large = GeoMultipartDefinitionRegistry.registerServer(
                rig(1, part("head", 1.0f, 0), part("tail", 1.0f, 0))
        );

        assertEquals(1, GeoMultipartDefinitionRegistry.getServer(ChaosLib.id("test_rig"), small.compactHash()).orElseThrow().definition().parts().size());
        assertEquals(2, GeoMultipartDefinitionRegistry.getServer(ChaosLib.id("test_rig"), large.compactHash()).orElseThrow().definition().parts().size());
    }

    @Test
    void overrideKeepsNewerRevision() {
        GeoMultipartDefinitionRegistry.registerServerOverride(rig(5, part("head", 1.0f, 0)));
        GeoMultipartDefinitionRegistry.registerServerOverride(rig(2, part("head", 2.0f, 0)));

        assertEquals(5, GeoMultipartDefinitionRegistry.getServerOverride(ChaosLib.id("test_rig")).orElseThrow().definition().revision());
    }

    private static GeoMultipartDefinition rig(int revision, GeoMultipartDefinition.Part... parts) {
        return new GeoMultipartDefinition(ChaosLib.id("test_rig"), revision, List.of(parts));
    }

    private static GeoMultipartDefinition.Part part(String bone, float width, int boxCount) {
        GeoMultipartLocalBox box = new GeoMultipartLocalBox(
                0.5f, 1.25f, 0.75f, 0.1f, 0.2f, -0.3f,
                0.0f, 0.0f, 0.0f, 1.0f
        );
        return new GeoMultipartDefinition.Part(
                bone, width, 1.25f, 0.75f, 0.0f, 0.25f, 0.0f,
                0.0f, 0.0f, 0.0f, 1.0f, Collections.nCopies(boxCount, box)
        );
    }
}
