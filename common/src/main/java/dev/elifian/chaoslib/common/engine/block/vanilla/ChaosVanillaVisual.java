package dev.elifian.chaoslib.common.engine.block.vanilla;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.block.ChaosBlockEntityVisual;
import dev.elifian.chaoslib.common.api.block.ChaosEntityModelGeometry;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffects;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.compat.emf.EmfCompat;
import dev.elifian.chaoslib.common.compat.etf.EtfCompat;
import dev.elifian.chaoslib.common.engine.block.ChaosBlockEntityVisuals;
import dev.elifian.chaoslib.common.engine.block.ChaosPosedDraw;
import dev.elifian.chaoslib.common.engine.block.ChaosPosedVisual;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTakeover.ModelSource;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTextures.Layer;
import dev.elifian.chaoslib.common.engine.block.vanilla.ChaosVanillaTextures.Look;
import dev.elifian.chaoslib.common.engine.render.ChaosVanillaLooks;
import dev.elifian.chaoslib.common.mixin.render.block.EntityModelSetAccessor;
import dev.elifian.chaoslib.common.mixin.render.block.ModelPartAccessor;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.util.IdentifierUtil;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * What the visuals of vanilla block entity models share: one baked model per variant key, dropped on resource reload,
 * and the takeover check of built-in visuals. A built-in visual draws a block entity only while the type keeps vanilla's
 * exact renderer class and its layers bake vanilla's parts or a model Entity Model Features replaced with one fixed shape
 * ({@link ModelSource}), so a mod that changed either in another way keeps drawing it.
 * A texture mod ({@link ChaosVanillaTextures}) may give a block entity a texture file of its own with a glow layer, an
 * enchanted layer, a render type and a light of its own; the look becomes part of the variant key. Geometry is in draw
 * space: around the block centre, before the instance yaw. Render thread, except {@link #accepts}.
 *
 * @param <K> variant key: everything the baked geometry depends on, such as the sprite and the facing
 */
@ClientOnly
abstract class ChaosVanillaVisual<B extends BlockEntity, K> implements ChaosPosedVisual<B> {
    private static final List<ChaosVanillaVisual<?, ?>> VISUALS = new ArrayList<>();
    private static final String SURFACE = ChaosShaderEffect.glsl(ChaosLib.id("shaders/internal/engine/vanilla_surface.glsl"));
    // The look each block entity is drawn with while a texture mod gives looks: asking the mod mounts its render state,
    // which posed draws would otherwise pay every frame.
    private static final Map<BlockEntity, Watched> LOOKS = new IdentityHashMap<>();

    private final Map<K, Model> models = new HashMap<>();
    private final Map<PosedKey<K>, ChaosVanillaRig<B, K>> rigs = new HashMap<>();
    private final Map<ModelLayerLocation, ModelPart> posedRoots = new HashMap<>();
    // Built-in visuals only: the renderer class vanilla registers for the type; null takes every block entity.
    private final @Nullable Class<?> vanillaRenderer;
    // Null until accepts asks after a reload; read from any thread, as accepts is.
    private volatile @Nullable ModelSource modelSource;
    // The vanilla renderer instance accepts last met, whose parts posed bakes read; the reload replaces renderers.
    private volatile @Nullable Object renderer;

    /**
     * Baked variant with the indices of up to two bones its effect moves, -1 when unused.
     *
     * @param texture the atlas the UVs point into, or the texture file they span
     * @param look what a texture mod draws over or in place of the texture, null for the renderer's own look
     * @param solid whether the renderer draws the model with entitySolid, which keeps transparent texels
     */
    record Model(BakedGeoModel geometry, ResourceLocation id, ResourceLocation texture, @Nullable Look look, boolean solid, int firstBone, int secondBone) {
        Draw draw(@Nullable ChaosShaderEffect effect, float boundingRadius, float effectW, float yawDegrees) {
            ResourceLocation texture = this.look != null && this.look.layer() == Layer.END_GATEWAY ? ChaosVanillaLooks.END_SKY : this.texture;
            return new Draw(this.geometry, this.id, texture, surface(effect, this.look, this.solid), boundingRadius, this.firstBone, this.secondBone, effectW, yawDegrees);
        }
    }

    /**
     * What a posed bake reads for a variant key: the parts the renderer renders, in its order, their transform after the
     * renderer's move to the block centre, and the texture the parts without one of their own draw with: the texture
     * file, the sprite when the renderer draws from an atlas, and the look.
     *
     * @param doubleSided whether the renderer draws the parts without culling
     */
    record Rendered(List<ModelPart> parts, Matrix4f modelToDraw, ResourceLocation texture, @Nullable Material sprite, @Nullable Look look, boolean doubleSided) {
        Rendered(List<ModelPart> parts, Matrix4f modelToDraw, Material sprite, @Nullable Look look, boolean doubleSided) {
            this(parts, modelToDraw, textureFile(sprite), sprite, look, doubleSided);
        }
    }

    /** @param ownLooks what the texture mod draws the textures of Entity Model Features' parts with for these block entities */
    private record PosedKey<K>(K key, int variant, Map<ResourceLocation, @Nullable Look> ownLooks) {
    }

    /** @param changes whether the texture has rules, so the look is asked again on the texture mod's update ticks */
    private record Watched(ChaosVanillaTextures textures, ResourceLocation texture, @Nullable Look look, boolean changes) {
    }

    ChaosVanillaVisual(@Nullable Class<?> vanillaRenderer) {
        this.vanillaRenderer = vanillaRenderer;
        VISUALS.add(this);
    }

    /** Drops every baked model after a resource reload moved the atlas sprites; the reload admits the block entities again. */
    static void clearModels() {
        for (ChaosVanillaVisual<?, ?> visual : VISUALS) {
            visual.models.clear();
            visual.rigs.clear();
            visual.posedRoots.clear();
            visual.modelSource = null;
            visual.renderer = null;
        }
        LOOKS.clear();
        EtfCompat.textures().clear();
    }

    /** Lets go of the block entities of the level the player left. */
    static void forgetLevel() {
        LOOKS.clear();
        EtfCompat.textures().clear();
    }

    /**
     * Asks the watched block entities for their look again on the game ticks the texture mod would, and redraws those
     * whose look changed; once per tick.
     */
    static void watchLooks() {
        Iterator<Map.Entry<BlockEntity, Watched>> entries = LOOKS.entrySet().iterator();
        while (entries.hasNext()) {
            Map.Entry<BlockEntity, Watched> entry = entries.next();
            BlockEntity blockEntity = entry.getKey();
            Watched watched = entry.getValue();
            if (ChaosBlockEntityVisuals.liveResidual(blockEntity) == null) {
                entries.remove();
                continue;
            }
            if (!watched.changes() || !watched.textures().due(blockEntity)) continue;
            // ETF forgets the variant it picked at the first ask and picks again at the second.
            watched.textures().look(blockEntity, watched.texture());
            Look look = watched.textures().look(blockEntity, watched.texture());
            if (Objects.equals(look, watched.look())) continue;
            entry.setValue(new Watched(watched.textures(), watched.texture(), look, true));
            ChaosBlockEntityVisual.redraw(blockEntity);
        }
    }

    @Override
    public final boolean accepts(B blockEntity) {
        if (this.vanillaRenderer != null && !this.takesVanillaOver(blockEntity)) return false;
        return this.acceptsState(blockEntity);
    }

    private boolean takesVanillaOver(B blockEntity) {
        if (EtfCompat.unsupported()) return false;
        // Section meshing asks from builder threads, and finding the source may bake a layer through Entity Model
        // Features' hook, which only the render thread may run. Until then the section list keeps the block entity; the
        // engine's refresh on the render thread admits it, and the renderer skips it from that frame on.
        if (this.modelSource == null && !RenderSystem.isOnRenderThread()) return false;
        Object renderer = Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(blockEntity);
        if (!ChaosVanillaTakeover.isVanillaRenderer(renderer, this.vanillaRenderer)) return false;
        this.renderer = renderer;
        ModelSource source = this.modelSource();
        return source == ModelSource.LAYER || source == ModelSource.EMF;
    }

    final ModelSource modelSource() {
        ModelSource checked = this.modelSource;
        if (checked == null) {
            // Visuals of other mods' types bake vanilla's layers; only a vanilla renderer has the parts a posed bake reads.
            checked = this.vanillaRenderer == null ? ModelSource.LAYER : this.bakesFrom();
            this.modelSource = checked;
        }
        return checked == ModelSource.EMF && EmfCompat.failed() ? ModelSource.EMF_VERSION : checked;
    }

    /** The vanilla renderer of an accepted or judged block entity, whose parts a posed bake and {@link #bakesFrom} read. */
    final Object renderer() {
        return this.renderer;
    }

    /** Why the type stays with another renderer, judged on a block entity of the type; null when the visual takes it over. */
    @Nullable ChaosVanillaVisuals.Holdout holdout(BlockEntity sample) {
        if (this.vanillaRenderer == null) return null;
        Object renderer = Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(sample);
        if (!ChaosVanillaTakeover.isVanillaRenderer(renderer, this.vanillaRenderer)) return ChaosVanillaVisuals.Holdout.RENDERER;
        this.renderer = renderer;
        if (EtfCompat.unsupported()) return ChaosVanillaVisuals.Holdout.TEXTURE_MOD;
        return switch (this.modelSource()) {
            case LAYER, EMF -> null;
            case EMF_VERSION -> ChaosVanillaVisuals.Holdout.EMF_VERSION;
            case FOREIGN_MODEL -> ChaosVanillaVisuals.Holdout.MODEL;
        };
    }

    /** Where the layers this visual bakes leave its models, see {@link ModelSource#of}; asked once per reload, after {@link #renderer} is set. */
    abstract ModelSource bakesFrom();

    /** Whether the vanilla renderer draws the model with entitySolid, which keeps the colour of transparent texels. */
    boolean solid() {
        return false;
    }

    // ETF's block entity dispatcher mixin hands the renderer its own light for some types.
    @Override
    public int light(B blockEntity, int packedLight) {
        return EtfCompat.textures().light(blockEntity, packedLight);
    }

    /** Per block entity refusal of what the visual cannot draw; vanilla then draws it. */
    boolean acceptsState(B blockEntity) {
        return true;
    }

    /** The texture file the renderer draws the block entity with, textures/....png; any thread, as accepts asks it. */
    abstract ResourceLocation texture(B blockEntity);

    /** What a texture mod draws the block entity with in place of its renderer's texture, null for that texture. */
    final @Nullable Look look(B blockEntity, ResourceLocation texture) {
        ChaosVanillaTextures textures = EtfCompat.textures();
        if (textures == ChaosVanillaTextures.VANILLA) return null;
        Watched known = LOOKS.get(blockEntity);
        if (known != null && known.textures() == textures && known.texture().equals(texture)) return known.look();
        Look look = textures.look(blockEntity, texture);
        LOOKS.put(blockEntity, new Watched(textures, texture, look, textures.changes(texture)));
        return look;
    }

    /** The texture file of a sprite, as texture mods name it. */
    static ResourceLocation textureFile(Material material) {
        ResourceLocation sprite = material.texture();
        return IdentifierUtil.id(sprite.getNamespace(), "textures/" + sprite.getPath() + ".png");
    }

    abstract Model bake(K key);

    final Model model(K key) {
        return this.models.computeIfAbsent(key, this::bakeSurface);
    }

    private Model bakeSurface(K key) {
        Model baked = this.bake(key);
        return this.solid() ? new Model(baked.geometry(), baked.id(), baked.texture(), baked.look(), true, baked.firstBone(), baked.secondBone()) : baked;
    }

    @Override
    public @Nullable ChaosPosedDraw<B> posedDraw(B blockEntity) {
        return null;
    }

    /**
     * The posed form of a block entity whose model Entity Model Features replaced, null for one of a vanilla model: one
     * draw per texture, baked once per key and model variant, posed by {@link ChaosVanillaRig}.
     *
     * @param boundingRadius radius of the vanilla model; a bigger replacement widens it
     */
    final @Nullable ChaosPosedDraw<B> posed(B blockEntity, K key, float yawDegrees, float boundingRadius) {
        if (this.modelSource() != ModelSource.EMF) return null;
        Rendered rendered = this.rendered(key);
        ModelPart first = rendered.parts().get(0);
        if (!EmfCompat.posed(first)) return null;
        int variant = EmfCompat.variant(blockEntity, first);
        PosedKey<K> posedKey = new PosedKey<>(key, variant, ownLooks(blockEntity, rendered.parts()));
        ChaosVanillaRig<B, K> rig = this.rigs.computeIfAbsent(posedKey, absent -> new ChaosVanillaRig<>(this, rendered, variant, boundingRadius, blockEntity, absent.ownLooks()));
        return new ChaosPosedDraw<>(rig.layers, rig.boundingRadius, yawDegrees, rig);
    }

    // Entity Texture Features picks the file of a part's own texture per block entity, as it does the renderer's.
    private static Map<ResourceLocation, @Nullable Look> ownLooks(BlockEntity blockEntity, List<ModelPart> parts) {
        ChaosVanillaTextures textures = EtfCompat.textures();
        if (textures == ChaosVanillaTextures.VANILLA) return Map.of();
        Map<ResourceLocation, @Nullable Look> looks = new HashMap<>();
        for (ModelPart part : parts) addOwnLooks(textures, blockEntity, part, looks);
        return looks;
    }

    private static void addOwnLooks(ChaosVanillaTextures textures, BlockEntity blockEntity, ModelPart part, Map<ResourceLocation, @Nullable Look> looks) {
        ResourceLocation texture = EmfCompat.texture(part);
        if (texture != null && !looks.containsKey(texture)) looks.put(texture, textures.look(blockEntity, texture));
        for (ModelPart child : ((ModelPartAccessor) (Object) part).chaoslib$children().values()) addOwnLooks(textures, blockEntity, child, looks);
    }

    /** The parts the renderer renders for a key; visuals that call {@link #posed} override it. */
    Rendered rendered(K key) {
        throw new UnsupportedOperationException(this.getClass().getSimpleName() + " draws no posed models");
    }

    /** Sets what the vanilla renderer sets on its parts before it renders them, such as the lid angle; parts in render order. */
    void setInputs(B blockEntity, List<ModelPart> parts, float partialTick) {
    }

    /**
     * One layer per texture of flattened parts, each with every bone and the cubes of the parts drawing with it: the
     * look's or the material's for parts without a texture of their own (null), the file for the others.
     */
    final List<ChaosPosedDraw.Layer> posedLayers(List<ModelPart> parts, List<@Nullable ResourceLocation> textures, Rendered rendered, Map<ResourceLocation, @Nullable Look> ownLooks) {
        List<ChaosPosedDraw.Layer> layers = new ArrayList<>();
        for (ResourceLocation texture : new LinkedHashSet<>(textures)) {
            BitSet drawn = new BitSet(parts.size());
            for (int i = 0; i < parts.size(); i++) {
                if (Objects.equals(textures.get(i), texture)) drawn.set(i);
            }
            Look look = rendered.look();
            boolean doubleSided = rendered.doubleSided() || look != null && !culls(look);
            // ETF's renderers draw the texture file, whose transparent texels keep the colour an entitySolid draw shows.
            Material sprite = EtfCompat.textures() == ChaosVanillaTextures.VANILLA ? rendered.sprite() : null;
            // EMF draws a part's own texture with the block entity layer factory, entitySolid: culled, transparent texels opaque,
            // and Entity Texture Features adds that texture's glow and enchantment.
            if (texture != null) layers.add(ownTextureLayer(ChaosEntityModelGeometry.bakeParts(parts, drawn, false), texture, ownLooks.get(texture)));
            else if (look != null) layers.add(new ChaosPosedDraw.Layer(ChaosEntityModelGeometry.bakeParts(parts, drawn, doubleSided), rendered.texture(), look.layer() == Layer.END_GATEWAY ? ChaosVanillaLooks.END_SKY : look.texture(), surface(null, look, this.solid())));
            else if (sprite != null) layers.add(new ChaosPosedDraw.Layer(ChaosEntityModelGeometry.bakeParts(parts, drawn, sprite, doubleSided), rendered.texture(), sprite.atlasLocation(), surface(null, null, this.solid())));
            else layers.add(new ChaosPosedDraw.Layer(ChaosEntityModelGeometry.bakeParts(parts, drawn, doubleSided), rendered.texture(), rendered.texture(), surface(null, null, this.solid())));
        }
        return List.copyOf(layers);
    }

    private static ChaosPosedDraw.Layer ownTextureLayer(BakedGeoModel geometry, ResourceLocation texture, @Nullable Look look) {
        Look solid = look == null ? null : new Look(look.texture(), look.glow(), look.brightGlow(), look.enchant(), Layer.VANILLA);
        return new ChaosPosedDraw.Layer(geometry, texture, solid == null ? texture : solid.texture(), surface(null, solid, true));
    }

    @Override
    public boolean moving(B blockEntity) {
        return false;
    }

    @Override
    public Residual residual(B blockEntity) {
        return Residual.NONE;
    }

    /** The layer as the model set bakes it, through every mod that hooks the bake, such as Entity Model Features. */
    static ModelPart bakeLayer(ModelLayerLocation layer) {
        return Minecraft.getInstance().getEntityModels().bakeLayer(layer);
    }

    /**
     * The layer's own definition baked past the model set's hooks: Entity Model Features names a block entity model by
     * the renderer that bakes the layer, so a bake without one would get another block's model.
     */
    static ModelPart vanillaLayer(ModelLayerLocation layer) {
        return ((EntityModelSetAccessor) Minecraft.getInstance().getEntityModels()).chaoslib$roots().get(layer).bakeRoot();
    }

    /** The source of the model a renderer part belongs to, read from the part the renderer holds. */
    static ModelSource partSource(ModelPart part) {
        return ModelSource.of(EmfCompat.posed(part) ? EmfCompat.root(part) : part, List.of());
    }

    /**
     * A root of the layer baked once per reload for posed draws, on versions whose renderers keep their parts in models
     * ChaosLib does not reach; Entity Model Features replaces every bake of a layer, so it animates this root as it does
     * the renderer's.
     */
    final ModelPart posedRoot(ModelLayerLocation layer) {
        return this.posedRoots.computeIfAbsent(layer, ChaosVanillaVisual::bakeLayer);
    }

    static ModelSource layerSource(ModelLayerLocation layer, List<String> parts) {
        return ModelSource.of(bakeLayer(layer), parts);
    }

    /** A root holding only the named children, for renderers that draw part of a shared layer. */
    static ModelPart children(ModelPart root, List<String> names) {
        Map<String, ModelPart> children = new LinkedHashMap<>();
        for (String name : names) children.put(name, root.getChild(name));
        return new ModelPart(List.of(), children);
    }

    /**
     * Bakes the tree under modelToDraw, the renderer's transform after its move to the block centre, into the material's
     * atlas sprite, or over the whole texture file of a look.
     */
    static Model bake(ModelPart root, Material material, @Nullable Look look, PoseStack modelToDraw, @Nullable String firstBone, @Nullable String secondBone) {
        if (look == null) return model(ChaosEntityModelGeometry.bake(root, material, modelToDraw), material, firstBone, secondBone);
        BakedGeoModel geometry = culls(look) ? ChaosEntityModelGeometry.bake(root, modelToDraw) : ChaosEntityModelGeometry.bakeDoubleSided(root, modelToDraw);
        return model(geometry, material.texture(), look, firstBone, secondBone);
    }

    /** Whether the look's render type culls back faces; entityTranslucent shows them, so its models bake both sides. */
    private static boolean culls(Look look) {
        return look.layer() != Layer.TRANSLUCENT;
    }

    /** {@link #bake} for a model whose renderer draws it without culling, so its faces show from inside too. */
    static Model bakeDoubleSided(ModelPart root, Material material, @Nullable Look look, PoseStack modelToDraw, @Nullable String firstBone, @Nullable String secondBone) {
        if (look == null) return model(ChaosEntityModelGeometry.bakeDoubleSided(root, material, modelToDraw), material, firstBone, secondBone);
        return model(ChaosEntityModelGeometry.bakeDoubleSided(root, modelToDraw), material.texture(), look, firstBone, secondBone);
    }

    /** {@link #bakeDoubleSided} for UVs that span the texture file itself, as a look's do. */
    static Model bakeDoubleSided(ModelPart root, ResourceLocation texture, @Nullable Look look, PoseStack modelToDraw) {
        BakedGeoModel geometry = ChaosEntityModelGeometry.bakeDoubleSided(root, modelToDraw);
        return look == null ? new Model(geometry, texture, texture, null, false, -1, -1) : model(geometry, texture, look, null, null);
    }

    private static Model model(BakedGeoModel geometry, Material material, @Nullable String firstBone, @Nullable String secondBone) {
        return new Model(geometry, material.texture(), material.atlasLocation(), null, false, boneIndex(geometry, firstBone), boneIndex(geometry, secondBone));
    }

    private static Model model(BakedGeoModel geometry, ResourceLocation id, Look look, @Nullable String firstBone, @Nullable String secondBone) {
        return new Model(geometry, id, look.texture(), look, false, boneIndex(geometry, firstBone), boneIndex(geometry, secondBone));
    }

    /**
     * The effect drawing the model as its renderer and a texture mod's look draw it, one per effect and surface: the
     * effect's vertex hook with vanilla_surface.glsl, set up by defines, as fragment hook. Null keeps the effect, which
     * draws the renderer's own cutout look.
     */
    private static @Nullable ChaosShaderEffect surface(@Nullable ChaosShaderEffect effect, @Nullable Look look, boolean solid) {
        Layer layer = look == null ? Layer.VANILLA : look.layer();
        ResourceLocation glow = look == null || layer == Layer.END_GATEWAY ? null : look.glow();
        ResourceLocation enchant = look == null || layer == Layer.END_GATEWAY ? null : look.enchant();
        // ETF's render type replaces entitySolid as it replaces every other entity render type.
        boolean opaque = solid && layer == Layer.VANILLA;
        if (glow == null && enchant == null && layer == Layer.VANILLA && !opaque) return effect;
        StringBuilder defines = new StringBuilder();
        StringBuilder key = new StringBuilder("vanilla_surface/").append(effect == null ? "none" : effect.id().getPath()).append('/').append(layer.name().toLowerCase(Locale.ROOT));
        if (opaque) key.append("/solid");
        if (glow != null) {
            defines.append("#define CHAOS_SURFACE_GLOW\n");
            if (!look.brightGlow()) defines.append("#define CHAOS_SHADED_GLOW\n");
            key.append(look.brightGlow() ? "/bright/" : "/glow/").append(glow.getNamespace()).append('/').append(glow.getPath());
        }
        if (enchant != null) key.append("/enchant/").append(enchant.getNamespace()).append('/').append(enchant.getPath());
        if (layer == Layer.END_GATEWAY) defines.append("#define CHAOS_SURFACE_END_GATEWAY\n");
        ResourceLocation id = ChaosLib.id(key.toString());
        ChaosShaderEffect existing = ChaosShaderEffects.get(id);
        if (existing != null) return existing;
        ChaosShaderEffect.Builder builder = ChaosShaderEffect.builder(id).fragment(defines + SURFACE);
        if (effect != null && effect.vertexSource() != null) builder.vertex(effect.vertexSource());
        if (glow != null) builder.emissive().mask(glow);
        if (layer == Layer.END_GATEWAY) builder.emissive().mask(ChaosVanillaLooks.END_PORTAL);
        if (enchant != null) builder.glint(enchant);
        if (layer == Layer.TRANSLUCENT || layer == Layer.TRANSLUCENT_CULL) builder.translucent();
        if (layer == Layer.OUTLINE) builder.outline();
        if (opaque) builder.opaque();
        return builder.build();
    }

    private static int boneIndex(BakedGeoModel geometry, @Nullable String name) {
        return name == null ? -1 : ChaosShaderEffect.boneIndex(geometry, name);
    }

    /**
     * Vanilla's brightness combiner, which lights both halves of a two-block model: the larger block and sky light of
     * each, read from the world, so a texture mod's light of its own reaches single blocks only.
     */
    static int combinedLight(int packedLight, Level level, BlockPos other) {
        int otherLight = LevelRenderer.getLightColor(level, other);
        return LightTexture.pack(Math.max(LightTexture.block(packedLight), LightTexture.block(otherLight)), Math.max(LightTexture.sky(packedLight), LightTexture.sky(otherLight)));
    }

    /** The whole quarters of a 0-360 turn, which the instance yaw takes; the geometry bakes the rest. */
    static float quarterTurns(float turnDegrees) {
        return 90.0f * Mth.floor(turnDegrees / 90.0f);
    }

    /** Vanilla turns horizontal models by -toYRot about the block centre; the engine takes the same turn as 0-360. */
    static float yawDegrees(Direction facing) {
        return (360.0f - facing.toYRot()) % 360.0f;
    }
}
