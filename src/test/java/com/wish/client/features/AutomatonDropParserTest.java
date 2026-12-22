package com.wish.client.features;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AutomatonDropParserTest {

    @Test
    void parsesAllRareDropPrecursorPartsWithMagicFind() {
        assertEquals(
                new AutomatonManager.DropMatch(AutomatonManager.PART_HEART, 1),
                AutomatonManager.parseRareDropText("§6§lRARE DROP! §9Synthetic Heart §b(+104✯ Magic Find)")
        );
        assertEquals(
                new AutomatonManager.DropMatch(AutomatonManager.PART_MOTOR, 1),
                AutomatonManager.parseRareDropText("RARE DROP! Superlite Motor (+104✯ Magic Find)")
        );
        assertEquals(
                new AutomatonManager.DropMatch(AutomatonManager.PART_REFLECTOR, 1),
                AutomatonManager.parseRareDropText("RARE DROP! Robotron Reflector (+104✯ Magic Find)")
        );
        assertEquals(
                new AutomatonManager.DropMatch(AutomatonManager.PART_SWITCH, 1),
                AutomatonManager.parseRareDropText("RARE DROP! Control Switch (+104✯ Magic Find)")
        );
        assertEquals(
                new AutomatonManager.DropMatch(AutomatonManager.PART_FTX, 1),
                AutomatonManager.parseRareDropText("RARE DROP! FTX 3070 (+104✯ Magic Find)")
        );
        assertEquals(
                new AutomatonManager.DropMatch(AutomatonManager.PART_TRANSMITTER, 1),
                AutomatonManager.parseRareDropText("RARE DROP! Electron Transmitter (+104✯ Magic Find)")
        );
    }

    @Test
    void parsesRareDropWithoutMagicFindAndWithCounts() {
        assertEquals(
                new AutomatonManager.DropMatch(AutomatonManager.PART_HEART, 1),
                AutomatonManager.parseRareDropText("RARE DROP! Synthetic Heart")
        );
        assertEquals(
                new AutomatonManager.DropMatch(AutomatonManager.PART_SWITCH, 2),
                AutomatonManager.parseRareDropText("RARE DROP! 2x Control Switch (+104✯ Magic Find)")
        );
    }

    @Test
    void ignoresPlayerChatAndSackMessages() {
        assertNull(AutomatonManager.parseRareDropText("Party > [MVP++] Player: RARE DROP! Synthetic Heart (+104✯ Magic Find)"));
        assertNull(AutomatonManager.parseRareDropText("[Sacks] +1 item. (Last 5s.)"));
        assertNull(AutomatonManager.parseRareDropText("+1 Synthetic Heart (Crystal Hollows Sack)"));
        assertNull(AutomatonManager.parseRareDropText("[Wish] RARE DROP! Synthetic Heart"));
    }
}
