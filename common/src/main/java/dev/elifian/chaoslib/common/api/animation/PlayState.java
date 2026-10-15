package dev.elifian.chaoslib.common.api.animation;

import dev.elifian.chaoslib.common.api.ChaosApi;

/** Whether playback keeps advancing or stops for the current tick. */
@ChaosApi.Since("2.2.0")
public enum PlayState {
    CONTINUE,
    STOP
}
