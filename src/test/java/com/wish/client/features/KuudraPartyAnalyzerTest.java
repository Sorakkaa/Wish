package com.wish.client.features;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.Base64;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class KuudraPartyAnalyzerTest {

    private static byte[] buildExtraAttributesNbt(String itemId, int ultimateRendLevel) throws Exception {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(raw);

        out.writeByte(10);
        out.writeUTF("");

        out.writeByte(10);
        out.writeUTF("ExtraAttributes");

        out.writeByte(8);
        out.writeUTF("id");
        out.writeUTF(itemId);

        out.writeByte(10);
        out.writeUTF("gems");
        out.writeByte(8);
        out.writeUTF("id");
        out.writeUTF("FAKE_GEM_ID");
        out.writeByte(0);

        if (ultimateRendLevel > 0) {
            out.writeByte(10);
            out.writeUTF("enchantments");
            out.writeByte(3);
            out.writeUTF("ultimate_rend");
            out.writeInt(ultimateRendLevel);
            out.writeByte(0);
        }
        out.writeByte(0);
        out.writeByte(0);
        return raw.toByteArray();
    }

    private static String gzipBase64(byte[] bytes) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(baos)) {
            gzip.write(bytes);
        }
        return Base64.getEncoder().encodeToString(baos.toByteArray());
    }

    @Test
    void parsesJoinPlayerName() {
        assertEquals("Soraka", KuudraPartyAnalyzer.parseJoinPlayerName("Party Finder > [MVP+] Soraka joined the group! (Combat Level 60)"));
        assertEquals("Alex_123", KuudraPartyAnalyzer.parseJoinPlayerName("Party Finder > Alex_123 joined the dungeon group! (Archer Level 42)"));
        assertEquals("", KuudraPartyAnalyzer.parseJoinPlayerName("Party > Soraka: joined the group!"));
        assertEquals("", KuudraPartyAnalyzer.parseJoinPlayerName("Random chat line"));
    }

    @Test
    void distinguishesRendVsNonRendItemsViaBinaryNbt() throws Exception {
        String uuid = "1234567890abcdef1234567890abcdef";
        String rendTerm = gzipBase64(buildExtraAttributesNbt("TERMINATOR", 5));
        String plainTerm = gzipBase64(buildExtraAttributesNbt("TERMINATOR", 0));
        String rendBone = gzipBase64(buildExtraAttributesNbt("BONE_BOOMERANG", 5));

        String jsonWithPlainTerm = "{\"profiles\":[{\"selected\":true,\"members\":{\"" + uuid + "\":{"
                + "\"nether_island_player_data\":{\"kuudra_completed_tiers\":{\"infernal\":1200}},"
                + "\"accessory_bag_storage\":{\"highest_magical_power\":1840},"
                + "\"inventory\":{\"inv_contents\":{\"data\":\"" + plainTerm + "\"}}}}}]}";
        var plainProfile = KuudraPartyAnalyzer.parseProfileJson("Plain", uuid, jsonWithPlainTerm, KuudraKeyTracker.KuudraTier.INFERNAL);
        assertTrue(plainProfile.hasTerminator());
        assertFalse(plainProfile.hasRendTerm());
        assertFalse(plainProfile.hasRendBone());

        String jsonWithRend = "{\"profiles\":[{\"selected\":true,\"members\":{\"" + uuid + "\":{"
                + "\"nether_island_player_data\":{\"kuudra_completed_tiers\":{\"infernal\":1500}},"
                + "\"accessory_bag_storage\":{\"highest_magical_power\":1950},"
                + "\"inventory\":{\"inv_contents\":{\"data\":\"" + rendTerm + "\"},"
                + "\"ender_chest_contents\":{\"data\":\"" + rendBone + "\"}}}}}]}";
        var rendProfile = KuudraPartyAnalyzer.parseProfileJson("Soraka", uuid, jsonWithRend, KuudraKeyTracker.KuudraTier.INFERNAL);
        assertTrue(rendProfile.hasRendTerm());
        assertTrue(rendProfile.hasRendBone());
        assertTrue(rendProfile.hasTerminator());

        var passRend = KuudraPartyAnalyzer.evaluate(rendProfile, KuudraKeyTracker.KuudraTier.INFERNAL, 1000, true, true, false);
        assertTrue(passRend.failReasons().isEmpty());
    }

    @Test
    void parsesWorkerKuudraResponseAndEvaluatesRequirements() {
        String workerJson = "{\"ok\":true,\"cached\":false,\"data\":{"
                + "\"username\":\"Soraka\","
                + "\"completions\":{\"basic\":10,\"hot\":20,\"burning\":30,\"fiery\":40,\"infernal\":450},"
                + "\"magicalPower\":1900,"
                + "\"inventoryApiOn\":true,"
                + "\"hasRendTerm\":true,"
                + "\"hasRendBone\":false,"
                + "\"hasTerminator\":true,"
                + "\"hasWitherBlade\":true}}";

        var profile = KuudraPartyAnalyzer.parseWorkerKuudraResponse("fallback", workerJson, KuudraKeyTracker.KuudraTier.INFERNAL);
        assertNotNull(profile);
        assertEquals("Soraka", profile.playerName());
        assertEquals(450, profile.tierCompletions());
        assertEquals(1900, profile.magicalPower());
        assertTrue(profile.hasRendTerm());
        assertFalse(profile.hasRendBone());

        var rendCheck = KuudraPartyAnalyzer.evaluate(profile, KuudraKeyTracker.KuudraTier.INFERNAL, 500, true, true, false);
        assertTrue(rendCheck.failReasons().contains("T5 comps (450/500)"));
        assertTrue(rendCheck.failReasons().contains("Missing Rend"));
        assertEquals("Kicked Soraka: T5 comps (450/500), Missing Rend",
                KuudraPartyAnalyzer.formatInformPartyMessage("Soraka", rendCheck.failReasons()));

        var nonRendCheck = KuudraPartyAnalyzer.evaluate(profile, KuudraKeyTracker.KuudraTier.INFERNAL, 0, true, false, false);
        assertTrue(nonRendCheck.failReasons().isEmpty());

        var whitelisted = KuudraPartyAnalyzer.evaluate(profile, KuudraKeyTracker.KuudraTier.INFERNAL, 5000, true, true, true);
        assertTrue(whitelisted.whitelisted());
        assertTrue(whitelisted.failReasons().isEmpty());
    }

    @Test
    void parsesKuudraPartyTooltipAndBatchResponse() {
        var lines = java.util.List.of(
                "Po3oBoe_BuHo2's Party",
                "Tier: Infernal Tier",
                "Note: 5k rend stun",
                "Combat Level Required: 60",
                "Members:",
                "harrryyyyyy1 (60)",
                "Po3oBoe_BuHo2 (0)",
                "Someperson101 (60)",
                "Empty",
                "to join!"
        );
        assertTrue(KuudraPartyAnalyzer.isKuudraPartyTooltip(lines));
        assertEquals(KuudraKeyTracker.KuudraTier.INFERNAL, KuudraPartyAnalyzer.parseTooltipKuudraTier(lines));
        assertEquals("harrryyyyyy1", KuudraPartyAnalyzer.parseTooltipMemberName("harrryyyyyy1 (60)"));
        assertEquals("Po3oBoe_BuHo2", KuudraPartyAnalyzer.parseTooltipMemberName("Po3oBoe_BuHo2 (0)"));
        assertEquals("Someperson101", KuudraPartyAnalyzer.parseTooltipMemberName("Someperson101 (60)"));
        assertEquals("Sorakkaa", KuudraPartyAnalyzer.parseTooltipMemberName("Sorakkaa: Combat 60"));
        assertEquals("PlayerTwo", KuudraPartyAnalyzer.parseTooltipMemberName("[MVP+] PlayerTwo: Combat 55"));
        assertEquals("", KuudraPartyAnalyzer.parseTooltipMemberName("Empty"));
        assertFalse(KuudraPartyAnalyzer.isKuudraPartyTooltip(java.util.List.of("Floor: VII", "Members:", "Bob: Archer 40")));

        String batchJson = "{\"ok\":true,\"rateLimited\":false,\"results\":{"
                + "\"sorakkaa\":{\"username\":\"Sorakkaa\",\"completions\":{\"infernal\":496},\"magicalPower\":2080,\"inventoryApiOn\":true,\"hasRendTerm\":true,\"hasRendBone\":true,\"hasTerminator\":true,\"hasWitherBlade\":true,\"canStun\":true}"
                + "}}";
        var parsed = KuudraPartyAnalyzer.parseWorkerKuudraBatchResponse(batchJson, KuudraKeyTracker.KuudraTier.INFERNAL);
        assertEquals(1, parsed.size());
        var p = parsed.get("sorakkaa");
        assertNotNull(p);
        assertTrue(p.canStun());
        String suffix = KuudraPartyAnalyzer.formatTooltipMemberSuffix(p, KuudraKeyTracker.KuudraTier.INFERNAL);
        assertTrue(suffix.contains("496"));
        assertFalse(suffix.contains("T5"));
        assertTrue(suffix.contains("2,080 MP"));
        assertTrue(suffix.contains("Rend \u2714"));
        assertTrue(suffix.contains("Stun \u2714"));
    }

    @Test
    void detectsStunCapabilityFromHollowWandOrArmor() throws Exception {
        String uuid = "1234567890abcdef1234567890abcdef";
        String wand = gzipBase64(buildExtraAttributesNbt("HOLLOW_WAND", 0));
        String helm = gzipBase64(buildExtraAttributesNbt("INFERNAL_HOLLOW_HELMET", 0));
        String chest = gzipBase64(buildExtraAttributesNbt("INFERNAL_HOLLOW_CHESTPLATE", 0));
        String legs = gzipBase64(buildExtraAttributesNbt("INFERNAL_HOLLOW_LEGGINGS", 0));
        String boots = gzipBase64(buildExtraAttributesNbt("INFERNAL_HOLLOW_BOOTS", 0));
        String pick = gzipBase64(buildExtraAttributesNbt("PICKONIMBUS", 0));


        String jsonFull = "{\"profiles\":[{\"selected\":true,\"members\":{\"" + uuid + "\":{"
                + "\"inventory\":{"
                + "\"inv_contents\":{\"data\":\"" + wand + "\"},"
                + "\"inv_armor\":{\"data\":\"" + helm + "\"},"
                + "\"wardrobe_contents\":{\"data\":\"" + chest + "\"},"
                + "\"ender_chest_contents\":{\"data\":\"" + legs + "\"},"
                + "\"personal_vault_contents\":{\"data\":\"" + boots + "\"},"
                + "\"backpack_contents\":{\"0\":{\"data\":\"" + pick + "\"}}"
                + "}}}}]}";
        assertTrue(KuudraPartyAnalyzer.parseProfileJson("FullStun", uuid, jsonFull, KuudraKeyTracker.KuudraTier.INFERNAL).canStun());


        String jsonNoPick = "{\"profiles\":[{\"selected\":true,\"members\":{\"" + uuid + "\":{"
                + "\"inventory\":{"
                + "\"inv_contents\":{\"data\":\"" + wand + "\"},"
                + "\"inv_armor\":{\"data\":\"" + helm + "\"},"
                + "\"wardrobe_contents\":{\"data\":\"" + chest + "\"},"
                + "\"ender_chest_contents\":{\"data\":\"" + legs + "\"},"
                + "\"personal_vault_contents\":{\"data\":\"" + boots + "\"}"
                + "}}}}]}";
        assertFalse(KuudraPartyAnalyzer.parseProfileJson("NoPick", uuid, jsonNoPick, KuudraKeyTracker.KuudraTier.INFERNAL).canStun());


        String jsonThreeQuarter = "{\"profiles\":[{\"selected\":true,\"members\":{\"" + uuid + "\":{"
                + "\"inventory\":{"
                + "\"inv_contents\":{\"data\":\"" + wand + "\"},"
                + "\"inv_armor\":{\"data\":\"" + helm + "\"},"
                + "\"wardrobe_contents\":{\"data\":\"" + chest + "\"},"
                + "\"ender_chest_contents\":{\"data\":\"" + legs + "\"},"
                + "\"backpack_contents\":{\"0\":{\"data\":\"" + pick + "\"}}"
                + "}}}}]}";
        assertFalse(KuudraPartyAnalyzer.parseProfileJson("NoBoots", uuid, jsonThreeQuarter, KuudraKeyTracker.KuudraTier.INFERNAL).canStun());

        assertEquals("Po3oBoe_BuHo2", KuudraPartyAnalyzer.stripTooltipCombatLevel("Po3oBoe_BuHo2 (0)"));
        assertEquals("harrryyyyyy1", KuudraPartyAnalyzer.stripTooltipCombatLevel("harrryyyyyy1 (60)"));
        assertEquals("Sorakkaa", KuudraPartyAnalyzer.stripTooltipCombatLevel("Sorakkaa: Combat 60"));
    }
}
