package dev.elifian.chaoslib.platform;

import dev.elifian.chaoslib.platform.services.NetworkHelper;
import dev.elifian.chaoslib.platform.services.PlatformHelper;
import dev.elifian.chaoslib.platform.services.RenderEventHelper;

import java.util.ServiceLoader;

/**
 * Entry point for platform services. Each loader ships an implementation registered
 * via {@code META-INF/services}; common code reaches them through the constants here.
 */
public final class Services {
    public static final PlatformHelper PLATFORM = load(PlatformHelper.class);
    public static final NetworkHelper NETWORK = load(NetworkHelper.class);
    public static final RenderEventHelper RENDER_EVENTS = load(RenderEventHelper.class);

    private Services() {
    }

    public static <T> T load(Class<T> serviceClass) {
        return ServiceLoader.load(serviceClass)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No ChaosLib platform implementation found for " + serviceClass.getName()));
    }
}
