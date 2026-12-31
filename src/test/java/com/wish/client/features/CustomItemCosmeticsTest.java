package com.wish.client.features;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CustomItemCosmeticsTest {

    @Test
    void skinCatalogLoadsSentinelWardenVariantsAndAnimations() {
        List<SkyblockSkinCatalog.SkinEntry> all = SkyblockSkinCatalog.getAllSkins();
        assertFalse(all.isEmpty(), "skyblock_skins.json should load skins");

        SkyblockSkinCatalog.SkinEntry sentinel = SkyblockSkinCatalog.findById("SENTINEL_WARDEN");
        assertNotNull(sentinel, "SENTINEL_WARDEN should be present");
        assertEquals(SkyblockSkinCatalog.SkinKind.HELMET, sentinel.kind());
        assertTrue(sentinel.isAnimated(), "SENTINEL_WARDEN should be animated");
        assertTrue(sentinel.frames().size() > 1, "SENTINEL_WARDEN should have multiple frames");
        assertTrue(sentinel.hasVariants(), "SENTINEL_WARDEN should have color variants");
        assertEquals(8, sentinel.variants().size(), "SENTINEL_WARDEN should have 8 color variants");

        SkyblockSkinCatalog.ResolvedSkin teal = SkyblockSkinCatalog.findResolved("SENTINEL_WARDEN_TEAL");
        assertNotNull(teal, "SENTINEL_WARDEN_TEAL variant should resolve");
        assertNotNull(teal.variant());
        assertEquals("Teal", teal.variant().label());
        assertTrue(teal.isAnimated());
        assertTrue(teal.tooltipLabel().contains("Teal"));

        SkyblockSkinCatalog.SkinEntry witherGoggles = SkyblockSkinCatalog.findById("WITHER_GOGGLES_CELESTIAL");
        assertNotNull(witherGoggles);
        assertTrue(witherGoggles.isAnimated());

        SkyblockSkinCatalog.SkinEntry spartan = SkyblockSkinCatalog.findById("WARDEN_SPARTAN");
        assertNotNull(spartan, "WARDEN_SPARTAN should be present");
        assertTrue(spartan.variants().size() > 32, "WARDEN_SPARTAN should preserve diverse color variants");
        assertTrue(spartan.variants().stream().anyMatch(v -> v.label().toLowerCase().contains("red")));
        assertTrue(spartan.variants().stream().anyMatch(v -> v.label().toLowerCase().contains("teal")));
        assertTrue(spartan.variants().stream().anyMatch(v -> v.label().toLowerCase().contains("purple")));

        List<SkyblockSkinCatalog.SkinEntry> helmetSkins = new ArrayList<>();
        SkyblockSkinCatalog.populateFilteredForSlot(CustomModelManager.ItemSkinSlot.HELMET, SkyblockSkinCatalog.SkinCategory.ALL, "", "", helmetSkins);
        assertFalse(helmetSkins.isEmpty());
        assertTrue(helmetSkins.stream().allMatch(e -> e.kind() == SkyblockSkinCatalog.SkinKind.HELMET), "HELMET slot must only show HELMET skins");

        List<SkyblockSkinCatalog.SkinEntry> petSkins = new ArrayList<>();
        SkyblockSkinCatalog.populateFilteredForSlot(CustomModelManager.ItemSkinSlot.PET, SkyblockSkinCatalog.SkinCategory.PET, "", "", petSkins);
        assertFalse(petSkins.isEmpty());
        assertTrue(petSkins.stream().allMatch(e -> e.kind() == SkyblockSkinCatalog.SkinKind.PET), "PET slot must only show PET skins");

        assertTrue(SkyblockSkinCatalog.hasMatchingPetSkins("SHEEP"));
        List<SkyblockSkinCatalog.SkinEntry> sheepSkins = new ArrayList<>();
        SkyblockSkinCatalog.populateFilteredForSlot(CustomModelManager.ItemSkinSlot.PET, SkyblockSkinCatalog.SkinCategory.MATCHING_PET, "SHEEP", "", sheepSkins);
        assertFalse(sheepSkins.isEmpty());
        assertTrue(sheepSkins.stream().allMatch(e -> e.kind() == SkyblockSkinCatalog.SkinKind.PET));
    }

    @Test
    void runeCatalogFindsSoundsAndFiltersStrictlyBySlot() {
        SkyblockRuneCatalog.RuneEntry iceSkates = SkyblockRuneCatalog.findById("ice_skates");
        assertNotNull(iceSkates);
        assertEquals("Ice Skates Rune III", iceSkates.name());
        assertEquals(SkyblockRuneCatalog.RuneCategory.BOOTS, iceSkates.category());
        assertEquals("snow", iceSkates.soundStyle());

        SkyblockRuneCatalog.RuneEntry meow = SkyblockRuneCatalog.findById("meow_music");
        assertNotNull(meow);
        assertEquals("cat", meow.soundStyle());

        List<SkyblockRuneCatalog.RuneEntry> bowRunes = new ArrayList<>();
        SkyblockRuneCatalog.populateFiltered(SkyblockRuneCatalog.RuneCategory.BOW, "", bowRunes);
        assertFalse(bowRunes.isEmpty());
        assertTrue(bowRunes.stream().allMatch(r -> r.category() == SkyblockRuneCatalog.RuneCategory.BOW));

        List<SkyblockRuneCatalog.RuneEntry> boots = new ArrayList<>();
        SkyblockRuneCatalog.populateFiltered(SkyblockRuneCatalog.RuneCategory.BOOTS, "ice", boots);
        assertEquals(1, boots.size());
        assertEquals("ice_skates", boots.get(0).id());


        assertNotNull(SkyblockRuneCatalog.findById("darkness_within"));
        assertNotNull(SkyblockRuneCatalog.findById("rainbow_carpet"));
        assertNotNull(SkyblockRuneCatalog.findById("peafowl"));
        assertNotNull(SkyblockRuneCatalog.findById("heartsplosion"));
        assertNotNull(SkyblockRuneCatalog.findById("explosifall"));
        assertNotNull(SkyblockRuneCatalog.findById("fiery_burst"));
        assertNotNull(SkyblockRuneCatalog.findById("fading_rainbow"));

        List<SkyblockRuneCatalog.RuneEntry> helmetRunes = new ArrayList<>();
        SkyblockRuneCatalog.populateFiltered(SkyblockRuneCatalog.RuneCategory.HELMET, "", helmetRunes);
        assertEquals(6, helmetRunes.size());
        assertNotNull(SkyblockRuneCatalog.findById("crowned"));
        assertNotNull(SkyblockRuneCatalog.findById("blazing_sun"));
        assertNotNull(SkyblockRuneCatalog.findById("rainy_day"));
    }

    @Test
    void petInfoParsersExtractTypeAndUuid() {
        String petInfo = "{\"type\":\"SHEEP\",\"active\":true,\"exp\":12345,\"tier\":\"LEGENDARY\",\"uuid\":\"abc-123-def\"}";
        assertEquals("SHEEP", SkyblockSkinCatalog.parsePetTypeFromPetInfo(petInfo));
        assertEquals("abc-123-def", SkyblockSkinCatalog.parsePetUuidFromPetInfo(petInfo));

        assertEquals("", SkyblockSkinCatalog.parsePetTypeFromPetInfo(""));
        assertEquals("", SkyblockSkinCatalog.parsePetTypeFromPetInfo("not-json"));
        assertEquals("", SkyblockSkinCatalog.parsePetUuidFromPetInfo("{}"));
    }

    @Test
    void tooltipHelperFormatsCustomTagInGrayAndVariantLabel() {
        ArmorDyeCatalog.DyeEntry ocean = ArmorDyeCatalog.findById("anim_ocean");
        SkyblockSkinCatalog.ResolvedSkin sentinelTeal = SkyblockSkinCatalog.findResolved("SENTINEL_WARDEN_TEAL");
        SkyblockRuneCatalog.RuneEntry iceSkates = SkyblockRuneCatalog.findById("ice_skates");
        assertNotNull(ocean);
        assertNotNull(sentinelTeal);
        assertNotNull(iceSkates);

        Component dyeLine = CustomItemTooltipHelper.formatDyeTooltipLine(ocean, 0L);
        assertTrue(dyeLine.getString().contains("\u273F Ocean Dyed (Custom)"));
        assertEquals(0xAAAAAA, dyeLine.getSiblings().get(0).getStyle().getColor().getValue());

        Component skinLine = CustomItemTooltipHelper.formatSkinTooltipLine(sentinelTeal);
        assertTrue(skinLine.getString().contains("\u2726 Sentinel Warden Skin - Teal (Custom)"));
        assertEquals(0xAAAAAA, skinLine.getSiblings().get(0).getStyle().getColor().getValue());

        Component runeLine = CustomItemTooltipHelper.formatRuneTooltipLine(iceSkates);
        assertTrue(runeLine.getString().contains("\u25C6 Ice Skates Rune III (Custom)"));
        assertEquals(0xAAAAAA, runeLine.getSiblings().get(0).getStyle().getColor().getValue());

        SkyblockSkinCatalog.ResolvedSkin catgirlSakura = SkyblockSkinCatalog.findResolved("PET_SKIN_BLACK_CAT_CATGIRL_BLACK_CAT_SAKURA");
        assertNotNull(catgirlSakura, "Catgirl Black Cat Sakura variant should resolve");
        Component petSkinLine = CustomItemTooltipHelper.formatSkinTooltipLine(catgirlSakura);
        assertEquals("\u2726 Catgirl - Sakura (Custom)", petSkinLine.getString());
    }

    @Test
    void tooltipHelperInsertsBeforePriceAndActionFooters() {
        SkyblockSkinCatalog.ResolvedSkin catgirlSakura = SkyblockSkinCatalog.findResolved("PET_SKIN_BLACK_CAT_CATGIRL_BLACK_CAT_SAKURA");
        assertNotNull(catgirlSakura);
        List<Component> lines = List.of(
                Component.literal("[Lvl 100] Black Cat"),
                Component.literal("Speed: +75"),
                Component.literal("NPC price: 10,000,000"),
                Component.literal("Bin Price: 38,700,000")
        );
        List<Component> updated = CustomItemTooltipHelper.applyCustomCosmeticLinesResolved(lines, null, 0L, catgirlSakura, null);
        assertEquals(5, updated.size());
        assertEquals("\u2726 Catgirl - Sakura (Custom)", updated.get(2).getString());
        assertEquals("NPC price: 10,000,000", updated.get(3).getString());
    }

    @Test
    void tooltipHelperReplacesExistingLinesAndPrependsDyeFlower() {
        ArmorDyeCatalog.DyeEntry ocean = ArmorDyeCatalog.findById("anim_ocean");
        SkyblockSkinCatalog.SkinEntry sentinel = SkyblockSkinCatalog.findById("SENTINEL_WARDEN");
        SkyblockRuneCatalog.RuneEntry iceSkates = SkyblockRuneCatalog.findById("ice_skates");

        List<Component> lines = List.of(
                Component.literal("Ancient Maxor's Boots 10"),
                Component.literal("Health: +316"),
                Component.literal("\u25C6 Old Rune I"),
                Component.literal("\u273F Red Dyed"),
                Component.literal("MYTHIC BOOTS")
        );

        List<Component> updated = CustomItemTooltipHelper.applyCustomCosmeticLines(lines, ocean, 0L, sentinel, iceSkates);
        assertTrue(updated.get(0).getString().startsWith("\u273F "), "Title should start with flower prefix");
        assertTrue(updated.stream().anyMatch(c -> c.getString().contains("Ice Skates Rune III (Custom)")));
        assertFalse(updated.stream().anyMatch(c -> c.getString().contains("Old Rune I")));
        assertTrue(updated.stream().anyMatch(c -> c.getString().contains("Ocean Dyed (Custom)")));
        assertFalse(updated.stream().anyMatch(c -> c.getString().contains("Red Dyed")));
        assertTrue(updated.stream().anyMatch(c -> c.getString().contains("Sentinel Warden Skin (Custom)")));

        int skinIdx = -1;
        int rarityIdx = -1;
        for (int i = 0; i < updated.size(); i++) {
            String s = updated.get(i).getString();
            if (s.contains("Sentinel Warden Skin (Custom)")) skinIdx = i;
            if (s.contains("MYTHIC BOOTS")) rarityIdx = i;
        }
        assertTrue(skinIdx > 0 && skinIdx < rarityIdx, "Inserted skin line should appear before rarity line");
    }

    @Test
    void tooltipHelperInsertsBeforeSeparatorWhenNoRarityLine() {
        ArmorDyeCatalog.DyeEntry ocean = ArmorDyeCatalog.findById("anim_ocean");
        List<Component> lines = List.of(
                Component.literal("Some Armor Piece"),
                Component.literal("Defense: +100"),
                Component.literal("--------------------"),
                Component.literal("Seller: Player")
        );

        List<Component> updated = CustomItemTooltipHelper.applyCustomCosmeticLines(lines, ocean, 0L, null, null);
        assertEquals(5, updated.size());
        assertTrue(updated.get(2).getString().contains("Ocean Dyed (Custom)"));
        assertTrue(updated.get(3).getString().startsWith("----"));
    }
}
