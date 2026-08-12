package dev.elifian.chaoslib.network.s2c;

import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.multipart.registry.GeoMultipartDefinitionLimits;
//#if MC < 1.21.1
//$$ import dev.elifian.chaoslib.network.ChaosPacket;
//#endif
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
//#if MC >= 1.21.1
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//#else
//$$ import net.minecraft.resources.ResourceLocation;
//#endif

public record GeoMultipartDefinitionManifestS2CPacket(
        ResourceLocation definitionId,
        int revision,
        int encodedBytes,
        int chunkCount,
        byte[] hash
//#if MC >= 1.21.1
) implements CustomPacketPayload {
    public static final Type<GeoMultipartDefinitionManifestS2CPacket> TYPE =
            new Type<>(ChaosLib.id("multipart_definition_manifest"));
    public static final StreamCodec<FriendlyByteBuf, GeoMultipartDefinitionManifestS2CPacket> STREAM_CODEC =
            CustomPacketPayload.codec(GeoMultipartDefinitionManifestS2CPacket::encode,
                    GeoMultipartDefinitionManifestS2CPacket::decode);
//#else
//$$ ) implements ChaosPacket {
    //$$ public static final ResourceLocation ID = ChaosLib.id("multipart_definition_manifest");
//#endif

    public GeoMultipartDefinitionManifestS2CPacket {
        if (encodedBytes <= 0 || encodedBytes > GeoMultipartDefinitionLimits.MAX_DEFINITION_BYTES
                || chunkCount <= 0 || chunkCount > GeoMultipartDefinitionLimits.MAX_CHUNKS
                || hash.length != GeoMultipartDefinitionLimits.HASH_BYTES) {
            throw new IllegalArgumentException("Invalid multipart definition manifest");
        }
        hash = hash.clone();
    }

    @Override
    public byte[] hash() {
        return this.hash.clone();
    }

//#if MC >= 1.21.1
    private void encode(FriendlyByteBuf buffer) {
//#else
    //$$ @Override
    //$$ public void encode(FriendlyByteBuf buffer) {
//#endif
        buffer.writeResourceLocation(this.definitionId);
        buffer.writeVarInt(this.revision);
        buffer.writeVarInt(this.encodedBytes);
        buffer.writeVarInt(this.chunkCount);
        buffer.writeBytes(this.hash);
    }

//#if MC >= 1.21.1
    private static GeoMultipartDefinitionManifestS2CPacket decode(FriendlyByteBuf buffer) {
//#else
    //$$ public static GeoMultipartDefinitionManifestS2CPacket decode(FriendlyByteBuf buffer) {
//#endif
        ResourceLocation id = buffer.readResourceLocation();
        int revision = buffer.readVarInt();
        int encodedBytes = buffer.readVarInt();
        int chunkCount = buffer.readVarInt();
        byte[] hash = new byte[GeoMultipartDefinitionLimits.HASH_BYTES];
        buffer.readBytes(hash);
        return new GeoMultipartDefinitionManifestS2CPacket(id, revision, encodedBytes, chunkCount, hash);
    }

    @Override
//#if MC >= 1.21.1
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
//#else
    //$$ public ResourceLocation id() {
        //$$ return ID;
//#endif
    }
}
