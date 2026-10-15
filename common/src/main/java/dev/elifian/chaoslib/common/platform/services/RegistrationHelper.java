package dev.elifian.chaoslib.common.platform.services;

import dev.elifian.chaoslib.common.platform.registry.ChaosBlockEntityFactory;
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

public interface RegistrationHelper {
    <T extends Entity> Supplier<EntityType<T>> registerEntityType(ResourceLocation id, Supplier<EntityType<T>> type);

    <T extends Block> Supplier<T> registerBlock(ResourceLocation id, Supplier<T> block);

    <T extends Item> Supplier<T> registerItem(ResourceLocation id, Supplier<T> item);

    <T extends BlockEntity> Supplier<BlockEntityType<T>> registerBlockEntityType(
            ResourceLocation id, ChaosBlockEntityFactory<T> factory, Supplier<Block> block);

    <T extends BlockEntity> void registerBlockEntityTypePerBlock(Predicate<Block> filter,
            ChaosBlockEntityFactory<T> factory, BiConsumer<Block, BlockEntityType<T>> bound);

    <T extends LivingEntity> void registerAttributes(Supplier<EntityType<T>> type,
            Supplier<AttributeSupplier> attributes);

    <T extends Entity> void registerEntityRenderer(Supplier<EntityType<T>> type, EntityRendererProvider<T> renderer);

    <T extends BlockEntity> void registerBlockEntityRenderer(Supplier<BlockEntityType<T>> type,
            BlockEntityRendererProvider<T> renderer);

    void onRegisterRenderers(Runnable task);
}
