package dev.elifian.chaoslib.client.resource;

import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class ChaosLibClientResourceReloader implements ResourceManagerReloadListener {
    public static final ChaosLibClientResourceReloader INSTANCE = new ChaosLibClientResourceReloader();

    private ChaosLibClientResourceReloader() {
    }

    @Override
    public void onResourceManagerReload(ResourceManager resourceManager) {
        ChaosLibClientReloadManager.reload(resourceManager);
    }
}
