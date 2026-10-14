const vec3 chaos_luminanceWeights = vec3(0.2126, 0.7152, 0.0722);
const float chaos_coloredLightStrength = 1.0;
const float chaos_coloredSurfaceTint = 0.7;
const float chaos_coloredFalloff = 0.4;
const float chaos_coloredLightFlatness = 0.7;
const float chaos_volumeLightCurve = 1.25;
const float chaos_coloredLightSaturation = 1.6;
const float chaos_maxHueGain = 3.0;
const float chaos_coreLightening = 0.35;
const float chaos_edgeHueShift = 0.45;
const float chaos_surfaceDetail = 0.4;
const float chaos_minBrightness = 0.001;

vec3 chaos_lightHue(vec3 lightColor) {
    vec3 hue = lightColor / max(max(lightColor.r, max(lightColor.g, lightColor.b)), chaos_minBrightness);
    return min(hue / max(dot(hue, chaos_luminanceWeights), chaos_minBrightness), vec3(chaos_maxHueGain));
}

vec3 chaos_lightLevelBrightness(vec3 level) {
    return level / (4.0 - 3.0 * level);
}

vec3 chaos_coloredLightLevels(vec4 levels) {
    return clamp(levels.rgb / max(levels.a, chaos_minBrightness), 0.0, 1.0);
}

float chaos_coloredLightLevel(vec4 levels) {
    vec3 light = chaos_coloredLightLevels(levels);
    return max(light.r, max(light.g, light.b));
}

vec3 chaos_rotateHue(vec3 color, float angle) {
    vec3 axis = vec3(0.57735);
    float cosine = cos(angle);
    return color * cosine + cross(axis, color) * sin(angle) + axis * dot(axis, color) * (1.0 - cosine);
}

vec3 chaos_coloredLightTint(vec4 levels) {
    vec3 brightness = chaos_lightLevelBrightness(chaos_coloredLightLevels(levels));
    vec3 tint = brightness / max(max(brightness.r, max(brightness.g, brightness.b)), chaos_minBrightness);
    return pow(tint, vec3(chaos_coloredLightSaturation));
}

vec3 chaos_coloredLightHue(vec4 levels) {
    float level = chaos_coloredLightLevel(levels);
    vec3 tint = max(chaos_rotateHue(chaos_coloredLightTint(levels), chaos_edgeHueShift * (1.0 - level)), vec3(0.0));
    tint = mix(tint, vec3(1.0), chaos_coreLightening * level * level * level);
    float luminance = max(dot(tint, chaos_luminanceWeights), chaos_minBrightness);
    return min(tint / sqrt(luminance), vec3(chaos_maxHueGain));
}

vec3 chaos_coloredSurface(vec3 albedo, vec4 levels, float tint) {
    vec3 lightTint = chaos_coloredLightTint(levels);
    float saturation = 1.0 - min(lightTint.r, min(lightTint.g, lightTint.b));
    float weight = pow(chaos_coloredLightLevel(levels), chaos_coloredFalloff);
    vec3 hue = chaos_coloredLightHue(levels);
    float luminance = dot(albedo, chaos_luminanceWeights);
    vec3 recolored = mix(luminance * hue, albedo * hue, chaos_surfaceDetail);
    return mix(albedo, recolored, clamp(tint * saturation * weight * levels.a, 0.0, 1.0));
}

float chaos_coloredLightBrightness(vec4 levels) {
    return pow(chaos_coloredLightLevel(levels), chaos_volumeLightCurve);
}

vec3 chaos_coloredLight(vec3 lit, vec3 sky, vec3 shade, vec4 levels) {
    vec3 block = max(lit - sky, vec3(0.0));
    float vanillaBrightness = max(block.r, max(block.g, block.b));
    float flattened = mix(pow(vanillaBrightness, chaos_coloredLightFlatness), vanillaBrightness, vanillaBrightness);
    float volumeBrightness = chaos_coloredLightBrightness(levels) * max(shade.r, max(shade.g, shade.b));
    vec3 colored = max(volumeBrightness, flattened) * chaos_coloredLightHue(levels) * chaos_coloredLightStrength;
    return sky + mix(block, colored, clamp(levels.a, 0.0, 1.0));
}

const float chaos_faceSampleDistance = 0.501;

int chaos_colorVolumeIndex(ivec3 block, ivec3 volumeSize) {
    ivec3 sections = volumeSize >> 4;
    ivec3 ring = ((block >> 4) + sections * 262144) % sections;
    ivec3 inner = block & 15;
    return ((ring.y + sections.y * (ring.x + sections.x * ring.z)) << 12) | inner.x | (inner.z << 4) | (inner.y << 8);
}

vec4 chaos_colorVolumeAt(samplerBuffer volume, ivec3 volumeOrigin, ivec3 volumeSize, ivec3 block) {
    ivec3 local = block - volumeOrigin;
    if (any(lessThan(local, ivec3(0))) || any(greaterThanEqual(local, volumeSize))) {
        return vec4(0.0);
    }
    return texelFetch(volume, chaos_colorVolumeIndex(block, volumeSize));
}

vec3 chaos_facingViewer(vec3 normal, vec3 toViewer) {
    float normalLength = length(normal);
    if (normalLength <= 0.0) {
        return vec3(0.0);
    }
    normal /= normalLength;
    return dot(normal, toViewer) < 0.0 ? -normal : normal;
}

vec4 chaos_sampleColorVolume(samplerBuffer volume, ivec3 volumeOrigin, ivec3 volumeSize, ivec3 anchor, vec3 position,
        vec3 normal) {
    vec3 voxel = position + normal * chaos_faceSampleDistance - vec3(0.5);
    vec3 cell = floor(voxel);
    ivec3 base = anchor + ivec3(cell);
    vec3 weight = voxel - cell;
    vec4 lower = mix(chaos_colorVolumeAt(volume, volumeOrigin, volumeSize, base),
            chaos_colorVolumeAt(volume, volumeOrigin, volumeSize, base + ivec3(1, 0, 0)), weight.x);
    vec4 upper = mix(chaos_colorVolumeAt(volume, volumeOrigin, volumeSize, base + ivec3(0, 1, 0)),
            chaos_colorVolumeAt(volume, volumeOrigin, volumeSize, base + ivec3(1, 1, 0)), weight.x);
    vec4 near = mix(lower, upper, weight.y);
    lower = mix(chaos_colorVolumeAt(volume, volumeOrigin, volumeSize, base + ivec3(0, 0, 1)),
            chaos_colorVolumeAt(volume, volumeOrigin, volumeSize, base + ivec3(1, 0, 1)), weight.x);
    upper = mix(chaos_colorVolumeAt(volume, volumeOrigin, volumeSize, base + ivec3(0, 1, 1)),
            chaos_colorVolumeAt(volume, volumeOrigin, volumeSize, base + ivec3(1, 1, 1)), weight.x);
    return mix(near, mix(lower, upper, weight.y), weight.z);
}
