package com.wish.client.features;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KuudraManagerTest {

    @Test
    void detectsKuudraScoreboardLines() {
        assertTrue(KuudraManager.isKuudraScoreboardLine("⏣ kuudra's hollow (t5)"));
        assertTrue(KuudraManager.isKuudraScoreboardLine("⏣ kuudra’s hollow"));
        assertTrue(KuudraManager.isKuudraScoreboardLine("retrieve supplies (3/6)"));
        assertTrue(KuudraManager.isKuudraScoreboardLine("build ballista (42%)"));
        assertTrue(KuudraManager.isKuudraScoreboardLine("fuel ballista"));
        assertTrue(KuudraManager.isKuudraScoreboardLine("stun kuudra"));
        assertTrue(KuudraManager.isKuudraScoreboardLine("defeat kuudra"));
        assertFalse(KuudraManager.isKuudraScoreboardLine("⏣ crimson isle"));
        assertFalse(KuudraManager.isKuudraScoreboardLine("⏣ the catacombs (m7)"));
        assertFalse(KuudraManager.isKuudraScoreboardLine(""));
        assertFalse(KuudraManager.isKuudraScoreboardLine(null));
    }

    @Test
    void detectsKuudraTabLines() {
        assertTrue(KuudraManager.isKuudraTabLine("area: kuudra's hollow"));
        assertTrue(KuudraManager.isKuudraTabLine("kuudra’s hollow (t5)"));
        assertFalse(KuudraManager.isKuudraTabLine("area: crimson isle"));
        assertFalse(KuudraManager.isKuudraTabLine(null));
    }

    @Test
    void parsesAndSanitizesLavaColorHex() {
        assertEquals(0xFF00AA, KuudraManager.parseLavaRgb("#FF00AA"));
        assertEquals("#FF00AA", KuudraManager.sanitizeLavaColorHex("#ff00aa"));
        assertEquals(KuudraManager.DEFAULT_LAVA_RGB, KuudraManager.parseLavaRgb("invalid"));
        assertEquals(KuudraManager.DEFAULT_LAVA_RGB, KuudraManager.parseLavaRgb("#FFF"));
        assertEquals(KuudraManager.DEFAULT_LAVA_COLOR, KuudraManager.sanitizeLavaColorHex(null));
    }

    @Test
    void clampsAlphaAndPacksArgb() {
        assertEquals(KuudraManager.MIN_LAVA_ALPHA, KuudraManager.clampLavaAlpha(0.0f));
        assertEquals(KuudraManager.MAX_LAVA_ALPHA, KuudraManager.clampLavaAlpha(2.5f));
        assertEquals(KuudraManager.DEFAULT_LAVA_ALPHA, KuudraManager.clampLavaAlpha(Float.NaN));
        assertEquals(0x80123456, KuudraManager.packArgb(0x123456, 0.5f));
        assertEquals(0xFFABCDEF, KuudraManager.packArgb(0xABCDEF, 1.0f));
    }
}
