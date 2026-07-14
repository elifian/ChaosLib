package dev.elifian.chaoslib.model.baked;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class StaticGeoVariantKeyTest {
    @Test
    void intRoundTrip() {
        StaticGeoVariantKey key = StaticGeoVariantKey.parse(StaticGeoVariantKey.builder().put("mana", 2).encode());

        assertEquals("mana=2", key.encode());
        assertEquals(2, key.getInt("mana", 0));
    }

    @Test
    void parsesSeveralInts() {
        StaticGeoVariantKey key = StaticGeoVariantKey.parse("mana=2|ember=3");

        assertEquals(2, key.getInt("mana", 0));
        assertEquals(3, key.getInt("ember", 0));
    }

    @Test
    void missingKeyFallback() {
        assertEquals(7, StaticGeoVariantKey.parse("mana=1").getInt("absent", 7));
    }

    @Test
    void badIntFallback() {
        assertEquals(7, StaticGeoVariantKey.parse("mana=x").getInt("mana", 7));
    }

    @Test
    void tokensJoinWithPlus() {
        assertEquals("hidden=arm+leg", StaticGeoVariantKey.builder().putTokens("hidden", List.of("arm", "leg")).encode());
        assertEquals(Set.of("arm", "leg"), StaticGeoVariantKey.parse("hidden=arm+leg").getTokenSet("hidden"));
    }

    @Test
    void duplicateTokensCollapse() {
        assertEquals("hidden=arm", StaticGeoVariantKey.builder().putTokens("hidden", List.of("arm", "arm")).encode());
    }

    @Test
    void emptyIsDefault() {
        assertEquals("default", StaticGeoVariantKey.builder().encode());
        assertEquals("default", StaticGeoVariantKey.builder().putTokens("hidden", List.of()).encode());
        assertEquals("default", StaticGeoVariantKey.parse("default").encode());
    }

    @Test
    void nullAndEmptyParse() {
        assertEquals(5, StaticGeoVariantKey.parse(null).getInt("x", 5));
        assertEquals(5, StaticGeoVariantKey.parse("").getInt("x", 5));
        assertTrue(StaticGeoVariantKey.parse(null).getTokenSet("x").isEmpty());
    }

    @Test
    void malformedSegmentsDropped() {
        StaticGeoVariantKey key = StaticGeoVariantKey.parse("noeq|=v|k=|good=4");

        assertEquals("good=4", key.encode());
        assertEquals(9, key.getInt("k", 9));
    }
}
