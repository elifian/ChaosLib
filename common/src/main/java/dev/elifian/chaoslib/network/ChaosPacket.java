package dev.elifian.chaoslib.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** A ChaosLib network packet. */
public interface ChaosPacket {
    ResourceLocation id();

    void encode(FriendlyByteBuf buf);
}
