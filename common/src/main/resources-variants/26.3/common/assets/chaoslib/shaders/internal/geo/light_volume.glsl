uniform int UseWorldLightVolume;
uniform ivec3 LightVolumeBlockOrigin;
uniform ivec3 LightVolumeSize;
uniform isamplerBuffer BlockLightVolumeSampler;
uniform isamplerBuffer SkyLightVolumeSampler;

int packWorldLight(int blockLight, int skyLight) {
    return ((blockLight & 15) << 4) | ((skyLight & 15) << 20);
}

const float LIGHT_SAMPLE_EPSILON = 1.0 / 64.0;
const float BLOCK_LIGHT_GRADIENT_STEP = 1.0;
const float BLOCK_LIGHT_GRADIENT_EPSILON = 1.0 / 4096.0;

int chaosLightVolumeIndex(ivec3 world, ivec3 size) {
    ivec3 sections = size >> 4;
    ivec3 ring = ((world >> 4) + sections * 262144) % sections;
    ivec3 inner = world & 15;
    return ((ring.y + sections.y * (ring.x + sections.x * ring.z)) << 12) | inner.x | (inner.z << 4) | (inner.y << 8);
}

bool readWorldLightCell(ivec3 blockPos, out vec2 lightLevels) {
    ivec3 local = blockPos - LightVolumeBlockOrigin;
    if (any(lessThan(local, ivec3(0))) || any(greaterThanEqual(local, LightVolumeSize))) {
        lightLevels = vec2(-1.0);
        return false;
    }

    int index = chaosLightVolumeIndex(blockPos, LightVolumeSize);
    int blockLight = texelFetch(BlockLightVolumeSampler, index).r;
    int skyLight = texelFetch(SkyLightVolumeSampler, index).r;
    if (blockLight < 0 || blockLight > 15 || skyLight < 0 || skyLight > 15) {
        lightLevels = vec2(-1.0);
        return false;
    }

    lightLevels = vec2(float(blockLight), float(skyLight));
    return true;
}

int packWorldLight(vec2 lightLevels) {
    int blockLight = int(round(clamp(lightLevels.x, 0.0, 15.0)));
    int skyLight = int(round(clamp(lightLevels.y, 0.0, 15.0)));
    return packWorldLight(blockLight, skyLight);
}

bool sampleWorldLightLevels(vec3 samplePos, out vec2 lightLevels) {
    ivec3 basePos = ivec3(floor(samplePos));
    vec3 frac = fract(samplePos);

    vec2 light000;
    vec2 light100;
    vec2 light010;
    vec2 light110;
    vec2 light001;
    vec2 light101;
    vec2 light011;
    vec2 light111;

    if (!readWorldLightCell(basePos, light000)
            || !readWorldLightCell(basePos + ivec3(1, 0, 0), light100)
            || !readWorldLightCell(basePos + ivec3(0, 1, 0), light010)
            || !readWorldLightCell(basePos + ivec3(1, 1, 0), light110)
            || !readWorldLightCell(basePos + ivec3(0, 0, 1), light001)
            || !readWorldLightCell(basePos + ivec3(1, 0, 1), light101)
            || !readWorldLightCell(basePos + ivec3(0, 1, 1), light011)
            || !readWorldLightCell(basePos + ivec3(1, 1, 1), light111)) {
        lightLevels = vec2(-1.0);
        return false;
    }

    vec2 lightX00 = mix(light000, light100, frac.x);
    vec2 lightX10 = mix(light010, light110, frac.x);
    vec2 lightX01 = mix(light001, light101, frac.x);
    vec2 lightX11 = mix(light011, light111, frac.x);
    vec2 lightY0 = mix(lightX00, lightX10, frac.y);
    vec2 lightY1 = mix(lightX01, lightX11, frac.y);
    lightLevels = mix(lightY0, lightY1, frac.z);
    return true;
}

int sampleWorldLight(vec3 worldPos, vec3 worldNormal, int fallbackPackedLight) {
    if (UseWorldLightVolume == 0) {
        return fallbackPackedLight;
    }

    ivec2 fallbackUv = ivec2(fallbackPackedLight & 0xFFFF, (fallbackPackedLight >> 16) & 0xFFFF);
    if (fallbackUv.x >= 240 && fallbackUv.y >= 240) {
        return fallbackPackedLight;
    }

    vec2 lightLevels;
    if (!sampleWorldLightLevels(worldPos + normalize(worldNormal) * LIGHT_SAMPLE_EPSILON, lightLevels)) {
        return fallbackPackedLight;
    }

    return packWorldLight(lightLevels);
}

vec4 sampleBlockLightShading(vec3 worldPos, vec3 worldNormal, int packedLight) {
    float blockLightStrength = clamp(float((packedLight >> 4) & 15) / 15.0, 0.0, 1.0);
    if (UseWorldLightVolume == 0) {
        return vec4(0.0, 0.0, 0.0, blockLightStrength);
    }

    vec3 samplePos = worldPos + normalize(worldNormal) * LIGHT_SAMPLE_EPSILON;
    vec2 lightNegativeX;
    vec2 lightPositiveX;
    vec2 lightNegativeY;
    vec2 lightPositiveY;
    vec2 lightNegativeZ;
    vec2 lightPositiveZ;

    if (!sampleWorldLightLevels(samplePos - vec3(BLOCK_LIGHT_GRADIENT_STEP, 0.0, 0.0), lightNegativeX)
            || !sampleWorldLightLevels(samplePos + vec3(BLOCK_LIGHT_GRADIENT_STEP, 0.0, 0.0), lightPositiveX)
            || !sampleWorldLightLevels(samplePos - vec3(0.0, BLOCK_LIGHT_GRADIENT_STEP, 0.0), lightNegativeY)
            || !sampleWorldLightLevels(samplePos + vec3(0.0, BLOCK_LIGHT_GRADIENT_STEP, 0.0), lightPositiveY)
            || !sampleWorldLightLevels(samplePos - vec3(0.0, 0.0, BLOCK_LIGHT_GRADIENT_STEP), lightNegativeZ)
            || !sampleWorldLightLevels(samplePos + vec3(0.0, 0.0, BLOCK_LIGHT_GRADIENT_STEP), lightPositiveZ)) {
        return vec4(0.0, 0.0, 0.0, blockLightStrength);
    }

    vec3 gradient = vec3(
        lightPositiveX.x - lightNegativeX.x,
        lightPositiveY.x - lightNegativeY.x,
        lightPositiveZ.x - lightNegativeZ.x
    );
    float gradientLength = length(gradient);
    if (gradientLength < BLOCK_LIGHT_GRADIENT_EPSILON) {
        return vec4(0.0, 0.0, 0.0, blockLightStrength);
    }

    return vec4(gradient / gradientLength, blockLightStrength);
}
