package dev.elifian.chaoslib.common.network.s2c;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.multipart.GeoTrackedBonePose;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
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
//$$ public record GeoMultipartPoseSnapshotS2CPacket(int entityId, long rigHash, int partCount, long serverTick, boolean full, boolean stopped, List<Entry> entries) implements CustomPacketPayload {
    //$$ public static final Type<GeoMultipartPoseSnapshotS2CPacket> TYPE = new Type<>(ChaosLib.id("multipart_pose_snapshot"));
    //$$ public static final StreamCodec<FriendlyByteBuf, GeoMultipartPoseSnapshotS2CPacket> STREAM_CODEC = CustomPacketPayload.codec(GeoMultipartPoseSnapshotS2CPacket::encode, GeoMultipartPoseSnapshotS2CPacket::decode);
//#else
public record GeoMultipartPoseSnapshotS2CPacket(int entityId, long rigHash, int partCount, long serverTick, boolean full, boolean stopped, List<Entry> entries) implements ChaosPacket {
    public static final ResourceLocation ID = ChaosLib.id("multipart_pose_snapshot");
//#endif

    private static final int MAX_PARTS = 256;
    private static final double POSITION_SCALE = 4096.0d;
    private static final float QUATERNION_SCALE = 32767.0f;

    public GeoMultipartPoseSnapshotS2CPacket {
        if (entries.size() > MAX_PARTS) {
            throw new IllegalArgumentException("Multipart snapshot exceeds " + MAX_PARTS + " parts");
        }
        if (partCount < 0 || partCount > MAX_PARTS) {
            throw new IllegalArgumentException("Invalid multipart rig part count " + partCount);
        }
        entries = List.copyOf(entries);
    }

//#if MC < 1.21.1
    @Override
//#endif
//#if MC >= 1.21.1
    //$$ private void encode(FriendlyByteBuf buffer) {
//#else
    public void encode(FriendlyByteBuf buffer) {
//#endif
        buffer.writeVarInt(this.entityId);
        buffer.writeLong(this.rigHash);
        buffer.writeVarInt(this.partCount);
        buffer.writeVarLong(this.serverTick);
        buffer.writeBoolean(this.full);
        buffer.writeBoolean(this.stopped);
        buffer.writeVarInt(this.entries.size());
        for (Entry entry : this.entries) {
            buffer.writeVarInt(entry.partId());
            GeoTrackedBonePose pose = entry.pose();
            writeSignedVarLong(buffer, Math.round(pose.x() * POSITION_SCALE));
            writeSignedVarLong(buffer, Math.round(pose.y() * POSITION_SCALE));
            writeSignedVarLong(buffer, Math.round(pose.z() * POSITION_SCALE));
            buffer.writeShort(encodeQuaternion(pose.qx()));
            buffer.writeShort(encodeQuaternion(pose.qy()));
            buffer.writeShort(encodeQuaternion(pose.qz()));
            buffer.writeShort(encodeQuaternion(pose.qw()));
        }
    }

//#if MC >= 1.21.1
    //$$ private static GeoMultipartPoseSnapshotS2CPacket decode(FriendlyByteBuf buffer) {
//#else
    public static GeoMultipartPoseSnapshotS2CPacket decode(FriendlyByteBuf buffer) {
//#endif
        int entityId = buffer.readVarInt();
        long rigHash = buffer.readLong();
        int partCount = buffer.readVarInt();
        long serverTick = buffer.readVarLong();
        boolean full = buffer.readBoolean();
        boolean stopped = buffer.readBoolean();
        int count = buffer.readVarInt();
        if (count < 0 || count > MAX_PARTS) {
            throw new IllegalArgumentException("Multipart snapshot exceeds " + MAX_PARTS + " parts");
        }
        ArrayList<Entry> entries = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            int partId = buffer.readVarInt();
            GeoTrackedBonePose pose = new GeoTrackedBonePose(readSignedVarLong(buffer) / POSITION_SCALE, readSignedVarLong(buffer) / POSITION_SCALE, readSignedVarLong(buffer) / POSITION_SCALE, decodeQuaternion(buffer.readShort()), decodeQuaternion(buffer.readShort()), decodeQuaternion(buffer.readShort()), decodeQuaternion(buffer.readShort()));
            entries.add(new Entry(partId, pose));
        }
        return new GeoMultipartPoseSnapshotS2CPacket(entityId, rigHash, partCount, serverTick, full, stopped, entries);
    }

    private static short encodeQuaternion(float value) {
        return (short) Math.round(Mth.clamp(value, -1.0f, 1.0f) * QUATERNION_SCALE);
    }

    private static float decodeQuaternion(short value) {
        return value / QUATERNION_SCALE;
    }

    private static void writeSignedVarLong(FriendlyByteBuf buffer, long value) {
        buffer.writeVarLong((value << 1) ^ (value >> 63));
    }

    private static long readSignedVarLong(FriendlyByteBuf buffer) {
        long encoded = buffer.readVarLong();
        return (encoded >>> 1) ^ -(encoded & 1L);
    }

    public record Entry(int partId, GeoTrackedBonePose pose) {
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
