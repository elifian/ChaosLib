package dev.elifian.chaoslib.common.network.s2c;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.animation.AnimationPlaybackController;
import dev.elifian.chaoslib.common.api.animation.RawAnimation;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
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
//$$ public record GeoAnimationTriggerS2CPacket(int entityId, RawAnimation animation, AnimationPlaybackController.BlendMode blendMode) implements CustomPacketPayload {
    //$$ public static final Type<GeoAnimationTriggerS2CPacket> TYPE = new Type<>(ChaosLib.id("animation_trigger"));
    //$$ public static final StreamCodec<FriendlyByteBuf, GeoAnimationTriggerS2CPacket> STREAM_CODEC = CustomPacketPayload.codec(GeoAnimationTriggerS2CPacket::encode, GeoAnimationTriggerS2CPacket::decode);
//#else
public record GeoAnimationTriggerS2CPacket(int entityId, RawAnimation animation, AnimationPlaybackController.BlendMode blendMode) implements ChaosPacket {
    public static final ResourceLocation ID = ChaosLib.id("animation_trigger");
//#endif
    private static final int MAX_STAGES = 32;
    private static final int MAX_ANIMATION_NAME_LENGTH = 256;

//#if MC < 1.21.1
    @Override
//#endif
//#if MC >= 1.21.1
    //$$ private void encode(FriendlyByteBuf buffer) {
//#else
    public void encode(FriendlyByteBuf buffer) {
//#endif
        buffer.writeVarInt(this.entityId);
        buffer.writeEnum(this.blendMode);
        buffer.writeVarInt(this.animation.getStages().size());
        for (RawAnimation.Stage stage : this.animation.getStages()) {
            buffer.writeUtf(stage.animationName(), MAX_ANIMATION_NAME_LENGTH);
            buffer.writeEnum(stage.playbackMode());
        }
    }

//#if MC >= 1.21.1
    //$$ private static GeoAnimationTriggerS2CPacket decode(FriendlyByteBuf buffer) {
//#else
    public static GeoAnimationTriggerS2CPacket decode(FriendlyByteBuf buffer) {
//#endif
        int entityId = buffer.readVarInt();
        AnimationPlaybackController.BlendMode blendMode = buffer.readEnum(AnimationPlaybackController.BlendMode.class);
        int stageCount = buffer.readVarInt();
        if (stageCount <= 0 || stageCount > MAX_STAGES) {
            throw new IllegalArgumentException("Invalid triggered animation stage count");
        }
        ArrayList<RawAnimation.Stage> stages = new ArrayList<>(stageCount);
        for (int stageIndex = 0; stageIndex < stageCount; stageIndex++) {
            stages.add(new RawAnimation.Stage(buffer.readUtf(MAX_ANIMATION_NAME_LENGTH), buffer.readEnum(RawAnimation.PlaybackMode.class)));
        }
        return new GeoAnimationTriggerS2CPacket(entityId, RawAnimation.fromStages(stages), blendMode);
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
