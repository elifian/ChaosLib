uniform samplerBuffer chaos_EffectInstances;
uniform int chaos_EffectInstanceCount;
uniform float chaos_EffectTime;
uniform int chaos_EffectBone;

struct ChaosEffectInstance {
    mat4 model;
    mat3 normal;
    vec4 params;
    int bone;
};

ChaosEffectInstance chaos_effectInstance(int chaos_vertexId) {
    int chaos_lo = 0;
    int chaos_hi = chaos_EffectInstanceCount - 1;
    while (chaos_lo < chaos_hi) {
        int chaos_mid = (chaos_lo + chaos_hi + 1) / 2;
        if (int(texelFetch(chaos_EffectInstances, chaos_mid).x) <= chaos_vertexId) {
            chaos_lo = chaos_mid;
        } else {
            chaos_hi = chaos_mid - 1;
        }
    }
    int chaos_record = chaos_EffectInstanceCount + chaos_lo * 8;
    return ChaosEffectInstance(
            mat4(texelFetch(chaos_EffectInstances, chaos_record),
                    texelFetch(chaos_EffectInstances, chaos_record + 1),
                    texelFetch(chaos_EffectInstances, chaos_record + 2),
                    texelFetch(chaos_EffectInstances, chaos_record + 3)),
            mat3(texelFetch(chaos_EffectInstances, chaos_record + 4).xyz,
                    texelFetch(chaos_EffectInstances, chaos_record + 5).xyz,
                    texelFetch(chaos_EffectInstances, chaos_record + 6).xyz),
            texelFetch(chaos_EffectInstances, chaos_record + 7),
            int(texelFetch(chaos_EffectInstances, chaos_record + 4).w));
}
