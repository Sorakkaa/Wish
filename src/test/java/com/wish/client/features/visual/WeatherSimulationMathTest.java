package com.wish.client.features.visual;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeatherSimulationMathTest {

    @Test
    void fastSinAndFastCosTrackMathTrigAcrossPositiveNegativeAndLargeAngles() {
        double[] angles = {
                -1000.5, -50.25, -Math.PI * 2.0, -Math.PI, -0.001, 0.0,
                0.001, Math.PI / 6.0, Math.PI / 2.0, Math.PI, Math.PI * 2.0,
                123.456, 4567.89
        };
        for (double angle : angles) {
            float expectedSin = (float) Math.sin(angle);
            float expectedCos = (float) Math.cos(angle);
            assertEquals(expectedSin, WeatherSimulationMath.fastSin(angle), 0.002f, "sin mismatch at " + angle);
            assertEquals(expectedCos, WeatherSimulationMath.fastCos(angle), 0.002f, "cos mismatch at " + angle);
        }
    }

    @Test
    void smoothstepClampsEdgesAndEvaluatesMidpoint() {
        assertEquals(0.0f, WeatherSimulationMath.smoothstep(1.0f, 3.0f, 0.5f), 1e-6f);
        assertEquals(0.0f, WeatherSimulationMath.smoothstep(1.0f, 3.0f, 1.0f), 1e-6f);
        assertEquals(0.5f, WeatherSimulationMath.smoothstep(1.0f, 3.0f, 2.0f), 1e-6f);
        assertEquals(1.0f, WeatherSimulationMath.smoothstep(1.0f, 3.0f, 3.0f), 1e-6f);
        assertEquals(1.0f, WeatherSimulationMath.smoothstep(1.0f, 3.0f, 10.0f), 1e-6f);
    }

    @Test
    void gridSlotHasZeroCollisionsAcrossCameraWindow() {
        int camX = -1537;
        int camZ = 4093;
        int half = WeatherSimulationMath.GRID_HALF;
        int expectedCount = (half * 2 + 1) * (half * 2 + 1);
        Set<Integer> seenSlots = new HashSet<>(expectedCount * 2);

        for (int wz = camZ - half; wz <= camZ + half; wz++) {
            for (int wx = camX - half; wx <= camX + half; wx++) {
                int slot = WeatherSimulationMath.gridSlot(wx, wz);
                assertTrue(slot >= 0 && slot < WeatherSimulationMath.GRID_SIZE * WeatherSimulationMath.GRID_SIZE);
                assertTrue(seenSlots.add(slot), "Slot collision at (" + wx + ", " + wz + ")");
            }
        }
        assertEquals(expectedCount, seenSlots.size());
    }

    @Test
    void variantAtlasUvsAreBoundedInsideUnitSquare() {
        for (int v = 0; v < 16; v++) {
            assertTrue(WeatherSimulationMath.VARIANT_U0[v] > 0.0f);
            assertTrue(WeatherSimulationMath.VARIANT_U0[v] < WeatherSimulationMath.VARIANT_U1[v]);
            assertTrue(WeatherSimulationMath.VARIANT_U1[v] < 1.0f);
            assertTrue(WeatherSimulationMath.VARIANT_V0[v] > 0.0f);
            assertTrue(WeatherSimulationMath.VARIANT_V0[v] < WeatherSimulationMath.VARIANT_V1[v]);
            assertTrue(WeatherSimulationMath.VARIANT_V1[v] < 1.0f);
        }
    }
}
