// Retained fluid box (ChaosRetainedFluidTracker). The mesh is the box at its full extent around the block centre;
// channels 0-11 hold (previous, current) min x, y, z and max x, y, z of the filled part and 12-13 the shift along y,
// in block corner coordinates before the turn. params.y and params.z are the sprite's U and V per block, params.w the
// turn: per row, base 6, the source axis times two plus one when negated.

vec3 chaosFluidTurn(vec3 value, int code) {
    vec3 turned;
    for (int row = 0; row < 3; row++) {
        int entry = code % 6;
        code /= 6;
        turned[row] = (entry & 1) == 1 ? -value[entry >> 1] : value[entry >> 1];
    }
    return turned;
}

void chaosEffectVertex(inout ChaosEffectVertex v, vec4 params, float time) {
    vec3 point = v.position + 0.5;
    vec3 low = vec3(chaosChannelLerp(params, 0), chaosChannelLerp(params, 2), chaosChannelLerp(params, 4));
    vec3 high = vec3(chaosChannelLerp(params, 6), chaosChannelLerp(params, 8), chaosChannelLerp(params, 10));
    vec3 clamped = clamp(point, low, high);
    vec3 moved = clamped - point;
    // UV gradients of FluidRenderHelper.renderTiledFace: U runs backwards on north and east faces, V runs down the
    // sides, along +z on the top face and along -z on the bottom face.
    vec3 normal = v.normal;
    if (abs(normal.y) > 0.5) {
        v.uv += vec2(moved.x * params.y, moved.z * sign(normal.y) * params.z);
    } else if (abs(normal.x) > 0.5) {
        v.uv += vec2(-moved.z * sign(normal.x) * params.y, -moved.y * params.z);
    } else {
        v.uv += vec2(moved.x * sign(normal.z) * params.y, -moved.y * params.z);
    }
    clamped.y += chaosChannelLerp(params, 12);
    int turn = int(params.w + 0.5);
    v.position = chaosFluidTurn(clamped - 0.5, turn);
    v.normal = chaosFluidTurn(normal, turn);
}
