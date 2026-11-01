package dev.elifian.chaoslib.neoforge;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.platform.registry.ChaosBlockEntityFactory;
import dev.elifian.chaoslib.common.platform.services.RegistrationHelper;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
//#if MC >= 26.3
import java.util.Set;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.server.level.TicketType;
//#endif

public final class NeoForgeRegistrationHelper implements RegistrationHelper {
    private static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, ChaosLib.MOD_ID);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, ChaosLib.MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, ChaosLib.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ChaosLib.MOD_ID);

    private static final List<Runnable> ATTRIBUTE_REGISTRATIONS = new ArrayList<>();
    private static final List<Runnable> RENDERER_REGISTRATIONS = new ArrayList<>();
    private static EntityAttributeCreationEvent attributeEvent;
    private static EntityRenderersEvent.RegisterRenderers rendererEvent;
    private static IEventBus modEventBus;

    public static void bind(IEventBus modEventBus) {
        NeoForgeRegistrationHelper.modEventBus = modEventBus;
        ENTITY_TYPES.register(modEventBus);
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
//#if MC >= 26.3
        TICKET_TYPES.register(modEventBus);
//#endif

        modEventBus.addListener(EntityAttributeCreationEvent.class, event -> {
            attributeEvent = event;
            ATTRIBUTE_REGISTRATIONS.forEach(Runnable::run);
        });

        if (FMLEnvironment.getDist() == Dist.CLIENT) {
            modEventBus.addListener(EntityRenderersEvent.RegisterRenderers.class, event -> {
                rendererEvent = event;
                RENDERER_REGISTRATIONS.forEach(Runnable::run);
            });
        }
    }

    @Override
    public <T extends Entity> Supplier<EntityType<T>> registerEntityType(Identifier id, Supplier<EntityType<T>> type) {
        return ENTITY_TYPES.register(id.getPath(), type::get)::get;
    }

    @Override
    public <T extends Block> Supplier<T> registerBlock(Identifier id, Supplier<T> block) {
        return BLOCKS.register(id.getPath(), block::get)::get;
    }

    @Override
    public <T extends Item> Supplier<T> registerItem(Identifier id, Supplier<T> item) {
        return ITEMS.register(id.getPath(), item::get)::get;
    }

    @Override
    public <T extends BlockEntity> Supplier<BlockEntityType<T>> registerBlockEntityType(Identifier id, ChaosBlockEntityFactory<T> factory, Supplier<Block> block) {
//#if MC >= 26.3
        return BLOCK_ENTITIES.register(id.getPath(), () -> new BlockEntityType<T>(factory::create, Set.of(block.get())))::get;
//#else
        //$$ return BLOCK_ENTITIES.register(id.getPath(), () -> BlockEntityType.Builder.of(factory::create, block.get()).build(null))::get;
//#endif
    }

    @Override
    public <T extends BlockEntity> void registerBlockEntityTypePerBlock(Predicate<Block> filter, ChaosBlockEntityFactory<T> factory, BiConsumer<Block, BlockEntityType<T>> bound) {
        modEventBus.addListener(RegisterEvent.class, event -> {
            if (!event.getRegistryKey().equals(Registries.BLOCK_ENTITY_TYPE)) return;
            for (Block block : BuiltInRegistries.BLOCK) {
                if (filter.test(block)) {
//#if MC >= 26.3
                    BlockEntityType<T> type = new BlockEntityType<>(factory::create, Set.of(block));
//#else
                    //$$ BlockEntityType<T> type = BlockEntityType.Builder.of(factory::create, block).build(null);
//#endif
                    event.register(Registries.BLOCK_ENTITY_TYPE, BuiltInRegistries.BLOCK.getKey(block), () -> type);
                    bound.accept(block, type);
                }
            }
        });
    }

    @Override
    public <T extends LivingEntity> void registerAttributes(Supplier<EntityType<T>> type, Supplier<AttributeSupplier> attributes) {
        ATTRIBUTE_REGISTRATIONS.add(() -> attributeEvent.put(type.get(), attributes.get()));
    }

    @Override
    public <T extends Entity> void registerEntityRenderer(Supplier<EntityType<T>> type, EntityRendererProvider<T> renderer) {
        RENDERER_REGISTRATIONS.add(() -> rendererEvent.registerEntityRenderer(type.get(), renderer));
    }

    @Override
    public void onRegisterRenderers(Runnable task) {
        RENDERER_REGISTRATIONS.add(task);
    }

//#if MC >= 26.3
    private static final DeferredRegister<TicketType> TICKET_TYPES = DeferredRegister.create(Registries.TICKET_TYPE, ChaosLib.MOD_ID);

    @Override
    public Supplier<TicketType> registerTicketType(Identifier id, TicketType type) {
        return TICKET_TYPES.register(id.getPath(), () -> type)::get;
    }

    @Override
    public <T extends BlockEntity, S extends BlockEntityRenderState> void registerBlockEntityRenderer(Supplier<BlockEntityType<T>> type, BlockEntityRendererProvider<T, S> renderer) {
        RENDERER_REGISTRATIONS.add(() -> rendererEvent.registerBlockEntityRenderer(type.get(), renderer));
    }
//#else
    @Override
    public <T extends BlockEntity> void registerBlockEntityRenderer(Supplier<BlockEntityType<T>> type, BlockEntityRendererProvider<T> renderer) {
        RENDERER_REGISTRATIONS.add(() -> rendererEvent.registerBlockEntityRenderer(type.get(), renderer));
    }
//#endif

}
