package com.wish.client.features;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PartyRosterTrackerTest {

    @BeforeEach
    void setUp() {
        PartyRosterTracker.reset();
    }

    @Test
    void tracksPartyLeaderTransitionsSafely() {
        assertFalse(PartyRosterTracker.isSelfPartyLeader("Soraka"));

        PartyRosterTracker.onChatMessage("Party Finder > Your party has been queued in the Party Finder!", "Soraka");
        assertTrue(PartyRosterTracker.isSelfPartyLeader("Soraka"));
        assertEquals("Soraka", PartyRosterTracker.getPartyLeader());

        PartyRosterTracker.onChatMessage("You have joined [MVP+] OtherGuy's party!", "Soraka");
        assertFalse(PartyRosterTracker.isSelfPartyLeader("Soraka"));
        assertEquals("OtherGuy", PartyRosterTracker.getPartyLeader());

        PartyRosterTracker.onChatMessage("The party was transferred to [MVP+] Soraka by [MVP+] OtherGuy.", "Soraka");
        assertTrue(PartyRosterTracker.isSelfPartyLeader("Soraka"));

        PartyRosterTracker.onChatMessage("The party was transferred to [MVP+] OtherGuy because [MVP+] Soraka left", "Soraka");
        assertFalse(PartyRosterTracker.isSelfPartyLeader("Soraka"));
        assertEquals("OtherGuy", PartyRosterTracker.getPartyLeader());

        PartyRosterTracker.onChatMessage("Party Leader: [MVP+] Soraka \u25CF", "Soraka");
        assertTrue(PartyRosterTracker.isSelfPartyLeader("Soraka"));

        PartyRosterTracker.onChatMessage("The party was disbanded", "Soraka");
        assertFalse(PartyRosterTracker.isSelfPartyLeader("Soraka"));
        assertEquals("", PartyRosterTracker.getPartyLeader());

        PartyRosterTracker.onChatMessage("Party Leader: [MVP+] Soraka \u25CF", "Soraka");
        assertTrue(PartyRosterTracker.isSelfPartyLeader("Soraka"));
        PartyRosterTracker.onChatMessage("You left the party.", "Soraka");
        assertFalse(PartyRosterTracker.isSelfPartyLeader("Soraka"));
    }
}
