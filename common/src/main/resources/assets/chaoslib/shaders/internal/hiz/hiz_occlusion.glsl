uniform int HiZEnabled;
uniform int HiZLevels;
uniform vec2 HiZScale;
uniform mat4 HiZViewProj;
uniform sampler2D HiZSampler;

bool chaosHiZOccluded(vec3 centre, float radius) {
    if (HiZEnabled == 0 || dot(centre, centre) <= 4.0 * radius * radius) {
        return false;
    }
    vec2 low = vec2(1.0);
    vec2 high = vec2(-1.0);
    float nearest = 1.0;
    for (int corner = 0; corner < 8; corner++) {
        vec3 offset = vec3((corner & 1) != 0 ? radius : -radius,
                           (corner & 2) != 0 ? radius : -radius,
                           (corner & 4) != 0 ? radius : -radius);
        vec4 clip = HiZViewProj * vec4(centre + offset, 1.0);
        if (clip.w <= 0.05) {
            return false;
        }
        vec3 ndc = clip.xyz / clip.w;
        low = min(low, ndc.xy);
        high = max(high, ndc.xy);
        nearest = min(nearest, ndc.z * 0.5 + 0.5);
    }
    if (nearest <= 0.0) {
        return false;
    }
    low = clamp(low * 0.5 + 0.5, 0.0, 1.0) * HiZScale - 1.0;
    high = clamp(high * 0.5 + 0.5, 0.0, 1.0) * HiZScale + 1.0;
    vec2 extent = high - low;
    int level = clamp(int(ceil(log2(max(max(extent.x, extent.y), 1.0)))), 0, HiZLevels - 1);
    ivec2 first;
    ivec2 last;
    for (;;) {
        ivec2 size = textureSize(HiZSampler, level);
        float scale = 1.0 / float(1 << level);
        first = clamp(ivec2(floor(low * scale)), ivec2(0), size - 1);
        last = clamp(ivec2(floor(high * scale)), ivec2(0), size - 1);
        if (all(lessThanEqual(last - first, ivec2(1)))) {
            break;
        }
        level++;
        if (level >= HiZLevels) {
            return false;
        }
    }
    float farthest = 0.0;
    for (int y = first.y; y <= last.y; y++) {
        for (int x = first.x; x <= last.x; x++) {
            farthest = max(farthest, texelFetch(HiZSampler, ivec2(x, y), level).r);
        }
    }
    return nearest > farthest;
}
