//#file-if MC < 26.3
package dev.elifian.chaoslib.common.engine.gpu.gl;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuShaderSource;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Shader compile breadcrumbs and failure reports. A driver fault inside {@code glShaderSource} kills the JVM,
 * so the last "Uploading shader" line in {@code debug.log} names the shader that was in flight.
 */
final class ChaosGlShaderDiagnostics {
    private static final Logger LOGGER = LoggerFactory.getLogger("ChaosLib/GPU");
    private static final Pattern ERROR_LINE = Pattern.compile("(?:\\d+[:(])(\\d+)[:)]?");
    private static final int CONTEXT_LINES = 3;
    private static final int MAX_REPORTED_LINES = 4;
    private static final long SLOW_STALL_MILLIS = 250;

    private static long uploads;

    private ChaosGlShaderDiagnostics() {
    }

    static void logDriver(boolean isParallel, int threads) {
        LOGGER.info("Shader compile on {} | {} | {} (parallel={}, driverThreads={}, cpus={})", GL11.glGetString(GL11.GL_VENDOR), GL11.glGetString(GL11.GL_RENDERER), GL11.glGetString(GL11.GL_VERSION), isParallel, threads, Runtime.getRuntime().availableProcessors());
    }

    static void beforeSource(String pipeline, ChaosGpuShaderSource source) {
        if (!LOGGER.isDebugEnabled()) return;
        CharSequence text = source.text();
        LOGGER.debug("Uploading shader #{} [{}] {} / {} ({} chars, hash {})", uploads++, Thread.currentThread().getName(), pipeline, source.label(), text.length(), Integer.toHexString(text.toString().hashCode()));
    }

    static void beforeLink(String pipeline) {
        if (LOGGER.isDebugEnabled()) LOGGER.debug("Linking program {}", pipeline);
    }

    static String compileFailure(String pipeline, ChaosGpuShaderSource source, String infoLog) {
        StringBuilder report = new StringBuilder("ChaosEngine shader compile failed (").append(pipeline).append(" / ").append(source.label()).append(") on ")
                .append(GL11.glGetString(GL11.GL_RENDERER)).append(" | ").append(GL11.glGetString(GL11.GL_VERSION)).append(": ").append(infoLog);
        String[] lines = source.text().toString().split("\n", -1);
        Matcher matcher = ERROR_LINE.matcher(infoLog);
        int reported = 0;
        int lastLine = -1;
        while (matcher.find() && reported < MAX_REPORTED_LINES) {
            int line = Integer.parseInt(matcher.group(1));
            if (line == lastLine || line < 1 || line > lines.length) continue;
            lastLine = line;
            reported++;
            report.append("\n--- source around line ").append(line).append(':');
            for (int number = Math.max(1, line - CONTEXT_LINES); number <= Math.min(lines.length, line + CONTEXT_LINES); number++) {
                report.append('\n').append(number == line ? ">> " : "   ").append(number).append(": ").append(lines[number - 1]);
            }
        }
        return report.toString();
    }

    static String linkFailure(String pipeline, String infoLog, ChaosGpuShaderSource[] sources, int count) {
        StringBuilder report = new StringBuilder("ChaosEngine program link failed (").append(pipeline).append(") on ")
                .append(GL11.glGetString(GL11.GL_RENDERER)).append(" | ").append(GL11.glGetString(GL11.GL_VERSION)).append(": ").append(infoLog);
        for (int index = 0; index < count; index++) {
            report.append("\n--- stage ").append(sources[index].label()).append(" (").append(sources[index].text().length()).append(" chars)");
        }
        return report.toString();
    }

    static void ready(String pipeline, long stallNanos, boolean isCached, int program) {
        long millis = stallNanos / 1_000_000L;
        if (millis >= SLOW_STALL_MILLIS) LOGGER.warn("Pipeline {} blocked the render thread for {} ms{}", pipeline, millis, isCached ? " (cached binary)" : "");
        if (isCached || !LOGGER.isDebugEnabled()) return;
        String driverLog = GL20.glGetProgramInfoLog(program).strip();
        if (!driverLog.isEmpty()) LOGGER.debug("Driver log for {}: {}", pipeline, driverLog);
    }

    static void cacheRejected() {
        LOGGER.debug("Driver rejected a cached program binary, recompiling");
    }
}
