package dev.elifian.chaoslib.network.c2s;

import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.multipart.interaction.GeoMultipartUseHintStore;
//#if MC < 1.21.1
//$$ import dev.elifian.chaoslib.network.ChaosPacket;
//#endif
import net.minecraft.network.FriendlyByteBuf;
//#if MC >= 1.21.1
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//#else
//$$ import net.minecraft.resources.ResourceLocation;
//#endif
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

//#if MC >= 1.21.1
public final class GeoMultipartUseHintC2SPacket implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<GeoMultipartUseHintC2SPacket> TYPE =
            new CustomPacketPayload.Type<>(ChaosLib.id("multipart_use_hint"));

    public static final StreamCodec<FriendlyByteBuf, GeoMultipartUseHintC2SPacket> STREAM_CODEC =
            CustomPacketPayload.codec(GeoMultipartUseHintC2SPacket::encode, GeoMultipartUseHintC2SPacket::decode);
//#else
//$$ public final class GeoMultipartUseHintC2SPacket implements ChaosPacket {
    //$$ public static final ResourceLocation ID = ChaosLib.id("multipart_use_hint");
//#endif

    private static final int MAX_BONE_NAME_LENGTH = 64;
    private final int entityId;
    private final String trackedBoneName;

    public GeoMultipartUseHintC2SPacket(int entityId, String trackedBoneName) {
        this.entityId = entityId;
        this.trackedBoneName = trackedBoneName;
    }

    public static GeoMultipartUseHintC2SPacket decode(FriendlyByteBuf buf) {
        return new GeoMultipartUseHintC2SPacket(
                buf.readVarInt(),
                buf.readUtf(MAX_BONE_NAME_LENGTH)
        );
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(this.entityId);
        buf.writeUtf(this.trackedBoneName, MAX_BONE_NAME_LENGTH);
    }

    @Override
//#if MC >= 1.21.1
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
//#else
    //$$ public ResourceLocation id() {
        //$$ return ID;
//#endif
    }

    public static void handle(GeoMultipartUseHintC2SPacket packet, ServerPlayer sender) {
        if (packet.trackedBoneName.isBlank()) {
            return;
        }

        Entity entity = sender.level().getEntity(packet.entityId);
        if (!(entity instanceof GeoMultipartEntity multipart)) {
            return;
        }

        if (sender.distanceToSqr(entity) > 8.0d * 8.0d) {
            return;
        }

        if (!multipart.getTrackedBones().contains(packet.trackedBoneName)) {
            return;
        }

        GeoMultipartUseHintStore.put(sender, packet.entityId, packet.trackedBoneName, sender.level().getGameTime());
    }
}
