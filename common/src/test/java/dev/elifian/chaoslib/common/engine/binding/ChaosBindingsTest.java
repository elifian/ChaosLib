package dev.elifian.chaoslib.common.engine.binding;

import dev.elifian.chaoslib.common.util.IdentifierUtil;
import net.minecraft.SharedConstants;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.TagKey;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ChaosBindingsTest {
    static {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static final ResourceKey<Registry<String>> REGISTRY = ResourceKey.createRegistryKey(IdentifierUtil.id("chaoslib", "test_keys"));
    private static final TagKey<String> ROUND = TagKey.create(REGISTRY, IdentifierUtil.id("chaoslib", "round"));
    private static final TagKey<String> RED = TagKey.create(REGISTRY, IdentifierUtil.id("chaoslib", "red"));
    private static final Map<String, Set<TagKey<String>>> MEMBERSHIP = Map.of("apple", Set.of(ROUND, RED), "ball", Set.of(ROUND), "brick", Set.of(RED));

    private static String find(ChaosBindings<String, String> bindings, String key) {
        return bindings.find(key, (candidate, tag) -> MEMBERSHIP.getOrDefault(candidate, Set.of()).contains(tag));
    }

    @Test
    void keyWinsOverTag() {
        ChaosBindings<String, String> bindings = new ChaosBindings<>();
        bindings.put(ROUND, "round");
        bindings.put("apple", "apple");
        assertEquals("apple", find(bindings, "apple"));
        assertEquals("round", find(bindings, "ball"));
    }

    @Test
    void firstRegisteredTagWins() {
        ChaosBindings<String, String> bindings = new ChaosBindings<>();
        bindings.put(RED, "red");
        bindings.put(ROUND, "round");
        assertEquals("red", find(bindings, "apple"));
        assertEquals("round", find(bindings, "ball"));
        assertEquals("red", find(bindings, "brick"));
        assertNull(find(bindings, "cloud"));
    }

    @Test
    void laterRegistrationReplacesKey() {
        ChaosBindings<String, String> bindings = new ChaosBindings<>();
        bindings.put("apple", "first");
        bindings.put("apple", "second");
        assertEquals("second", bindings.get("apple"));
    }
}
