package com.wish.client.features.rend;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RendBoneAimSpotMathTest {

    @Test
    void rayHitsBoxCenterDirectly() {
        assertTrue(RendBoneAimSpotMath.isAimingAtBox(
                0.0, 0.0, 0.0,
                0.0, 0.0, 1.0,
                0.0, 0.0, 12.0,
                1.25, 64.0
        ));
    }

    @Test
    void rayHitsBoxEdgeAndCorner() {
        assertTrue(RendBoneAimSpotMath.isAimingAtBox(
                0.0, 0.0, 0.0,
                1.25, 1.25, 10.0,
                0.0, 0.0, 10.0,
                1.25, 64.0
        ));
    }

    @Test
    void rayMissesBoxOrPointsOppositeDirection() {
        assertFalse(RendBoneAimSpotMath.isAimingAtBox(
                0.0, 0.0, 0.0,
                0.0, 0.0, -1.0,
                0.0, 0.0, 12.0,
                1.25, 64.0
        ));
        assertFalse(RendBoneAimSpotMath.isAimingAtBox(
                0.0, 0.0, 0.0,
                1.0, 0.0, 1.0,
                0.0, 0.0, 12.0,
                1.25, 64.0
        ));
    }

    @Test
    void rayStartingInsideBoxHits() {
        assertTrue(RendBoneAimSpotMath.isAimingAtBox(
                0.1, 0.1, 12.1,
                1.0, 0.0, 0.0,
                0.0, 0.0, 12.0,
                1.25, 64.0
        ));
    }

    @Test
    void rayBeyondMaxDistanceMisses() {
        assertFalse(RendBoneAimSpotMath.isAimingAtBox(
                0.0, 0.0, 0.0,
                0.0, 0.0, 1.0,
                0.0, 0.0, 80.0,
                1.25, 64.0
        ));
    }

    @Test
    void invalidRayOrBoxReturnsFalse() {
        assertFalse(RendBoneAimSpotMath.isAimingAtBox(
                0.0, 0.0, 0.0,
                0.0, 0.0, 0.0,
                0.0, 0.0, 12.0,
                1.25, 64.0
        ));
        assertFalse(RendBoneAimSpotMath.isAimingAtBox(
                0.0, 0.0, 0.0,
                0.0, 0.0, 1.0,
                0.0, 0.0, 12.0,
                0.0, 64.0
        ));
        assertFalse(RendBoneAimSpotMath.isAimingAtBox(
                0.0, 0.0, 0.0,
                0.0, 0.0, 1.0,
                0.0, 0.0, 12.0,
                1.25, 0.0
        ));
    }

    @Test
    void resolveActiveRgbSwitchesToGreenWhenAimed() {
        assertEquals(RendBoneAimSpotMath.LOCKED_ON_RGB, RendBoneAimSpotMath.resolveActiveRgb(true, "#123456"));
        assertEquals(0x123456, RendBoneAimSpotMath.resolveActiveRgb(false, "#123456"));
        assertEquals(RendBoneAimSpotMath.DEFAULT_COLOR_RGB, RendBoneAimSpotMath.resolveActiveRgb(false, "invalid"));
    }

    @Test
    void clampAndSanitizeHelpersEnforceBounds() {
        assertEquals(RendBoneAimSpotMath.MIN_ALPHA, RendBoneAimSpotMath.clampAlpha(0.0f));
        assertEquals(RendBoneAimSpotMath.MAX_ALPHA, RendBoneAimSpotMath.clampAlpha(1.0f));
        assertEquals(RendBoneAimSpotMath.DEFAULT_ALPHA, RendBoneAimSpotMath.clampAlpha(Float.NaN));

        assertEquals(RendBoneAimSpotMath.MIN_SIZE, RendBoneAimSpotMath.clampSize(0.1f));
        assertEquals(RendBoneAimSpotMath.MAX_SIZE, RendBoneAimSpotMath.clampSize(20.0f));
        assertEquals(RendBoneAimSpotMath.DEFAULT_SIZE, RendBoneAimSpotMath.clampSize(Float.POSITIVE_INFINITY));

        assertEquals("#ABCDEF", RendBoneAimSpotMath.sanitizeColorHex("#abcdef"));
        assertEquals(RendBoneAimSpotMath.DEFAULT_COLOR_HEX, RendBoneAimSpotMath.sanitizeColorHex("bad"));
    }

    @Test
    void computeHalfExtentCapsInsideKuudraHitbox() {
        assertEquals(1.25, RendBoneAimSpotMath.computeHalfExtent(2.5f, 15.0, 15.0), 1e-6);
        assertEquals(0.96, RendBoneAimSpotMath.computeHalfExtent(6.0f, 2.0, 15.0), 1e-6);
        assertEquals(2.0, RendBoneAimSpotMath.computeHalfExtent(4.0f, 0.0, 0.0), 1e-6);
    }
}
