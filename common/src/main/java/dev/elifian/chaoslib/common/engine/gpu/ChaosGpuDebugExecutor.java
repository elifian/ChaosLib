package dev.elifian.chaoslib.common.engine.gpu;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ClientOnly
public final class ChaosGpuDebugExecutor implements InvocationHandler {
    public static final String PROPERTY = "chaoslib.gpu.debug";
    private static final Logger LOGGER = LoggerFactory.getLogger("ChaosLib");
    private static final int REPORT_INTERVAL_FRAMES = 600;

    private final ChaosGpuExecutor delegate;
    private final Map<String, Integer> calls = new TreeMap<>();
    private int frames;

    private ChaosGpuDebugExecutor(ChaosGpuExecutor delegate) {
        this.delegate = delegate;
    }

    public static boolean isEnabled() {
        return Boolean.getBoolean(PROPERTY);
    }

    public static ChaosGpuExecutor wrapIfEnabled(ChaosGpuExecutor executor) {
        if (!isEnabled() || Proxy.isProxyClass(executor.getClass())) {
            return executor;
        }
        LOGGER.info("[ChaosLib GPU] debug executor enabled for '{}'", executor.name());
        return wrap(executor);
    }

    public static ChaosGpuExecutor wrap(ChaosGpuExecutor executor) {
        ChaosGpuDebugExecutor handler = new ChaosGpuDebugExecutor(executor);
        return (ChaosGpuExecutor) Proxy.newProxyInstance(ChaosGpuExecutor.class.getClassLoader(),
                new Class<?>[]{ChaosGpuExecutor.class}, handler);
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        String name = method.getName();
        if (name.equals("unwrap")) {
            return this.delegate.unwrap();
        }
        Object result = call(this.delegate, method, args, "executor." + name);
        if (name.equals("endFrame")) {
            onFrameEnd();
        }
        if (result instanceof ChaosGpuRenderPass pass) {
            return passProxy(ChaosGpuRenderPass.class, pass, args);
        }
        if (result instanceof ChaosGpuComputePass pass) {
            return passProxy(ChaosGpuComputePass.class, pass, args);
        }
        return result;
    }

    private <T> T passProxy(Class<T> type, T pass, Object[] args) {
        String label = args != null && args.length > 0 ? String.valueOf(args[0]) : "pass";
        InvocationHandler handler = (proxy, method, methodArgs) ->
                call(pass, method, methodArgs, label + "." + method.getName());
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }

    private Object call(Object target, Method method, Object[] args, String stage) throws Throwable {
        String name = method.getName();
        if (!name.equals("checkErrors") && !name.equals("failIfErrored")) {
            this.calls.merge(name, 1, Integer::sum);
            this.delegate.checkErrors("before " + stage);
        }
        Object result;
        try {
            result = method.invoke(target, args);
        } catch (InvocationTargetException exception) {
            LOGGER.error("[ChaosLib GPU] {} failed", stage, exception.getCause());
            throw exception.getCause();
        }
        if (!name.equals("checkErrors") && !name.equals("failIfErrored")) {
            this.delegate.checkErrors(stage);
        }
        return result;
    }

    private void onFrameEnd() {
        if (++this.frames % REPORT_INTERVAL_FRAMES != 0) {
            return;
        }
        StringBuilder report = new StringBuilder();
        this.calls.forEach((name, count) -> report.append(' ').append(name).append('=')
                .append(count / REPORT_INTERVAL_FRAMES));
        LOGGER.info("[ChaosLib GPU] calls/frame over {} frames:{}", REPORT_INTERVAL_FRAMES, report);
        this.calls.clear();
    }
}
