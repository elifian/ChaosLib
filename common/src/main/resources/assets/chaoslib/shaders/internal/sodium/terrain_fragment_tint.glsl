    vec4 chaos_levels = chaos_sampleColorLight();
    if (chaos_levels.a > 0.0) {
        color.rgb = chaos_coloredSurface(color.rgb, chaos_levels, chaos_coloredSurfaceTint)
                * chaos_coloredLight(v_Color.rgb, chaos_AmbientColor * chaos_SkyColor, chaos_AmbientColor,
                        chaos_levels);
    } else {
        color.rgb *= v_Color.rgb;
    }
    color.a *= v_Color.a;
