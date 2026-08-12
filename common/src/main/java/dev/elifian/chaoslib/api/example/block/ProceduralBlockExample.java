package dev.elifian.chaoslib.api.example.block;

import dev.elifian.chaoslib.api.example.ChaosExampleContent;

//#if MC >= 1.21.1
import com.mojang.serialization.MapCodec;
//#endif
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
//#if MC >= 1.21.1
import net.minecraft.world.ItemInteractionResult;
//#else
//$$ import net.minecraft.world.InteractionResult;
//#endif
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Host block of the procedural example: it stores a facing and hands the item you right-click with to
 * the block entity, so the rising platform has something to carry.
 */
public class ProceduralBlockExample extends BaseEntityBlock {
//#if MC >= 1.21.1
    public static final MapCodec<ProceduralBlockExample> CODEC = simpleCodec(ProceduralBlockExample::new);
//#endif
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    public ProceduralBlockExample(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.UP));
//#if MC >= 1.21.1
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
//#endif
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
//#if MC >= 1.21.1
    protected RenderShape getRenderShape(BlockState state) {
//#else
    //$$ public RenderShape getRenderShape(BlockState state) {
//#endif
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ProceduralBlockEntityExample(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ChaosExampleContent.proceduralBlockEntity(), ProceduralBlockEntityExample::tick);
    }

    @Override
//#if MC >= 1.21.1
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
//#else
    //$$ public InteractionResult use(BlockState state, Level level, BlockPos pos,
                                 //$$ Player player, InteractionHand hand, BlockHitResult hit) {
        //$$ ItemStack stack = player.getItemInHand(hand);
//#endif
        if (!(level.getBlockEntity(pos) instanceof ProceduralBlockEntityExample block)) {
//#if MC >= 1.21.1
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
//#else
            //$$ return InteractionResult.PASS;
//#endif
        }

        if (level.isClientSide) {
//#if MC >= 1.21.1
            return ItemInteractionResult.SUCCESS;
//#else
            //$$ return InteractionResult.SUCCESS;
//#endif
        }

        if (stack.isEmpty()) {
            ItemStack held = block.getHeldStack();
            if (!held.isEmpty()) {
                player.getInventory().placeItemBackInInventory(held);
                block.setHeldStack(ItemStack.EMPTY);
            }
//#if MC >= 1.21.1
            return ItemInteractionResult.SUCCESS;
//#else
            //$$ return InteractionResult.SUCCESS;
//#endif
        }

        ItemStack single = stack.copyWithCount(1);
        ItemStack previous = block.getHeldStack();
        block.setHeldStack(single);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        if (!previous.isEmpty()) {
            player.getInventory().placeItemBackInInventory(previous);
        }
//#if MC >= 1.21.1
        return ItemInteractionResult.SUCCESS;
//#else
        //$$ return InteractionResult.SUCCESS;
//#endif
    }
}
