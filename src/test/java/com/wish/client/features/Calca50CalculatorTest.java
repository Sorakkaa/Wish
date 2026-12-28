package com.wish.client.features;

import com.wish.client.features.CalcataCalculator.CatacombsProfileData;
import com.wish.client.features.CalcataCalculator.DungeonClass;
import com.wish.client.features.CalcataCalculator.DungeonFloor;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Calca50CalculatorTest {

    @Test
    void parseCommandArgsSupportsOptionalPlayerAndM7Only() {
        var selfDefault = Calca50Calculator.parseCommandArgs("Party > Sender: !calca50", "Sender");
        assertNull(selfDefault.errorMessage());
        assertEquals("Sender", selfDefault.targetPlayer());

        var playerOnly = Calca50Calculator.parseCommandArgs("Party > Sender: !calca50 Ssckay", "Sender");
        assertNull(playerOnly.errorMessage());
        assertEquals("Ssckay", playerOnly.targetPlayer());

        var typoAlias = Calca50Calculator.parseCommandArgs("§9Party §8> §6[MVP§f++§6] ❀§f: !calac50\u00A0ssckay", "Sorakkaa");
        assertNull(typoAlias.errorMessage());
        assertEquals("ssckay", typoAlias.targetPlayer());

        var redundantM7 = Calca50Calculator.parseCommandArgs("Party > Sender: !calca50 m7 Ssckay", "Sender");
        assertNull(redundantM7.errorMessage());
        assertEquals("Ssckay", redundantM7.targetPlayer());

        var m7Self = Calca50Calculator.parseCommandArgs("Party > Sender: !calca50 m7", "Sender");
        assertNull(m7Self.errorMessage());
        assertEquals("Sender", m7Self.targetPlayer());

        assertTrue(Calca50Calculator.containsCalca50Command("Party > Sender: !calca50"));
        assertTrue(Calca50Calculator.containsCalca50Command("Party > Sender: !calac50 ssckay"));
        assertFalse(Calca50Calculator.containsCalca50Command("Party > Sender: !calca500"));
        assertFalse(Calca50Calculator.containsCalca50Command("Party > Sender: foo!calca50"));

        var otherFloor = Calca50Calculator.parseCommandArgs("Party > Sender: !calca50 f7 Ssckay", "Sender");
        assertNotNull(otherFloor.errorMessage());

        var tooMany = Calca50Calculator.parseCommandArgs("Party > Sender: !calca50 50 m7 Sorakka", "Sender");
        assertNotNull(tooMany.errorMessage());
    }

    @Test
    void classXpPerRunMatchesAdjectilsFormulaIncludingHecatombScarfGraduatePerksAndDerpy() {

        double screenshotBaseline = Calca50Calculator.computeSelectedClassXpPerRun(
                DungeonFloor.M7, 10, 0, 3, 10, 0.0
        );
        assertEquals(390_000.0, screenshotBaseline, 0.01);

        double withPerkMax = Calca50Calculator.computeSelectedClassXpPerRun(
                DungeonFloor.M7, 10, 5, 3, 10, 0.0
        );
        assertEquals(420_000.0, withPerkMax, 0.01);

        double withDerpy = Calca50Calculator.computeSelectedClassXpPerRun(
                DungeonFloor.M7, 10, 5, 3, 10, 0.50
        );
        assertEquals(630_000.0, withDerpy, 0.01);
    }

    @Test
    void simulationDistributesActiveAndPassiveClassXpUntilCa50() {
        double level50 = Calca50Calculator.TARGET_CA50_XP;
        Map<DungeonClass, Double> classXp = new EnumMap<>(DungeonClass.class);
        classXp.put(DungeonClass.ARCHER, level50);
        classXp.put(DungeonClass.BERSERK, level50 - 390_000.0);
        classXp.put(DungeonClass.HEALER, level50 - 97_500.0);
        classXp.put(DungeonClass.MAGE, level50);
        classXp.put(DungeonClass.TANK, level50 - 97_500.0);

        var profile = new CatacombsProfileData(
                "abcd", "Sorakka", "Apple", level50, 7, 7,
                Map.of(DungeonFloor.M7, 100), true, 10, 10, 0.0,
                classXp, 3, 10, Map.of()
        );

        var result = Calca50Calculator.calculateRunsToCa50(profile, DungeonFloor.M7);
        assertNotNull(result);
        assertFalse(result.alreadyReached());
        assertEquals(1L, result.totalRuns());
        assertEquals(Map.of(DungeonClass.BERSERK, 1L), result.runsPerClass());
        assertEquals(
                "Sorakka needs 1 M7 run to reach Class Avg 50 (1 Bers)",
                Calca50Calculator.formatResponseMessage(result)
        );
    }

    @Test
    void simulationMatchesBalancedMultiClassRunsAndFormatting() {
        double level50 = Calca50Calculator.TARGET_CA50_XP;
        Map<DungeonClass, Double> classXp = new EnumMap<>(DungeonClass.class);
        for (DungeonClass cls : DungeonClass.values()) {
            classXp.put(cls, level50 - 780_000.0);
        }

        var profile = new CatacombsProfileData(
                "abcd", "Sorakka", "Apple", level50, 7, 7,
                Map.of(DungeonFloor.M7, 100), true, 10, 10, 0.0,
                classXp, 3, 10, Map.of()
        );

        var result = Calca50Calculator.calculateRunsToCa50(profile, DungeonFloor.M7);
        assertNotNull(result);
        assertEquals(5L, result.totalRuns());
        assertEquals(
                "Sorakka needs 5 M7 runs to reach Class Avg 50 (1 Arch, 1 Bers, 1 Heal, 1 Mage, 1 Tank)",
                Calca50Calculator.formatResponseMessage(result)
        );
    }

    @Test
    void simulationHandlesAlreadyClassAverage50() {
        double level50 = Calca50Calculator.TARGET_CA50_XP;
        Map<DungeonClass, Double> maxedClasses = Map.of(
                DungeonClass.ARCHER, level50 + 5_000_000.0,
                DungeonClass.BERSERK, level50,
                DungeonClass.HEALER, level50,
                DungeonClass.MAGE, level50 + 100_000.0,
                DungeonClass.TANK, level50
        );
        var profile = new CatacombsProfileData(
                "abcd", "Sorakka", "Apple", level50, 7, 7,
                Map.of(DungeonFloor.M7, 1000), true, 10, 10, 0.0,
                maxedClasses, 3, 10, Map.of()
        );
        var result = Calca50Calculator.calculateRunsToCa50(profile, DungeonFloor.M7);
        assertNotNull(result);
        assertTrue(result.alreadyReached());
        assertEquals(0L, result.totalRuns());
        assertEquals("Sorakka is already Class Avg 50", Calca50Calculator.formatResponseMessage(result));
    }
}
