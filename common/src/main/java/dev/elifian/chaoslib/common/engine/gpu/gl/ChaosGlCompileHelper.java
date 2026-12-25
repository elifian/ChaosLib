//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Map;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.ARBGetProgramBinary;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

/**
 * Main class of a shader compile helper process. NVIDIA drivers hold a process-wide lock while they compile or link, so
 * the game's render thread stalls behind every program built in the game; a program built here only costs the game
 * loading its binary. Builds one request at a time on a hidden window's context and exits at the end of its input, so
 * it never outlives the game. Loads only LWJGL and {@link ChaosGlCompileProtocol}.
 *
 * <p>Arguments: the game context's major and minor version, GLFW profile and forward-compatible flag.
 */
public final class ChaosGlCompileHelper {
    private static final int STREAM_BUFFER_BYTES = 1 << 16;

    private ChaosGlCompileHelper() {
    }

    public static void main(String[] args) throws IOException {
        Thread.currentThread().setPriority(Thread.MIN_PRIORITY);
        DataInputStream in = new DataInputStream(new BufferedInputStream(System.in, STREAM_BUFFER_BYTES));
        DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(FileDescriptor.out), STREAM_BUFFER_BYTES));
        // Standard output carries the protocol; anything a library prints goes to the error stream.
        System.setOut(System.err);
        if (!GLFW.glfwInit()) return;
        GLFW.glfwDefaultWindowHints();
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, Integer.parseInt(args[0]));
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, Integer.parseInt(args[1]));
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, Integer.parseInt(args[2]));
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_FORWARD_COMPAT, Integer.parseInt(args[3]));
        long window = GLFW.glfwCreateWindow(16, 16, "ChaosLib shader compile helper", 0L, 0L);
        if (window == 0L) return;
        GLFW.glfwMakeContextCurrent(window);
        GL.createCapabilities();
        ChaosGlCompileProtocol.writeHello(out, new ChaosGlCompileProtocol.Hello(GL11.glGetString(GL11.GL_VENDOR), GL11.glGetString(GL11.GL_RENDERER), GL11.glGetString(GL11.GL_VERSION)));
        out.flush();
        while (true) {
            ChaosGlCompileProtocol.Request request;
            try {
                request = ChaosGlCompileProtocol.readRequest(in);
            } catch (EOFException end) {
                return;
            }
            ChaosGlCompileProtocol.writeAnswer(out, build(request));
            out.flush();
        }
    }

    private static byte[] build(ChaosGlCompileProtocol.Request request) {
        int program = GL20.glCreateProgram();
        ARBGetProgramBinary.glProgramParameteri(program, ARBGetProgramBinary.GL_PROGRAM_BINARY_RETRIEVABLE_HINT, GL11.GL_TRUE);
        int[] shaders = new int[request.stages().size()];
        for (int index = 0; index < shaders.length; index++) {
            ChaosGlCompileProtocol.Stage stage = request.stages().get(index);
            shaders[index] = GL20.glCreateShader(stage.type());
            GL20.glShaderSource(shaders[index], stage.text());
            GL20.glCompileShader(shaders[index]);
            GL20.glAttachShader(program, shaders[index]);
        }
        for (Map.Entry<String, Integer> attribute : request.attributeLocations().entrySet()) GL20.glBindAttribLocation(program, attribute.getValue(), attribute.getKey());
        for (Map.Entry<String, Integer> output : request.fragmentOutputs().entrySet()) GL30.glBindFragDataLocation(program, output.getValue(), output.getKey());
        if (!request.feedbackVaryings().isEmpty()) {
            GL30.glTransformFeedbackVaryings(program, request.feedbackVaryings().toArray(new CharSequence[0]), GL30.GL_INTERLEAVED_ATTRIBS);
        }
        GL20.glLinkProgram(program);
        byte[] entry = GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_TRUE ? entry(program) : null;
        for (int shader : shaders) {
            GL20.glDetachShader(program, shader);
            GL20.glDeleteShader(shader);
        }
        GL20.glDeleteProgram(program);
        return entry;
    }

    private static byte[] entry(int program) {
        int length = GL20.glGetProgrami(program, ARBGetProgramBinary.GL_PROGRAM_BINARY_LENGTH);
        if (length <= 0) return null;
        ByteBuffer binary = ByteBuffer.allocateDirect(length);
        int[] written = new int[1];
        int[] format = new int[1];
        ARBGetProgramBinary.glGetProgramBinary(program, written, format, binary);
        binary.limit(written[0]);
        return ChaosGlCompileProtocol.entry(format[0], binary);
    }
}
