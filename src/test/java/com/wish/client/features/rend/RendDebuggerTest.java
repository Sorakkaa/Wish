package com.wish.client.features.rend;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RendDebuggerTest {

    @Test
    void skyBlockItemParserDetectsRendAndDuplex() {
        var bone = SkyBlockItemParser.fromRawAttributes(
                "BONE_BOOMERANG", "uuid-1", "Bonemerang", "minecraft:bone",
                Map.of("ultimate_rend", 5, "overload", 5)
        );
        assertTrue(bone.isBonemerang());
        assertTrue(bone.hasUltimateRend());
        assertEquals(5, bone.getRendLevel());
        assertFalse(bone.hasUltimateDuplex());
        assertTrue(bone.formatSummary().contains("Rend 5"));

        var duplexTerm = SkyBlockItemParser.fromRawAttributes(
                "TERMINATOR", "uuid-2", "Hasty Terminator", "minecraft:bow",
                Map.of("ULTIMATE_DUPLEX", 5)
        );
        assertTrue(duplexTerm.isTerminator());
        assertTrue(duplexTerm.isBowLike());
        assertTrue(duplexTerm.hasUltimateDuplex());
        assertFalse(duplexTerm.hasUltimateRend());
        assertTrue(duplexTerm.formatSummary().contains("Duplex 5"));

        var starredBone = SkyBlockItemParser.fromRawAttributes(
                "STARRED_BONE_BOOMERANG", "uuid-3", "Bonemerang", "minecraft:bone",
                Map.of("ultimate_rend", 5)
        );
        assertTrue(starredBone.isBonemerang());
        assertTrue(starredBone.formatSummary().contains("Bone Rend 5"));

        var starredTerm = SkyBlockItemParser.fromRawAttributes(
                "STARRED_TERMINATOR", "uuid-4", "Terminator", "minecraft:bow",
                Map.of("ultimate_rend", 5)
        );
        assertTrue(starredTerm.isTerminator());
        assertTrue(starredTerm.formatSummary().contains("Term Rend 5"));

        var starredIceSpray = SkyBlockItemParser.fromRawAttributes(
                "STARRED_ICE_SPRAY_WAND", "uuid-5", "Ice Spray Wand", "minecraft:stick",
                Map.of()
        );
        assertTrue(starredIceSpray.isIceSpray());
        assertTrue(starredIceSpray.isBackboneHoldWeapon());

        var pitchforkNoSwarm = SkyBlockItemParser.fromRawAttributes(
                "POLTERGEIST_PITCHFORK", "uuid-6", "Poltergeist Pitchfork", "minecraft:iron_shovel",
                Map.of()
        );
        assertTrue(pitchforkNoSwarm.isBackboneHoldWeapon());

        var pitchforkSwarm = SkyBlockItemParser.fromRawAttributes(
                "POLTERGEIST_PITCHFORK", "uuid-7", "Poltergeist Pitchfork", "minecraft:iron_shovel",
                Map.of("ultimate_swarm", 5)
        );
        assertTrue(pitchforkSwarm.isBackboneHoldWeapon());

        var swarmSword = SkyBlockItemParser.fromRawAttributes(
                "DARK_CLAYMORE", "uuid-8", "Dark Claymore", "minecraft:diamond_sword",
                Map.of("ultimate_swarm", 5)
        );
        assertTrue(swarmSword.isBackboneHoldWeapon());

        var aotvNoSwarm = SkyBlockItemParser.fromRawAttributes(
                "ASPECT_OF_THE_VOID", "uuid-9", "Aspect of the Void", "minecraft:diamond_shovel",
                Map.of()
        );
        assertFalse(aotvNoSwarm.isBackboneHoldWeapon());
    }

    @Test
    void kuudraTrackerComputesGeometryCorrectly() {
        KuudraTracker.KuudraState kuudra = new KuudraTracker.KuudraState(
                true, 1, 30, 240_000_000f, 240_000_000f,
                0.0, 20.0, 0.0,
                -8.0, 12.0, -8.0,
                8.0, 28.0, 8.0,
                "LEFT"
        );

        var centered = KuudraTracker.computePositionMetrics(
                0.0, 20.0, 14.0,
                0.0, 21.6, 14.0,
                0.0, 0.0, -1.0,
                kuudra
        );
        assertTrue(centered.valid());
        assertEquals(14.0, centered.distanceToCenter(), 0.01);
        assertEquals(6.0, centered.distanceToSurface(), 0.01);
        assertEquals(0.0, centered.deltaY(), 0.01);
        assertTrue(centered.lookAngleDeg() < 10.0);
        assertFalse(centered.isOutOfPullRange());
        assertFalse(centered.offCenterAngle());

        var farOff = KuudraTracker.computePositionMetrics(
                0.0, 10.0, 30.0,
                0.0, 11.6, 30.0,
                1.0, 0.0, 0.0,
                kuudra
        );
        assertTrue(farOff.isOutOfPullRange());
        assertTrue(farOff.offCenterAngle());
        assertTrue(farOff.tooLowInLava());
    }

    @Test
    void parsersHandleHypixelTabChatAndActionBar() {
        assertEquals(2450.0, RendDiagnosticAnalyzer.parseStrengthFromTabLine("\u00A7cStrength: \u00A7c\u27412,450"), 0.001);
        assertEquals(1850.0, RendDiagnosticAnalyzer.parseCritDamageFromTabLine("\u00A79Crit Damage: \u00A79\u26201,850%"), 0.001);

        assertFalse(RendDiagnosticAnalyzer.isRendDamageChat("Party > Mate: rend 140M"));
        assertFalse(RendDiagnosticAnalyzer.isRendDamageChat("Player: pulled for 100M damage"));

        assertFalse(RendDiagnosticAnalyzer.isRendDamageChatForPlayer(
                "[PhantomAddons] Timeless_rl pulled for 45.1M damage at 7.42s!",
                "Sorakkaa", "[MVP++] Friren the Slayer"
        ));
        assertTrue(RendDiagnosticAnalyzer.isRendDamageChatForPlayer(
                "[PhantomAddons] Paper_Flany and Friren the Slayer pulled for 216.6M damage at 7.78s!",
                "Sorakkaa", "[MVP++] Friren the Slayer"
        ));
        assertTrue(RendDiagnosticAnalyzer.isRendDamageChatForPlayer(
                "[PhantomAddons] Sorakkaa pulled for 180.5M damage at 7.50s!",
                "Sorakkaa", ""
        ));
        assertTrue(RendDiagnosticAnalyzer.isRendDamageChatForPlayer(
                "You pulled for 150M damage!",
                "Sorakkaa", ""
        ));
        assertFalse(RendDiagnosticAnalyzer.isRendDamageChatForPlayer(
                "Party > [MVP++] Sorakkaa: pulled for 100M damage",
                "Sorakkaa", ""
        ));

        assertEquals(316_938_850L, KuudraTracker.parseDamageHologramValue("316,938,850"));
        assertEquals("316.9M", KuudraTracker.formatCompactDamage(316_938_850L));
        assertEquals(142_500_000L, KuudraTracker.parseDamageHologramValue("\u2727142.5M\u2727"));

        assertEquals("[Lvl 100] Blaze", RendDiagnosticAnalyzer.parsePetFromTabLine("\u00A77[Lvl 100] \u00A76Blaze"));
        assertEquals("T3!", RendDiagnosticAnalyzer.parseTerrorStacks("4,973/5,616\u2764   181\u2748   T3!   1,585/1,585\u270E"));
        assertEquals("T2", RendDiagnosticAnalyzer.parseTerrorStacks("650/650\u2764  T2  1,241/1,340\u270E"));
        assertEquals(625, RendDiagnosticAnalyzer.parseRagnarockStrength("You buffed yourself for +625 Strength!"));
        assertEquals(-1, RendDiagnosticAnalyzer.parseRagnarockStrength("You buffed yourself for +100\uE00D Strength"));
        assertEquals(100, RendDiagnosticAnalyzer.parseSotbStrength("You buffed yourself for +100\uE00D Strength"));
        assertTrue(RendDiagnosticAnalyzer.isRagnarockCastingActionBar("4,912/5,616\u2764  T2  CASTING"));
        assertFalse(RendDiagnosticAnalyzer.isRagnarockCastingActionBar("4,912/5,616\u2764  T2  1,585/1,585\u270E"));
        assertTrue(RendDiagnosticAnalyzer.isReaperSetName("Kuudra Reaper"));
        assertTrue(RendDiagnosticAnalyzer.isToxicArrowPoisonChat("Moved 32 Toxic Arrow Poison from your Sacks to your inventory."));
        assertEquals("[Lvl 100] Blaze", RendDiagnosticAnalyzer.parsePetChangeChat("Autopet equipped your [Lvl 100] Blaze! VIEW RULE"));
        assertEquals("Loadout 10", RendDiagnosticAnalyzer.parseEquippedSet("You equipped Loadout 10!"));
        assertTrue(RendDiagnosticAnalyzer.isRagnarockCancelledChat("Your Ragnarock was cancelled!"));
        assertFalse(RendDiagnosticAnalyzer.isRagnarockCancelledChat("You buffed yourself for +625 Strength!"));
        assertTrue(RendDiagnosticAnalyzer.isMysticalForceError("A mystical force in this chamber prevents you from using that ability!"));
        assertTrue(RendDiagnosticAnalyzer.isCommandCooldownError("Command Failed: This command is on cooldown! Try again in about a second!"));
        assertFalse(RendDiagnosticAnalyzer.isCommandCooldownError("You equipped Kuudra Rend!"));
        assertEquals("LEFT", RendDiagnosticAnalyzer.parseSpawnDirection("LEFT!"));
        assertTrue(RendDiagnosticAnalyzer.isWardrobeOrLoadoutTitle("(1/3) Loadouts"));
    }

    @Test
    void kuudraTrackerComputesDirectionalCameraHints() {
        KuudraTracker.KuudraState kuudra = new KuudraTracker.KuudraState(
                true, 1, 30, 240_000_000f, 240_000_000f,
                0.0, 20.0, 0.0,
                -8.0, 12.0, -8.0,
                8.0, 28.0, 8.0,
                "LEFT"
        );

        var lookingDown = KuudraTracker.computePositionMetrics(
                0.0, 20.0, 14.0,
                0.0, 20.0, 14.0,
                0.0, -0.5, -0.866,
                kuudra
        );
        assertTrue(lookingDown.pitchDeltaDeg() > 20.0);
        assertTrue(lookingDown.formatCameraDirectionHint().contains("UP"));
        assertEquals("UP", lookingDown.formatShortCameraArrow());

        var lookingUp = KuudraTracker.computePositionMetrics(
                0.0, 20.0, 14.0,
                0.0, 20.0, 14.0,
                0.0, 0.5, -0.866,
                kuudra
        );
        assertTrue(lookingUp.pitchDeltaDeg() < -20.0);
        assertTrue(lookingUp.formatCameraDirectionHint().contains("DOWN"));
        assertEquals("DOWN", lookingUp.formatShortCameraArrow());

        var lookingLeft = KuudraTracker.computePositionMetrics(
                0.0, 20.0, 14.0,
                0.0, 20.0, 14.0,
                -0.5, 0.0, -0.866,
                kuudra
        );
        assertTrue(lookingLeft.yawDeltaDeg() > 20.0);
        assertTrue(lookingLeft.formatCameraDirectionHint().contains("RIGHT"));
        assertEquals("RIGHT", lookingLeft.formatShortCameraArrow());

        var lookingRight = KuudraTracker.computePositionMetrics(
                0.0, 20.0, 14.0,
                0.0, 20.0, 14.0,
                0.5, 0.0, -0.866,
                kuudra
        );
        assertTrue(lookingRight.yawDeltaDeg() < -20.0);
        assertTrue(lookingRight.formatCameraDirectionHint().contains("LEFT"));
        assertEquals("LEFT", lookingRight.formatShortCameraArrow());
    }

    @Test
    void analyzerConfirmsSuccessfulRendPullAndOptimalTip() {
        var rendBone = SkyBlockItemParser.fromRawAttributes("BONE_BOOMERANG", "1", "Bonemerang", "minecraft:bone", Map.of("ultimate_rend", 5));
        var rendTerm = SkyBlockItemParser.fromRawAttributes("TERMINATOR", "2", "Terminator", "minecraft:bow", Map.of("ultimate_rend", 5));
        var goodPos = new KuudraTracker.PositionMetrics(true, 14.0, 5.5, 0.5, 6.0, false, false, false, 0.0, 0.0);

        var data = new RendDiagnosticAnalyzer.RendAttemptData(
                "LEFT", rendBone, rendTerm, SkyBlockItemParser.ParsedItem.EMPTY,
                620L, 420L, "Loadout 10", false,
                0, 780L,
                true, 625, true, 100, true, true,
                "[Lvl 200] Golden Dragon", "T3!", 6,
                false, false, goodPos, goodPos,
                240_000_000f, 240_000_000f, 50_000_000f,
                false, "", 316_938_850L, 2450.0, 1850.0, -1.0, -1.0, false, "Post-pull window finished",
                true, true,
                List.of(new RendTimelineEvent(0L, RendTimelineEvent.Severity.OK, RendTimelineEvent.Category.BONE_THROW, "Bonemerang", ""))
        );

        var report = RendDiagnosticAnalyzer.analyze(data);
        assertTrue(report.pullSucceeded());
        assertTrue(report.probableCause().isEmpty());
        assertTrue(report.chatLines().get(0).contains("(316.9M)"));
        assertTrue(report.chatLines().stream().anyMatch(l -> l.contains("Buffs:") && l.contains("Rag") && !l.contains("Rag(+625)") && l.contains("SOTB") && !l.contains("SOTB(+100)")));
        assertTrue(report.chatLines().stream().anyMatch(l -> l.contains("Stats:") && l.contains("2,450") && l.contains("1,850%") && !l.contains("\u2623")));
        assertFalse(report.chatLines().stream().anyMatch(l -> l.contains("0.00s")));
        assertTrue(report.chatLines().stream().anyMatch(l -> l.contains("Optimal timing, camera & pos")));
    }

    @Test
    void analyzerOutputsCleanTipsWithDirectionalCameraAndPositionAndPracticeMode() {
        var rendBone = SkyBlockItemParser.fromRawAttributes("BONE_BOOMERANG", "1", "Bonemerang", "minecraft:bone", Map.of("ultimate_rend", 5));
        var rendTerm = SkyBlockItemParser.fromRawAttributes("TERMINATOR", "2", "Terminator", "minecraft:bow", Map.of("ultimate_rend", 5));

        var highAndOffPos = new KuudraTracker.PositionMetrics(true, 18.0, 8.2, 5.5, 34.0, false, false, true, 22.0, 15.0);
        var highAttempt = new RendDiagnosticAnalyzer.RendAttemptData(
                "RIGHT", rendBone, rendTerm, SkyBlockItemParser.ParsedItem.EMPTY,
                600L, 500L, "Loadout 10", false,
                0, 750L,
                false, 0, true, 100, false, true,
                "[Lvl 200] Golden Dragon", "T3!", 4,
                false, false, highAndOffPos, highAndOffPos,
                240_000_000f, 240_000_000f, 240_000_000f,
                false, "", -1L, -1.0, -1.0, -1.0, -1.0, false, "Post-pull window finished",
                true, true,
                List.of(new RendTimelineEvent(0L, RendTimelineEvent.Severity.OK, RendTimelineEvent.Category.BONE_THROW, "Bonemerang", ""))
        );
        var highReport = RendDiagnosticAnalyzer.analyze(highAttempt);
        assertFalse(highReport.pullSucceeded());
        assertTrue(highReport.probableCause().contains("Cam UP (+22\u00B0) & RIGHT (15\u00B0)"));
        assertTrue(highReport.chatLines().stream().anyMatch(l -> l.contains("Buffs:")));
        assertFalse(highReport.chatLines().stream().anyMatch(l -> l.contains("0.00s")));
        assertTrue(highReport.chatLines().stream().anyMatch(l -> l.contains("Cam UP (+22\u00B0) & RIGHT (15\u00B0)")));
        assertTrue(highReport.chatLines().stream().anyMatch(l -> l.contains("Move closer")));
        assertTrue(highReport.chatLines().stream().anyMatch(l -> l.contains("Go lower")));
        assertTrue(highReport.chatLines().stream().anyMatch(l -> l.contains("Missing buffs: Rag, Reaper")));

        var lowPos = new KuudraTracker.PositionMetrics(true, 14.0, 5.0, -5.0, 10.0, false, false, false, 0.0, 0.0);
        var practiceClean = new RendDiagnosticAnalyzer.RendAttemptData(
                "", rendBone, rendTerm, SkyBlockItemParser.ParsedItem.EMPTY,
                600L, 500L, "Loadout 10", false,
                0, 750L,
                true, 625, true, 100, true, true,
                "[Lvl 100] Blaze", "T2", 4,
                false, false, lowPos, lowPos,
                -1f, -1f, -1f,
                false, "", -1L, -1.0, -1.0, -1.0, -1.0, false, "Post-pull window finished",
                true, true, List.of()
        );
        var practiceReport = RendDiagnosticAnalyzer.analyze(practiceClean);
        assertTrue(practiceReport.pullSucceeded());
        assertTrue(practiceReport.chatLines().get(0).contains("Practice Pull OK"));
        assertTrue(practiceReport.chatLines().stream().anyMatch(l -> l.contains("Go higher")));

        var duplexTerm = SkyBlockItemParser.fromRawAttributes("TERMINATOR", "3", "Terminator", "minecraft:bow", Map.of("ultimate_duplex", 5));
        var practiceDuplex = new RendDiagnosticAnalyzer.RendAttemptData(
                "", rendBone, duplexTerm, SkyBlockItemParser.ParsedItem.EMPTY,
                600L, 500L, "Loadout 10", false,
                0, 750L,
                true, 625, true, 100, true, true,
                "[Lvl 100] Blaze", "T2", 4,
                false, false, lowPos, lowPos,
                -1f, -1f, -1f,
                false, "", -1L, -1.0, -1.0, -1.0, -1.0, false, "Post-pull window finished",
                true, true, List.of()
        );
        var practiceDuplexReport = RendDiagnosticAnalyzer.analyze(practiceDuplex);
        assertFalse(practiceDuplexReport.pullSucceeded());
        assertTrue(practiceDuplexReport.probableCause().toLowerCase().contains("duplex"));
    }

    @Test
    void analyzerAllowsRealisticSwapAndPullTimingRelativeToBackbone() {
        var rendBone = SkyBlockItemParser.fromRawAttributes("STARRED_BONE_BOOMERANG", "1", "Bonemerang", "minecraft:bone", Map.of("ultimate_rend", 5));
        var rendTerm = SkyBlockItemParser.fromRawAttributes("STARRED_TERMINATOR", "2", "Terminator", "minecraft:bow", Map.of("ultimate_rend", 5));
        var goodPos = new KuudraTracker.PositionMetrics(true, 14.0, 5.5, 0.0, 5.0, false, false, false, 0.0, 0.0);

        var normalTiming = new RendDiagnosticAnalyzer.RendAttemptData(
                "", rendBone, rendTerm, SkyBlockItemParser.ParsedItem.EMPTY,
                1500L, 1180L, "Kuudra Rend", false,
                0, 1999L,
                true, 625, true, 100, true, true,
                "[Lvl 200] Golden Dragon", "T3!", 5,
                false, false, goodPos, goodPos,
                -1f, -1f, -1f,
                false, "", -1L, -1.0, -1.0, -1.0, -1.0, false, "Post-pull window finished",
                true, true, List.of()
        );
        var normalReport = RendDiagnosticAnalyzer.analyze(normalTiming);
        assertTrue(normalReport.pullSucceeded());
        assertFalse(normalReport.chatLines().stream().anyMatch(l -> l.contains("Swap faster")));
        assertFalse(normalReport.chatLines().stream().anyMatch(l -> l.contains("Pull faster")));

        var slowPull = new RendDiagnosticAnalyzer.RendAttemptData(
                "", rendBone, rendTerm, SkyBlockItemParser.ParsedItem.EMPTY,
                1500L, 1180L, "Kuudra Rend", false,
                0, 2450L,
                true, 625, true, 100, true, true,
                "[Lvl 200] Golden Dragon", "T3!", 5,
                false, false, goodPos, goodPos,
                -1f, -1f, -1f,
                false, "", -1L, -1.0, -1.0, -1.0, -1.0, false, "Post-pull window finished",
                true, true, List.of()
        );
        var slowReport = RendDiagnosticAnalyzer.analyze(slowPull);
        assertTrue(slowReport.chatLines().stream().anyMatch(l -> l.contains("Pull faster (+950ms -> <800ms)")));
    }

    @Test
    void analyzerFlagsSlowGdragPetSwapAndStatsBelowBest() {
        var rendBone = SkyBlockItemParser.fromRawAttributes("STARRED_BONE_BOOMERANG", "1", "Bonemerang", "minecraft:bone", Map.of("ultimate_rend", 5));
        var rendTerm = SkyBlockItemParser.fromRawAttributes("STARRED_TERMINATOR", "2", "Terminator", "minecraft:bow", Map.of("ultimate_rend", 5));
        var goodPos = new KuudraTracker.PositionMetrics(true, 14.0, 5.5, 0.0, 5.0, false, false, false, 0.0, 0.0);

        var lateGdrag = new RendDiagnosticAnalyzer.RendAttemptData(
                "", rendBone, rendTerm, SkyBlockItemParser.ParsedItem.EMPTY,
                1500L, 1100L, "Kuudra Rend", false,
                0, 1800L,
                true, 625, true, 100, true, true,
                "[Lvl 100] Ankylosaurus", "T3!", 5,
                false, false, goodPos, goodPos,
                -1f, -1f, -1f,
                false, "", 250_000_000L, 2100.0, 1650.0,
                2500.0, 1900.0,
                false, "Post-pull window finished",
                true, true, List.of()
        );
        var lateReport = RendDiagnosticAnalyzer.analyze(lateGdrag);
        assertTrue(lateReport.chatLines().stream().anyMatch(l -> l.contains("Wrong pet ([Lvl 100] Ankylosaurus -> GDrag)")));
        assertFalse(lateReport.chatLines().stream().anyMatch(l -> l.contains("Stats below Best")));
        assertFalse(lateReport.chatLines().stream().anyMatch(l -> l.contains("(-400)")));

        var gdragBelowBest = new RendDiagnosticAnalyzer.RendAttemptData(
                "", rendBone, rendTerm, SkyBlockItemParser.ParsedItem.EMPTY,
                1500L, 1100L, "Kuudra Rend", false,
                0, 1800L,
                true, 625, true, 100, true, true,
                "[Lvl 200] Golden Dragon", "T3!", 5,
                false, false, goodPos, goodPos,
                -1f, -1f, -1f,
                false, "", 250_000_000L, 2100.0, 1650.0,
                2500.0, 1900.0,
                false, "Post-pull window finished",
                true, true, List.of()
        );
        var bestReport = RendDiagnosticAnalyzer.analyze(gdragBelowBest);
        assertTrue(bestReport.chatLines().stream().anyMatch(l -> l.contains("Stats:") && l.contains("(-400)") && l.contains("(-250%)")));
        assertTrue(bestReport.chatLines().stream().anyMatch(l -> l.contains("Stats below Best") && l.contains("Str -400") && l.contains("CD -250%")));
    }

    @Test
    void analyzerDiagnosesDuplexWeaponAndLateArmorSwap() {
        var rendBone = SkyBlockItemParser.fromRawAttributes("BONE_BOOMERANG", "1", "Bonemerang", "minecraft:bone", Map.of("ultimate_rend", 5));
        var duplexTerm = SkyBlockItemParser.fromRawAttributes("TERMINATOR", "2", "Terminator", "minecraft:bow", Map.of("ultimate_duplex", 5));
        var rendTerm = SkyBlockItemParser.fromRawAttributes("TERMINATOR", "3", "Terminator", "minecraft:bow", Map.of("ultimate_rend", 5));
        var goodPos = new KuudraTracker.PositionMetrics(true, 14.0, 5.5, 0.0, 5.0, false, false, false, 0.0, 0.0);

        var duplexAttempt = new RendDiagnosticAnalyzer.RendAttemptData(
                "LEFT", rendBone, duplexTerm, SkyBlockItemParser.ParsedItem.EMPTY,
                600L, 450L, "Loadout 10", false,
                0, 900L,
                true, 625, true, 100, true, true,
                "[Lvl 100] Blaze", "T2", 4,
                false, false, goodPos, goodPos,
                240_000_000f, 240_000_000f, 239_999_900f,
                false, "", -1L, -1.0, -1.0, -1.0, -1.0, false, "Post-pull window finished",
                true, true, List.of()
        );
        var duplexReport = RendDiagnosticAnalyzer.analyze(duplexAttempt);
        assertFalse(duplexReport.pullSucceeded());
        assertTrue(duplexReport.probableCause().toLowerCase().contains("duplex"));

        var lateSwapAttempt = new RendDiagnosticAnalyzer.RendAttemptData(
                "RIGHT", rendBone, rendTerm, SkyBlockItemParser.ParsedItem.EMPTY,
                550L, 710L, "Loadout 10", false,
                0, 950L,
                true, 625, true, 100, true, true,
                "[Lvl 100] Blaze", "T3!", 5,
                false, false, goodPos, goodPos,
                240_000_000f, 240_000_000f, 240_000_000f,
                false, "", -1L, -1.0, -1.0, -1.0, -1.0, false, "Post-pull window finished",
                true, true, List.of()
        );
        var lateSwapReport = RendDiagnosticAnalyzer.analyze(lateSwapAttempt);
        assertFalse(lateSwapReport.pullSucceeded());
        assertTrue(lateSwapReport.probableCause().contains("160ms"));
    }

    @Test
    void segmentIntersectsBoxDetectsBoneHitOnKuudra() {
        assertTrue(KuudraTracker.segmentIntersectsBox(0, 20, 15, 0, 20, 5, -8, 12, -8, 8, 28, 8, 0.0));
        assertFalse(KuudraTracker.segmentIntersectsBox(20, 20, 15, 20, 20, -15, -8, 12, -8, 8, 28, 8, 0.0));
        assertTrue(KuudraTracker.segmentIntersectsBox(0, 20, 0, 0, 20, 0, -8, 12, -8, 8, 28, 8, 0.0));
        assertFalse(KuudraTracker.segmentIntersectsBox(0, 20, 9.2, 0, 20, 9.2, -8, 12, -8, 8, 28, 8, 0.0));
        assertTrue(KuudraTracker.segmentIntersectsBox(0, 20, 9.2, 0, 20, 9.2, -8, 12, -8, 8, 28, 8, 1.5));
    }

    @Test
    void analyzerDiagnosesCommandCooldownLateSwapAndBadBackboneHand() {
        var rendBone = SkyBlockItemParser.fromRawAttributes("BONE_BOOMERANG", "1", "Bonemerang", "minecraft:bone", Map.of("ultimate_rend", 5));
        var rendTerm = SkyBlockItemParser.fromRawAttributes("TERMINATOR", "2", "Terminator", "minecraft:bow", Map.of("ultimate_rend", 5));
        var aotv = SkyBlockItemParser.fromRawAttributes("ASPECT_OF_THE_VOID", "3", "Aspect of the Void", "minecraft:diamond_shovel", Map.of());
        var goodPos = new KuudraTracker.PositionMetrics(true, 14.0, 5.5, 0.0, 5.0, false, false, false, 0.0, 0.0);

        var data = new RendDiagnosticAnalyzer.RendAttemptData(
                "LEFT", rendBone, rendTerm, aotv,
                740L, 1150L, "Kuudra Rend", false,
                0, 1780L,
                false, 0, true, 100, true, true,
                "[Lvl 100] Blaze", "T3!", 5,
                false, true, goodPos, goodPos,
                240_000_000f, 240_000_000f, 239_999_000f,
                false, "", -1L, 1489.0, 1347.0, 2764.0, 1236.0, false, "Post-pull window finished",
                true, true, List.of()
        );

        var report = RendDiagnosticAnalyzer.analyze(data);
        assertFalse(report.pullSucceeded());
        assertTrue(report.probableCause().contains("Armor swap too late (+410ms after backbone, /wd on cooldown)"));
        assertTrue(report.chatLines().stream().anyMatch(l -> l.contains("Avoid /wd cooldown before drop")));
        assertTrue(report.chatLines().stream().anyMatch(l -> l.contains("Bad hand at BB (was ASPECT_OF_THE_VOID)")));
        assertTrue(report.chatLines().stream().anyMatch(l -> l.contains("Wrong pet ([Lvl 100] Blaze -> GDrag)")));
    }

    @Test
    void pullCueUsesServerTickBackboneClockAndPingOffset() {
        assertEquals(20, RendDebugger.resolveTargetBackboneTicks(100L));
        assertEquals(18, RendDebugger.resolveTargetBackboneTicks(0L));
        assertEquals(22, RendDebugger.resolveTargetBackboneTicks(200L));

        var midTicks = RendDebugger.computePullCueState(500L, 10, -1L, false, 100L, false);
        assertEquals(RendDebugHudOverlay.PullCueState.PROGRESS, midTicks.state());
        assertEquals(49, midTicks.progressPercent());

        var nearDone = RendDebugger.computePullCueState(950L, 19, -1L, false, 100L, false);
        assertEquals(RendDebugHudOverlay.PullCueState.PROGRESS, nearDone.state());
        assertEquals(94, nearDone.progressPercent());

        var ready = RendDebugger.computePullCueState(1000L, 20, -1L, false, 100L, false);
        assertEquals(RendDebugHudOverlay.PullCueState.PULL_NOW, ready.state());
        assertEquals(100, ready.progressPercent());

        var wrongWeapon = RendDebugger.computePullCueState(1000L, 20, -1L, false, 100L, true);
        assertEquals(RendDebugHudOverlay.PullCueState.WRONG_WEAPON, wrongWeapon.state());

        var entityHit = RendDebugger.computePullCueState(650L, 13, 650L, true, 100L, false);
        assertEquals(RendDebugHudOverlay.PullCueState.PULL_NOW, entityHit.state());

        var fallbackProgress = RendDebugger.computePullCueState(500L, 0, -1L, false, 100L, false);
        assertEquals(RendDebugHudOverlay.PullCueState.PROGRESS, fallbackProgress.state());
        assertEquals(49, fallbackProgress.progressPercent());

        var fallbackReady = RendDebugger.computePullCueState(1000L, 0, -1L, false, 100L, false);
        assertEquals(RendDebugHudOverlay.PullCueState.PULL_NOW, fallbackReady.state());
    }

    @Test
    void formatTimingSummaryShowsReaperSwapWardrobeAndPullMargin() {
        var bone = SkyBlockItemParser.fromRawAttributes("BONE_BOOMERANG", "u1", "Bonemerang", "minecraft:bone", Map.of("ultimate_rend", 5));
        var okData = new RendDiagnosticAnalyzer.RendAttemptData(
                "LEFT", bone, bone, bone,
                880L, 620L, 410L, true,
                "Terror", false, 0, 1060L,
                true, 1000, false, 0, true, true, "[Lvl 200] Golden Dragon", "T3!", 0,
                false, false, KuudraTracker.PositionMetrics.INVALID, KuudraTracker.PositionMetrics.INVALID,
                240_000_000f, 240_000_000f, 100_000_000f, false, "", 300_000_000L,
                2400.0, 1800.0, 2400.0, 1800.0, false, "ok", true, true, List.of()
        );
        String okSummary = RendDiagnosticAnalyzer.formatTimingSummary(okData, true);
        assertTrue(okSummary.contains("Reaper\u2192Rend: \u00A7a620ms \u00A7a(+260ms avant BB)"));
        assertTrue(okSummary.contains("/wd: \u00A7f410ms"));
        assertTrue(okSummary.contains("Pull: \u00A7a+180ms"));

        var tightData = new RendDiagnosticAnalyzer.RendAttemptData(
                "LEFT", bone, bone, bone,
                880L, 800L, -1L, true,
                "Terror", false, 0, 1060L,
                true, 1000, false, 0, true, true, "[Lvl 200] Golden Dragon", "T3!", 0,
                false, false, KuudraTracker.PositionMetrics.INVALID, KuudraTracker.PositionMetrics.INVALID,
                240_000_000f, 240_000_000f, 100_000_000f, false, "", 300_000_000L,
                2400.0, 1800.0, 2400.0, 1800.0, false, "ok", true, true, List.of()
        );
        String tightSummary = RendDiagnosticAnalyzer.formatTimingSummary(tightData, true);
        assertTrue(tightSummary.contains("Reaper\u2192Rend: \u00A7e800ms \u00A7e(+80ms avant BB)"));

        var lateData = new RendDiagnosticAnalyzer.RendAttemptData(
                "LEFT", bone, bone, bone,
                880L, 950L, 520L, true,
                "Terror", false, 0, 1060L,
                true, 1000, false, 0, true, true, "[Lvl 200] Golden Dragon", "T3!", 0,
                false, false, KuudraTracker.PositionMetrics.INVALID, KuudraTracker.PositionMetrics.INVALID,
                240_000_000f, 240_000_000f, 240_000_000f, false, "", -1L,
                2400.0, 1800.0, 2400.0, 1800.0, false, "fail", true, true, List.of()
        );
        String lateSummary = RendDiagnosticAnalyzer.formatTimingSummary(lateData, true);
        assertTrue(lateSummary.contains("Reaper\u2192Rend: \u00A7c950ms \u00A7c(+70ms LATE)"));
        assertTrue(lateSummary.contains("/wd: \u00A7f520ms"));
    }

    @Test
    void resolveEffectivePingMsUsesLivePingWhenAutoEnabled() {
        assertEquals(145L, RendDebugger.resolveEffectivePingMs(true, 145, 100));
        assertEquals(100L, RendDebugger.resolveEffectivePingMs(true, -1, 100));
        assertEquals(300L, RendDebugger.resolveEffectivePingMs(true, 550, 100));
        assertEquals(100L, RendDebugger.resolveEffectivePingMs(false, 145, 100));
        assertEquals(0L, RendDebugger.resolveEffectivePingMs(false, 145, -20));
    }

    @Test
    void summarizeEquippedArmorFingerprintAndLoadoutPetLag() {
        assertEquals("3/4 Tux + Warden", RendDiagnosticAnalyzer.summarizeEquippedArmorFingerprint(
                "WARDEN_HELMET|TUXEDO_CHESTPLATE|TUXEDO_LEGGINGS|TUXEDO_BOOTS|"));
        assertEquals("3/4 Terror + Warden", RendDiagnosticAnalyzer.summarizeEquippedArmorFingerprint(
                "WARDEN_HELMET|TERROR_CHESTPLATE|TERROR_LEGGINGS|TERROR_BOOTS|"));
        assertEquals("4/4 Terror", RendDiagnosticAnalyzer.summarizeEquippedArmorFingerprint(
                "TERROR_HELMET|TERROR_CHESTPLATE|TERROR_LEGGINGS|TERROR_BOOTS|"));
        assertEquals("Reaper (3/4)!", RendDiagnosticAnalyzer.summarizeEquippedArmorFingerprint(
                "WARDEN_HELMET|REAPER_CHESTPLATE|REAPER_LEGGINGS|REAPER_BOOTS|"));
        assertTrue(RendDiagnosticAnalyzer.isReaperArmorFingerprint(
                "WARDEN_HELMET|REAPER_CHESTPLATE|REAPER_LEGGINGS|REAPER_BOOTS|"));
        assertFalse(RendDiagnosticAnalyzer.isReaperArmorFingerprint(
                "WARDEN_HELMET|TERROR_CHESTPLATE|TERROR_LEGGINGS|TERROR_BOOTS|"));

        var bone = SkyBlockItemParser.fromRawAttributes("BONE_BOOMERANG", "u1", "Bonemerang", "minecraft:bone", Map.of("ultimate_rend", 5));
        var data = new RendDiagnosticAnalyzer.RendAttemptData(
                "FRONT", bone, bone, bone,
                880L, 620L, 200L, true,
                "3/4 Tux + Warden", true,
                "Kuudra Rend", false, 0, 1060L,
                true, 1000, false, 0, true, false, "[Lvl 100] Blaze", "T2", 0,
                false, false, KuudraTracker.PositionMetrics.INVALID, KuudraTracker.PositionMetrics.INVALID,
                240_000_000f, 240_000_000f, 100_000_000f, false, "", 300_000_000L,
                2400.0, 1800.0, 2400.0, 1800.0, false, "ok", true, true, List.of()
        );
        var report = RendDiagnosticAnalyzer.analyze(data);
        String joined = String.join("\n", report.chatLines());
        assertTrue(joined.contains("3/4 Tux + Warden"), "Report should show equipped armor set");
        assertTrue(joined.contains("Loadout (Tab lag)"), "Report should show Loadout (Tab lag) instead of Blaze error");
        assertFalse(joined.contains("Wrong pet"), "Should suppress false Wrong pet tip after loadout swap");
        assertFalse(joined.contains("Stack Terror to T3!"), "Should not warn about Terror stacks on Tux meta");
    }

    @Test
    void ragnarockStrengthLoreParserAndThrowDistanceTip() {
        List<String> ragLore = List.of(
                "\u00A77Damage: \u00A7c+250",
                "\u00A77Strength: \u00A7c+700 \u00A7e(+30)",
                "\u00A77Crit Damage: \u00A7c+50%"
        );
        assertEquals(1050, SkyBlockItemParser.parseRagnarockBuffStrengthFromLore(ragLore));
        assertEquals(0, SkyBlockItemParser.parseRagnarockBuffStrengthFromLore(List.of("No strength here")));
        assertTrue(RendDebugger.isRagnarockCompleteSound("entity.wolf.death", 1.4920635f));
        assertFalse(RendDebugger.isRagnarockCompleteSound("entity.wolf.death", 1.0f));
        assertFalse(RendDebugger.isRagnarockCompleteSound("entity.cat.death", 1.4920635f));
        assertEquals("\u00A7fRagnarock \u00A78\u00BB \u00A7c+1050\u2741 Strength", RendDebugger.formatRagnarockChatMessage(1050));
        assertEquals("\u00A7fRagnarock \u00A78\u00BB \u00A7aActive", RendDebugger.formatRagnarockChatMessage(0));
        assertEquals("Ragnarock \u00BB +904\u2741 Strength", RendDebugger.formatRagnarockPartyMessage(904));
        assertEquals("Ragnarock \u00BB Active", RendDebugger.formatRagnarockPartyMessage(0));
        assertFalse(RendDebugger.shouldStartRagnarockCast(false, 3100L, 3000L));
        assertTrue(RendDebugger.shouldStartRagnarockCast(false, 8500L, 3000L));
        assertFalse(RendDebugger.shouldStartRagnarockCast(true, 9000L, 3000L));

        var bone = SkyBlockItemParser.fromRawAttributes("BONE_BOOMERANG", "u1", "Bonemerang", "minecraft:bone", Map.of("ultimate_rend", 5));
        var farThrow = new KuudraTracker.PositionMetrics(true, 22.0, 16.0, -7.5, 10.0, true, false, false, 0.0, 0.0);
        var closePull = new KuudraTracker.PositionMetrics(true, 12.0, 4.5, -1.0, 8.0, false, false, false, 0.0, 0.0);
        var data = new RendDiagnosticAnalyzer.RendAttemptData(
                "BACK", bone, bone, bone,
                880L, 620L, 150L, true,
                "3/4 Tux + Warden", true,
                "Kuudra Rend", false, 0, 1060L,
                true, 1050, false, 0, true, true, "[Lvl 200] Golden Dragon", "T3!", 0,
                false, false, farThrow, closePull,
                240_000_000f, 240_000_000f, 200_000_000f, false, "", 4_000_000L,
                2400.0, 1800.0, 2400.0, 1800.0, false, "ok", true, true, List.of()
        );
        var report = RendDiagnosticAnalyzer.analyze(data);
        assertTrue(report.chatLines().stream().anyMatch(l -> l.contains("Throw bone closer (16.0m -> <11m)")));
    }
}
