package dev.elifian.chaoslib.common.network.c2s;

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
//$$ public record GeoMultipartDefinitionRequestC2SPacket(ResourceLocation definitionId, byte[] hash) implements CustomPacketPayload {
    //$$ public static final Type<GeoMultipartDefinitionRequestC2SPacket> TYPE = new Type<>(ChaosLib.id("multipart_definition_request"));
    //$$ public static final StreamCodec<FriendlyByteBuf, GeoMultipartDefinitionRequestC2SPacket> STREAM_CODEC = CustomPacketPayload.codec(GeoMultipartDefinitionRequestC2SPacket::encode, GeoMultipartDefinitionRequestC2SPacket::decode);
//#else
public record GeoMultipartDefinitionRequestC2SPacket(ResourceLocation definitionId, byte[] hash) implements ChaosPacket {
    public static final ResourceLocation ID = ChaosLib.id("multipart_definition_request");
//#endif

    public GeoMultipartDefinitionRequestC2SPacket {
        if (hash.length != GeoMultipartDefinitionLimits.HASH_BYTES) {
            throw new IllegalArgumentException("Invalid multipart definition request hash");
        }
        hash = hash.clone();
    }

    @Override
    public byte[] hash() {
        return this.hash.clone();
    }

//#if MC >= 1.21.1
    //$$ private static GeoMultipartDefinitionRequestC2SPacket decode(FriendlyByteBuf buffer) {
//#else
    public static GeoMultipartDefinitionRequestC2SPacket decode(FriendlyByteBuf buffer) {
//#endif
        ResourceLocation id = buffer.readResourceLocation();
        byte[] hash = new byte[GeoMultipartDefinitionLimits.HASH_BYTES];
        buffer.readBytes(hash);
        return new GeoMultipartDefinitionRequestC2SPacket(id, hash);
    }

//#if MC >= 1.21.1
    //$$ private void encode(FriendlyByteBuf buffer) {
        //$$ buffer.writeResourceLocation(this.definitionId);
        //$$ buffer.writeBytes(this.hash);
    //$$ }
//$$
    //$$ @Override
    //$$ public Type<? extends CustomPacketPayload> type() {
        //$$ return TYPE;
    //$$ }
//#else
    @Override
    public void encode(FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(this.definitionId);
        buffer.writeBytes(this.hash);
    }

    @Override
    public ResourceLocation id() {
        return ID;
    }
//#endif
}
