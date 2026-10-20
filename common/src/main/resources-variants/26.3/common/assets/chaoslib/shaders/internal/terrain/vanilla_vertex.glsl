    #ifndef OIT_ALPHA_ONLY
    chaos_WorldPos = pos;
    chaos_SkyColor = Color.rgb * sample_lightmap(Sampler2, ivec2(0, UV2.y)).rgb;
    chaos_Shade = Color.rgb;
    #endif
