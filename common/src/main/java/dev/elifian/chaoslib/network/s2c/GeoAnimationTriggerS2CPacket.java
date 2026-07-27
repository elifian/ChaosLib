package dev.elifian.chaoslib.network.s2c;

import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.api.animation.AnimationPlaybackController;
import dev.elifian.chaoslib.api.animation.RawAnimation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;

public record GeoAnimationTriggerS2CPacket(
        int entityId,
        RawAnimation animation,
        AnimationPlaybackController.BlendMode blendMode
) implements CustomPacketPayload {
    public static final Type<GeoAnimationTriggerS2CPacket> TYPE =
            new Type<>(ChaosLib.id("animation_trigger"));
    public static final StreamCodec<FriendlyByteBuf, GeoAnimationTriggerS2CPacket> STREAM_CODEC =
            CustomPacketPayload.codec(GeoAnimationTriggerS2CPacket::encode, GeoAnimationTriggerS2CPacket::decode);

    private void encode(FriendlyByteBuf buffer) {
        buffer.writeVarInt(this.entityId);
        buffer.writeEnum(this.blendMode);
        buffer.writeCollection(this.animation.getStages(), (target, stage) -> {
            target.writeUtf(stage.animationName());
            target.writeEnum(stage.playbackMode());
        });
    }

    private static GeoAnimationTriggerS2CPacket decode(FriendlyByteBuf buffer) {
        int entityId = buffer.readVarInt();
        AnimationPlaybackController.BlendMode blendMode = buffer.readEnum(AnimationPlaybackController.BlendMode.class);
        ArrayList<RawAnimation.Stage> stages = buffer.readCollection(
                ArrayList::new,
                source -> new RawAnimation.Stage(source.readUtf(), source.readEnum(RawAnimation.PlaybackMode.class))
        );
        RawAnimation animation = RawAnimation.fromStages(stages);
        return new GeoAnimationTriggerS2CPacket(entityId, animation, blendMode);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
