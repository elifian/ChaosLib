    vec4 chaos_levels = chaos_sampleColorLight();
    if (chaos_levels.a > 0.0) {
        diffuseColor.rgb = chaos_coloredSurface(diffuseColor.rgb, chaos_levels, chaos_coloredSurfaceTint)
                * chaos_coloredLight(v_Color.rgb, chaos_AmbientColor * chaos_SkyColor, chaos_AmbientColor,
                        chaos_levels);
    } else {
        diffuseColor.rgb *= v_Color.rgb;
    }
