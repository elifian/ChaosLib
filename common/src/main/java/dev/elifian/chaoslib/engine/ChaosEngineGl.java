package dev.elifian.chaoslib.engine;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import dev.elifian.chaoslib.gpu.debug.ChaosGlDebug;
import dev.elifian.chaoslib.gpu.shader.ChaosGpuShaderSources;
import dev.elifian.chaoslib.platform.ClientOnly;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL31;
import org.lwjgl.opengl.GL33;
import org.lwjgl.opengl.GL40;
import org.lwjgl.opengl.GL42;
import org.lwjgl.opengl.GL43;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import org.joml.Matrix4fc;
import org.lwjgl.system.MemoryStack;

/**
 * Minimal OpenGL helpers shared by the retained ChaosEngine passes.
 *
 * <p>The engine deliberately owns raw GL programs instead of Minecraft {@code ShaderInstance}s: it needs
 * shader storage blocks, compute dispatch and indirect draw parameters, none of which vanilla exposes.
 */
@ClientOnly
public final class ChaosEngineGl {
    private ChaosEngineGl() {
    }

    public enum BufferUsage {
        STATIC(GL15.GL_STATIC_DRAW),
        DYNAMIC(GL15.GL_DYNAMIC_DRAW);

        private final int glValue;

        BufferUsage(int glValue) {
            this.glValue = glValue;
        }
    }

    public enum TextureBufferFormat {
        SIGNED_INT(GL30.GL_R32I),
        INT4(GL30.GL_RGBA32I),
        FLOAT4(GL30.GL_RGBA32F);

        private final int glValue;

        TextureBufferFormat(int glValue) {
            this.glValue = glValue;
        }
    }

    public enum AttributeType {
        FLOAT(GL11.GL_FLOAT),
        BYTE(GL11.GL_BYTE),
        UNSIGNED_BYTE(GL11.GL_UNSIGNED_BYTE),
        SIGNED_INT(GL11.GL_INT),
        UNSIGNED_INT(GL11.GL_UNSIGNED_INT);

        private final int glValue;

        AttributeType(int glValue) {
            this.glValue = glValue;
        }
    }

    /** Creates a shader storage buffer object sized to {@code bytes} with undefined content. */
    public static int createStorageBuffer(long bytes, BufferUsage usage) {
        int buffer = GL15.glGenBuffers();
        GL15.glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, buffer);
        GL15.glBufferData(GL43.GL_SHADER_STORAGE_BUFFER, bytes, usage.glValue);
        GL15.glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
        ChaosGlDebug.check("ChaosEngineGl.createStorageBuffer");
        return buffer;
    }

    /** Uploads {@code data} into an existing buffer object at {@code byteOffset}. */
    public static void uploadStorageRange(int buffer, long byteOffset, ByteBuffer data) {
        GL15.glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, buffer);
        GL15.glBufferSubData(GL43.GL_SHADER_STORAGE_BUFFER, byteOffset, data);
        GL15.glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
        ChaosGlDebug.check("ChaosEngineGl.uploadStorageRange");
    }

    /** Reallocates {@code buffer} to {@code bytes}, preserving its first {@code preservedBytes} bytes. */
    public static void growStorageBuffer(int buffer, long bytes, long preservedBytes, BufferUsage usage) {
        int staging = 0;
        if (preservedBytes > 0L) {
            staging = GL15.glGenBuffers();
            GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, staging);
            GL15.glBufferData(GL31.GL_COPY_WRITE_BUFFER, preservedBytes, GL15.GL_STREAM_COPY);
            GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, buffer);
            GL31.glCopyBufferSubData(GL31.GL_COPY_READ_BUFFER, GL31.GL_COPY_WRITE_BUFFER, 0L, 0L, preservedBytes);
        }

        GL15.glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, buffer);
        GL15.glBufferData(GL43.GL_SHADER_STORAGE_BUFFER, bytes, usage.glValue);
        GL15.glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);

        if (staging != 0) {
            GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, staging);
            GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, buffer);
            GL31.glCopyBufferSubData(GL31.GL_COPY_READ_BUFFER, GL31.GL_COPY_WRITE_BUFFER, 0L, 0L, preservedBytes);
            GL15.glDeleteBuffers(staging);
        }

        GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, 0);
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, 0);
        ChaosGlDebug.check("ChaosEngineGl.growStorageBuffer");
    }

    /** Creates immutable-use vertex storage; capacity may still be replaced explicitly when an arena grows. */
    public static int createVertexBuffer(long bytes) {
        int buffer = GL15.glGenBuffers();
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, buffer);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, bytes, GL15.GL_STATIC_DRAW);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        ChaosGlDebug.check("ChaosEngineGl.createVertexBuffer");
        return buffer;
    }

    /** Replaces vertex storage after callers have preserved the used prefix. */
    public static void allocateVertexBuffer(int buffer, long bytes) {
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, buffer);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, bytes, GL15.GL_STATIC_DRAW);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
    }

    public static void uploadVertexRange(int buffer, long byteOffset, ByteBuffer data) {
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, buffer);
        GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, byteOffset, data);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
    }

    public static int createVertexArray() {
        return GL30.glGenVertexArrays();
    }

    public static void bindVertexArray(int vertexArray) {
        GL30.glBindVertexArray(vertexArray);
    }

    public static void unbindVertexArray() {
        GL30.glBindVertexArray(0);
        BufferUploader.invalidate();
    }

    public static void bindVertexBuffer(int buffer) {
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, buffer);
    }

    public static void unbindVertexBuffer() {
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
    }

    public static void vertexAttribute(
            int location, int components, AttributeType type, boolean normalized, int stride, long offset) {
        GL20.glEnableVertexAttribArray(location);
        GL20.glVertexAttribPointer(location, components, type.glValue, normalized, stride, offset);
    }

    public static void integerVertexAttribute(
            int location, int components, AttributeType type, int stride, long offset) {
        GL20.glEnableVertexAttribArray(location);
        GL30.glVertexAttribIPointer(location, components, type.glValue, stride, offset);
    }

    public static void instancedIntegerAttribute(
            int location, int components, AttributeType type, int stride, long offset) {
        integerVertexAttribute(location, components, type, stride, offset);
        GL33.glVertexAttribDivisor(location, 1);
    }

    public static void constantIntegerAttribute2(int location, int x, int y) {
        GL20.glDisableVertexAttribArray(location);
        GL30.glVertexAttribI2i(location, x, y);
    }

    public static void constantIntegerAttribute3(int location, int x, int y, int z) {
        GL20.glDisableVertexAttribArray(location);
        GL30.glVertexAttribI3i(location, x, y, z);
    }

    public static int createTextureBuffer(int buffer, TextureBufferFormat format) {
        int texture = GL11.glGenTextures();
        retargetTextureBuffer(texture, buffer, format);
        return texture;
    }

    public static void retargetTextureBuffer(int texture, int buffer, TextureBufferFormat format) {
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glBindTexture(GL31.GL_TEXTURE_BUFFER, texture);
        GL31.glTexBuffer(GL31.GL_TEXTURE_BUFFER, format.glValue, buffer);
        GL11.glBindTexture(GL31.GL_TEXTURE_BUFFER, 0);
    }

    public static void bindTextureBuffer(int unit, int texture) {
        GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
        GL11.glBindTexture(GL31.GL_TEXTURE_BUFFER, texture);
    }

    public static void unbindTextureBuffer(int unit) {
        GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
        GL11.glBindTexture(GL31.GL_TEXTURE_BUFFER, 0);
    }

    public static void deleteTexture(int texture) {
        if (texture != 0) {
            GL11.glDeleteTextures(texture);
        }
    }

    public static void activateTextureUnit(int unit) {
        RenderSystem.activeTexture(GL13.GL_TEXTURE0 + unit);
    }

    public static void bindTexture2D(int texture) {
        RenderSystem.bindTexture(texture);
    }

    /** Deletes a buffer object when it is a live name. */
    public static void deleteBuffer(int buffer) {
        if (buffer != 0) {
            GL15.glDeleteBuffers(buffer);
        }
    }
    public static void copyBufferRange(
            int sourceBuffer, int targetBuffer, long sourceOffset, long targetOffset, long bytes) {
        GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, sourceBuffer);
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, targetBuffer);
        GL31.glCopyBufferSubData(
                GL31.GL_COPY_READ_BUFFER, GL31.GL_COPY_WRITE_BUFFER, sourceOffset, targetOffset, bytes);
        GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, 0);
        GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, 0);
    }

    public static void useProgram(int program) {
        GL20.glUseProgram(program);
    }

    public static int uniformLocation(int program, String name) {
        return GL20.glGetUniformLocation(program, name);
    }

    public static void uniformInt(int location, int value) {
        GL20.glUniform1i(location, value);
    }

    public static void uniformFloat(int location, float value) {
        GL20.glUniform1f(location, value);
    }

    public static void uniformInt3(int location, int x, int y, int z) {
        GL20.glUniform3i(location, x, y, z);
    }

    public static void uniformFloat3(int location, float x, float y, float z) {
        GL20.glUniform3f(location, x, y, z);
    }

    public static void uniformFloat4(int location, float x, float y, float z, float w) {
        GL20.glUniform4f(location, x, y, z, w);
    }

    public static void uniformFloat4Array(int location, FloatBuffer values) {
        GL20.glUniform4fv(location, values);
    }

    public static void uniformMatrix4(int location, Matrix4fc matrix) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            GL20.glUniformMatrix4fv(location, false, matrix.get(stack.mallocFloat(16)));
        }
    }

    public static void bindStorageBuffer(int binding, int buffer) {
        GL30.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, binding, buffer);
    }

    /**
     * Dispatches visibility work and exposes its storage, indirect-command, vertex-attribute and texture
     * results to the following draw without a CPU round-trip.
     */
    public static void dispatchVisibility(int groups) {
        GL43.glDispatchCompute(Math.max(groups, 1), 1, 1);
        GL42.glMemoryBarrier(GL43.GL_SHADER_STORAGE_BARRIER_BIT
                | GL42.GL_COMMAND_BARRIER_BIT
                | GL42.GL_VERTEX_ATTRIB_ARRAY_BARRIER_BIT
                | GL42.GL_TEXTURE_FETCH_BARRIER_BIT);
    }

    public static void bindIndirectCommands(int buffer) {
        GL15.glBindBuffer(GL40.GL_DRAW_INDIRECT_BUFFER, buffer);
    }

    public static void unbindIndirectCommands() {
        GL15.glBindBuffer(GL40.GL_DRAW_INDIRECT_BUFFER, 0);
    }

    public static void drawTrianglesIndirect(long byteOffset) {
        GL40.glDrawArraysIndirect(GL11.GL_TRIANGLES, byteOffset);
    }

    public static void drawTriangleRunsIndirect(long byteOffset, int drawCount, int stride) {
        GL43.glMultiDrawArraysIndirect(GL11.GL_TRIANGLES, byteOffset, drawCount, stride);
    }


    /** Compiles a compute program from a classpath shader resource. */
    public static int createComputeProgram(String resourcePath) {
        int shader = compileShader(GL43.GL_COMPUTE_SHADER, resourcePath);
        int program = GL20.glCreateProgram();
        GL20.glAttachShader(program, shader);
        GL20.glLinkProgram(program);
        GL20.glDeleteShader(shader);
        verifyLink(program, resourcePath);
        return program;
    }

    /** Compiles a vertex/fragment program pair from classpath shader resources. */
    public static int createDrawProgram(String vertexResourcePath, String fragmentResourcePath) {
        int vertexShader = compileShader(GL20.GL_VERTEX_SHADER, vertexResourcePath);
        int fragmentShader = compileShader(GL20.GL_FRAGMENT_SHADER, fragmentResourcePath);
        int program = GL20.glCreateProgram();
        GL20.glAttachShader(program, vertexShader);
        GL20.glAttachShader(program, fragmentShader);
        GL20.glLinkProgram(program);
        GL20.glDeleteShader(vertexShader);
        GL20.glDeleteShader(fragmentShader);
        verifyLink(program, vertexResourcePath + " + " + fragmentResourcePath);
        return program;
    }

    /** Links a draw program from already-loaded GLSL sources; {@code label} names it in errors. */
    public static int createDrawProgramFromSources(String vertexSource, String fragmentSource, String label) {
        int vertexShader = compileShaderSource(GL20.GL_VERTEX_SHADER, vertexSource, label);
        int fragmentShader;
        try {
            fragmentShader = compileShaderSource(GL20.GL_FRAGMENT_SHADER, fragmentSource, label);
        } catch (IllegalStateException exception) {
            GL20.glDeleteShader(vertexShader);
            throw exception;
        }
        int program = GL20.glCreateProgram();
        GL20.glAttachShader(program, vertexShader);
        GL20.glAttachShader(program, fragmentShader);
        GL20.glLinkProgram(program);
        GL20.glDeleteShader(vertexShader);
        GL20.glDeleteShader(fragmentShader);
        verifyLink(program, label);
        return program;
    }

    private static int compileShader(int type, String resourcePath) {
        return compileShaderSource(type, ChaosGpuShaderSources.load(resourcePath), resourcePath);
    }

    private static int compileShaderSource(int type, String source, String label) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetShaderInfoLog(shader);
            GL20.glDeleteShader(shader);
            throw new IllegalStateException("ChaosEngine shader compile failed (" + label + "): " + log);
        }
        return shader;
    }

    private static void verifyLink(int program, String description) {
        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetProgramInfoLog(program);
            GL20.glDeleteProgram(program);
            throw new IllegalStateException("ChaosEngine program link failed (" + description + "): " + log);
        }
    }

    /** Deletes a program object when it is a live name. */
    public static void deleteProgram(int program) {
        if (program != 0) {
            GL20.glDeleteProgram(program);
        }
    }

    /** Deletes a vertex array object when it is a live name. */
    public static void deleteVertexArray(int vertexArray) {
        if (vertexArray != 0) {
            GL30.glDeleteVertexArrays(vertexArray);
        }
    }
}
