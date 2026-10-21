#version 410 core

uniform sampler2D Sampler0;

layout(location = 0) out vec4 fragColor;

const int RADIUS = 5;
const float SPREAD = 1.8;

void main() {
    ivec2 origin = ivec2(gl_FragCoord.xy);
    ivec2 last = textureSize(Sampler0, 0) - 1;
    vec3 sum = vec3(0.0);
    float total = 0.0;
    float sigma = float(RADIUS) * 0.6;
    for (int x = -RADIUS; x <= RADIUS; x++) {
        for (int y = -RADIUS; y <= RADIUS; y++) {
            float weight = exp(-float(x * x + y * y) / (2.0 * sigma * sigma));
            ivec2 texel = clamp(origin + ivec2(round(vec2(x, y) * SPREAD)), ivec2(0), last);
            sum += texelFetch(Sampler0, texel, 0).rgb * weight;
            total += weight;
        }
    }
    vec3 blurred = sum / total;

    float luma = dot(blurred, vec3(0.299, 0.587, 0.114));
    vec3 frosted = mix(blurred, vec3(luma), 0.35);
    frosted = frosted * 0.82 + vec3(0.04, 0.05, 0.08);

    fragColor = vec4(frosted, 1.0);
}
