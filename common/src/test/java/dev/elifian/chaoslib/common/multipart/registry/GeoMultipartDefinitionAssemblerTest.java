package dev.elifian.chaoslib.common.multipart.registry;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartDefinition;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartLocalBox;
import dev.elifian.chaoslib.common.network.s2c.GeoMultipartDefinitionChunkS2CPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoMultipartDefinitionManifestS2CPacket;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class GeoMultipartDefinitionAssemblerTest {
    private static final int CHUNK = 24576;

    @AfterEach
    void clearRegistry() {
        GeoMultipartDefinitionRegistry.clear();
    }

    @Test
    void outOfOrderChunksAssemble() {
        GeoMultipartDefinition rig = bigRig();
        byte[] encoded = GeoMultipartDefinitionCodec.encode(rig);
        byte[] hash = GeoMultipartDefinitionCodec.hash(encoded);
        GeoMultipartDefinitionAssembler assembler = new GeoMultipartDefinitionAssembler();

        assertTrue(assembler.acceptManifest(manifest(encoded, hash, 2), 10L));
        assertTrue(assembler.acceptChunk(chunk(encoded, hash, 1), 11L).isEmpty());
        assertEquals(rig, assembler.acceptChunk(chunk(encoded, hash, 0), 12L).orElseThrow().definition());
        assertEquals(0, assembler.pendingCount());
    }

    @Test
    void tamperedChunkRejected() {
        byte[] encoded = GeoMultipartDefinitionCodec.encode(bigRig());
        byte[] hash = GeoMultipartDefinitionCodec.hash(encoded);
        GeoMultipartDefinitionAssembler assembler = new GeoMultipartDefinitionAssembler();
        assembler.acceptManifest(manifest(encoded, hash, 2), 0L);
        assembler.acceptChunk(chunk(encoded, hash, 0), 1L);
        encoded[encoded.length - 1] ^= 1;

        assertTrue(assembler.acceptChunk(chunk(encoded, hash, 1), 2L).isEmpty());
        assertEquals(0, assembler.pendingCount());
    }

    @Test
    void shortChunkDropsTransfer() {
        byte[] encoded = GeoMultipartDefinitionCodec.encode(bigRig());
        byte[] hash = GeoMultipartDefinitionCodec.hash(encoded);
        GeoMultipartDefinitionAssembler assembler = new GeoMultipartDefinitionAssembler();
        assembler.acceptManifest(manifest(encoded, hash, 2), 0L);

        assertTrue(assembler.acceptChunk(new GeoMultipartDefinitionChunkS2CPacket(
                ChaosLib.id("big_rig"), hash, 0, 2, new byte[100]
        ), 1L).isEmpty());
        assertEquals(0, assembler.pendingCount());
    }

    @Test
    void wrongChunkCountRejected() {
        byte[] encoded = GeoMultipartDefinitionCodec.encode(bigRig());
        byte[] hash = GeoMultipartDefinitionCodec.hash(encoded);
        GeoMultipartDefinitionAssembler assembler = new GeoMultipartDefinitionAssembler();

        assertFalse(assembler.acceptManifest(manifest(encoded, hash, 3), 0L));
        assertEquals(0, assembler.pendingCount());
    }

    @Test
    void staleTransferExpires() {
        byte[] encoded = GeoMultipartDefinitionCodec.encode(bigRig());
        byte[] hash = GeoMultipartDefinitionCodec.hash(encoded);
        byte[] otherHash = hash.clone();
        otherHash[0] ^= 1;
        GeoMultipartDefinitionAssembler assembler = new GeoMultipartDefinitionAssembler();
        assembler.acceptManifest(manifest(encoded, hash, 2), 0L);
        assembler.acceptManifest(manifest(encoded, otherHash, 2), 10_000L);

        assertEquals(2, assembler.pendingCount());
        assembler.acceptManifest(manifest(encoded, otherHash, 2), 10_001L);
        assertEquals(1, assembler.pendingCount());
    }

    private static GeoMultipartDefinitionManifestS2CPacket manifest(byte[] encoded, byte[] hash, int chunkCount) {
        return new GeoMultipartDefinitionManifestS2CPacket(ChaosLib.id("big_rig"), 1, encoded.length, chunkCount, hash);
    }

    private static GeoMultipartDefinitionChunkS2CPacket chunk(byte[] encoded, byte[] hash, int index) {
        byte[] data = Arrays.copyOfRange(encoded, index * CHUNK, Math.min(encoded.length, (index + 1) * CHUNK));
        return new GeoMultipartDefinitionChunkS2CPacket(ChaosLib.id("big_rig"), hash, index, 2, data);
    }

    private static GeoMultipartDefinition bigRig() {
        GeoMultipartLocalBox box = new GeoMultipartLocalBox(
                1.0f, 1.0f, 1.0f, 0.0f, 0.0f, 0.0f,
                0.0f, 0.0f, 0.0f, 1.0f
        );
        ArrayList<GeoMultipartDefinition.Part> parts = new ArrayList<>();
        for (int index = 0; index < 256; index++) {
            parts.add(new GeoMultipartDefinition.Part(
                    "bone_" + index, 1.0f, 1.0f, 1.0f, index, 0.0f, 0.0f,
                    0.0f, 0.0f, 0.0f, 1.0f, List.of(box, box)
            ));
        }
        return new GeoMultipartDefinition(ChaosLib.id("big_rig"), 1, parts);
    }
}
