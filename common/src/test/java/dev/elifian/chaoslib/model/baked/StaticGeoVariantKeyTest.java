package dev.elifian.chaoslib.model.baked;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class StaticGeoVariantKeyTest {
    @Test
    void encodesInt() {
        assertEquals("mana=2", StaticGeoVariantKey.builder().put("mana", 2).encode());
    }

    @Test
    void parsesInts() {
        StaticGeoVariantKey key = StaticGeoVariantKey.parse("mana=2|ember=3");

        assertEquals(2, key.getInt("mana", 0));
        assertEquals(3, key.getInt("ember", 0));
    }

    @Test
    void missingKeyFallsBack() {
        assertEquals(7, StaticGeoVariantKey.parse("mana=1").getInt("absent", 7));
    }

    @Test
    void invalidIntFallsBack() {
        assertEquals(7, StaticGeoVariantKey.parse("mana=many").getInt("mana", 7));
    }

    @Test
    void tokensRoundTrip() {
        String encoded = StaticGeoVariantKey.builder().putTokens("hidden", List.of("arm", "leg")).encode();

        assertEquals("hidden=arm+leg", encoded);
        assertEquals(Set.of("arm", "leg"), StaticGeoVariantKey.parse(encoded).getTokenSet("hidden"));
    }

    @Test
    void reEncodeIsStable() {
        assertEquals("mana=2", StaticGeoVariantKey.parse("mana=2").encode());
    }

    @Test
    void emptyEncodesDefault() {
        assertEquals("default", StaticGeoVariantKey.builder().encode());
        assertEquals("default", StaticGeoVariantKey.parse("default").encode());
    }

    @Test
    void nullAndEmptyFallBack() {
        assertEquals(5, StaticGeoVariantKey.parse(null).getInt("x", 5));
        assertEquals(5, StaticGeoVariantKey.parse("").getInt("x", 5));
        assertTrue(StaticGeoVariantKey.parse(null).getTokenSet("x").isEmpty());
    }

    @Test
    void malformedSegmentsDropped() {
        assertEquals("good=4", StaticGeoVariantKey.parse("noeq|=v|k=|good=4").encode());
    }
}
