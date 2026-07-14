package dev.elifian.chaoslib.platform.services;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Platform-agnostic packet transport. Payloads themselves are vanilla
 * {@link CustomPacketPayload} implementations; only registration and sending differ.
 */
public interface NetworkHelper {
    void sendToServer(CustomPacketPayload payload);
}
