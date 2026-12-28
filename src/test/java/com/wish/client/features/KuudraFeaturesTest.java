package com.wish.client.features;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KuudraFeaturesTest {

    @Test
    void computesServerLagAndFormatsDuration() {
        assertEquals(1500L, KuudraLagTracker.computeServerLagMs(12000L, 10000L, 500L));
        assertEquals(0L, KuudraLagTracker.computeServerLagMs(9500L, 10000L, 0L));
        assertEquals("2.45s", KuudraLagTracker.formatDuration(2450L));
        assertEquals("1m 5.20s", KuudraLagTracker.formatDuration(65200L));
        assertEquals("0.00s", KuudraLagTracker.formatDuration(-50L));
    }

    @Test
    void detectsKuudraRunStartAndEndMessages() {
        assertTrue(KuudraLagTracker.isRunStartMessage("[NPC] Elle: Okay adventurers, I will go and fish up Kuudra!"));
        assertTrue(KuudraLagTracker.isRunEndMessage("KUUDRA DOWN!"));
        assertTrue(KuudraLagTracker.isRunEndMessage("DEFEAT"));
        assertFalse(KuudraLagTracker.isRunEndMessage("Protect Elle"));
        assertTrue(KuudraLagTracker.isActivePhaseLine("retrieve supplies (2/6)"));
        assertTrue(KuudraLagTracker.isActivePhaseLine("stun kuudra"));
        assertFalse(KuudraLagTracker.isActivePhaseLine("kuudra's hollow (t5)"));
    }

    @Test
    void mapsWorldCoordsAndShadesTerrain() {
        assertEquals(0.0f, KuudraRadarManager.worldToNorm(-101.0, -101.0, 60.0), 0.0001f);
        assertEquals(1.0f, KuudraRadarManager.worldToNorm(50.0, -101.0, 60.0), 0.0001f);
        assertEquals(-1.0f, KuudraRadarManager.worldToNorm(-250.0, -101.0, 60.0), 0.0001f);

        assertEquals("SorakaMa", KuudraRadarManager.abbreviateName("SorakaMain"));
        assertEquals("Elle", KuudraRadarManager.abbreviateName("Elle"));
    }
}
