#ifndef OIT_ALPHA_ONLY
    chaos_WorldPos = position;
    chaos_SkyColor = _vert_color.rgb * texture(u_LightTex, vec2(0.5 / 16.0, _vert_tex_light_coord.y)).rgb;
    chaos_Shade = _vert_color.rgb;
#endif
