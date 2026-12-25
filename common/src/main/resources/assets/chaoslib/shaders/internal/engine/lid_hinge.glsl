// Vanilla chest hinge (y 9/16, z 1/16 of the block) in model space, which ChaosChestVisual centres on the block.
const vec2 CHAOS_LID_HINGE = vec2(9.0 / 16.0 - 0.5, 1.0 / 16.0 - 0.5);

// params.y and params.z: bone indices of the lid and the lock. Channels 0-1: (previous, current) lid angle in radians;
// the parts turn by its negative about x, as ChestRenderer sets xRot.
void chaosEffectVertex(inout ChaosEffectVertex v, vec4 params, float time) {
    if (v.bone != int(params.y) && v.bone != int(params.z)) return;
    float angle = -chaosChannelLerp(params, 0);
    float c = cos(angle);
    float s = sin(angle);
    vec2 arm = v.position.yz - CHAOS_LID_HINGE;
    v.position.yz = CHAOS_LID_HINGE + vec2(arm.x * c - arm.y * s, arm.x * s + arm.y * c);
    v.normal.yz = vec2(v.normal.y * c - v.normal.z * s, v.normal.y * s + v.normal.z * c);
}
