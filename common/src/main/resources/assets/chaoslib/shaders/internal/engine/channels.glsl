layout(std430, binding = CHAOS_BINDING_ENGINE_POSES) readonly buffer ChaosEnginePoseBank {
    mat4 poses[];
};

// Level renderer ticks plus the frame's partial tick, wrapped at ChaosEngineConfig.RENDER_TICK_WRAP.
uniform float RenderTicks;

const float CHAOS_RENDER_TICK_WRAP = 24000.0;

// Channel block of one instance: one pose bank matrix whose element 0 is the render tick of the last upload and
// elements 1..15 the values. params.x carries the matrix index.
float chaosChannel(vec4 params, int index) {
    int element = index + 1;
    return poses[uint(params.x)][element >> 2][element & 3];
}

// Pose bank matrix at this index, for hooks that keep their own matrices next to their channel block.
mat4 chaosPose(int index) {
    return poses[uint(index)];
}

// Time since the channel block's upload as a 0..1 blend: values move over one tick and then hold.
float chaosChannelProgress(vec4 params) {
    float age = RenderTicks - poses[uint(params.x)][0][0];
    if (age < 0.0) age += CHAOS_RENDER_TICK_WRAP;
    return clamp(age, 0.0, 1.0);
}

// Values uploaded as a (previous, current) pair at channels previous and previous + 1, interpolated by the time since
// the upload: the pair moves over one tick and then holds the current value.
float chaosChannelLerp(vec4 params, int previous) {
    return mix(chaosChannel(params, previous), chaosChannel(params, previous + 1), chaosChannelProgress(params));
}
