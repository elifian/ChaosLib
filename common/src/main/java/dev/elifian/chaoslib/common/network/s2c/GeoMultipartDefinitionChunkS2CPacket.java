package dev.elifian.chaoslib.common.network.s2c;

import dev.elifian.chaoslib.common.ChaosLib;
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
//$$ public record GeoMultipartDefinitionChunkS2CPacket(ResourceLocation definitionId, byte[] hash, int chunkIndex, int chunkCount, byte[] data) implements CustomPacketPayload {
    //$$ public static final Type<GeoMultipartDefinitionChunkS2CPacket> TYPE = new Type<>(ChaosLib.id("multipart_definition_chunk"));
    //$$ public static final StreamCodec<FriendlyByteBuf, GeoMultipartDefinitionChunkS2CPacket> STREAM_CODEC = CustomPacketPayload.codec(GeoMultipartDefinitionChunkS2CPacket::encode, GeoMultipartDefinitionChunkS2CPacket::decode);
//#else
public record GeoMultipartDefinitionChunkS2CPacket(ResourceLocation definitionId, byte[] hash, int chunkIndex, int chunkCount, byte[] data) implements ChaosPacket {
    public static final ResourceLocation ID = ChaosLib.id("multipart_definition_chunk");
//#endif

    public GeoMultipartDefinitionChunkS2CPacket {
        if (hash.length != GeoMultipartDefinitionLimits.HASH_BYTES || chunkCount <= 0 || chunkCount > GeoMultipartDefinitionLimits.maxChunks() || chunkIndex < 0 || chunkIndex >= chunkCount || data.length <= 0 || data.length > GeoMultipartDefinitionLimits.CHUNK_BYTES) {
            throw new IllegalArgumentException("Invalid multipart definition chunk");
        }
        hash = hash.clone();
        data = data.clone();
    }

    @Override
    public byte[] hash() {
        return this.hash.clone();
    }

    @Override
    public byte[] data() {
        return this.data.clone();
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
        buffer.writeBytes(this.hash);
        buffer.writeVarInt(this.chunkIndex);
        buffer.writeVarInt(this.chunkCount);
        buffer.writeVarInt(this.data.length);
        buffer.writeBytes(this.data);
    }

//#if MC >= 1.21.1
    //$$ private static GeoMultipartDefinitionChunkS2CPacket decode(FriendlyByteBuf buffer) {
//#else
    public static GeoMultipartDefinitionChunkS2CPacket decode(FriendlyByteBuf buffer) {
//#endif
        ResourceLocation id = buffer.readResourceLocation();
        byte[] hash = new byte[GeoMultipartDefinitionLimits.HASH_BYTES];
        buffer.readBytes(hash);
        int index = buffer.readVarInt();
        int count = buffer.readVarInt();
        int length = buffer.readVarInt();
        if (length <= 0 || length > GeoMultipartDefinitionLimits.CHUNK_BYTES) {
            throw new IllegalArgumentException("Invalid multipart definition chunk length");
        }
        byte[] data = new byte[length];
        buffer.readBytes(data);
        return new GeoMultipartDefinitionChunkS2CPacket(id, hash, index, count, data);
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
