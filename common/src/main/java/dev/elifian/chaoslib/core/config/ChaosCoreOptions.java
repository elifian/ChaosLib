package dev.elifian.chaoslib.core.config;

import dev.elifian.chaoslib.common.platform.ClientOnly;

@ClientOnly
public final class ChaosCoreOptions {
    public static final ChaosGraphicsApi DEFAULT_GRAPHICS_API = ChaosGraphicsApi.VULKAN;

    @ChaosConfigComment("API for ChaosLib compute work: opengl or vulkan. Vulkan shares memory with OpenGL and falls " +
            "back to it. Switches without a restart.")
    public ChaosGraphicsApi graphicsApi = DEFAULT_GRAPHICS_API;
//#if MC >= 1.21.1

    @ChaosConfigComment("Interface tweaks.")
    public ChaosAdditionalOptions additional = new ChaosAdditionalOptions();
//#endif
}
