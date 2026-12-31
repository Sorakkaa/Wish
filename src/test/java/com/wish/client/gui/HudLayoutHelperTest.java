package com.wish.client.gui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HudLayoutHelperTest {

    @Test
    void scalesProportionallyBetween2kAnd1080p() {
        assertEquals(320, HudLayoutHelper.resolveX(640, 40, 640, 1280));
        assertEquals(180, HudLayoutHelper.resolveY(360, 20, 360, 720));

        assertEquals(640, HudLayoutHelper.resolveX(320, 40, 1280, 640));
        assertEquals(360, HudLayoutHelper.resolveY(180, 20, 720, 360));
    }

    @Test
    void clampsSavedCoordinatesInsideSmallerViewport() {
        assertEquals(598, HudLayoutHelper.resolveX(900, 40, 640, 0));
        assertEquals(338, HudLayoutHelper.resolveY(500, 20, 360, 0));
        assertEquals(2, HudLayoutHelper.resolveX(-10, 40, 640, 0));
        assertEquals(2, HudLayoutHelper.resolveY(-10, 20, 360, 0));
    }

    @Test
    void centeredFallbackPositionsPullTimerSafely() {
        assertEquals(270, HudLayoutHelper.resolveCenteredOrSavedX(-1, 100, 640, 1280));
        assertEquals(202, HudLayoutHelper.resolveCenteredOrSavedY(-1, 16, 360, 720, 22));
    }
}
