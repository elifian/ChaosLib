package dev.elifian.chaoslib.common.network.s2c;

import dev.elifian.chaoslib.common.ChaosLib;
import net.minecraft.network.FriendlyByteBuf;
//#if MC < 1.21.1
import dev.elifian.chaoslib.common.network.ChaosPacket;
//#endif
//#if MC >= 1.21.1
//$$ import net.minecraft.network.codec.StreamCodec;
//$$ import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//#else
import net.minecraft.resources.ResourceLocation;
//#endif

//#if MC >= 1.21.1
//$$ public record ChaosTickSyncS2CPacket(long serverTick) implements CustomPacketPayload {
    //$$ public static final Type<ChaosTickSyncS2CPacket> TYPE = new Type<>(ChaosLib.id("tick_sync"));
    //$$ public static final StreamCodec<FriendlyByteBuf, ChaosTickSyncS2CPacket> STREAM_CODEC = CustomPacketPayload.codec(ChaosTickSyncS2CPacket::encode, ChaosTickSyncS2CPacket::decode);
//#else
public record ChaosTickSyncS2CPacket(long serverTick) implements ChaosPacket {
    public static final ResourceLocation ID = ChaosLib.id("tick_sync");
//#endif

//#if MC >= 1.21.1
    //$$ private static ChaosTickSyncS2CPacket decode(FriendlyByteBuf buffer) {
//#else
    public static ChaosTickSyncS2CPacket decode(FriendlyByteBuf buffer) {
//#endif
        return new ChaosTickSyncS2CPacket(buffer.readVarLong());
    }

//#if MC >= 1.21.1
    //$$ private void encode(FriendlyByteBuf buffer) {
        //$$ buffer.writeVarLong(this.serverTick);
    //$$ }
//$$
    //$$ @Override
    //$$ public Type<? extends CustomPacketPayload> type() {
        //$$ return TYPE;
    //$$ }
//#else
    @Override
    public void encode(FriendlyByteBuf buffer) {
        buffer.writeVarLong(this.serverTick);
    }

    @Override
    public ResourceLocation id() {
        return ID;
    }
//#endif
}
