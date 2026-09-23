package dev.elifian.chaoslib.platform.services;

import dev.elifian.chaoslib.platform.registry.ChaosBlockEntityFactory;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Registers content and its renderers. */
public interface RegistrationHelper {
    <T extends Entity> Supplier<EntityType<T>> registerEntityType(ResourceLocation id, Supplier<EntityType<T>> type);

    <T extends Block> Supplier<T> registerBlock(ResourceLocation id, Supplier<T> block);

    <T extends Item> Supplier<T> registerItem(ResourceLocation id, Supplier<T> item);

    <T extends BlockEntity> Supplier<BlockEntityType<T>> registerBlockEntityType(
            ResourceLocation id, ChaosBlockEntityFactory<T> factory, Supplier<Block> block);

    /**
     * For every block matching {@code filter}, from any mod, registers a block-entity type under that block's
     * own id and hands the pair to {@code bound}. Runs after all blocks exist and before block-entity types
     * freeze, so blocks registered by other mods are covered too.
     */
    <T extends BlockEntity> void registerBlockEntityTypePerBlock(Predicate<Block> filter,
            ChaosBlockEntityFactory<T> factory, BiConsumer<Block, BlockEntityType<T>> bound);

    <T extends LivingEntity> void registerAttributes(Supplier<EntityType<T>> type, Supplier<AttributeSupplier> attributes);

    <T extends Entity> void registerEntityRenderer(Supplier<EntityType<T>> type, EntityRendererProvider<T> renderer);

    <T extends BlockEntity> void registerBlockEntityRenderer(Supplier<BlockEntityType<T>> type, BlockEntityRendererProvider<T> renderer);

    /**
     * Runs {@code task} once entity/block-entity registries are guaranteed bound (the same point
     * at which {@link #registerEntityRenderer} and {@link #registerBlockEntityRenderer} resolve
     * their {@code Supplier}s). Use this to register population renderers keyed by the resolved
     * type instead of a deferred {@code Supplier}.
     */
    void onRegisterRenderers(Runnable task);
}
