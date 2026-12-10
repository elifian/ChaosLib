// Shader-pack counterpart of engine/channels.glsl: the same API reading the pose bank through chaos_EnginePoses.

// Level renderer ticks plus the partial tick of this and the previous frame, wrapped at ChaosEngineConfig.RENDER_TICK_WRAP.
uniform float chaos_EngineRenderTicks;
uniform float chaos_EnginePreviousRenderTicks;

// The clock effect hooks read. A variable rather than the uniform, so the hook can run once per frame time and give the
// pack a motion vector for movement made by the effect; the hook sets it before each run.
float RenderTicks;

const float CHAOS_RENDER_TICK_WRAP = 24000.0;

// Channel block of one instance: one pose bank matrix whose element 0 is the render tick of the last upload and
// elements 1..15 the values. params.x carries the matrix index.
float chaosChannel(vec4 params, int index) {
    int element = index + 1;
    return texelFetch(chaos_EnginePoses, int(params.x) * 4 + (element >> 2))[element & 3];
}

// Pose bank matrix at this index, for hooks that keep their own matrices next to their channel block.
mat4 chaosPose(int index) {
    return mat4(texelFetch(chaos_EnginePoses, index * 4), texelFetch(chaos_EnginePoses, index * 4 + 1), texelFetch(chaos_EnginePoses, index * 4 + 2), texelFetch(chaos_EnginePoses, index * 4 + 3));
}

// Time since the channel block's upload as a 0..1 blend: values move over one tick and then hold.
float chaosChannelProgress(vec4 params) {
    float age = RenderTicks - texelFetch(chaos_EnginePoses, int(params.x) * 4).x;
    if (age < 0.0) age += CHAOS_RENDER_TICK_WRAP;
    return clamp(age, 0.0, 1.0);
}

// Values uploaded as a (previous, current) pair at channels previous and previous + 1, interpolated by the time since
// the upload: the pair moves over one tick and then holds the current value.
float chaosChannelLerp(vec4 params, int previous) {
    return mix(chaosChannel(params, previous), chaosChannel(params, previous + 1), chaosChannelProgress(params));
}
