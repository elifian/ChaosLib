package dev.elifian.chaoslib.common.molang.query.block;

import dev.elifian.chaoslib.common.molang.MolangQueryNames;
import dev.elifian.chaoslib.common.molang.MolangRuntime;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class MolangBlockQueryProviderTest {
    private static final double EPSILON = 1.0e-9d;

    private final MolangBlockQueryProvider provider = new MolangBlockQueryProvider(new MolangBlockQueryProvider.Access() {
        @Override
        public int getBlockFace() {
            return 3;
        }

        @Override
        public MolangRuntime.MolangValue getBlockStateValue(String name) {
            return "facing".equals(name) ? MolangRuntime.MolangValue.string("south") : null;
        }

        @Override
        public boolean hasBlockTag(int relativeX, int relativeY, int relativeZ, String tagName) {
            return relativeX == 1 && relativeY == 2 && relativeZ == 3 && "minecraft:logs".equals(tagName);
        }

        @Override
        public boolean hasBiomeTag(String tagName) {
            return false;
        }

        @Override
        public int getHeightmap(int x, int z) {
            return x * 100 + z;
        }

        @Override
        public int getAboveTopSolid(int x, int z) {
            return x * 100 + z + 1;
        }
    }, name -> "custom_flag".equals(name) ? MolangRuntime.MolangValue.TRUE : null);

    @Test
    void blockStateByName() {
        assertEquals("south", call(MolangQueryNames.BLOCK_STATE, string("facing")).asString());
        assertEquals(1.0d, call(MolangQueryNames.HAS_BLOCK_STATE, string("facing")).asNumber(), EPSILON);
        assertEquals(0.0d, call(MolangQueryNames.HAS_BLOCK_STATE, string("age")).asNumber(), EPSILON);
    }

    @Test
    void propertyByName() {
        assertEquals(1.0d, call(MolangQueryNames.HAS_PROPERTY, string("custom_flag")).asNumber(), EPSILON);
        assertEquals(0.0d, call(MolangQueryNames.HAS_PROPERTY, string("other_flag")).asNumber(), EPSILON);
    }

    @Test
    void relativeTagOffsets() {
        MolangRuntime.MolangValue x = number(1);
        MolangRuntime.MolangValue y = number(2);
        MolangRuntime.MolangValue z = number(3);
        MolangRuntime.MolangValue logs = string("minecraft:logs");
        MolangRuntime.MolangValue planks = string("minecraft:planks");

        assertEquals(1.0d, call(MolangQueryNames.RELATIVE_BLOCK_HAS_ANY_TAG, x, y, z, planks, logs).asNumber(), EPSILON);
        assertEquals(0.0d, call(MolangQueryNames.RELATIVE_BLOCK_HAS_ALL_TAGS, x, y, z, planks, logs).asNumber(), EPSILON);
        assertEquals(1.0d, call(MolangQueryNames.RELATIVE_BLOCK_HAS_ALL_TAGS, x, y, z, logs).asNumber(), EPSILON);
        assertEquals(0.0d, call(MolangQueryNames.RELATIVE_BLOCK_HAS_ANY_TAG, number(0), y, z, logs).asNumber(), EPSILON);
    }

    @Test
    void neighborTagsUseOrigin() {
        assertEquals(0.0d, call(MolangQueryNames.BLOCK_NEIGHBOR_HAS_ANY_TAG, string("minecraft:logs")).asNumber(), EPSILON);
    }

    @Test
    void heightmapTakesXz() {
        assertEquals(507.0d, call(MolangQueryNames.HEIGHTMAP, number(5), number(7)).asNumber(), EPSILON);
        assertEquals(508.0d, call(MolangQueryNames.ABOVE_TOP_SOLID, number(5), number(7)).asNumber(), EPSILON);
        assertEquals(0.0d, call(MolangQueryNames.HEIGHTMAP).asNumber(), EPSILON);
    }

    private MolangRuntime.MolangValue call(String name, MolangRuntime.MolangValue... args) {
        return provider.callQuery(name, List.of(args));
    }

    private static MolangRuntime.MolangValue string(String value) {
        return MolangRuntime.MolangValue.string(value);
    }

    private static MolangRuntime.MolangValue number(double value) {
        return MolangRuntime.MolangValue.number(value);
    }
}
