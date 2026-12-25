//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Messages between the game and a {@link ChaosGlCompileHelper} process over the helper's standard input and output: one
 * {@link Hello} from the helper, then one answer per request, in order. JDK only, since the helper loads it without
 * Minecraft or the rest of ChaosLib.
 */
final class ChaosGlCompileProtocol {
    /** Bytes of the binary format in front of the binary in a program cache entry. */
    static final int ENTRY_FORMAT_BYTES = Integer.BYTES;
    private static final int FAILED = 0;

    private ChaosGlCompileProtocol() {
    }

    /** The helper's context identity; binaries load only into a context of the same driver and GPU. */
    record Hello(String vendor, String renderer, String version) {
    }

    record Stage(int type, String text) {
    }

    record Request(List<Stage> stages, Map<String, Integer> attributeLocations, Map<String, Integer> fragmentOutputs, List<String> feedbackVaryings) {
    }

    /** A program cache entry: the binary format as a little-endian int, then the binary. */
    static byte[] entry(int format, ByteBuffer binary) {
        byte[] entry = new byte[ENTRY_FORMAT_BYTES + binary.remaining()];
        ByteBuffer.wrap(entry).order(ByteOrder.LITTLE_ENDIAN).putInt(format).put(binary.duplicate());
        return entry;
    }

    static int entryFormat(byte[] entry) {
        return ByteBuffer.wrap(entry).order(ByteOrder.LITTLE_ENDIAN).getInt();
    }

    static void writeHello(DataOutput out, Hello hello) throws IOException {
        writeText(out, hello.vendor());
        writeText(out, hello.renderer());
        writeText(out, hello.version());
    }

    static Hello readHello(DataInput in) throws IOException {
        return new Hello(readText(in), readText(in), readText(in));
    }

    static void writeRequest(DataOutput out, Request request) throws IOException {
        out.writeInt(request.stages().size());
        for (Stage stage : request.stages()) {
            out.writeInt(stage.type());
            writeText(out, stage.text());
        }
        writeLocations(out, request.attributeLocations());
        writeLocations(out, request.fragmentOutputs());
        out.writeInt(request.feedbackVaryings().size());
        for (String varying : request.feedbackVaryings()) writeText(out, varying);
    }

    static Request readRequest(DataInput in) throws IOException {
        int stageCount = in.readInt();
        List<Stage> stages = new ArrayList<>(stageCount);
        for (int index = 0; index < stageCount; index++) stages.add(new Stage(in.readInt(), readText(in)));
        Map<String, Integer> attributes = readLocations(in);
        Map<String, Integer> outputs = readLocations(in);
        int varyingCount = in.readInt();
        List<String> varyings = new ArrayList<>(varyingCount);
        for (int index = 0; index < varyingCount; index++) varyings.add(readText(in));
        return new Request(stages, attributes, outputs, varyings);
    }

    /** @param entry the program cache entry of the linked program, or null when it did not link */
    static void writeAnswer(DataOutput out, byte[] entry) throws IOException {
        if (entry == null) {
            out.writeInt(FAILED);
            return;
        }
        out.writeInt(entry.length);
        out.write(entry);
    }

    /** @return the program cache entry, or null when the helper could not link the program */
    static byte[] readAnswer(DataInput in) throws IOException {
        int length = in.readInt();
        if (length == FAILED) return null;
        byte[] entry = new byte[length];
        in.readFully(entry);
        return entry;
    }

    private static void writeLocations(DataOutput out, Map<String, Integer> locations) throws IOException {
        out.writeInt(locations.size());
        for (Map.Entry<String, Integer> location : locations.entrySet()) {
            writeText(out, location.getKey());
            out.writeInt(location.getValue());
        }
    }

    private static Map<String, Integer> readLocations(DataInput in) throws IOException {
        int count = in.readInt();
        Map<String, Integer> locations = new LinkedHashMap<>();
        for (int index = 0; index < count; index++) locations.put(readText(in), in.readInt());
        return locations;
    }

    /** Length-prefixed UTF-8: shader texts pass the 64 KB limit of {@link DataOutput#writeUTF}. */
    private static void writeText(DataOutput out, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        out.writeInt(bytes.length);
        out.write(bytes);
    }

    private static String readText(DataInput in) throws IOException {
        byte[] bytes = new byte[in.readInt()];
        in.readFully(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }
}
