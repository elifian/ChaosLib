// Bell body pivot (8, 12, 8) px of the block in model space, which ChaosBellVisual centres on the block.
const vec3 CHAOS_BELL_PIVOT = vec3(0.0, 12.0 / 16.0 - 0.5, 0.0);

// Channels 0-1: (previous, current) ticks since the hit; 2-3: signs of the swing about x and z, zero at rest.
// BellRenderer's swing angle, applied to the whole model about the body pivot.
void chaosEffectVertex(inout ChaosEffectVertex v, vec4 params, float time) {
    float ticks = chaosChannelLerp(params, 0);
    float swing = sin(ticks / 3.14159265) / (4.0 + ticks / 3.0);
    float x = swing * chaosChannel(params, 2);
    float z = swing * chaosChannel(params, 3);
    vec3 arm = v.position - CHAOS_BELL_PIVOT;
    float cx = cos(x);
    float sx = sin(x);
    float cz = cos(z);
    float sz = sin(z);
    // ModelPart turns x first, then z; one of the two is zero.
    arm.yz = vec2(arm.y * cx - arm.z * sx, arm.y * sx + arm.z * cx);
    arm.xy = vec2(arm.x * cz - arm.y * sz, arm.x * sz + arm.y * cz);
    v.position = CHAOS_BELL_PIVOT + arm;
    v.normal.yz = vec2(v.normal.y * cx - v.normal.z * sx, v.normal.y * sx + v.normal.z * cx);
    v.normal.xy = vec2(v.normal.x * cz - v.normal.y * sz, v.normal.x * sz + v.normal.y * cz);
}
