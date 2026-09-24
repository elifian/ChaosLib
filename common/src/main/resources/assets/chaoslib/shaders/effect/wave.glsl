void chaosEffectVertex(inout ChaosEffectVertex v, vec4 params, float time) {
    float angle = v.position.y * params.y * 6.28318530718 + time * params.z;
    v.position.x += sin(angle) * params.x;
    v.position.z += cos(angle) * params.x * 0.5;
}
