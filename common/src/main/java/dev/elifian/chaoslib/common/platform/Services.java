package dev.elifian.chaoslib.common.platform;

import dev.elifian.chaoslib.common.platform.services.ModelDiscovery;
import dev.elifian.chaoslib.common.platform.services.Network;
import dev.elifian.chaoslib.common.platform.services.Platform;
import dev.elifian.chaoslib.common.platform.services.Registration;

import java.util.ServiceLoader;

public final class Services {
    public static final Platform PLATFORM = load(Platform.class);
    public static final Network NETWORK = load(Network.class);
    public static final ModelDiscovery MODEL_DISCOVERY = load(ModelDiscovery.class);
    public static final Registration REGISTRATION = load(Registration.class);

    private Services() {
    }

    public static <T> T load(Class<T> serviceClass) {
        return ServiceLoader.load(serviceClass).findFirst().orElseThrow(() -> new IllegalStateException("No ChaosLib platform implementation found for " + serviceClass.getName()));
    }
}
