package com.wish.client.features;

import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CalcataCalculatorTest {

    @Test
    void cumulativeXpMatchesOfficialCatacombsCurveAndOverflow() {
        assertEquals(0.0, CalcataCalculator.getCumulativeXpForLevel(0), 0.001);
        assertEquals(50.0, CalcataCalculator.getCumulativeXpForLevel(1), 0.001);
        assertEquals(125.0, CalcataCalculator.getCumulativeXpForLevel(2), 0.001);
        assertEquals(569_809_640.0, CalcataCalculator.getCumulativeXpForLevel(50), 0.001);
        assertEquals(769_809_640.0, CalcataCalculator.getCumulativeXpForLevel(51), 0.001);
        assertEquals(969_809_640.0, CalcataCalculator.getCumulativeXpForLevel(52), 0.001);
        assertEquals(87.5, CalcataCalculator.getCumulativeXpForLevel(1.5), 0.001);

        assertEquals(50.0, CalcataCalculator.getLevelForXp(569_809_640.0), 0.0001);
        assertEquals(51.5, CalcataCalculator.getLevelForXp(869_809_640.0), 0.0001);
    }

    @Test
    void parseFloorHandlesRegularMasterEntranceAndInvalidTokens() {
        assertEquals(CalcataCalculator.DungeonFloor.ENTRANCE, CalcataCalculator.DungeonFloor.parseFloor("e"));
        assertEquals(CalcataCalculator.DungeonFloor.ENTRANCE, CalcataCalculator.DungeonFloor.parseFloor("Entrance"));
        assertEquals(CalcataCalculator.DungeonFloor.F7, CalcataCalculator.DungeonFloor.parseFloor("F7"));
        assertEquals(CalcataCalculator.DungeonFloor.M7, CalcataCalculator.DungeonFloor.parseFloor("m7"));
        assertEquals(CalcataCalculator.DungeonFloor.M1, CalcataCalculator.DungeonFloor.parseFloor("M1"));
        assertNull(CalcataCalculator.DungeonFloor.parseFloor("m8"));
        assertNull(CalcataCalculator.DungeonFloor.parseFloor("f0"));
        assertNull(CalcataCalculator.DungeonFloor.parseFloor("Sorakka"));
        assertNull(CalcataCalculator.DungeonFloor.parseFloor(null));
    }

    @Test
    void parseCommandArgsSupportsFlexibleOptionalFloorAndPlayer() {
        var full = CalcataCalculator.parseCommandArgs("Party > [MVP+] Sender: !calcata 50 m7 Sorakka", "Sender");
        assertNull(full.errorMessage());
        assertEquals(50.0, full.targetLevel(), 0.001);
        assertEquals(CalcataCalculator.DungeonFloor.M7, full.requestedFloor());
        assertEquals("Sorakka", full.targetPlayer());

        var noPlayer = CalcataCalculator.parseCommandArgs("Party > Sender: !calcata 45 f7", "Sender");
        assertNull(noPlayer.errorMessage());
        assertEquals(45.0, noPlayer.targetLevel(), 0.001);
        assertEquals(CalcataCalculator.DungeonFloor.F7, noPlayer.requestedFloor());
        assertEquals("Sender", noPlayer.targetPlayer());

        var levelAndPlayerOnly = CalcataCalculator.parseCommandArgs("Party > Sender: !calcata 48.5 OtherGuy", "Sender");
        assertNull(levelAndPlayerOnly.errorMessage());
        assertEquals(48.5, levelAndPlayerOnly.targetLevel(), 0.001);
        assertNull(levelAndPlayerOnly.requestedFloor());
        assertEquals("OtherGuy", levelAndPlayerOnly.targetPlayer());

        var levelOnly = CalcataCalculator.parseCommandArgs("Party > Sender: !calcata 50", "Sender");
        assertNull(levelOnly.errorMessage());
        assertEquals(50.0, levelOnly.targetLevel(), 0.001);
        assertNull(levelOnly.requestedFloor());
        assertEquals("Sender", levelOnly.targetPlayer());

        var swappedOrder = CalcataCalculator.parseCommandArgs("§9Party > §b[MVP+] Sender§f: !calcata\u00A048,5\u00A0OtherGuy\u00A0m6", "Sender");
        assertNull(swappedOrder.errorMessage());
        assertEquals(48.5, swappedOrder.targetLevel(), 0.001);
        assertEquals(CalcataCalculator.DungeonFloor.M6, swappedOrder.requestedFloor());
        assertEquals("OtherGuy", swappedOrder.targetPlayer());

        assertTrue(CalcataCalculator.containsCalcataCommand("Party > Sender: !calcata 50"));
        assertFalse(CalcataCalculator.containsCalcataCommand("Party > Sender: foo!calcata 50"));
        assertFalse(CalcataCalculator.containsCalcataCommand("Party > Sender: !calcata2 50"));

        var invalid = CalcataCalculator.parseCommandArgs("Party > Sender: !calcata", "Sender");
        assertNotNull(invalid.errorMessage());
    }

    @Test
    void resolveHighestFloorPrefersMasterModeThenRegularCompletions() {
        Map<CalcataCalculator.DungeonFloor, Integer> completions = new EnumMap<>(CalcataCalculator.DungeonFloor.class);
        completions.put(CalcataCalculator.DungeonFloor.F7, 150);
        completions.put(CalcataCalculator.DungeonFloor.M5, 12);
        var profile = new CalcataCalculator.CatacombsProfileData(
                "abcd", "Sorakka", "Apple", 100_000_000.0, 7, 5, completions, false, 0, 0, 0.0
        );
        assertEquals(CalcataCalculator.DungeonFloor.M5, CalcataCalculator.resolveHighestFloor(profile));

        var noMaster = new CalcataCalculator.CatacombsProfileData(
                "abcd", "Sorakka", "Apple", 1_000_000.0, 6, -1,
                Map.of(CalcataCalculator.DungeonFloor.F6, 10, CalcataCalculator.DungeonFloor.F5, 30),
                false, 0, 0, 0.0
        );
        assertEquals(CalcataCalculator.DungeonFloor.F6, CalcataCalculator.resolveHighestFloor(noMaster));

        var zeroRuns = new CalcataCalculator.CatacombsProfileData(
                "abcd", "NewPlayer", "Apple", 0.0, -1, -1, Map.of(), false, 0, 0, 0.0
        );
        assertNull(CalcataCalculator.resolveHighestFloor(zeroRuns));
    }

    @Test
    void calculateRunsNeededAutomaticallyAppliesCompletionsRingHecatombBonzoShardAndDerpy() {
        double cata49Xp = CalcataCalculator.getCumulativeXpForLevel(49);
        Map<CalcataCalculator.DungeonFloor, Integer> maxedM7 = Map.of(CalcataCalculator.DungeonFloor.M7, 30);

        var profileMaxed = new CalcataCalculator.CatacombsProfileData(
                "abcd", "Sorakka", "Apple", cata49Xp, 7, 7, maxedM7, false, 0, 0, 0.0
        );
        var resultMaxed = CalcataCalculator.calculateRunsNeeded(profileMaxed, 50, null);
        assertFalse(resultMaxed.alreadyReached());
        assertEquals(CalcataCalculator.DungeonFloor.M7, resultMaxed.floor());
        assertEquals(259L, resultMaxed.runsNeeded());
        assertEquals("Sorakka needs 259 M7 runs to reach Cata 50", CalcataCalculator.formatResponseMessage(resultMaxed));

        var profileZeroM7 = new CalcataCalculator.CatacombsProfileData(
                "abcd", "Sorakka", "Apple", cata49Xp, 7, 6,
                Map.of(CalcataCalculator.DungeonFloor.M6, 20), false, 0, 0, 0.0
        );
        var resultZeroM7 = CalcataCalculator.calculateRunsNeeded(profileZeroM7, 50, CalcataCalculator.DungeonFloor.M7);
        assertTrue(resultZeroM7.runsNeeded() > resultMaxed.runsNeeded());

        var profileGear = new CalcataCalculator.CatacombsProfileData(
                "abcd", "Sorakka", "Apple", cata49Xp, 7, 7, maxedM7, true, 10, 10, 0.0
        );
        assertEquals(212L, CalcataCalculator.calculateRunsNeeded(profileGear, 50, CalcataCalculator.DungeonFloor.M7).runsNeeded());

        var profileDerpy = new CalcataCalculator.CatacombsProfileData(
                "abcd", "Sorakka", "Apple", cata49Xp, 7, 7, maxedM7, true, 10, 10, 0.50
        );
        assertEquals(151L, CalcataCalculator.calculateRunsNeeded(profileDerpy, 50, CalcataCalculator.DungeonFloor.M7).runsNeeded());
    }

    @Test
    void calculateRunsNeededDetectsAlreadyReachedTarget() {
        var profile = new CalcataCalculator.CatacombsProfileData(
                "abcd", "Sorakka", "Apple", 600_000_000.0, 7, 7,
                Map.of(CalcataCalculator.DungeonFloor.M7, 500), true, 10, 10, 0.0
        );
        var result = CalcataCalculator.calculateRunsNeeded(profile, 50, CalcataCalculator.DungeonFloor.M7);
        assertTrue(result.alreadyReached());
        assertEquals(0L, result.runsNeeded());
        assertTrue(CalcataCalculator.formatResponseMessage(result).startsWith("Sorakka is already Cata 50"));
    }

    @Test
    void parseWorkerCatacombsResponseParsesAllBoostsAndRejectsInvalidPayloads() {
        String workerJson = """
                {
                  "ok": true,
                  "cached": true,
                  "data": {
                    "uuid": "01139046dbc3410b8d67cba5ce9fc6ed",
                    "username": "Sorakka",
                    "profileName": "Apple",
                    "catacombsXp": 453559640,
                    "highestRegularFloor": 7,
                    "highestMasterFloor": 7,
                    "hasExpertRing": true,
                    "scarfAccessoryTier": 3,
                    "hecatombLevel": 10,
                    "bonzoShardLevel": 7,
                    "catacombsGraduateLevel": 10,
                    "mayorXpBonusRatio": 0.5,
                    "classXp": {
                      "archer": 400000000,
                      "berserk": 350000000,
                      "healer": 250000000,
                      "mage": 500000000,
                      "tank": 300000000
                    },
                    "classPerks": {
                      "archer": 5,
                      "berserk": 4,
                      "healer": 0,
                      "mage": 3,
                      "tank": 2
                    },
                    "completions": {
                      "e": 2,
                      "f7": 250,
                      "m7": 80
                    }
                  }
                }
                """;
        var parsed = CalcataCalculator.parseWorkerCatacombsResponse(workerJson);
        assertNotNull(parsed);
        assertEquals("Sorakka", parsed.username());
        assertEquals(453_559_640.0, parsed.catacombsXp(), 0.01);
        assertEquals(80, parsed.completions().get(CalcataCalculator.DungeonFloor.M7));
        assertTrue(parsed.hasExpertRing());
        assertEquals(3, parsed.scarfAccessoryTier());
        assertEquals(10, parsed.hecatombLevel());
        assertEquals(7, parsed.bonzoShardLevel());
        assertEquals(10, parsed.catacombsGraduateLevel());
        assertEquals(0.5, parsed.mayorXpBonusRatio(), 0.001);
        assertEquals(400_000_000.0, parsed.classXp().get(CalcataCalculator.DungeonClass.ARCHER), 0.01);
        assertEquals(5, parsed.classPerkLevels().get(CalcataCalculator.DungeonClass.ARCHER));
        assertEquals(CalcataCalculator.DungeonFloor.M7, CalcataCalculator.resolveHighestFloor(parsed));

        assertNull(CalcataCalculator.parseWorkerCatacombsResponse("{\"ok\":false,\"error\":\"nope\"}"));
    }
}
