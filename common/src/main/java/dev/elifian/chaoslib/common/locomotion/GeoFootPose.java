package dev.elifian.chaoslib.common.locomotion;

import dev.elifian.chaoslib.common.cache.object.GeoBone;
import dev.elifian.chaoslib.common.client.animation.GeoAnimationRuntime.EvaluatedBonePose;

import java.util.Map;

interface GeoFootPose {
    int CHANNELS = 9;

    GeoFootPose LIVE = new GeoFootPose() {
        @Override
        public void read(GeoBone bone, float[] channels) {
            channels[0] = bone.getPosX();
            channels[1] = bone.getPosY();
            channels[2] = bone.getPosZ();
            channels[3] = bone.getRotX();
            channels[4] = bone.getRotY();
            channels[5] = bone.getRotZ();
            channels[6] = bone.getScaleX();
            channels[7] = bone.getScaleY();
            channels[8] = bone.getScaleZ();
        }

        @Override
        public void write(GeoBone bone, float[] channels) {
            bone.setPosX(channels[0]);
            bone.setPosY(channels[1]);
            bone.setPosZ(channels[2]);
            bone.setRotX(channels[3]);
            bone.setRotY(channels[4]);
            bone.setRotZ(channels[5]);
        }
    };

    void read(GeoBone bone, float[] channels);

    void write(GeoBone bone, float[] channels);

    final class Evaluated implements GeoFootPose {
        private static final ThreadLocal<Evaluated> INSTANCE = ThreadLocal.withInitial(Evaluated::new);
        private Map<String, EvaluatedBonePose> poses = Map.of();

        static Evaluated of(Map<String, EvaluatedBonePose> poses) {
            Evaluated evaluated = INSTANCE.get();
            evaluated.poses = poses;
            return evaluated;
        }

        @Override
        public void read(GeoBone bone, float[] channels) {
            EvaluatedBonePose pose = this.poses.get(bone.getName());
            if (pose == null) {
                channels[0] = 0.0f;
                channels[1] = 0.0f;
                channels[2] = 0.0f;
                channels[3] = bone.getInitialRotX();
                channels[4] = bone.getInitialRotY();
                channels[5] = bone.getInitialRotZ();
                channels[6] = 1.0f;
                channels[7] = 1.0f;
                channels[8] = 1.0f;
                return;
            }
            channels[0] = pose.positionX();
            channels[1] = pose.positionY();
            channels[2] = pose.positionZ();
            channels[3] = pose.rotationX();
            channels[4] = pose.rotationY();
            channels[5] = pose.rotationZ();
            channels[6] = pose.scaleX();
            channels[7] = pose.scaleY();
            channels[8] = pose.scaleZ();
        }

        @Override
        public void write(GeoBone bone, float[] channels) {
            this.poses.put(bone.getName(), new EvaluatedBonePose(
                    channels[0], channels[1], channels[2],
                    channels[3], channels[4], channels[5],
                    channels[6], channels[7], channels[8]));
        }
    }
}
