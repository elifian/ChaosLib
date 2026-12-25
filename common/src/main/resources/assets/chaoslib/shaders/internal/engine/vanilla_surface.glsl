// A vanilla block entity as its renderer and a texture mod's look draw it, set up by the defines Java puts in front:
// CHAOS_SURFACE_GLOW lays the mask, a glowing texture of the model's layout, over the model by its alpha;
// CHAOS_SURFACE_END_GATEWAY draws TheEndPortalRenderer's end gateway in screen space, the sky from CHAOS_SURFACE_SKY and
// the portal layers from CHAOS_SURFACE_PORTAL, which the host program defines with CHAOS_SURFACE_SCREEN_SIZE and
// CHAOS_SURFACE_GAME_TIME.

#ifdef CHAOS_SURFACE_END_GATEWAY
// rendertype_end_gateway.fsh with its 16 layers, at the GameTime vanilla gives it.
const vec3 CHAOS_END_COLORS[16] = vec3[](
        vec3(0.022087, 0.098399, 0.110818), vec3(0.011892, 0.095924, 0.089485), vec3(0.027636, 0.101689, 0.100326),
        vec3(0.046564, 0.109883, 0.114838), vec3(0.064901, 0.117696, 0.097189), vec3(0.063761, 0.086895, 0.123646),
        vec3(0.084817, 0.111994, 0.166380), vec3(0.097489, 0.154120, 0.091064), vec3(0.106152, 0.131144, 0.195191),
        vec3(0.097721, 0.110188, 0.187229), vec3(0.133516, 0.138278, 0.148582), vec3(0.070006, 0.243332, 0.235792),
        vec3(0.196766, 0.142899, 0.214696), vec3(0.047281, 0.315338, 0.321970), vec3(0.204675, 0.390010, 0.302066),
        vec3(0.080955, 0.314821, 0.661491));
// Vanilla's literals, column by column, with the vector on the left of the product: the offsets sit in each column's
// last row and scale with w.
const mat4 CHAOS_END_SCALE_TRANSLATE = mat4(0.5, 0.0, 0.0, 0.25, 0.0, 0.5, 0.0, 0.25, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0);

mat4 chaosEndLayer(float layer, float gameTime) {
    mat4 translate = mat4(1.0, 0.0, 0.0, 17.0 / layer, 0.0, 1.0, 0.0, (2.0 + layer / 1.5) * (gameTime * 1.5), 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0);
    float angle = radians((layer * layer * 4321.0 + layer * 9.0) * 2.0);
    mat2 rotate = mat2(cos(angle), -sin(angle), sin(angle), cos(angle));
    mat2 scale = mat2((4.5 - layer / 4.0) * 2.0);
    return mat4(scale * rotate) * translate * CHAOS_END_SCALE_TRANSLATE;
}

// textureProj, repeating: vanilla's portal textures repeat, the engine's samplers of Minecraft textures may clamp.
vec3 chaosEndSample(sampler2D image, vec4 projected) {
    return texture(image, fract(projected.xy / projected.w)).rgb;
}

vec3 chaosEndGateway() {
    // projection_from_position divided by w: the screen position.
    vec4 screen = vec4(gl_FragCoord.xy / CHAOS_SURFACE_SCREEN_SIZE, 0.0, 1.0);
    vec3 color = chaosEndSample(CHAOS_SURFACE_SKY, screen) * CHAOS_END_COLORS[0];
    for (int i = 0; i < 16; i++) {
        color += chaosEndSample(CHAOS_SURFACE_PORTAL, screen * chaosEndLayer(float(i + 1), CHAOS_SURFACE_GAME_TIME)) * CHAOS_END_COLORS[i];
    }
    return color;
}
#endif

void chaosEffectFragment(inout ChaosEffectFragment f, vec4 params, float time) {
#ifdef CHAOS_SURFACE_END_GATEWAY
    f.color = vec4(chaosEndGateway(), 1.0);
    f.emissive = 1.0;
#endif
#ifdef CHAOS_SURFACE_GLOW
    f.color = vec4(mix(f.color.rgb, f.mask.rgb, f.mask.a), max(f.color.a, f.mask.a));
    f.emissive = f.mask.a;
#endif
}
