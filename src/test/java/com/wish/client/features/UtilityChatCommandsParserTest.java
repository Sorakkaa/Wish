package com.wish.client.features;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UtilityChatCommandsParserTest {

    @BeforeEach
    void resetTps() {
        ServerTpsTracker.reset();
        ServerPingTracker.reset();
        PartyRosterTracker.reset();
    }

    @Test
    void parseMessageBodyHandlesPartyGuildAllAndOutgoing() {
        var party = UtilityChatCommandsParser.parseMessageBody("§9Party §8> §b[MVP+] Alex§f: !warp");
        assertNotNull(party);
        assertEquals("!warp", party.command());
        assertEquals("", party.firstArg());

        var guild = UtilityChatCommandsParser.parseMessageBody("Guild > Steve: !kick Player_1");
        assertNotNull(guild);
        assertEquals("!kick", guild.command());
        assertEquals("Player_1", guild.firstArg());

        var dt = UtilityChatCommandsParser.parseMessageBody("Party > [VIP] Bob: !dt bio break 2m");
        assertNotNull(dt);
        assertEquals("!dt", dt.command());
        assertEquals("bio", dt.firstArg());
        assertEquals("bio break 2m", dt.restArgs());

        var outgoing = UtilityChatCommandsParser.parseMessageBody("/pc !m7");
        assertNotNull(outgoing);
        assertEquals("!m7", outgoing.command());
        assertEquals("", outgoing.firstArg());

        assertNull(UtilityChatCommandsParser.parseMessageBody("Party > Alex: hello everyone"));
        assertNull(UtilityChatCommandsParser.parseMessageBody("Party > Alex: !"));
    }

    @Test
    void resolveQueueInstanceMapsFloorsAndKuudraTiers() {
        assertEquals("catacombs_floor_one", UtilityChatCommandsParser.resolveQueueInstance("!f1"));
        assertEquals("catacombs_floor_seven", UtilityChatCommandsParser.resolveQueueInstance("!F7"));
        assertEquals("master_catacombs_floor_one", UtilityChatCommandsParser.resolveQueueInstance("!m1"));
        assertEquals("master_catacombs_floor_seven", UtilityChatCommandsParser.resolveQueueInstance("!m7"));
        assertEquals("kuudra_normal", UtilityChatCommandsParser.resolveQueueInstance("!t1"));
        assertEquals("kuudra_infernal", UtilityChatCommandsParser.resolveQueueInstance("!t5"));
        assertNull(UtilityChatCommandsParser.resolveQueueInstance("!f8"));
        assertNull(UtilityChatCommandsParser.resolveQueueInstance("!t6"));
    }

    @Test
    void isValidUsernameRejectsInvalidAndInjectionStrings() {
        assertTrue(UtilityChatCommandsParser.isValidUsername("Alex_123"));
        assertTrue(UtilityChatCommandsParser.isValidUsername("ab"));
        assertFalse(UtilityChatCommandsParser.isValidUsername("a"));
        assertFalse(UtilityChatCommandsParser.isValidUsername("name with space"));
        assertFalse(UtilityChatCommandsParser.isValidUsername("bad;cmd"));
        assertFalse(UtilityChatCommandsParser.isValidUsername("toolongusername1234"));
    }

    @Test
    void isRunEndLineDetectsDungeonAndKuudraCompletion() {
        assertTrue(UtilityChatCommandsParser.isRunEndLine("> EXTRA STATS <"));
        assertTrue(UtilityChatCommandsParser.isRunEndLine("KUUDRA DOWN!"));
        assertTrue(UtilityChatCommandsParser.isRunEndLine("                                    DEFEAT"));
        assertTrue(UtilityChatCommandsParser.isRunEndLine("DEFEAT"));
        assertTrue(UtilityChatCommandsParser.isRunEndLine("Necron Defeated in 5m 12s"));
        assertFalse(UtilityChatCommandsParser.isRunEndLine("Party > Alex: defeat"));
        assertFalse(UtilityChatCommandsParser.isRunEndLine("Party > Alex: gg"));
    }

    @Test
    void serverTpsTrackerComputesRollingAverageAndResets() {
        assertEquals(20.0, ServerTpsTracker.getTps(), 1e-6);

        ServerTpsTracker.recordSample(100L, 1_000L);
        ServerTpsTracker.recordSample(120L, 2_000L);
        assertEquals(20.0, ServerTpsTracker.getTps(), 1e-6);

        ServerTpsTracker.recordSample(130L, 3_000L);
        assertEquals(15.0, ServerTpsTracker.getTps(), 1e-6);

        ServerTpsTracker.reset();
        assertEquals(20.0, ServerTpsTracker.getTps(), 1e-6);
    }

    @Test
    void serverPingTrackerRecordsValidRttAndResets() {
        assertEquals(-1, ServerPingTracker.getPingMs());

        ServerPingTracker.recordRtt(85L, 1_000L);
        assertEquals(85, ServerPingTracker.getPingMs());

        ServerPingTracker.recordRtt(-5L, 2_000L);
        assertEquals(85, ServerPingTracker.getPingMs());

        ServerPingTracker.recordRtt(99_999L, 3_000L);
        assertEquals(85, ServerPingTracker.getPingMs());

        ServerPingTracker.reset();
        assertEquals(-1, ServerPingTracker.getPingMs());
    }

    @Test
    void resolveTargetUsernameSupportsExactPrefixAndValidation() {
        List<String> online = List.of("SorakaMain", "Soraka", "Alex_1", "bad name");
        assertEquals("Soraka", UtilityChatCommandsParser.resolveTargetUsername("soraka", online));
        assertEquals("SorakaMain", UtilityChatCommandsParser.resolveTargetUsername("sor", online));
        assertEquals("Alex_1", UtilityChatCommandsParser.resolveTargetUsername("al", online));
        assertEquals("OfflineGuy", UtilityChatCommandsParser.resolveTargetUsername("OfflineGuy", online));
        assertNull(UtilityChatCommandsParser.resolveTargetUsername("a", online));
        assertNull(UtilityChatCommandsParser.resolveTargetUsername("bad;cmd", online));
    }

    @Test
    void isSamePlayerComparesCaseInsensitively() {
        assertTrue(UtilityChatCommandsParser.isSamePlayer("Soraka", "soraka"));
        assertFalse(UtilityChatCommandsParser.isSamePlayer("Soraka", "Alex"));
        assertFalse(UtilityChatCommandsParser.isSamePlayer(null, "Soraka"));
        assertFalse(UtilityChatCommandsParser.isSamePlayer("Soraka", ""));
    }

    @Test
    void extractPartyInviterParsesSingleAndMultiLineInvites() {
        assertEquals("Bark4Term", UtilityChatCommandsParser.extractPartyInviter(
                "[MVP+] Bark4Term has invited you to join their party!"
        ));
        assertEquals("Bark4Term", UtilityChatCommandsParser.extractPartyInviter(
                "-----------------------------------------------------\n"
                        + "[MVP+] Bark4Term has invited you to join their party!\n"
                        + "You have 60 seconds to accept. Click here to join!\n"
                        + "-----------------------------------------------------"
        ));
        assertEquals("Steve", UtilityChatCommandsParser.extractPartyInviter(
                "Steve has invited you to join their party!"
        ));
        assertNull(UtilityChatCommandsParser.extractPartyInviter("Party > Alex: gg"));
    }

    @Test
    void isStrictPartyChatMessageAllowsOnlyPartyChat() {
        assertTrue(UtilityChatCommandsParser.isStrictPartyChatMessage("§9Party §8> §b[MVP+] Alex§f: !warp", false));
        assertTrue(UtilityChatCommandsParser.isStrictPartyChatMessage("P > Steve: !pt", false));
        assertTrue(UtilityChatCommandsParser.isStrictPartyChatMessage("/pc !warp", true));

        assertFalse(UtilityChatCommandsParser.isStrictPartyChatMessage("Guild > Alex: !warp", false));
        assertFalse(UtilityChatCommandsParser.isStrictPartyChatMessage("Officer > Alex: !warp", false));
        assertFalse(UtilityChatCommandsParser.isStrictPartyChatMessage("[MVP+] Alex: !warp", false));
        assertFalse(UtilityChatCommandsParser.isStrictPartyChatMessage("From Alex: !warp", false));
        assertFalse(UtilityChatCommandsParser.isStrictPartyChatMessage("[party] Alex: !warp", false));
        assertFalse(UtilityChatCommandsParser.isStrictPartyChatMessage("/gc !warp", true));
        assertFalse(UtilityChatCommandsParser.isStrictPartyChatMessage("!warp", true));
    }

    @Test
    void partyRosterTrackerTracksJoinsListsRemovalsLeavesAndDisband() {
        PartyRosterTracker.onChatMessage("Party > [MVP+] Chestercheetah_: hi");
        assertTrue(PartyRosterTracker.getMembersSnapshot().contains("Chestercheetah_"));

        PartyRosterTracker.onChatMessage("[VIP] Pieular joined the party.");
        assertTrue(PartyRosterTracker.getMembersSnapshot().contains("Pieular"));

        PartyRosterTracker.onChatMessage("Party Finder > wata_ame1203 joined the dungeon group!");
        assertTrue(PartyRosterTracker.getMembersSnapshot().contains("wata_ame1203"));

        PartyRosterTracker.onChatMessage("Party Leader: [MVP++] Soraka ●\nParty Members: [MVP+] Nedludd2 ● [MVP+] mina_float ●");
        assertTrue(PartyRosterTracker.getMembersSnapshot().contains("Soraka"));
        assertTrue(PartyRosterTracker.getMembersSnapshot().contains("Nedludd2"));
        assertTrue(PartyRosterTracker.getMembersSnapshot().contains("mina_float"));

        PartyRosterTracker.onChatMessage("[MVP+] Chestercheetah_ has been removed from the party.");
        assertFalse(PartyRosterTracker.getMembersSnapshot().contains("Chestercheetah_"));

        PartyRosterTracker.onChatMessage("[VIP] Pieular has left the party.");
        assertFalse(PartyRosterTracker.getMembersSnapshot().contains("Pieular"));

        PartyRosterTracker.onChatMessage("The party was disbanded because all invites expired and the party was empty.");
        assertTrue(PartyRosterTracker.getMembersSnapshot().isEmpty());
    }

    @Test
    void resolveTargetUsernameMultiTierPrefersPartyAndSupportsUniqueSubstring() {
        PartyRosterTracker.onChatMessage("Party > [MVP+] Chestercheetah_: yo");
        List<String> party = PartyRosterTracker.getMembersSnapshot();

        assertEquals("Chestercheetah_", UtilityChatCommandsParser.resolveTargetUsername("ches", party, List.of(), List.of()));
        assertEquals("Chestercheetah_", UtilityChatCommandsParser.resolveTargetUsername("ches", party, List.of("Ches_Lobby"), List.of()));
        assertEquals("Chestercheetah_", UtilityChatCommandsParser.resolveTargetUsername("cheetah", party, List.of(), List.of()));

        List<String> ambiguous = List.of("AlphaCheetah", "BetaCheetah");
        assertEquals("cheetah", UtilityChatCommandsParser.resolveTargetUsername("cheetah", ambiguous, List.of(), List.of()));
    }

    @Test
    void extractTabListUsernamesParsesSkyblockLinesAndIgnoresMetadata() {
        List<String> extracted = UtilityChatCommandsParser.extractTabListUsernames(List.of(
                "§aServer: mini12A",
                "§eSkills",
                "§7[401] ❖ §b[MVP+] Chestercheetah_",
                "§bChestercheetah_ §7(Berserk 40)"
        ));
        assertEquals(List.of("Chestercheetah_"), extracted);
    }
}
