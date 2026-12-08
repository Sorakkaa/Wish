package com.wish.client.features;

import com.wish.client.features.CalcataCalculator.CatacombsProfileData;
import com.wish.client.features.CalcataCalculator.DungeonFloor;
import com.wish.client.features.CalmCalculator.CollectionMode;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CalmCalculatorTest {

    @Test
    void containsAndParseCommandArgsSupportTiers1Through7AndRejectInvalidTiers() {
        for (int tier = 1; tier <= 7; tier++) {
            assertTrue(CalmCalculator.containsCalmCommand("Party > Sender: !calm" + tier));
            var parsed = CalmCalculator.parseCommandArgs("Party > Sender: !calm" + tier, "Sender");
            assertNull(parsed.errorMessage());
            assertEquals(tier, parsed.tier());
            assertEquals("Sender", parsed.targetPlayer());
            assertEquals(CollectionMode.MASTER, parsed.mode());
        }

        assertFalse(CalmCalculator.containsCalmCommand("Party > Sender: !calm"));
        assertFalse(CalmCalculator.containsCalmCommand("Party > Sender: !calm0"));
        assertFalse(CalmCalculator.containsCalmCommand("Party > Sender: !calm8"));
        assertFalse(CalmCalculator.containsCalmCommand("Party > Sender: !calm12"));
        assertFalse(CalmCalculator.containsCalmCommand("Party > Sender: foo!calm3"));
        assertFalse(CalmCalculator.containsCalmCommand("Party > Sender: !collecdj"));

        var playerOnly = CalmCalculator.parseCommandArgs("Party > Sender: !calm5 Sorakka", "Sender");
        assertNull(playerOnly.errorMessage());
        assertEquals(5, playerOnly.tier());
        assertEquals("Sorakka", playerOnly.targetPlayer());
        assertEquals(CollectionMode.MASTER, playerOnly.mode());

        var modeOnly = CalmCalculator.parseCommandArgs("Party > Sender: !calm3 normal", "Sender");
        assertNull(modeOnly.errorMessage());
        assertEquals(3, modeOnly.tier());
        assertEquals("Sender", modeOnly.targetPlayer());
        assertEquals(CollectionMode.NORMAL, modeOnly.mode());

        var playerThenMode = CalmCalculator.parseCommandArgs("§9Party > §b[MVP+] Sender§f: !calm7\u00A0Ssckay\u00A0nm", "Sender");
        assertNull(playerThenMode.errorMessage());
        assertEquals(7, playerThenMode.tier());
        assertEquals("Ssckay", playerThenMode.targetPlayer());
        assertEquals(CollectionMode.NORMAL, playerThenMode.mode());

        var modeThenPlayer = CalmCalculator.parseCommandArgs("Party > Sender: !calm2 mm Ssckay", "Sender");
        assertNull(modeThenPlayer.errorMessage());
        assertEquals(2, modeThenPlayer.tier());
        assertEquals("Ssckay", modeThenPlayer.targetPlayer());
        assertEquals(CollectionMode.MASTER, modeThenPlayer.mode());

        var tooMany = CalmCalculator.parseCommandArgs("Party > Sender: !calm4 Sorakka master extra", "Sender");
        assertNotNull(tooMany.errorMessage());

        var invalidTier = CalmCalculator.parseCommandArgs("Party > Sender: !calm8 Sorakka", "Sender");
        assertNotNull(invalidTier.errorMessage());
    }

    @Test
    void calculateRemainingCollectionComputesPerFloorRunsInMasterAndNormalMode() {
        Map<DungeonFloor, Integer> completions = new EnumMap<>(DungeonFloor.class);
        completions.put(DungeonFloor.F2, 500);
        completions.put(DungeonFloor.M2, 100);
        completions.put(DungeonFloor.F7, 300);
        completions.put(DungeonFloor.M7, 349);
        completions.put(DungeonFloor.M5, 600);

        var profile = new CatacombsProfileData(
                "abcd", "Ssckay", "Apple", 500_000_000.0, 7, 7, completions, true, 10, 10, 0.0
        );

        var m2 = CalmCalculator.calculateRemainingCollection(profile, 2, CollectionMode.MASTER);
        assertNotNull(m2);
        assertFalse(m2.alreadyCompleted());
        assertEquals(700L, m2.currentPoints());
        assertEquals(150L, m2.runsNeeded());
        assertEquals(
                "Ssckay needs 150 M2 runs to finish Scarf boss collection (700/1,000)",
                CalmCalculator.formatResponseMessage(m2)
        );

        var f2 = CalmCalculator.calculateRemainingCollection(profile, 2, CollectionMode.NORMAL);
        assertNotNull(f2);
        assertEquals(300L, f2.runsNeeded());
        assertEquals(
                "Ssckay needs 300 F2 runs to finish Scarf boss collection (700/1,000)",
                CalmCalculator.formatResponseMessage(f2)
        );

        var m7Singular = CalmCalculator.calculateRemainingCollection(profile, 7, CollectionMode.MASTER);
        assertNotNull(m7Singular);
        assertEquals(1L, m7Singular.runsNeeded());
        assertEquals(
                "Ssckay needs 1 M7 run to finish Necron boss collection (998/1,000)",
                CalmCalculator.formatResponseMessage(m7Singular)
        );

        var m5Done = CalmCalculator.calculateRemainingCollection(profile, 5, CollectionMode.MASTER);
        assertNotNull(m5Done);
        assertTrue(m5Done.alreadyCompleted());
        assertEquals(0L, m5Done.runsNeeded());
        assertEquals(
                "Ssckay already finished Livid boss collection (1,200/1,000)",
                CalmCalculator.formatResponseMessage(m5Done)
        );

        assertNull(CalmCalculator.calculateRemainingCollection(profile, 0, CollectionMode.MASTER));
        assertNull(CalmCalculator.calculateRemainingCollection(profile, 8, CollectionMode.MASTER));
    }
}
