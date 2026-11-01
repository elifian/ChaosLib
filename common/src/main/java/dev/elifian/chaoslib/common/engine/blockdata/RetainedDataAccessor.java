package dev.elifian.chaoslib.common.engine.blockdata;

import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.Dynamic2CommandExceptionType;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.serialization.DataResult;
import dev.elifian.chaoslib.common.api.blockdata.BlockData;
import dev.elifian.chaoslib.common.api.blockdata.BlockDataTickingBlock;
import dev.elifian.chaoslib.common.api.blockdata.DataKey;
import dev.elifian.chaoslib.common.api.blockdata.network.BlockNetworks;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.NbtPathArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.commands.data.DataAccessor;
import net.minecraft.server.level.ServerLevel;
//#if MC >= 26.3
//$$ import net.minecraft.server.commands.ArgProvider;
//#else
import net.minecraft.server.commands.data.DataCommands;
//#endif

public final class RetainedDataAccessor implements DataAccessor {
    private static final DynamicCommandExceptionType UNKNOWN_KEY = new DynamicCommandExceptionType(key -> Component.translatable("commands.chaoslib.retained.unknown_key", key));
    private static final Dynamic2CommandExceptionType INVALID_VALUE = new Dynamic2CommandExceptionType((key, error) -> Component.translatable("commands.chaoslib.retained.invalid", key, error));

    private final ServerLevel level;
    private final BlockPos pos;

    private RetainedDataAccessor(ServerLevel level, BlockPos pos) {
        this.level = level;
        this.pos = pos;
    }

    @Override
    public CompoundTag getData() {
        BlockData data = BlockData.get(level, pos);
        CompoundTag tag = new CompoundTag();
        for (DataKey<?> key : DataKeyRegistry.all()) {
            if (data.contains(key)) tag.put(key.id().toString(), encode(data, key));
        }
        return tag;
    }

    @Override
    public void setData(CompoundTag tag) throws CommandSyntaxException {
        Map<DataKey<?>, Object> values = new HashMap<>();
        for (String id : tagKeys(tag)) {
            ResourceLocation location = ResourceLocation.tryParse(id);
            DataKey<?> key = location == null ? null : DataKeyRegistry.byId(location);
            if (key == null) throw UNKNOWN_KEY.create(id);
            values.put(key, decode(key, tag.get(id)));
        }
        BlockData data = BlockData.get(level, pos);
        for (DataKey<?> key : DataKeyRegistry.all()) {
            Object value = values.get(key);
            if (value == null) data.remove(key);
            else set(data, key, value);
        }
        level.updateNeighbourForOutputSignal(pos, level.getBlockState(pos).getBlock());
        BlockDataTickingBlock.wake(level, pos);
        BlockNetworks.of(level).wakeAround(pos);
    }

    @Override
    public Component getModifiedSuccess() {
        return Component.translatable("commands.chaoslib.retained.modified", pos.getX(), pos.getY(), pos.getZ());
    }

    @Override
    public Component getPrintSuccess(Tag tag) {
        return Component.translatable("commands.chaoslib.retained.query", pos.getX(), pos.getY(), pos.getZ(), NbtUtils.toPrettyComponent(tag));
    }

    @Override
    public Component getPrintSuccess(NbtPathArgument.NbtPath path, double scale, int value) {
//#if MC >= 1.21.1
        //$$ String text = path.asString();
//#else
        String text = path.toString();
//#endif
        return Component.translatable("commands.chaoslib.retained.get", text, pos.getX(), pos.getY(), pos.getZ(), String.format(Locale.ROOT, "%.2f", scale), value);
    }

    private static <T> Tag encode(BlockData data, DataKey<T> key) {
        T value = data.get(key);
        return switch (key.kind()) {
            case DENSE_INT -> IntTag.valueOf((Integer) value);
            case DENSE_BOOLEAN -> ByteTag.valueOf((Boolean) value);
            case SPARSE -> key.sparseCodec().encodeStart(NbtOps.INSTANCE, value).result().map(Tag::copy).orElseGet(CompoundTag::new);
        };
    }

    private static Object decode(DataKey<?> key, Tag value) throws CommandSyntaxException {
        String id = key.id().toString();
        return switch (key.kind()) {
            case DENSE_INT -> {
                if (!(value instanceof NumericTag number) || intOf(number) < 0 || intOf(number) > key.denseIntMax()) {
                    throw INVALID_VALUE.create(id, value.toString());
                }
                yield intOf(number);
            }
            case DENSE_BOOLEAN -> {
                if (!(value instanceof NumericTag number)) throw INVALID_VALUE.create(id, value.toString());
                yield byteOf(number) != 0;
            }
            case SPARSE -> {
                DataResult<?> parsed = key.sparseCodec().parse(NbtOps.INSTANCE, value.copy());
                if (parsed.result().isEmpty()) {
                    throw INVALID_VALUE.create(id, parsed.error().map(error -> error.message()).orElse(value.toString()));
                }
                yield parsed.result().get();
            }
        };
    }

    @SuppressWarnings("unchecked")
    private static <T> void set(BlockData data, DataKey<T> key, Object value) {
        data.set(key, (T) value);
    }

    private static Iterable<String> tagKeys(CompoundTag tag) {
//#if MC >= 26.3
        //$$ return tag.keySet();
//#else
        return tag.getAllKeys();
//#endif
    }

    private static int intOf(NumericTag number) {
//#if MC >= 26.3
        //$$ return number.intValue();
//#else
        return number.getAsInt();
//#endif
    }

    private static byte byteOf(NumericTag number) {
//#if MC >= 26.3
        //$$ return number.byteValue();
//#else
        return number.getAsByte();
//#endif
    }

//#if MC >= 26.3
    //$$ public static final ArgProvider.Factory<DataAccessor> PROVIDER = name -> ArgProvider.create("retained", () -> Commands.argument(name, BlockPosArgument.blockPos()), context -> new RetainedDataAccessor(context.getSource().getLevel(), BlockPosArgument.getLoadedBlockPos(context, name)));
//#else
    public static final Function<String, DataCommands.DataProvider> PROVIDER = name -> new DataCommands.DataProvider() {
        @Override
        public DataAccessor access(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
            ServerLevel level = context.getSource().getLevel();
            return new RetainedDataAccessor(level, BlockPosArgument.getLoadedBlockPos(context, name));
        }

        @Override
        public ArgumentBuilder<CommandSourceStack, ?> wrap(ArgumentBuilder<CommandSourceStack, ?> builder, Function<ArgumentBuilder<CommandSourceStack, ?>, ArgumentBuilder<CommandSourceStack, ?>> action) {
            return builder.then(Commands.literal("retained").then(action.apply(Commands.argument(name, BlockPosArgument.blockPos()))));
        }
    };
//#endif
}
