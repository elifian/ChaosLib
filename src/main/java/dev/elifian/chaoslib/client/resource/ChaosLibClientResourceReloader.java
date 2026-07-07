package dev.elifian.chaoslib.client.resource;

import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.SynchronousResourceReloader;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class ChaosLibClientResourceReloader implements SynchronousResourceReloader {
    public static final ChaosLibClientResourceReloader INSTANCE = new ChaosLibClientResourceReloader();

    private ChaosLibClientResourceReloader() {
    }

    @Override
    public void reload(ResourceManager resourceManager) {
        ChaosLibClientReloadManager.reload(resourceManager);
    }
}
