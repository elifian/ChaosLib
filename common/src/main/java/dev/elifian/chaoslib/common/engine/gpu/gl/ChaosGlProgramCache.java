package dev.elifian.chaoslib.common.engine.gpu.gl;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipelineDescriptor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuShaderSource;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import org.lwjgl.opengl.ARBGetProgramBinary;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLCapabilities;
import org.lwjgl.system.MemoryUtil;

final class ChaosGlProgramCache {
    private static final long MAX_BYTES = 64L * 1024 * 1024;

    private final LinkedHashMap<String, Binary> binaries = new LinkedHashMap<>(16, 0.75f, true);
    private long totalBytes;
    private boolean isAvailable;
    private boolean isInitialized;

    private record Binary(int format, ByteBuffer data) {
    }

    String key(ChaosGpuPipelineDescriptor descriptor) {
        if (!initialize()) {
            return null;
        }
        MessageDigest digest = sha256();
        updateStage(digest, "compute", descriptor.compute());
        updateStage(digest, "vertex", descriptor.vertex());
        updateStage(digest, "tessellation control", descriptor.tessellationControl());
        updateStage(digest, "tessellation evaluation", descriptor.tessellationEvaluation());
        updateStage(digest, "geometry", descriptor.geometry());
        updateStage(digest, "fragment", descriptor.fragment());
        updateLocations(digest, "attribute", descriptor.attributeLocations());
        updateLocations(digest, "output", descriptor.fragmentOutputs());
        for (String varying : descriptor.feedbackVaryings()) {
            updateText(digest, "varying");
            updateText(digest, varying);
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    boolean load(int program, String key) {
        Binary binary = this.binaries.get(key);
        if (binary == null) {
            return false;
        }
        ARBGetProgramBinary.glProgramBinary(program, binary.format(), binary.data());
        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            remove(key);
            return false;
        }
        return true;
    }

    void prepareLink(int program) {
        if (this.isAvailable) {
            ARBGetProgramBinary.glProgramParameteri(program, ARBGetProgramBinary.GL_PROGRAM_BINARY_RETRIEVABLE_HINT,
                    GL11.GL_TRUE);
        }
    }

    void store(int program, String key) {
        int length = GL20.glGetProgrami(program, ARBGetProgramBinary.GL_PROGRAM_BINARY_LENGTH);
        if (length <= 0 || length > MAX_BYTES) {
            return;
        }
        ByteBuffer data = MemoryUtil.memAlloc(length);
        int[] written = new int[1];
        int[] format = new int[1];
        ARBGetProgramBinary.glGetProgramBinary(program, written, format, data);
        data.limit(written[0]);
        remove(key);
        this.binaries.put(key, new Binary(format[0], data));
        this.totalBytes += data.capacity();
        Iterator<Binary> eldest = this.binaries.values().iterator();
        while (this.totalBytes > MAX_BYTES && eldest.hasNext()) {
            Binary evicted = eldest.next();
            eldest.remove();
            this.totalBytes -= evicted.data().capacity();
            MemoryUtil.memFree(evicted.data());
        }
    }

    private void remove(String key) {
        Binary removed = this.binaries.remove(key);
        if (removed != null) {
            this.totalBytes -= removed.data().capacity();
            MemoryUtil.memFree(removed.data());
        }
    }

    private boolean initialize() {
        if (!this.isInitialized) {
            this.isInitialized = true;
            GLCapabilities caps = GL.getCapabilities();
            this.isAvailable = (caps.OpenGL41 || caps.GL_ARB_get_program_binary)
                    && GL11.glGetInteger(ARBGetProgramBinary.GL_NUM_PROGRAM_BINARY_FORMATS) > 0;
        }
        return this.isAvailable;
    }

    private static void updateStage(MessageDigest digest, String stage, ChaosGpuShaderSource source) {
        if (source != null) {
            updateText(digest, stage);
            updateText(digest, source.text());
        }
    }

    private static void updateLocations(MessageDigest digest, String kind, Map<String, Integer> locations) {
        for (Map.Entry<String, Integer> location : new TreeMap<>(locations).entrySet()) {
            updateText(digest, kind);
            updateText(digest, location.getKey());
            updateText(digest, location.getValue().toString());
        }
    }

    private static void updateText(MessageDigest digest, String text) {
        digest.update(text.getBytes(StandardCharsets.UTF_8));
        digest.update((byte) 0);
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
