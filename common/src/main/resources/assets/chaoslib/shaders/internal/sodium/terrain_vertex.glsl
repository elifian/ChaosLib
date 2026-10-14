    chaos_WorldPos = position;
    chaos_SkyColor = texture(u_LightTex, vec2(0.5 / 16.0, _vert_tex_light_coord.y)).rgb;
    chaos_AmbientColor = _vert_color.rgb;
