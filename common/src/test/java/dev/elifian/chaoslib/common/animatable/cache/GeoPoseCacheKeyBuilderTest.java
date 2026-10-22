package dev.elifian.chaoslib.common.animatable.cache;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

final class GeoPoseCacheKeyBuilderTest {
    @Test
    void sameValuesEqual() {
        Object a = new GeoPoseCacheKeyBuilder()
                .add(1.0f)
                .add(2.0f)
                .add(3.0f)
                .build();
        Object b = new GeoPoseCacheKeyBuilder()
                .add(1.0f)
                .add(2.0f)
                .add(3.0f)
                .build();

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void differentValuesDiffer() {
        Object a = new GeoPoseCacheKeyBuilder()
                .add(1.0f)
                .add(2.0f)
                .add(3.0f)
                .build();
        Object b = new GeoPoseCacheKeyBuilder()
                .add(1.0f)
                .add(2.0f)
                .add(3.5f)
                .build();

        assertNotEquals(a, b);
    }

    @Test
    void arrayMatchesSingleAdds() {
        Object array = new GeoPoseCacheKeyBuilder().add(new float[]{1.0f, 2.0f, 3.0f}).build();
        Object singles = new GeoPoseCacheKeyBuilder()
                .add(1.0f)
                .add(2.0f)
                .add(3.0f)
                .build();

        assertEquals(array, singles);
        assertEquals(array.hashCode(), singles.hashCode());
    }

    @Test
    void bitsMatchFloat() {
        Object bits = new GeoPoseCacheKeyBuilder().addBits(Float.floatToIntBits(2.5f)).build();

        assertEquals(new GeoPoseCacheKeyBuilder().add(2.5f).build(), bits);
    }

    @Test
    void lengthDiffers() {
        Object one = new GeoPoseCacheKeyBuilder().add(1.0f).build();
        Object two = new GeoPoseCacheKeyBuilder().add(1.0f).add(0.0f).build();

        assertNotEquals(one, two);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5, 6, 7, 8, 9, 16})
    void lastValueMatters(int size) {
        assertEquals(key(size, 0.0f), key(size, 0.0f));
        assertNotEquals(key(size, 0.0f), key(size, 9.0f));
    }

    private static Object key(int size, float last) {
        GeoPoseCacheKeyBuilder builder = new GeoPoseCacheKeyBuilder();
        for (int i = 0; i < size - 1; i++) builder.add(i);
        return builder.add(last).build();
    }
}
