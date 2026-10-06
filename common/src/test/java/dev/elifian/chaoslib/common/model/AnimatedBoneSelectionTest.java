package dev.elifian.chaoslib.common.model;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class AnimatedBoneSelectionTest {
    @Test
    void emptyNamesSelectNone() {
        assertTrue(AnimatedBoneSelection.of().isNone());
    }

    @Test
    void emptyExclusionSelectsAll() {
        assertTrue(AnimatedBoneSelection.excluding().isAll());
    }

    @Test
    void namesResolveToThemselves() {
        assertEquals(Set.of("head", "arm"), AnimatedBoneSelection.of("head", "arm").resolve(null));
    }

    @Test
    void namedSelectionHasNoMode() {
        AnimatedBoneSelection selection = AnimatedBoneSelection.of("head");

        assertFalse(selection.isNone());
        assertFalse(selection.isAuto());
        assertFalse(selection.isAll());
    }

    @Test
    void noneAndAutoResolveEmpty() {
        assertEquals(Set.of(), AnimatedBoneSelection.none().resolve(null));
        assertEquals(Set.of(), AnimatedBoneSelection.auto().resolve(null));
    }
}
