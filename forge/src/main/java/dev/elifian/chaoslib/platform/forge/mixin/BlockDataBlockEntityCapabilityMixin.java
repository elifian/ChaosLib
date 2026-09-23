package dev.elifian.chaoslib.platform.forge.mixin;

import dev.elifian.chaoslib.api.blockdata.BlockDataBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.wrapper.InvWrapper;
import net.minecraftforge.items.wrapper.SidedInvWrapper;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

/** Forge hands out item handlers only through block entities, so the detached view provides one. */
@Mixin(BlockDataBlockEntity.class)
abstract class BlockDataBlockEntityCapabilityMixin extends BlockEntity {
    private BlockDataBlockEntityCapabilityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            BlockDataBlockEntity self = (BlockDataBlockEntity) (Object) this;
            return LazyOptional.of(() -> side == null ? new InvWrapper(self) : new SidedInvWrapper(self, side)).cast();
        }
        return super.getCapability(capability, side);
    }
}
