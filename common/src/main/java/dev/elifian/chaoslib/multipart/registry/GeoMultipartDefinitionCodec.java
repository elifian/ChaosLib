package dev.elifian.chaoslib.multipart.registry;

import dev.elifian.chaoslib.api.multipart.GeoMultipartDefinition;
import dev.elifian.chaoslib.api.multipart.GeoMultipartLocalBox;
import net.minecraft.resources.ResourceLocation;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;

/** Strict binary codec. It validates budgets before allocating nested collections. */
public final class GeoMultipartDefinitionCodec {
    private static final int MAGIC = 0x43484D50;

    private GeoMultipartDefinitionCodec() {
    }

    public static byte[] encode(GeoMultipartDefinition definition) {
        validate(definition);
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream output = new DataOutputStream(bytes);
            output.writeInt(MAGIC);
            output.writeByte(GeoMultipartDefinitionLimits.FORMAT_VERSION);
            writeString(output, definition.id().toString());
            output.writeInt(definition.revision());
            output.writeShort(definition.parts().size());
            for (GeoMultipartDefinition.Part part : definition.parts()) {
                writePart(output, part);
            }
            output.flush();
            byte[] encoded = bytes.toByteArray();
            if (encoded.length > GeoMultipartDefinitionLimits.MAX_DEFINITION_BYTES) {
                throw new IllegalArgumentException("Multipart definition exceeds byte budget");
            }
            return encoded;
        } catch (IOException exception) {
            throw new IllegalStateException("Unexpected in-memory multipart encoding failure", exception);
        }
    }

    public static GeoMultipartDefinition decode(byte[] encoded) {
        if (encoded == null || encoded.length == 0
                || encoded.length > GeoMultipartDefinitionLimits.MAX_DEFINITION_BYTES) {
            throw new IllegalArgumentException("Invalid multipart definition byte length");
        }
        try {
            DataInputStream input = new DataInputStream(new ByteArrayInputStream(encoded));
            if (input.readInt() != MAGIC) {
                throw new IllegalArgumentException("Invalid multipart definition magic");
            }
            int version = input.readUnsignedByte();
            if (version != GeoMultipartDefinitionLimits.FORMAT_VERSION) {
                throw new IllegalArgumentException("Unsupported multipart definition format " + version);
            }
            ResourceLocation id = ResourceLocation.tryParse(readString(input));
            if (id == null) {
                throw new IllegalArgumentException("Invalid multipart definition id");
            }
            int revision = input.readInt();
            if (revision < 0) {
                throw new IllegalArgumentException("Negative multipart definition revision");
            }
            int partCount = input.readUnsignedShort();
            if (partCount > GeoMultipartDefinitionLimits.MAX_PARTS) {
                throw new IllegalArgumentException("Multipart definition has too many parts");
            }
            ArrayList<GeoMultipartDefinition.Part> parts = new ArrayList<>(partCount);
            int totalBoxes = 0;
            for (int partIndex = 0; partIndex < partCount; partIndex++) {
                GeoMultipartDefinition.Part part = readPart(input);
                totalBoxes += part.boxes().size();
                if (totalBoxes > GeoMultipartDefinitionLimits.MAX_TOTAL_BOXES) {
                    throw new IllegalArgumentException("Multipart definition has too many boxes");
                }
                parts.add(part);
            }
            if (input.available() != 0) {
                throw new IllegalArgumentException("Trailing multipart definition bytes");
            }
            GeoMultipartDefinition definition = new GeoMultipartDefinition(id, revision, parts);
            validate(definition);
            return definition;
        } catch (EOFException exception) {
            throw new IllegalArgumentException("Truncated multipart definition", exception);
        } catch (IOException exception) {
            throw new IllegalArgumentException("Invalid multipart definition", exception);
        }
    }

    public static byte[] hash(byte[] encoded) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(encoded);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    public static boolean hashMatches(byte[] encoded, byte[] expected) {
        return expected != null && expected.length == GeoMultipartDefinitionLimits.HASH_BYTES
                && MessageDigest.isEqual(hash(encoded), expected);
    }

    public static long compactHash(byte[] hash) {
        if (hash == null || hash.length != GeoMultipartDefinitionLimits.HASH_BYTES) {
            throw new IllegalArgumentException("Invalid multipart definition hash");
        }
        long value = 0L;
        for (int index = 0; index < Long.BYTES; index++) {
            value = (value << 8) | (hash[index] & 255L);
        }
        return value;
    }

    private static void validate(GeoMultipartDefinition definition) {
        if (definition.parts().size() > GeoMultipartDefinitionLimits.MAX_PARTS) {
            throw new IllegalArgumentException("Multipart definition has too many parts");
        }
        int totalBoxes = 0;
        for (GeoMultipartDefinition.Part part : definition.parts()) {
            validateName(part.boneName());
            validatePositiveFinite(part.width());
            validatePositiveFinite(part.height());
            validatePositiveFinite(part.depth());
            validateFinite(part.offsetX());
            validateFinite(part.offsetY());
            validateFinite(part.offsetZ());
            validateQuaternion(part.qx(), part.qy(), part.qz(), part.qw());
            if (part.boxes().size() > GeoMultipartDefinitionLimits.MAX_BOXES_PER_PART) {
                throw new IllegalArgumentException("Multipart part has too many boxes");
            }
            totalBoxes += part.boxes().size();
            for (GeoMultipartLocalBox box : part.boxes()) {
                validatePositiveFinite(box.width());
                validatePositiveFinite(box.height());
                validatePositiveFinite(box.depth());
                validateFinite(box.centerX());
                validateFinite(box.centerY());
                validateFinite(box.centerZ());
                validateQuaternion(box.qx(), box.qy(), box.qz(), box.qw());
            }
        }
        if (totalBoxes > GeoMultipartDefinitionLimits.MAX_TOTAL_BOXES) {
            throw new IllegalArgumentException("Multipart definition has too many boxes");
        }
    }

    private static void writePart(DataOutputStream output, GeoMultipartDefinition.Part part) throws IOException {
        writeString(output, part.boneName());
        writeFloats(output, part.width(), part.height(), part.depth(), part.offsetX(), part.offsetY(), part.offsetZ(),
                part.qx(), part.qy(), part.qz(), part.qw());
        output.writeByte(part.boxes().size());
        for (GeoMultipartLocalBox box : part.boxes()) {
            writeFloats(output, box.width(), box.height(), box.depth(), box.centerX(), box.centerY(), box.centerZ(),
                    box.qx(), box.qy(), box.qz(), box.qw());
        }
    }

    private static GeoMultipartDefinition.Part readPart(DataInputStream input) throws IOException {
        String name = readString(input);
        float[] values = readFloats(input, 10);
        int boxCount = input.readUnsignedByte();
        if (boxCount > GeoMultipartDefinitionLimits.MAX_BOXES_PER_PART) {
            throw new IllegalArgumentException("Multipart part has too many boxes");
        }
        ArrayList<GeoMultipartLocalBox> boxes = new ArrayList<>(boxCount);
        for (int boxIndex = 0; boxIndex < boxCount; boxIndex++) {
            float[] box = readFloats(input, 10);
            boxes.add(new GeoMultipartLocalBox(box[0], box[1], box[2], box[3], box[4], box[5],
                    box[6], box[7], box[8], box[9]));
        }
        return new GeoMultipartDefinition.Part(name, values[0], values[1], values[2], values[3], values[4],
                values[5], values[6], values[7], values[8], values[9], boxes);
    }

    private static void writeFloats(DataOutputStream output, float... values) throws IOException {
        for (float value : values) {
            output.writeFloat(value);
        }
    }

    private static float[] readFloats(DataInputStream input, int count) throws IOException {
        float[] values = new float[count];
        for (int index = 0; index < count; index++) {
            values[index] = input.readFloat();
        }
        return values;
    }

    private static void writeString(DataOutputStream output, String value) throws IOException {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        if (bytes.length == 0 || bytes.length > GeoMultipartDefinitionLimits.MAX_NAME_BYTES) {
            throw new IllegalArgumentException("Invalid multipart string length");
        }
        output.writeByte(bytes.length);
        output.write(bytes);
    }

    private static String readString(DataInputStream input) throws IOException {
        int length = input.readUnsignedByte();
        if (length == 0 || length > GeoMultipartDefinitionLimits.MAX_NAME_BYTES) {
            throw new IllegalArgumentException("Invalid multipart string length");
        }
        byte[] bytes = new byte[length];
        input.readFully(bytes);
        String value = new String(bytes, StandardCharsets.UTF_8);
        if (!Arrays.equals(bytes, value.getBytes(StandardCharsets.UTF_8))) {
            throw new IllegalArgumentException("Invalid UTF-8 in multipart definition");
        }
        return value;
    }

    private static void validateName(String value) {
        int length = value.getBytes(StandardCharsets.UTF_8).length;
        if (length == 0 || length > GeoMultipartDefinitionLimits.MAX_NAME_BYTES) {
            throw new IllegalArgumentException("Invalid multipart bone name length");
        }
    }

    private static void validatePositiveFinite(float value) {
        if (!Float.isFinite(value) || value <= 0.0f || value > 1024.0f) {
            throw new IllegalArgumentException("Invalid multipart dimension");
        }
    }

    private static void validateFinite(float value) {
        if (!Float.isFinite(value) || Math.abs(value) > 1048576.0f) {
            throw new IllegalArgumentException("Invalid multipart value");
        }
    }

    private static void validateQuaternion(float x, float y, float z, float w) {
        validateFinite(x);
        validateFinite(y);
        validateFinite(z);
        validateFinite(w);
        float lengthSquared = x * x + y * y + z * z + w * w;
        if (lengthSquared < 0.25f || lengthSquared > 4.0f) {
            throw new IllegalArgumentException("Invalid multipart quaternion length");
        }
    }
}
