package dev.elifian.chaoslib.platform.neoforge;

import dev.elifian.chaoslib.platform.services.NetworkHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;

public final class NeoForgeNetworkHelper implements NetworkHelper {
    @Override
    public void sendToServer(CustomPacketPayload payload) {
        PacketDistributor.sendToServer(payload);
    }
}
