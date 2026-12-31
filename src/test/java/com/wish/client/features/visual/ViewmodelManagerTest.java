package com.wish.client.features.visual;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ViewmodelManagerTest {

    @Test
    void inspectTransformStartsAndEndsAtIdentityAndRotatesMidAnimation() {
        float[] out = new float[6];
        ViewmodelManager.computeInspectTransform(0.0f, out);
        assertEquals(0.0f, out[0], 1e-4f);
        assertEquals(0.0f, out[1], 1e-4f);
        assertEquals(0.0f, out[4], 1e-4f);

        ViewmodelManager.computeInspectTransform(0.30f, out);
        assertTrue(Math.abs(out[0]) > 0.1f);
        assertTrue(out[1] > 0.05f);
        assertTrue(out[4] > 10.0f);

        ViewmodelManager.computeInspectTransform(0.80f, out);
        assertTrue(out[4] > 100.0f);

        ViewmodelManager.computeInspectTransform(1.0f, out);
        assertEquals(0.0f, out[0], 1e-4f);
        assertEquals(0.0f, out[1], 1e-4f);
        assertEquals(0.0f, out[2], 1e-4f);
        assertEquals(0.0f, out[3], 1e-4f);
        assertEquals(0.0f, out[4] % 360.0f, 1e-4f);
        assertEquals(0.0f, out[5], 1e-4f);
    }

    @Test
    void swingDurationRespectsNoHasteAndSpeedMultiplier() {
        assertEquals(6, ViewmodelManager.computeModifiedSwingDuration(6, true, 2, false, 0, true, 1.0f));
        assertEquals(3, ViewmodelManager.computeModifiedSwingDuration(6, true, 2, false, 0, false, 1.0f));
        assertEquals(3, ViewmodelManager.computeModifiedSwingDuration(6, false, 0, false, 0, true, 2.0f));
        assertEquals(120, ViewmodelManager.computeModifiedSwingDuration(6, false, 0, false, 0, true, 0.05f));
        assertEquals(2, ViewmodelManager.computeModifiedSwingDuration(6, false, 0, false, 0, true, 2.5f));
    }
}
