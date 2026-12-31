package com.wish.client.features;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KuudraPartyHighlightEvaluatorTest {

    private static final KuudraPartyHighlightEvaluator.HighlightConfig DEFAULT_CFG =
            new KuudraPartyHighlightEvaluator.HighlightConfig(
                    "ANY", "ANY", true, true, true, true, "", ""
            );

    private static final KuudraPartyHighlightEvaluator.PlayerSelfProfile STRONG_SELF =
            new KuudraPartyHighlightEvaluator.PlayerSelfProfile(60, 1200, 1600, true, true, true);

    @Test
    void parsesLoreTierNoteCombatAndFullState() {
        List<String> lines = List.of(
                "SomeLeader's Party",
                "Tier: Infernal",
                "Note: 1k+ rend 1.5k mp",
                "Minimum Combat Level: 50",
                "Members:",
                "PlayerOne (55)",
                "PlayerTwo (52)",
                "PlayerThree (50)",
                "PlayerFour (51)",
                "Party is full!"
        );
        var lore = KuudraPartyHighlightEvaluator.parsePartyLore(lines);
        assertTrue(lore.isKuudraParty());
        assertEquals(KuudraKeyTracker.KuudraTier.INFERNAL, lore.tier());
        assertEquals("1k+ rend 1.5k mp", lore.note());
        assertEquals(50, lore.requiredCombatLevel());
        assertEquals(4, lore.memberCount());
        assertEquals(0, lore.emptySlots());
        assertTrue(lore.full());
        assertTrue(lore.hypixelBlocked());
    }

    @Test
    void parsesNoteRequirementsAccurately() {
        var rendNote = KuudraPartyHighlightEvaluator.parseNoteRequirements("1k+ rend 1.5k mp");
        assertEquals(1000, rendNote.minCompletions());
        assertEquals(1500, rendNote.minMagicalPower());
        assertTrue(rendNote.requiresRend());
        assertFalse(rendNote.explicitlyNonRend());

        var nonRendNote = KuudraPartyHighlightEvaluator.parseNoteRequirements("500+ non-rend");
        assertEquals(500, nonRendNote.minCompletions());
        assertTrue(nonRendNote.explicitlyNonRend());
        assertFalse(nonRendNote.requiresRend());

        var carryNote = KuudraPartyHighlightEvaluator.parseNoteRequirements("free carry 10m");
        assertTrue(carryNote.isCarry());
        assertEquals(0, carryNote.minCompletions());

        var complexNote = KuudraPartyHighlightEvaluator.parseNoteRequirements("t5 sub 1:10 3/4 have stun ll 10 mp 10");
        assertEquals(0, complexNote.minCompletions());
        assertEquals(0, complexNote.minMagicalPower());
        assertFalse(complexNote.requiresStun());

        var vcNoVc = KuudraPartyHighlightEvaluator.parseNoteRequirements("500+ no vc");
        assertFalse(vcNoVc.requiresVc());
        var vcReq = KuudraPartyHighlightEvaluator.parseNoteRequirements("500+ vc req");
        assertTrue(vcReq.requiresVc());

        var stunReq = KuudraPartyHighlightEvaluator.parseNoteRequirements("lf stun");
        assertTrue(stunReq.requiresStun());
        var noStun = KuudraPartyHighlightEvaluator.parseNoteRequirements("no stun");
        assertFalse(noStun.requiresStun());
    }

    @Test
    void evaluatesJoinableWarningUnjoinableAndNone() {
        var nonPf = KuudraPartyHighlightEvaluator.evaluate(
                List.of("Diamond Sword", "Damage: +100"), STRONG_SELF, DEFAULT_CFG
        );
        assertEquals(KuudraPartyHighlightEvaluator.PartyJoinStatus.NONE, nonPf.status());

        List<String> openParty = List.of(
                "GoodLeader's Party",
                "Tier: Infernal",
                "Note: 1k+ rend 1.5k mp",
                "Members:",
                "GoodLeader (55)",
                "Empty",
                "Empty",
                "Empty",
                "Click to join!"
        );
        assertEquals(
                KuudraPartyHighlightEvaluator.PartyJoinStatus.JOINABLE,
                KuudraPartyHighlightEvaluator.evaluate(openParty, STRONG_SELF, DEFAULT_CFG).status()
        );

        var weakSelf = new KuudraPartyHighlightEvaluator.PlayerSelfProfile(60, 500, 1200, false, false, true);
        var weakEval = KuudraPartyHighlightEvaluator.evaluate(openParty, weakSelf, DEFAULT_CFG);
        assertEquals(KuudraPartyHighlightEvaluator.PartyJoinStatus.UNJOINABLE, weakEval.status());
        assertTrue(weakEval.reasons().size() >= 2);

        List<String> vcParty = List.of(
                "VcLeader's Party",
                "Tier: Infernal",
                "Note: 500+ vc",
                "Members:",
                "VcLeader (55)",
                "Empty",
                "Click to join!"
        );
        var vcEval = KuudraPartyHighlightEvaluator.evaluate(vcParty, STRONG_SELF, DEFAULT_CFG);
        assertEquals(KuudraPartyHighlightEvaluator.PartyJoinStatus.WARNING, vcEval.status());

        var loadingSelf = new KuudraPartyHighlightEvaluator.PlayerSelfProfile(60, -1, -1, false, false, false);
        var loadingEval = KuudraPartyHighlightEvaluator.evaluate(openParty, loadingSelf, DEFAULT_CFG);
        assertEquals(KuudraPartyHighlightEvaluator.PartyJoinStatus.WARNING, loadingEval.status());
    }

    @Test
    void respectsTierModeAndKeywordFilters() {
        List<String> party = List.of(
                "Leader's Party",
                "Tier: Fiery",
                "Note: 300+ fast chill",
                "Members:",
                "Leader (50)",
                "Empty",
                "Click to join!"
        );
        var tierCfg = new KuudraPartyHighlightEvaluator.HighlightConfig(
                "INFERNAL", "ANY", true, true, true, true, "", ""
        );
        assertEquals(
                KuudraPartyHighlightEvaluator.PartyJoinStatus.UNJOINABLE,
                KuudraPartyHighlightEvaluator.evaluate(party, STRONG_SELF, tierCfg).status()
        );

        var blockedCfg = new KuudraPartyHighlightEvaluator.HighlightConfig(
                "ANY", "ANY", true, true, true, true, "chill, scam", ""
        );
        assertEquals(
                KuudraPartyHighlightEvaluator.PartyJoinStatus.UNJOINABLE,
                KuudraPartyHighlightEvaluator.evaluate(party, STRONG_SELF, blockedCfg).status()
        );

        var reqMissCfg = new KuudraPartyHighlightEvaluator.HighlightConfig(
                "ANY", "ANY", true, true, true, true, "", "rend, sub"
        );
        assertEquals(
                KuudraPartyHighlightEvaluator.PartyJoinStatus.UNJOINABLE,
                KuudraPartyHighlightEvaluator.evaluate(party, STRONG_SELF, reqMissCfg).status()
        );

        var reqHitCfg = new KuudraPartyHighlightEvaluator.HighlightConfig(
                "ANY", "ANY", true, true, true, true, "", "fast, sub"
        );
        assertEquals(
                KuudraPartyHighlightEvaluator.PartyJoinStatus.JOINABLE,
                KuudraPartyHighlightEvaluator.evaluate(party, STRONG_SELF, reqHitCfg).status()
        );
    }

    @Test
    void warnsOrangeWhenAnyMemberLacksRend() {
        List<String> rendParty = List.of(
                "Leader's Party",
                "Tier: Infernal",
                "Note: 1k+ rend",
                "Members:",
                "Alice (55)",
                "Bob (52)",
                "Empty",
                "Empty",
                "Click to join!"
        );
        var rendProfile = new KuudraPartyAnalyzer.KuudraPartyProfile("Alice", 2000, 1800, true, true, true, true, true, false);
        var noBoneProfile = new KuudraPartyAnalyzer.KuudraPartyProfile("Bob", 1500, 1700, true, true, false, true, true, false);
        var apiOffProfile = new KuudraPartyAnalyzer.KuudraPartyProfile("Bob", 1500, 1700, false, false, false, false, false, false);

        var allRend = KuudraPartyHighlightEvaluator.evaluate(
                rendParty, STRONG_SELF, DEFAULT_CFG, java.util.Map.of("alice", rendProfile, "bob", rendProfile)
        );
        assertEquals(KuudraPartyHighlightEvaluator.PartyJoinStatus.JOINABLE, allRend.status());

        var oneMissingRend = KuudraPartyHighlightEvaluator.evaluate(
                rendParty, STRONG_SELF, DEFAULT_CFG, java.util.Map.of("alice", rendProfile, "bob", noBoneProfile)
        );
        assertEquals(KuudraPartyHighlightEvaluator.PartyJoinStatus.WARNING, oneMissingRend.status());
        assertTrue(oneMissingRend.reasons().stream().anyMatch(r -> r.contains("has no Rend")));

        var oneApiOff = KuudraPartyHighlightEvaluator.evaluate(
                rendParty, STRONG_SELF, DEFAULT_CFG, java.util.Map.of("alice", rendProfile, "bob", apiOffProfile)
        );
        assertEquals(KuudraPartyHighlightEvaluator.PartyJoinStatus.WARNING, oneApiOff.status());
        assertTrue(oneApiOff.reasons().stream().anyMatch(r -> r.contains("API OFF")));

        var unchecked = KuudraPartyHighlightEvaluator.evaluate(
                rendParty, STRONG_SELF, DEFAULT_CFG, java.util.Map.of("alice", rendProfile)
        );
        assertEquals(KuudraPartyHighlightEvaluator.PartyJoinStatus.WARNING, unchecked.status());
        assertTrue(unchecked.reasons().stream().anyMatch(r -> r.contains("Checking members Rend")));

        List<String> nonRendParty = List.of(
                "Leader's Party",
                "Tier: Infernal",
                "Note: 1k+ non-rend",
                "Members:",
                "Alice (55)",
                "Bob (52)",
                "Empty",
                "Empty",
                "Click to join!"
        );
        var nonRendEval = KuudraPartyHighlightEvaluator.evaluate(
                nonRendParty, STRONG_SELF, DEFAULT_CFG, java.util.Map.of("alice", rendProfile, "bob", noBoneProfile)
        );
        assertEquals(KuudraPartyHighlightEvaluator.PartyJoinStatus.JOINABLE, nonRendEval.status());
    }

    @Test
    void detectsOwnPartyAsLightBlue() {
        List<String> ownPartyByMember = List.of(
                "SomeLeader's Party",
                "Tier: Infernal",
                "Note: 5k+ rend",
                "Members:",
                "SomeLeader (55)",
                "MyPlayer (50)",
                "Empty",
                "Empty",
                "Click to join!"
        );
        var weakNamedSelf = new KuudraPartyHighlightEvaluator.PlayerSelfProfile(
                60, 100, 900, false, false, true, "MyPlayer"
        );
        assertEquals(
                KuudraPartyHighlightEvaluator.PartyJoinStatus.OWN_PARTY,
                KuudraPartyHighlightEvaluator.evaluate(ownPartyByMember, weakNamedSelf, DEFAULT_CFG).status()
        );

        List<String> ownPartyByTitle = List.of(
                "[MVP+] MyPlayer\u2019s Party",
                "Tier: Infernal",
                "Note: 5k+ rend",
                "Members:",
                "Empty",
                "Click to join!"
        );
        assertEquals(
                KuudraPartyHighlightEvaluator.PartyJoinStatus.OWN_PARTY,
                KuudraPartyHighlightEvaluator.evaluate(ownPartyByTitle, weakNamedSelf, DEFAULT_CFG).status()
        );

        List<String> otherParty = List.of(
                "OtherLeader's Party",
                "Tier: Infernal",
                "Note: 5k+ rend",
                "Members:",
                "OtherLeader (55)",
                "Empty",
                "Click to join!"
        );
        assertEquals(
                KuudraPartyHighlightEvaluator.PartyJoinStatus.UNJOINABLE,
                KuudraPartyHighlightEvaluator.evaluate(otherParty, weakNamedSelf, DEFAULT_CFG).status()
        );
    }
}
