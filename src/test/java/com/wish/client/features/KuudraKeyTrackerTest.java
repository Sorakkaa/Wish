package com.wish.client.features;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KuudraKeyTrackerTest {

    @Test
    void computesInfernalCostsForBarbarianAndMage() {
        var barb1 = KuudraKeyTracker.computeSummary(1, KuudraKeyTracker.Faction.BARBARIAN, KuudraKeyTracker.KuudraTier.INFERNAL);
        assertEquals(2, barb1.netherStars());
        assertEquals(80, barb1.factionMaterialCount());
        assertEquals("Enchanted Red Sand", barb1.factionMaterialName());
        assertEquals(2_328_000L, barb1.totalCoins());

        var barb10 = KuudraKeyTracker.computeSummary(10, KuudraKeyTracker.Faction.BARBARIAN, KuudraKeyTracker.KuudraTier.INFERNAL);
        assertEquals(20, barb10.netherStars());
        assertEquals(800, barb10.factionMaterialCount());
        assertEquals(23_280_000L, barb10.totalCoins());

        var mage5 = KuudraKeyTracker.computeSummary(5, KuudraKeyTracker.Faction.MAGE, KuudraKeyTracker.KuudraTier.INFERNAL);
        assertEquals(10, mage5.netherStars());
        assertEquals(400, mage5.factionMaterialCount());
        assertEquals("Enchanted Mycelium", mage5.factionMaterialName());
        assertEquals(11_640_000L, mage5.totalCoins());
    }

    @Test
    void computesAllTierCostsCorrectly() {
        assertEquals(2, KuudraKeyTracker.computeSummary(1, KuudraKeyTracker.Faction.BARBARIAN, KuudraKeyTracker.KuudraTier.BASIC).factionMaterialCount());
        assertEquals(155_200L, KuudraKeyTracker.computeSummary(1, KuudraKeyTracker.Faction.BARBARIAN, KuudraKeyTracker.KuudraTier.BASIC).totalCoins());
        assertEquals(6, KuudraKeyTracker.computeSummary(1, KuudraKeyTracker.Faction.BARBARIAN, KuudraKeyTracker.KuudraTier.HOT).factionMaterialCount());
        assertEquals(20, KuudraKeyTracker.computeSummary(1, KuudraKeyTracker.Faction.BARBARIAN, KuudraKeyTracker.KuudraTier.BURNING).factionMaterialCount());
        assertEquals(40, KuudraKeyTracker.computeSummary(1, KuudraKeyTracker.Faction.BARBARIAN, KuudraKeyTracker.KuudraTier.FIERY).factionMaterialCount());
        assertEquals(80, KuudraKeyTracker.computeSummary(1, KuudraKeyTracker.Faction.BARBARIAN, KuudraKeyTracker.KuudraTier.INFERNAL).factionMaterialCount());
        assertEquals(0, KuudraKeyTracker.computeSummary(-3, KuudraKeyTracker.Faction.MAGE, KuudraKeyTracker.KuudraTier.INFERNAL).runsWon());
    }

    @Test
    void detectsTiersAndWinMessagesAndFormatsCoins() {
        assertEquals(KuudraKeyTracker.KuudraTier.INFERNAL, KuudraKeyTracker.KuudraTier.detectFromScoreboardLine("kuudra's hollow (t5)"));
        assertEquals(KuudraKeyTracker.KuudraTier.FIERY, KuudraKeyTracker.KuudraTier.detectFromScoreboardLine("kuudra fiery tier"));
        assertEquals(KuudraKeyTracker.KuudraTier.BURNING, KuudraKeyTracker.KuudraTier.detectFromScoreboardLine("kuudra's hollow (t3)"));
        assertEquals(KuudraKeyTracker.KuudraTier.HOT, KuudraKeyTracker.KuudraTier.detectFromScoreboardLine("hot tier"));
        assertEquals(KuudraKeyTracker.KuudraTier.BASIC, KuudraKeyTracker.KuudraTier.detectFromScoreboardLine("basic (t1)"));
        assertNull(KuudraKeyTracker.KuudraTier.detectFromScoreboardLine("crimson isle"));

        assertTrue(KuudraKeyTracker.isKuudraWinMessage("KUUDRA DOWN!"));
        assertFalse(KuudraKeyTracker.isKuudraWinMessage("Defeat!"));

        assertEquals("2.3M", KuudraKeyTracker.formatCoins(2_328_000L));
        assertEquals("23.3M", KuudraKeyTracker.formatCoins(23_280_000L));
        assertEquals("155k", KuudraKeyTracker.formatCoins(155_200L));
        assertEquals("500", KuudraKeyTracker.formatCoins(500L));

        assertEquals(KuudraKeyTracker.Faction.BARBARIAN, KuudraKeyTracker.detectEmissaryFaction("Barbarian Emissary"));
        assertEquals(KuudraKeyTracker.Faction.MAGE, KuudraKeyTracker.detectEmissaryFaction("Mage Emissary"));
        assertNull(KuudraKeyTracker.detectEmissaryFaction("Random NPC"));

        assertEquals(1, KuudraKeyTracker.parseKuudraKeysBought("You bought Infernal Kuudra Key!"));
        assertEquals(5, KuudraKeyTracker.parseKuudraKeysBought("You purchased 5x Infernal Kuudra Key!"));
        assertEquals(3, KuudraKeyTracker.parseKuudraKeysBought("You bought Kuudra Key x3"));
        assertEquals(0, KuudraKeyTracker.parseKuudraKeysBought("Party > Player: You bought Infernal Kuudra Key!"));
        assertEquals(0, KuudraKeyTracker.parseKuudraKeysBought("Random chat message"));
    }
}
