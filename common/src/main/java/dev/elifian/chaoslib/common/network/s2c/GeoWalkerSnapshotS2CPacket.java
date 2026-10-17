package dev.elifian.chaoslib.common.network.s2c;

import dev.elifian.chaoslib.common.ChaosLib;
//#if MC < 1.21.1
//$$ import dev.elifian.chaoslib.common.network.ChaosPacket;
//#endif
import net.minecraft.network.FriendlyByteBuf;
//#if MC >= 1.21.1
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//#else
//$$ import net.minecraft.resources.ResourceLocation;
//#endif

public record GeoWalkerSnapshotS2CPacket(int entityId, long tick, double x, double y, double z, float qx, float qy, float qz, float qw, float[] feet)
//#if MC >= 1.21.1
        implements CustomPacketPayload {
    public static final Type<GeoWalkerSnapshotS2CPacket> TYPE = new Type<>(ChaosLib.id("walker_snapshot"));
    public static final StreamCodec<FriendlyByteBuf, GeoWalkerSnapshotS2CPacket> STREAM_CODEC = CustomPacketPayload.codec(GeoWalkerSnapshotS2CPacket::encode, GeoWalkerSnapshotS2CPacket::decode);
//#else
        //$$ implements ChaosPacket {
    //$$ public static final ResourceLocation ID = ChaosLib.id("walker_snapshot");
//#endif

//#if MC >= 1.21.1
    private void encode(FriendlyByteBuf buffer) {
//#else
    //$$ @Override
    //$$ public void encode(FriendlyByteBuf buffer) {
//#endif
        buffer.writeVarInt(this.entityId);
        buffer.writeVarLong(this.tick);
        buffer.writeDouble(this.x);
        buffer.writeDouble(this.y);
        buffer.writeDouble(this.z);
        buffer.writeFloat(this.qx);
        buffer.writeFloat(this.qy);
        buffer.writeFloat(this.qz);
        buffer.writeFloat(this.qw);
        buffer.writeVarInt(this.feet.length);
        for (float value : this.feet) {
            buffer.writeFloat(value);
        }
    }

//#if MC >= 1.21.1
    private static GeoWalkerSnapshotS2CPacket decode(FriendlyByteBuf buffer) {
//#else
    //$$ public static GeoWalkerSnapshotS2CPacket decode(FriendlyByteBuf buffer) {
//#endif
        int entityId = buffer.readVarInt();
        long tick = buffer.readVarLong();
        double x = buffer.readDouble();
        double y = buffer.readDouble();
        double z = buffer.readDouble();
        float qx = buffer.readFloat();
        float qy = buffer.readFloat();
        float qz = buffer.readFloat();
        float qw = buffer.readFloat();
        float[] feet = new float[buffer.readVarInt()];
        for (int i = 0; i < feet.length; i++) {
            feet[i] = buffer.readFloat();
        }
        return new GeoWalkerSnapshotS2CPacket(entityId, tick, x, y, z, qx, qy, qz, qw, feet);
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
