package dev.elifian.chaoslib.common.network.s2c;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.animation.AnimationPlaybackController;
import dev.elifian.chaoslib.common.api.animation.RawAnimation;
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

import java.util.ArrayList;

public record GeoAnimationTriggerS2CPacket(
        int entityId,
        RawAnimation animation,
        AnimationPlaybackController.BlendMode blendMode
//#if MC >= 1.21.1
) implements CustomPacketPayload {
    public static final Type<GeoAnimationTriggerS2CPacket> TYPE =
            new Type<>(ChaosLib.id("animation_trigger"));
    public static final StreamCodec<FriendlyByteBuf, GeoAnimationTriggerS2CPacket> STREAM_CODEC =
            CustomPacketPayload.codec(GeoAnimationTriggerS2CPacket::encode, GeoAnimationTriggerS2CPacket::decode);
//#else
//$$ ) implements ChaosPacket {
    //$$ public static final ResourceLocation ID = ChaosLib.id("animation_trigger");
//#endif
    private static final int MAX_STAGES = 32;
    private static final int MAX_ANIMATION_NAME_LENGTH = 256;

//#if MC >= 1.21.1
    private void encode(FriendlyByteBuf buffer) {
//#else
    //$$ @Override
    //$$ public void encode(FriendlyByteBuf buffer) {
//#endif
        buffer.writeVarInt(this.entityId);
        buffer.writeEnum(this.blendMode);
        buffer.writeCollection(this.animation.getStages(), (target, stage) -> {
            target.writeUtf(stage.animationName(), MAX_ANIMATION_NAME_LENGTH);
            target.writeEnum(stage.playbackMode());
        });
    }

//#if MC >= 1.21.1
    private static GeoAnimationTriggerS2CPacket decode(FriendlyByteBuf buffer) {
//#else
    //$$ public static GeoAnimationTriggerS2CPacket decode(FriendlyByteBuf buffer) {
//#endif
        int entityId = buffer.readVarInt();
        AnimationPlaybackController.BlendMode blendMode = buffer.readEnum(AnimationPlaybackController.BlendMode.class);
        int stageCount = buffer.readVarInt();
        if (stageCount <= 0 || stageCount > MAX_STAGES) {
            throw new IllegalArgumentException("Invalid triggered animation stage count");
        }
        ArrayList<RawAnimation.Stage> stages = new ArrayList<>(stageCount);
        for (int stageIndex = 0; stageIndex < stageCount; stageIndex++) {
            stages.add(new RawAnimation.Stage(
                    buffer.readUtf(MAX_ANIMATION_NAME_LENGTH),
                    buffer.readEnum(RawAnimation.PlaybackMode.class)
            ));
        }
//#if MC >= 1.21.1
        RawAnimation animation = RawAnimation.fromStages(stages);
        return new GeoAnimationTriggerS2CPacket(entityId, animation, blendMode);
//#else
        //$$ return new GeoAnimationTriggerS2CPacket(entityId, RawAnimation.fromStages(stages), blendMode);
//#endif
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
