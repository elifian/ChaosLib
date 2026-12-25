package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.api.block.ChaosBlockEntityVisual;
import dev.elifian.chaoslib.common.config.ChaosLibRenderingOptions;
import java.util.List;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
//#if MC >= 26.3
//$$ import net.minecraft.world.level.block.entity.BlockEntityTypes;
//#endif

final class ChaosBlockEntityVisualTableTest {
    private final ChaosBlockEntityVisualTable table = new ChaosBlockEntityVisualTable();
    private final ChaosLibRenderingOptions rendering = new ChaosLibRenderingOptions();

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void registerChestAndBell() {
        this.table.add(chestType(), "minecraft:chest", new TestVisual(), this.rendering);
        this.table.add(bellType(), "minecraft:bell", new TestVisual(), this.rendering);
    }

    @Test
    void defaultConfigEnablesEveryType() {
        assertTrue(this.table.get(chestType()).enabled());
        assertTrue(this.table.get(bellType()).enabled());
    }

    @Test
    void disabledIdSwitchesOnlyItsTypeOffAndBackOn() {
        this.rendering.disabledBlockEntityVisuals = List.of("minecraft:bell", "absentmod:crate");
        assertEquals(Set.of(bellType()), this.table.configure(this.rendering));
        assertTrue(this.table.get(chestType()).enabled());
        assertFalse(this.table.get(bellType()).enabled());
        assertEquals(Set.of(), this.table.configure(this.rendering));

        this.rendering.disabledBlockEntityVisuals = List.of();
        assertEquals(Set.of(bellType()), this.table.configure(this.rendering));
        assertTrue(this.table.get(bellType()).enabled());
    }

    @Test
    void masterSwitchOverridesTheList() {
        this.rendering.blockEntityVisuals = false;
        assertEquals(Set.of(chestType(), bellType()), this.table.configure(this.rendering));
        assertFalse(this.table.get(chestType()).enabled());
        assertFalse(this.table.get(bellType()).enabled());

        this.rendering.blockEntityVisuals = true;
        this.table.configure(this.rendering);
        assertTrue(this.table.get(chestType()).enabled());
    }

    @Test
    void typeRegisteredAfterConfigFollowsIt() {
        this.rendering.disabledBlockEntityVisuals = List.of("minecraft:skull");
        this.table.add(skullType(), "minecraft:skull", new TestVisual(), this.rendering);
        assertFalse(this.table.get(skullType()).enabled());
    }

    @Test
    void secondVisualForATypeIsRejected() {
        assertThrows(IllegalStateException.class, () -> this.table.add(chestType(), "minecraft:chest", new TestVisual(), this.rendering));
        assertNull(this.table.get(skullType()));
    }

    private static final class TestVisual implements ChaosBlockEntityVisual<BlockEntity> {
        @Override
        public boolean accepts(BlockEntity blockEntity) {
            return true;
        }

        @Override
        public Draw draw(BlockEntity blockEntity) {
            return null;
        }
    }

//#if MC >= 26.3
    //$$ private static BlockEntityType<?> chestType() {
        //$$ return BlockEntityTypes.CHEST;
    //$$ }
//$$
    //$$ private static BlockEntityType<?> bellType() {
        //$$ return BlockEntityTypes.BELL;
    //$$ }
//$$
    //$$ private static BlockEntityType<?> skullType() {
        //$$ return BlockEntityTypes.SKULL;
    //$$ }
//#else
    private static BlockEntityType<?> chestType() {
        return BlockEntityType.CHEST;
    }

    private static BlockEntityType<?> bellType() {
        return BlockEntityType.BELL;
    }

    private static BlockEntityType<?> skullType() {
        return BlockEntityType.SKULL;
    }
//#endif
}
