package dev.elifian.chaoslib.common.gpu.debug;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuDebugExecutor;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.nio.IntBuffer;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@ClientOnly
public final class ChaosGlDebug {
    private static final Logger LOGGER = LoggerFactory.getLogger("ChaosLib");
    private static final boolean CHECKS_ERRORS = ChaosGpuDebugExecutor.isEnabled();

    private static final Set<String> LOGGED_ERRORS = Collections.synchronizedSet(new HashSet<>());
    private static final Set<String> LOGGED_VERTEX_ARRAY_WARNINGS = Collections.synchronizedSet(new HashSet<>());
    private static volatile boolean glDebugReflectionResolved;
    private static volatile Class<?> glDebugClass;
    private static volatile Field glDebugEnabledField;
    private static volatile Field glDebugLastEntryField;
    private static volatile Method glDebugIsEnabledMethod;
    private static volatile Method glDebugGetMessagesMethod;
    private static volatile Method glDebugSourceToStringMethod;
    private static volatile Method glDebugTypeToStringMethod;
    private static volatile Method glDebugSeverityToStringMethod;
    private static volatile String lastCallbackFingerprint;
    private static volatile int lastCallbackCount;
    private static volatile boolean callbackEntryFieldsResolved;
    private static volatile Field callbackIdField;
    private static volatile Field callbackSourceField;
    private static volatile Field callbackTypeField;
    private static volatile Field callbackSeverityField;
    private static volatile Field callbackMessageField;
    private static volatile Field callbackCountField;

    private ChaosGlDebug() {
    }

    public static void check(String stage) {
        if (CHECKS_ERRORS) drainErrors(stage);
    }

    public static void drain(String stage) {
        drainErrors(stage);
    }

    public static boolean failIfErrored(String stage) {
        return drainErrors(stage) > 0;
    }

    public static int captureVertexArrayBinding(String stage) {
        int currentVertexArray = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        if (!ChaosGpuDebugExecutor.isEnabled() || currentVertexArray == 0 || GL30.glIsVertexArray(currentVertexArray)) {
            return currentVertexArray;
        }

        logInvalidVertexArray(stage, currentVertexArray);
        GL30.glBindVertexArray(0);
        check(stage + ".sanitize.glBindVertexArray.0");
        return 0;
    }

    public static void restoreVertexArrayBinding(int vertexArrayId, String stage) {
        if (!ChaosGpuDebugExecutor.isEnabled()) {
            GL30.glBindVertexArray(vertexArrayId);
            return;
        }
        if (vertexArrayId != 0 && !GL30.glIsVertexArray(vertexArrayId)) {
            logInvalidVertexArray(stage, vertexArrayId);
            vertexArrayId = 0;
        }

        GL30.glBindVertexArray(vertexArrayId);
        check(stage + ".glBindVertexArray");
    }

    private static int drainErrors(String stage) {
        int errorCount = 0;
        int error = GL11.glGetError();
        while (error != GL11.GL_NO_ERROR) {
            errorCount++;
            int currentProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
            String key = stage + "-" + error + "-" + currentProgram;
            if (LOGGED_ERRORS.add(key)) {
                String drawState = error == GL11.GL_INVALID_OPERATION ? describeDrawState() : "";
                LOGGER.warn("Chaos GL error after {}: {} ({}) currentProgram={}{}{}", stage, errorName(error), String.format("0x%04X", error), currentProgram, callbackDetail(), drawState);
            }
            error = GL11.glGetError();
        }
        return errorCount;
    }

    private static boolean useVanillaDebugCallback() {
        try {
            resolveGlDebugReflection();
            if (glDebugEnabledField != null) return glDebugEnabledField.getBoolean(null);

            Method method = glDebugIsEnabledMethod;
            return method != null && Boolean.TRUE.equals(method.invoke(null));
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String callbackDetail() {
        if (!useVanillaDebugCallback()) return "";

        CallbackDebugMessage message = latestCallbackMessage();
        if (message == null || !message.isError()) return "";

        boolean isNewMessage = !message.fingerprint().equals(lastCallbackFingerprint) || message.count() != lastCallbackCount;
        lastCallbackFingerprint = message.fingerprint();
        lastCallbackCount = message.count();
        if (!isNewMessage) return "";

        return " (latest debug callback: id=" + message.id() + ", source=" + message.source() + ", severity=" + message.severity() + ", message='" + message.message() + "')";
    }

    private static CallbackDebugMessage latestCallbackMessage() {
        try {
            resolveGlDebugReflection();

            Object lastMessage = null;
            if (glDebugLastEntryField != null) lastMessage = glDebugLastEntryField.get(null);

            if (lastMessage == null) {
                Method method = glDebugGetMessagesMethod;
                if (method == null) return null;
                Object value = method.invoke(null);
                if (!(value instanceof List<?> listValue) || listValue.isEmpty()) return null;
                lastMessage = listValue.get(listValue.size() - 1);
            }

            if (lastMessage == null) return null;
            if (lastMessage instanceof String rawMessage) {
                return new CallbackDebugMessage("?", "?", rawMessage.contains("type=ERROR") ? "ERROR" : "?", "?", rawMessage, rawMessage, 1);
            }

            resolveCallbackEntryFields(lastMessage.getClass());
            if (callbackMessageField == null) {
                String fallback = String.valueOf(lastMessage);
                return new CallbackDebugMessage("?", "?", fallback.contains("ERROR") ? "ERROR" : "?", "?", fallback, fallback, 1);
            }

            int id = callbackIdField != null ? callbackIdField.getInt(lastMessage) : -1;
            int source = callbackSourceField != null ? callbackSourceField.getInt(lastMessage) : -1;
            int type = callbackTypeField != null ? callbackTypeField.getInt(lastMessage) : -1;
            int severity = callbackSeverityField != null ? callbackSeverityField.getInt(lastMessage) : -1;
            int count = callbackCountField != null ? callbackCountField.getInt(lastMessage) : 1;
            String text = String.valueOf(callbackMessageField.get(lastMessage));
            String sourceName = source >= 0 ? invokeDebugStringMethod(glDebugSourceToStringMethod(), source) : "?";
            String typeName = type >= 0 ? invokeDebugStringMethod(glDebugTypeToStringMethod(), type) : "?";
            String severityName = severity >= 0 ? invokeDebugStringMethod(glDebugSeverityToStringMethod(), severity) : "?";
            String fingerprint = id + "|" + source + "|" + type + "|" + severity + "|" + text;
            return new CallbackDebugMessage(id >= 0 ? Integer.toString(id) : "?", sourceName, typeName, severityName, text, fingerprint, Math.max(count, 1));
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Method glDebugIsEnabledMethod() {
        resolveGlDebugReflection();
        return glDebugIsEnabledMethod;
    }

    private static Method glDebugGetMessagesMethod() {
        resolveGlDebugReflection();
        return glDebugGetMessagesMethod;
    }

    private static Method glDebugSourceToStringMethod() {
        resolveGlDebugReflection();
        return glDebugSourceToStringMethod;
    }

    private static Method glDebugTypeToStringMethod() {
        resolveGlDebugReflection();
        return glDebugTypeToStringMethod;
    }

    private static Method glDebugSeverityToStringMethod() {
        resolveGlDebugReflection();
        return glDebugSeverityToStringMethod;
    }

    private static synchronized void resolveGlDebugReflection() {
        if (glDebugReflectionResolved) return;
        glDebugReflectionResolved = true;
        glDebugClass = loadGlDebugClass();
        if (glDebugClass == null) return;

        glDebugEnabledField = findStaticField(glDebugClass, boolean.class, "debugEnabled", "g");
        glDebugLastEntryField = findLastEntryField(glDebugClass);
        glDebugIsEnabledMethod = findStaticMethod(glDebugClass, boolean.class, new Class<?>[0], "isDebugEnabled", "method_36479", "m_166226_", "b");
        glDebugGetMessagesMethod = findStaticMethod(glDebugClass, List.class, new Class<?>[0], "getLastOpenGlDebugMessages", "method_36478", "m_166225_", "a");
        glDebugSourceToStringMethod = findStaticMethod(glDebugClass, String.class, new Class<?>[]{int.class}, "sourceToString", "method_4222", "m_84055_", "a");
        glDebugTypeToStringMethod = findStaticMethod(glDebugClass, String.class, new Class<?>[]{int.class}, "typeToString", "method_4228", "m_84057_", "b");
        glDebugSeverityToStringMethod = findStaticMethod(glDebugClass, String.class, new Class<?>[]{int.class}, "severityToString", "method_4226", "m_84059_", "c");
    }

    private static Class<?> loadGlDebugClass() {
        for (String className : new String[]{"com.mojang.blaze3d.platform.GlDebug", "com.mojang.blaze3d.platform.GlDebug"}) {
            try {
                return Class.forName(className);
            } catch (ClassNotFoundException ignored) {
            }
        }
        return null;
    }

    private static Method findStaticMethod(Class<?> owner, Class<?> returnType, Class<?>[] parameterTypes, String... candidates) {
        for (String candidate : candidates) {
            try {
                Method method = owner.getDeclaredMethod(candidate, parameterTypes);
                if (method.getReturnType() != returnType) continue;
                method.setAccessible(true);
                return method;
            } catch (ReflectiveOperationException ignored) {
            }
        }

        for (Method method : owner.getDeclaredMethods()) {
            if (method.getReturnType() != returnType) continue;
            if (!Modifier.isStatic(method.getModifiers())) continue;
            if (!Arrays.equals(method.getParameterTypes(), parameterTypes)) continue;
            method.setAccessible(true);
            return method;
        }

        return null;
    }

    private static Field findStaticField(Class<?> owner, Class<?> type, String... candidates) {
        for (String candidate : candidates) {
            try {
                Field field = owner.getDeclaredField(candidate);
                if (field.getType() != type || !Modifier.isStatic(field.getModifiers())) continue;
                field.setAccessible(true);
                return field;
            } catch (ReflectiveOperationException ignored) {
            }
        }

        for (Field field : owner.getDeclaredFields()) {
            if (field.getType() != type || !Modifier.isStatic(field.getModifiers())) continue;
            field.setAccessible(true);
            return field;
        }

        return null;
    }

    private static Field findLastEntryField(Class<?> owner) {
        for (String candidate : new String[]{"lastEntry", "d"}) {
            try {
                Field field = owner.getDeclaredField(candidate);
                if (!Modifier.isStatic(field.getModifiers())) continue;
                field.setAccessible(true);
                return field;
            } catch (ReflectiveOperationException ignored) {
            }
        }

        for (Field field : owner.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers())) continue;
            if (!field.getType().getSimpleName().contains("LogEntry")) continue;
            field.setAccessible(true);
            return field;
        }

        return null;
    }

    private static String invokeDebugStringMethod(Method method, int value) {
        if (method == null) return "?";
        try {
            Object result = method.invoke(null, value);
            return result instanceof String string ? string : "?";
        } catch (ReflectiveOperationException ignored) {
            return "?";
        }
    }

    private static synchronized void resolveCallbackEntryFields(Class<?> entryClass) {
        if (callbackEntryFieldsResolved) return;
        callbackEntryFieldsResolved = true;
        callbackIdField = findIntField(entryClass, "id");
        callbackSourceField = findIntField(entryClass, "source");
        callbackTypeField = findIntField(entryClass, "type");
        callbackSeverityField = findIntField(entryClass, "severity");
        callbackCountField = findIntField(entryClass, "count");
        callbackMessageField = findField(entryClass, "message", String.class);

        if (callbackIdField == null || callbackSourceField == null || callbackTypeField == null || callbackSeverityField == null || callbackMessageField == null || callbackCountField == null) {
            List<Field> instanceFields = new ArrayList<>();
            for (Field field : entryClass.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers())) instanceFields.add(field);
            }
            if (callbackIdField == null && instanceFields.size() > 0 && instanceFields.get(0).getType() == int.class) {
                callbackIdField = makeAccessible(instanceFields.get(0));
            }
            if (callbackSourceField == null && instanceFields.size() > 1 && instanceFields.get(1).getType() == int.class) {
                callbackSourceField = makeAccessible(instanceFields.get(1));
            }
            if (callbackTypeField == null && instanceFields.size() > 2 && instanceFields.get(2).getType() == int.class) {
                callbackTypeField = makeAccessible(instanceFields.get(2));
            }
            if (callbackSeverityField == null && instanceFields.size() > 3 && instanceFields.get(3).getType() == int.class) {
                callbackSeverityField = makeAccessible(instanceFields.get(3));
            }
            if (callbackMessageField == null && instanceFields.size() > 4 && instanceFields.get(4).getType() == String.class) {
                callbackMessageField = makeAccessible(instanceFields.get(4));
            }
            if (callbackCountField == null && instanceFields.size() > 5 && instanceFields.get(5).getType() == int.class) {
                callbackCountField = makeAccessible(instanceFields.get(5));
            }
        }
    }

    private static Field findIntField(Class<?> owner, String name) {
        return findField(owner, name, int.class);
    }

    private static Field findField(Class<?> owner, String name, Class<?> type) {
        try {
            Field field = owner.getDeclaredField(name);
            if (field.getType() != type) return null;
            return makeAccessible(field);
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    private static Field makeAccessible(Field field) {
        field.setAccessible(true);
        return field;
    }

    private static void logInvalidVertexArray(String stage, int vertexArrayId) {
        String key = stage + "-" + vertexArrayId;
        if (LOGGED_VERTEX_ARRAY_WARNINGS.add(key)) {
            LOGGER.warn("Chaos invalid VAO binding detected at {}: vao={}", stage, vertexArrayId);
        }
    }

    /**
     * Dumps why the current draw is illegal: the program's active vertex attributes against the bound vertex array's
     * enabled arrays, flagging the usual causes of "Wrong component type or count" — a disabled array the shader reads,
     * a float array feeding an integer attribute (or the reverse), a component-count mismatch or a missing buffer.
     */
    public static String describeDrawState() {
        try {
            int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
            if (program == 0) {
                return " (draw state: no program bound — a draw with GL_CURRENT_PROGRAM=0 is GL_INVALID_OPERATION)";
            }
            int vao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
            int indexBuffer = GL11.glGetInteger(GL15.GL_ELEMENT_ARRAY_BUFFER_BINDING);
            StringBuilder sb = new StringBuilder(" (draw state: program=").append(program)
                    .append(", vao=").append(vao).append(", indexBuffer=").append(indexBuffer);
            int attributes = GL20.glGetProgrami(program, GL20.GL_ACTIVE_ATTRIBUTES);
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer size = stack.mallocInt(1);
                IntBuffer glslType = stack.mallocInt(1);
                for (int i = 0; i < attributes; i++) {
                    String name = GL20.glGetActiveAttrib(program, i, size, glslType);
                    int location = GL20.glGetAttribLocation(program, name);
                    if (location < 0) continue;
                    int shaderType = glslType.get(0);
                    boolean wantInteger = isIntegerAttribType(shaderType);
                    int wantComponents = attribComponentCount(shaderType);
                    boolean enabled = GL20.glGetVertexAttribi(location, GL20.GL_VERTEX_ATTRIB_ARRAY_ENABLED) != 0;
                    int haveSize = GL20.glGetVertexAttribi(location, GL20.GL_VERTEX_ATTRIB_ARRAY_SIZE);
                    int haveType = GL20.glGetVertexAttribi(location, GL20.GL_VERTEX_ATTRIB_ARRAY_TYPE);
                    boolean haveInteger = GL20.glGetVertexAttribi(location, GL30.GL_VERTEX_ATTRIB_ARRAY_INTEGER) != 0;
                    int buffer = GL20.glGetVertexAttribi(location, GL15.GL_VERTEX_ATTRIB_ARRAY_BUFFER_BINDING);
                    sb.append("\n  attr '").append(name).append("' loc=").append(location)
                            .append(" shaderType=").append(glslTypeName(shaderType))
                            .append(" | vao[enabled=").append(enabled)
                            .append(", size=").append(haveSize)
                            .append(", type=").append(glScalarTypeName(haveType))
                            .append(", integer=").append(haveInteger)
                            .append(", buffer=").append(buffer).append("]");
                    List<String> problems = new ArrayList<>();
                    if (!enabled) {
                        problems.add("array DISABLED but the shader reads this attribute");
                    } else {
                        if (wantInteger != haveInteger) {
                            problems.add(wantInteger
                                    ? "shader attribute is integer but the array was set with glVertexAttribPointer (float); use glVertexAttribIPointer"
                                    : "shader attribute is float but the array was set with glVertexAttribIPointer (integer); use glVertexAttribPointer");
                        }
                        if (wantComponents > 0 && wantComponents != haveSize) {
                            problems.add("component count mismatch: shader wants " + wantComponents + ", array supplies " + haveSize);
                        }
                        if (buffer == 0) {
                            problems.add("no vertex buffer bound to this attribute");
                        }
                    }
                    if (!problems.isEmpty()) sb.append(" <-- ").append(String.join("; ", problems));
                }
            }
            return sb.append(")").toString();
        } catch (Throwable t) {
            return " (draw state unavailable: " + t + ")";
        }
    }

    private static boolean isIntegerAttribType(int type) {
        return switch (type) {
            case GL11.GL_INT, GL20.GL_INT_VEC2, GL20.GL_INT_VEC3, GL20.GL_INT_VEC4,
                    GL11.GL_UNSIGNED_INT, GL30.GL_UNSIGNED_INT_VEC2, GL30.GL_UNSIGNED_INT_VEC3, GL30.GL_UNSIGNED_INT_VEC4 -> true;
            default -> false;
        };
    }

    private static int attribComponentCount(int type) {
        return switch (type) {
            case GL11.GL_FLOAT, GL11.GL_INT, GL11.GL_UNSIGNED_INT -> 1;
            case GL20.GL_FLOAT_VEC2, GL20.GL_INT_VEC2, GL30.GL_UNSIGNED_INT_VEC2 -> 2;
            case GL20.GL_FLOAT_VEC3, GL20.GL_INT_VEC3, GL30.GL_UNSIGNED_INT_VEC3 -> 3;
            case GL20.GL_FLOAT_VEC4, GL20.GL_INT_VEC4, GL30.GL_UNSIGNED_INT_VEC4 -> 4;
            default -> 0;
        };
    }

    private static String glslTypeName(int type) {
        return switch (type) {
            case GL11.GL_FLOAT -> "float";
            case GL20.GL_FLOAT_VEC2 -> "vec2";
            case GL20.GL_FLOAT_VEC3 -> "vec3";
            case GL20.GL_FLOAT_VEC4 -> "vec4";
            case GL11.GL_INT -> "int";
            case GL20.GL_INT_VEC2 -> "ivec2";
            case GL20.GL_INT_VEC3 -> "ivec3";
            case GL20.GL_INT_VEC4 -> "ivec4";
            case GL11.GL_UNSIGNED_INT -> "uint";
            case GL30.GL_UNSIGNED_INT_VEC2 -> "uvec2";
            case GL30.GL_UNSIGNED_INT_VEC3 -> "uvec3";
            case GL30.GL_UNSIGNED_INT_VEC4 -> "uvec4";
            case GL20.GL_FLOAT_MAT2 -> "mat2";
            case GL20.GL_FLOAT_MAT3 -> "mat3";
            case GL20.GL_FLOAT_MAT4 -> "mat4";
            default -> String.format("0x%04X", type);
        };
    }

    private static String glScalarTypeName(int type) {
        return switch (type) {
            case GL11.GL_BYTE -> "byte";
            case GL11.GL_UNSIGNED_BYTE -> "ubyte";
            case GL11.GL_SHORT -> "short";
            case GL11.GL_UNSIGNED_SHORT -> "ushort";
            case GL11.GL_INT -> "int";
            case GL11.GL_UNSIGNED_INT -> "uint";
            case GL11.GL_FLOAT -> "float";
            case GL11.GL_DOUBLE -> "double";
            default -> String.format("0x%04X", type);
        };
    }

    public static String errorName(int error) {
        return switch (error) {
            case GL11.GL_INVALID_ENUM -> "GL_INVALID_ENUM";
            case GL11.GL_INVALID_VALUE -> "GL_INVALID_VALUE";
            case GL11.GL_INVALID_OPERATION -> "GL_INVALID_OPERATION";
            case GL30.GL_INVALID_FRAMEBUFFER_OPERATION -> "GL_INVALID_FRAMEBUFFER_OPERATION";
            case GL11.GL_OUT_OF_MEMORY -> "GL_OUT_OF_MEMORY";
            default -> "GL_ERROR_" + error;
        };
    }

    private record CallbackDebugMessage(String id, String source, String type, String severity, String message, String fingerprint, int count) {
        private boolean isError() {
            return "ERROR".equalsIgnoreCase(this.type);
        }
    }
}
