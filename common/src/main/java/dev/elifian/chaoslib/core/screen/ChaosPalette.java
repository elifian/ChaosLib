package dev.elifian.chaoslib.core.screen;

/** Colours of the settings look; a mod gives its accents, the dark panel colours are shared unless a theme replaces them. */
public interface ChaosPalette {
    int accent();

    int accentLight();

    int accentDark();

    default int text() {
        return 0xFFFFFFFF;
    }

    default int muted() {
        return 0xFFAAAAAA;
    }

    default int row() {
        return 0x40000000;
    }

    default int header() {
        return 0x90000000;
    }

    default int hover() {
        return 0xE0000000;
    }

    default int title() {
        return 0xB0000000;
    }

    default int tooltip() {
        return 0xEA000000;
    }

    default int scrollTrack() {
        return 0x40000000;
    }

    default int scrollThumb() {
        return 0xFFE6E6E6;
    }

    record Accents(int accent, int accentLight, int accentDark) implements ChaosPalette {
    }
}
