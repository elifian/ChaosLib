package dev.elifian.chaoslib.fabric;

import dev.elifian.chaoslib.common.platform.registry.ChaosBlockEntityFactory;
import dev.elifian.chaoslib.common.platform.services.Registration;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.event.registry.RegistryEntryAddedCallback;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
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
//#if MC >= 26.3
//$$ import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
//$$ import net.minecraft.server.level.TicketType;
//#endif

public final class FabricRegistration implements Registration {
    @Override
    public <T extends Entity> Supplier<EntityType<T>> registerEntityType(ResourceLocation id, Supplier<EntityType<T>> type) {
        EntityType<T> registered = Registry.register(BuiltInRegistries.ENTITY_TYPE, id, type.get());
        return () -> registered;
    }

    @Override
    public <T extends Block> Supplier<T> registerBlock(ResourceLocation id, Supplier<T> block) {
        T registered = Registry.register(BuiltInRegistries.BLOCK, id, block.get());
        return () -> registered;
    }

    @Override
    public <T extends Item> Supplier<T> registerItem(ResourceLocation id, Supplier<T> item) {
        T registered = Registry.register(BuiltInRegistries.ITEM, id, item.get());
        return () -> registered;
    }

    @Override
    public <T extends BlockEntity> Supplier<BlockEntityType<T>> registerBlockEntityType(ResourceLocation id, ChaosBlockEntityFactory<T> factory, Supplier<Block> block) {
        BlockEntityType<T> registered = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id, FabricBlockEntityTypeBuilder.create(factory::create, block.get()).build());

        return () -> registered;
    }

    @Override
    public <T extends BlockEntity> void registerBlockEntityTypePerBlock(Predicate<Block> filter, ChaosBlockEntityFactory<T> factory, BiConsumer<Block, BlockEntityType<T>> bound) {
        for (Block block : BuiltInRegistries.BLOCK) {
            registerPerBlock(block, BuiltInRegistries.BLOCK.getKey(block), filter, factory, bound);
        }
        RegistryEntryAddedCallback.event(BuiltInRegistries.BLOCK).register((rawId, id, block) -> registerPerBlock(block, id, filter, factory, bound));
    }

    private static <T extends BlockEntity> void registerPerBlock(Block block, ResourceLocation id, Predicate<Block> filter, ChaosBlockEntityFactory<T> factory, BiConsumer<Block, BlockEntityType<T>> bound) {
        if (filter.test(block)) {
            BlockEntityType<T> registered = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id, FabricBlockEntityTypeBuilder.create(factory::create, block).build());
            bound.accept(block, registered);
        }
    }

    @Override
    public <T extends LivingEntity> void registerAttributes(Supplier<EntityType<T>> type, Supplier<AttributeSupplier> attributes) {
        FabricDefaultAttributeRegistry.register(type.get(), attributes.get());
    }

    @Override
    public <T extends Entity> void registerEntityRenderer(Supplier<EntityType<T>> type, EntityRendererProvider<T> renderer) {
        EntityRendererRegistry.register(type.get(), renderer);
    }

    @Override
    public void onRegisterRenderers(Runnable task) {
        task.run();
    }

//#if MC >= 26.3
    //$$ @Override
    //$$ public <T extends BlockEntity, S extends BlockEntityRenderState> void registerBlockEntityRenderer(Supplier<BlockEntityType<T>> type, BlockEntityRendererProvider<T, S> renderer) {
        //$$ BlockEntityRendererRegistry.register(type.get(), renderer);
    //$$ }
//$$
    //$$ @Override
    //$$ public Supplier<TicketType> registerTicketType(ResourceLocation id, TicketType type) {
        //$$ TicketType registered = Registry.register(BuiltInRegistries.TICKET_TYPE, id, type);
        //$$ return () -> registered;
    //$$ }
//#else
    @Override
    public <T extends BlockEntity> void registerBlockEntityRenderer(Supplier<BlockEntityType<T>> type, BlockEntityRendererProvider<T> renderer) {
        BlockEntityRendererRegistry.register(type.get(), renderer);
    }
//#endif
}
