package dev.elifian.chaoslib.common.multipart.registry;

import dev.elifian.chaoslib.common.client.multipart.GeoMultipartClientPoseStore;
import dev.elifian.chaoslib.common.network.c2s.GeoMultipartDefinitionRequestC2SPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoMultipartDefinitionChunkS2CPacket;
import dev.elifian.chaoslib.common.network.s2c.GeoMultipartDefinitionManifestS2CPacket;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.Services;
import dev.elifian.chaoslib.common.tick.ChaosClientTicks;
import net.minecraft.client.Minecraft;

import java.lang.ref.WeakReference;

@ClientOnly
public final class GeoMultipartDefinitionClientSync {
    private static final GeoMultipartDefinitionAssembler ASSEMBLER = new GeoMultipartDefinitionAssembler();
    private static WeakReference<Object> connectionIdentity = new WeakReference<>(null);

    private GeoMultipartDefinitionClientSync() {
    }

    public static void handleManifest(GeoMultipartDefinitionManifestS2CPacket packet) {
        ensureCurrentConnection();
        byte[] hash = packet.hash();
        long compactHash = GeoMultipartDefinitionCodec.compactHash(hash);
        if (GeoMultipartDefinitionRegistry.getClient(packet.definitionId(), compactHash).isPresent()) {
            return;
        }
        if (ASSEMBLER.acceptManifest(packet, ChaosClientTicks.local())) {
            Services.NETWORK.sendToServer(new GeoMultipartDefinitionRequestC2SPacket(packet.definitionId(), hash));
        }
    }

    public static void handleChunk(GeoMultipartDefinitionChunkS2CPacket packet) {
        ensureCurrentConnection();
        ASSEMBLER.acceptChunk(packet, ChaosClientTicks.local()).ifPresent(entry ->
                GeoMultipartClientPoseStore.onDefinitionAvailable(entry.definition().id(), entry.compactHash()));
    }

    private static void ensureCurrentConnection() {
        Object current = Minecraft.getInstance().getConnection();
        if (connectionIdentity.get() == current) {
            return;
        }
        connectionIdentity = new WeakReference<>(current);
        ASSEMBLER.clear();
        GeoMultipartDefinitionRegistry.clearClient();
        GeoMultipartClientPoseStore.clearAuthoritative();
    }
}
