package dev.elifian.chaoslib.api.example.model;

import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.engine.render.ChaosRetainedModel;
import dev.elifian.chaoslib.util.IdentifierUtil;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** Shared immutable retained assets for {@link dev.elifian.chaoslib.api.example.entity.TridentProjectileExample}. */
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
