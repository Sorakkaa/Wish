package com.wish.client.features;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutoRequeueManagerTest {

    @Test
    void isRunEndTriggerMatchesDungeonAndKuudra() {
        assertTrue(AutoRequeueManager.isRunEndTrigger("> EXTRA STATS <"));
        assertTrue(AutoRequeueManager.isRunEndTrigger("KUUDRA DOWN!"));
        assertTrue(AutoRequeueManager.isRunEndTrigger("KUUDRA DEFEATED!"));
        assertFalse(AutoRequeueManager.isRunEndTrigger("Party > Alex: gg"));
    }

    @Test
    void isPartyDowntimeMessageMatchesOnlyPartyChatKeywords() {
        assertTrue(AutoRequeueManager.isPartyDowntimeMessage("Party > [MVP+] Alex: !dt"));
        assertTrue(AutoRequeueManager.isPartyDowntimeMessage("Party > Bob: !dt bio"));
        assertTrue(AutoRequeueManager.isPartyDowntimeMessage("P > Steve: !dt!"));

        assertFalse(AutoRequeueManager.isPartyDowntimeMessage("Party > [MVP+] Alex: dt"));
        assertFalse(AutoRequeueManager.isPartyDowntimeMessage("Party > Bob: need downtime please"));
        assertFalse(AutoRequeueManager.isPartyDowntimeMessage("Guild > Alex: !dt"));
        assertFalse(AutoRequeueManager.isPartyDowntimeMessage("Alex: !dt"));
        assertFalse(AutoRequeueManager.isPartyDowntimeMessage("Party > Alex: edit the width"));
    }

    @Test
    void isPartyLeaveOrDisbandLineMatchesLeaveKickDisconnectDisband() {
        assertTrue(AutoRequeueManager.isPartyLeaveOrDisbandLine("Alex has left the party."));
        assertTrue(AutoRequeueManager.isPartyLeaveOrDisbandLine("Bob has been removed from the party."));
        assertTrue(AutoRequeueManager.isPartyLeaveOrDisbandLine("Steve was kicked from the party."));
        assertTrue(AutoRequeueManager.isPartyLeaveOrDisbandLine("Alex has disconnected, they have 5 minutes to rejoin."));
        assertTrue(AutoRequeueManager.isPartyLeaveOrDisbandLine("The party was disbanded because all invites expired."));
        assertTrue(AutoRequeueManager.isPartyLeaveOrDisbandLine("You left the party."));
        assertTrue(AutoRequeueManager.isPartyLeaveOrDisbandLine("You have been kicked from the party."));
        assertTrue(AutoRequeueManager.isPartyLeaveOrDisbandLine("The party leader, Alex has disconnected."));
        assertFalse(AutoRequeueManager.isPartyLeaveOrDisbandLine("Party > Alex: ready"));
    }

    @Test
    void clampDelaySecondsEnforcesBounds() {
        assertEquals(AutoRequeueManager.MIN_DELAY_SEC, AutoRequeueManager.clampDelaySeconds(0.1f));
        assertEquals(AutoRequeueManager.MAX_DELAY_SEC, AutoRequeueManager.clampDelaySeconds(25.0f));
        assertEquals(AutoRequeueManager.DEFAULT_DELAY_SEC, AutoRequeueManager.clampDelaySeconds(Float.NaN));
        assertEquals(4.5f, AutoRequeueManager.clampDelaySeconds(4.5f));
    }

    @Test
    void instanceStartTriggerAndCooldownParserWork() {
        assertTrue(AutoRequeueManager.isInstanceStartTrigger("Starting in 4 seconds..."));
        assertTrue(AutoRequeueManager.isInstanceStartTrigger("Entering The Catacombs, Floor VII!"));
        assertTrue(AutoRequeueManager.isInstanceStartTrigger("Entering Master Mode, Floor VII!"));
        assertTrue(AutoRequeueManager.isInstanceStartTrigger("[NPC] Elle: Talk with me to begin!"));
        assertFalse(AutoRequeueManager.isInstanceStartTrigger("Party > Alex: ready?"));

        assertEquals(18, AutoRequeueManager.parseInstanceCooldownSeconds("Please wait 18s before starting another instance!"));
        assertEquals(5, AutoRequeueManager.parseInstanceCooldownSeconds("Instance cooldown: 5s remaining."));
        assertEquals(-1, AutoRequeueManager.parseInstanceCooldownSeconds("Party > Alex: wait 18s"));
        assertEquals(12000L, AutoRequeueManager.computeRemainingCooldownMs(10_000L, 22_000L));
        assertEquals(0L, AutoRequeueManager.computeRemainingCooldownMs(25_000L, 22_000L));
    }

    @Test
    void ghostDeathReviveSpectatorAndDelayHelpersWork() {
        assertTrue(AutoRequeueManager.isSelfGhostDeathLine(" ☠ You died and became a ghost."));
        assertTrue(AutoRequeueManager.isSelfGhostDeathLine(" ☠ You were killed by Blight and became a ghost."));
        assertTrue(AutoRequeueManager.isSelfGhostDeathLine(" ☠ You burned to death and became a ghost."));
        assertFalse(AutoRequeueManager.isSelfGhostDeathLine(" ☠ ImOwni died and became a ghost."));
        assertFalse(AutoRequeueManager.isSelfGhostDeathLine("Party > Alex: You died and became a ghost."));
        assertFalse(AutoRequeueManager.isSelfGhostDeathLine(""));
        assertFalse(AutoRequeueManager.isSelfGhostDeathLine(null));

        assertTrue(AutoRequeueManager.isSelfReviveLine("You were revived by Alex!"));
        assertTrue(AutoRequeueManager.isSelfReviveLine("You have respawned!"));
        assertFalse(AutoRequeueManager.isSelfReviveLine("Party > Alex: You were revived"));

        assertTrue(AutoRequeueManager.isSpectatorCommandBlockedLine("You are not allowed to use that command as a spectator!"));
        assertFalse(AutoRequeueManager.isSpectatorCommandBlockedLine("Party > Alex: You are not allowed to use that command as a spectator!"));

        assertEquals(1.0f, AutoRequeueManager.resolveEffectiveDelaySeconds(1.0f, false));
        assertEquals(AutoRequeueManager.GHOST_REQUEUE_MIN_DELAY_SEC, AutoRequeueManager.resolveEffectiveDelaySeconds(1.0f, true));
        assertEquals(5.0f, AutoRequeueManager.resolveEffectiveDelaySeconds(5.0f, true));
    }
}
