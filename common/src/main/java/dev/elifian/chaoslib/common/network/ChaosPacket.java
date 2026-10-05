package dev.elifian.chaoslib.common.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public interface ChaosPacket {
    ResourceLocation id();

    void encode(FriendlyByteBuf buf);
}
