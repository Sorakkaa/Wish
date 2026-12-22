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
        assertTrue(UtilityChatCommandsParser.isRunEndLine("Necron Defeated in 5m 12s"));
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
}
