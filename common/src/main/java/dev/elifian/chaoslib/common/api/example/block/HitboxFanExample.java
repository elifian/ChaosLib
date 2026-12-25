package dev.elifian.chaoslib.common.api.example.block;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Plain block whose plain block entity gives it turning blade hitboxes, see {@link HitboxFanBlockEntity}. */
public class HitboxFanExample extends Block implements EntityBlock {
    private final Supplier<BlockEntityType<HitboxFanBlockEntity>> type;

    public HitboxFanExample(Properties properties, Supplier<BlockEntityType<HitboxFanBlockEntity>> type) {
        super(properties);
        this.type = type;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HitboxFanBlockEntity(this.type.get(), pos, state);
    }
}
