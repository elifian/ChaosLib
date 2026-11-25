package dev.elifian.chaoslib.common.platform;

import dev.elifian.chaoslib.common.platform.services.ClientLifecycle;
import dev.elifian.chaoslib.common.platform.services.RenderEvents;

/**
 * Platform services whose implementations reference client classes. Kept apart from {@link Services} so a dedicated
 * server, which loads {@code Services} during bootstrap, never instantiates them; touch only from client code.
 */
@ClientOnly
public final class ClientServices {
    public static final ClientLifecycle CLIENT_LIFECYCLE = Services.load(ClientLifecycle.class);
    public static final RenderEvents RENDER_EVENTS = Services.load(RenderEvents.class);

    private ClientServices() {
    }
}
