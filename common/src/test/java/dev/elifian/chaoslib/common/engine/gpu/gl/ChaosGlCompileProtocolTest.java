//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ChaosGlCompileProtocolTest {
    @Test
    void requestSurvivesTheRoundTrip() throws IOException {
        // Past the 64 KB limit of writeUTF, with text outside ASCII.
        String longText = "#version 330\n// ünïcödé ✓\n" + "float value;\n".repeat(8000);
        ChaosGlCompileProtocol.Request request = new ChaosGlCompileProtocol.Request(List.of(new ChaosGlCompileProtocol.Stage(0x8B31, longText), new ChaosGlCompileProtocol.Stage(0x8B30, "void main() {}")), Map.of("position", 0, "uv", 3), Map.of("color", 1), List.of("outPosition", "outNormal"));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ChaosGlCompileProtocol.writeRequest(new DataOutputStream(bytes), request);
        assertEquals(request, ChaosGlCompileProtocol.readRequest(input(bytes)));
    }

    @Test
    void answersCarryTheEntryOrTheFailure() throws IOException {
        byte[] entry = ChaosGlCompileProtocol.entry(0x8E21, ByteBuffer.wrap(new byte[] {7, 8, 9}));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        ChaosGlCompileProtocol.writeHello(out, new ChaosGlCompileProtocol.Hello("NVIDIA Corporation", "RTX", "4.6.0"));
        ChaosGlCompileProtocol.writeAnswer(out, entry);
        ChaosGlCompileProtocol.writeAnswer(out, null);
        DataInputStream in = input(bytes);
        assertEquals(new ChaosGlCompileProtocol.Hello("NVIDIA Corporation", "RTX", "4.6.0"), ChaosGlCompileProtocol.readHello(in));
        byte[] received = ChaosGlCompileProtocol.readAnswer(in);
        assertArrayEquals(entry, received);
        assertEquals(0x8E21, ChaosGlCompileProtocol.entryFormat(received));
        assertNull(ChaosGlCompileProtocol.readAnswer(in));
    }

    @Test
    void helpersFollowCoresAndFreeMemory() {
        long plenty = 64L << 30;
        assertEquals(4, ChaosGlCompilePool.helperCount(12, plenty));
        assertEquals(2, ChaosGlCompilePool.helperCount(4, plenty));
        assertEquals(1, ChaosGlCompilePool.helperCount(1, plenty));
        assertEquals(2, ChaosGlCompilePool.helperCount(12, (1L << 30) + (1100L << 20)));
        assertEquals(0, ChaosGlCompilePool.helperCount(12, 1200L << 20));
    }

    private static DataInputStream input(ByteArrayOutputStream bytes) {
        return new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()));
    }
}
