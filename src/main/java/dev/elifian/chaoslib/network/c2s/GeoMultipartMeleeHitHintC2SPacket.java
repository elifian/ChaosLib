package dev.elifian.chaoslib.network.c2s;

import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartMeleeHitHintStore;
import net.minecraft.entity.Entity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public final class GeoMultipartMeleeHitHintC2SPacket {
    private static final int MAX_BONE_NAME_LENGTH = 64;
    private final int entityId;
    private final String trackedBoneName;

    public GeoMultipartMeleeHitHintC2SPacket(int entityId, String trackedBoneName) {
        this.entityId = entityId;
        this.trackedBoneName = trackedBoneName;
    }

    public static GeoMultipartMeleeHitHintC2SPacket decode(PacketByteBuf buf) {
        return new GeoMultipartMeleeHitHintC2SPacket(
                buf.readVarInt(),
                buf.readString(MAX_BONE_NAME_LENGTH)
        );
    }

    public void encode(PacketByteBuf buf) {
        buf.writeVarInt(this.entityId);
        buf.writeString(this.trackedBoneName, MAX_BONE_NAME_LENGTH);
    }

    public void handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayerEntity sender = context.getSender();
            if (sender == null || this.trackedBoneName.isBlank()) {
                return;
            }

            Entity entity = sender.getWorld().getEntityById(this.entityId);
            if (!(entity instanceof GeoMultipartEntity multipart)) {
                return;
            }

            if (sender.squaredDistanceTo(entity) > 8.0d * 8.0d) {
                return;
            }

            if (!multipart.getTrackedBones().contains(this.trackedBoneName)) {
                return;
            }

            GeoMultipartMeleeHitHintStore.put(sender, this.entityId, this.trackedBoneName, sender.getWorld().getTime());
        });
        context.setPacketHandled(true);
    }
}
