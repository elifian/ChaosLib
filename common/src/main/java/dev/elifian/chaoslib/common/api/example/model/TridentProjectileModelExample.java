package dev.elifian.chaoslib.common.api.example.model;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.example.entity.TridentProjectileExample;
import dev.elifian.chaoslib.common.engine.render.ChaosRetainedModel;
import dev.elifian.chaoslib.common.util.IdentifierUtil;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** Shared immutable retained assets for {@link TridentProjectileExample}. */
public final class TridentProjectileModelExample implements ChaosRetainedModel {
    public static final TridentProjectileModelExample INSTANCE = new TridentProjectileModelExample();
    private static final ResourceLocation MODEL = ChaosLib.id("geo/example_trident.geo.json");
    private static final ResourceLocation TEXTURE = IdentifierUtil.id("minecraft", "textures/entity/trident.png");

    private TridentProjectileModelExample() {
    }

    @Override public ResourceLocation model() { return MODEL; }
    @Override public ResourceLocation texture() { return TEXTURE; }
    @Override public @Nullable ResourceLocation animation() { return null; }
    @Override public float boundingRadius() { return 2.1f; }
}
