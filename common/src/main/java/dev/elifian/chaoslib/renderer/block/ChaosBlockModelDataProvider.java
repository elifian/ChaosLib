package dev.elifian.chaoslib.renderer.block;

import dev.elifian.chaoslib.model.baked.GeoStaticModelData;
import org.jetbrains.annotations.Nullable;

public interface ChaosBlockModelDataProvider {

    @Nullable
    GeoStaticModelData.State getStaticModelData();
}