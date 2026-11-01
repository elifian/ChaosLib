package dev.elifian.chaoslib.common.network.s2c;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.multipart.ChaosMultipartLimits;
import dev.elifian.chaoslib.common.multipart.registry.GeoMultipartDefinitionLimits;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
//#if MC < 1.21.1
import dev.elifian.chaoslib.common.network.ChaosPacket;
//#endif
//#if MC >= 1.21.1
//$$ import net.minecraft.network.codec.StreamCodec;
//$$ import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//#endif

//#if MC >= 1.21.1
//$$ public record GeoMultipartDefinitionManifestS2CPacket(ResourceLocation definitionId, int revision, int encodedBytes, int chunkCount, byte[] hash) implements CustomPacketPayload {
    //$$ public static final Type<GeoMultipartDefinitionManifestS2CPacket> TYPE = new Type<>(ChaosLib.id("multipart_definition_manifest"));
    //$$ public static final StreamCodec<FriendlyByteBuf, GeoMultipartDefinitionManifestS2CPacket> STREAM_CODEC = CustomPacketPayload.codec(GeoMultipartDefinitionManifestS2CPacket::encode, GeoMultipartDefinitionManifestS2CPacket::decode);
//#else
public record GeoMultipartDefinitionManifestS2CPacket(ResourceLocation definitionId, int revision, int encodedBytes, int chunkCount, byte[] hash) implements ChaosPacket {
    public static final ResourceLocation ID = ChaosLib.id("multipart_definition_manifest");
//#endif

    public GeoMultipartDefinitionManifestS2CPacket {
        if (encodedBytes <= 0 || encodedBytes > ChaosMultipartLimits.get().maxDefinitionBytes() || chunkCount <= 0 || chunkCount > GeoMultipartDefinitionLimits.maxChunks() || hash.length != GeoMultipartDefinitionLimits.HASH_BYTES) {
            throw new IllegalArgumentException("Invalid multipart definition manifest");
        }
        hash = hash.clone();
    }

    @Override
    public byte[] hash() {
        return this.hash.clone();
    }

//#if MC < 1.21.1
    @Override
//#endif
//#if MC >= 1.21.1
    //$$ private void encode(FriendlyByteBuf buffer) {
//#else
    public void encode(FriendlyByteBuf buffer) {
//#endif
        buffer.writeResourceLocation(this.definitionId);
        buffer.writeVarInt(this.revision);
        buffer.writeVarInt(this.encodedBytes);
        buffer.writeVarInt(this.chunkCount);
        buffer.writeBytes(this.hash);
    }

//#if MC >= 1.21.1
    //$$ private static GeoMultipartDefinitionManifestS2CPacket decode(FriendlyByteBuf buffer) {
//#else
    public static GeoMultipartDefinitionManifestS2CPacket decode(FriendlyByteBuf buffer) {
//#endif
        ResourceLocation id = buffer.readResourceLocation();
        int revision = buffer.readVarInt();
        int encodedBytes = buffer.readVarInt();
        int chunkCount = buffer.readVarInt();
        byte[] hash = new byte[GeoMultipartDefinitionLimits.HASH_BYTES];
        buffer.readBytes(hash);
        return new GeoMultipartDefinitionManifestS2CPacket(id, revision, encodedBytes, chunkCount, hash);
    }

//#if MC >= 1.21.1
    //$$ @Override
    //$$ public Type<? extends CustomPacketPayload> type() {
        //$$ return TYPE;
    //$$ }
//#else
    @Override
    public ResourceLocation id() {
        return ID;
    }
//#endif
}
