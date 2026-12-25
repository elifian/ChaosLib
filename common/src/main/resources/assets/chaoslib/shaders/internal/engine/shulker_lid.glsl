// Facing by Direction.get3DDataValue: down, up, north, south, west, east.
const vec3 CHAOS_SHULKER_FACING[6] = vec3[6](vec3(0.0, -1.0, 0.0), vec3(0.0, 1.0, 0.0), vec3(0.0, 0.0, -1.0), vec3(0.0, 0.0, 1.0), vec3(-1.0, 0.0, 0.0), vec3(1.0, 0.0, 0.0));
// ShulkerBoxRenderer scales the box by 0.9995 about the block centre; the lift happens inside that scale.
const float CHAOS_SHULKER_LIFT = 0.5 * 0.9995;
// 270 degrees.
const float CHAOS_SHULKER_TWIST = 4.71238898;

// params.y: lid bone, params.w: facing. Channels 0-1: (previous, current) progress. The model is baked for its facing,
// so the lid turns about the facing axis through the block centre and then rises along it; the model's y flip makes
// vanilla's yRot a turn by its negative here.
void chaosEffectVertex(inout ChaosEffectVertex v, vec4 params, float time) {
    if (v.bone != int(params.y)) return;
    float progress = chaosChannelLerp(params, 0);
    vec3 axis = CHAOS_SHULKER_FACING[int(params.w)];
    float angle = -CHAOS_SHULKER_TWIST * progress;
    float c = cos(angle);
    float s = sin(angle);
    v.position = v.position * c + cross(axis, v.position) * s + axis * dot(axis, v.position) * (1.0 - c) + axis * (CHAOS_SHULKER_LIFT * progress);
    v.normal = v.normal * c + cross(axis, v.normal) * s + axis * dot(axis, v.normal) * (1.0 - c);
}
