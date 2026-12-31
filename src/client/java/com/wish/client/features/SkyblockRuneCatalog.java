package com.wish.client.features;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SkyblockRuneCatalog {

    public enum RuneCategory {
        ALL("All"),
        BOOTS("Boots"),
        WEAPON("Weapons"),
        BOW("Bows"),
        CHESTPLATE("Chest"),
        HELMET("Helmet");

        private final String label;

        RuneCategory(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public record RuneEntry(
            String id,
            String name,
            RuneCategory category,
            int colorRgb,
            String particleStyle,
            String soundStyle
    ) {}

    private static final List<RuneEntry> ALL_RUNES;
    private static final Map<String, RuneEntry> BY_ID;

    static {
        List<RuneEntry> list = new ArrayList<>();


        add(list, "ice_skates", "Ice Skates Rune III", RuneCategory.BOOTS, 0x55FFFF, "snow", "snow");
        add(list, "rainbow", "Rainbow Rune III", RuneCategory.BOOTS, 0xFF55FF, "rainbow", "chime");
        add(list, "couture", "Couture Rune III", RuneCategory.BOOTS, 0xFFAA00, "dust", "xp");
        add(list, "snake", "Snake Rune III", RuneCategory.BOOTS, 0x55FF55, "dust", "none");
        add(list, "tidal", "Tidal Rune III", RuneCategory.BOOTS, 0x00AAAA, "soul_flame", "soul");
        add(list, "soulless", "Soulless Rune III", RuneCategory.BOOTS, 0x555555, "soul_flame", "soul");
        add(list, "enchant", "Enchant Rune III", RuneCategory.BOOTS, 0xAA00AA, "enchant", "chime");
        add(list, "grand_searing", "Grand Searing Rune III", RuneCategory.BOOTS, 0xFF5555, "flame", "fire");
        add(list, "nyanza", "Nyanza Rune III", RuneCategory.BOOTS, 0xFF55FF, "rainbow", "cat");
        add(list, "clouds", "Clouds Rune III", RuneCategory.BOOTS, 0xFFFFFF, "cloud", "none");
        add(list, "redstone", "Redstone Rune III", RuneCategory.BOOTS, 0xFF5555, "dust", "none");
        add(list, "sparkling", "Sparkling Rune III", RuneCategory.BOOTS, 0xFFFF55, "spark", "chime");
        add(list, "smoky", "Smoky Rune III", RuneCategory.BOOTS, 0xAAAAAA, "cloud", "none");
        add(list, "starry", "Starry Rune III", RuneCategory.BOOTS, 0xFFFF55, "spark", "chime");
        add(list, "hot", "Hot Rune III", RuneCategory.BOOTS, 0xFF5555, "flame", "fire");
        add(list, "zap", "Zap Rune III", RuneCategory.BOOTS, 0xFFFF55, "spark", "thunder");
        add(list, "darkness_within", "Darkness Within Rune III", RuneCategory.BOOTS, 0x555555, "soul_flame", "soul");
        add(list, "endersnake", "Endersnake Rune III", RuneCategory.BOOTS, 0xAA00AA, "portal", "ender");
        add(list, "flower_carpet", "Flowery Carpet Rune III", RuneCategory.BOOTS, 0xFFAA00, "heart", "chime");
        add(list, "flowing_fall", "Flowing Fall Rune III", RuneCategory.BOOTS, 0xFF5555, "flame", "fire");
        add(list, "golden_carpet", "Golden Carpet Rune III", RuneCategory.BOOTS, 0xFFAA00, "dust", "xp");
        add(list, "rainbow_carpet", "Rainbow Carpet Rune III", RuneCategory.BOOTS, 0xFF55FF, "rainbow", "chime");


        add(list, "bite", "Bite Rune III", RuneCategory.BOW, 0xAA0000, "dust", "crit");
        add(list, "end", "End Rune III", RuneCategory.BOW, 0xAA00AA, "portal", "ender");
        add(list, "fire_spiral", "Fire Spiral Rune III", RuneCategory.BOW, 0xFFAA00, "flame", "fire");
        add(list, "gem", "Gem Rune III", RuneCategory.BOW, 0x00AA00, "dust", "xp");
        add(list, "golden", "Golden Rune III", RuneCategory.BOW, 0xFFFF55, "dust", "xp");
        add(list, "ice", "Ice Rune III", RuneCategory.BOW, 0xFFFFFF, "snow", "snow");
        add(list, "lavatears", "Lavatears Rune III", RuneCategory.BOW, 0xFF5555, "flame", "fire");
        add(list, "lava", "Lava Rune III", RuneCategory.BOW, 0xAA0000, "flame", "fire");
        add(list, "magical", "Magical Rune III", RuneCategory.BOW, 0xFF55FF, "enchant", "chime");
        add(list, "slimy", "Slimy Rune III", RuneCategory.BOW, 0x55FF55, "dust", "none");
        add(list, "smokey", "Smokey Rune III", RuneCategory.BOW, 0xAAAAAA, "cloud", "none");
        add(list, "wake", "Wake Rune III", RuneCategory.BOW, 0x5555FF, "soul_flame", "soul");
        add(list, "white_spiral", "White Spiral Rune III", RuneCategory.BOW, 0xFFFFFF, "cloud", "none");
        add(list, "fading_rainbow", "Fading Rainbow Rune III", RuneCategory.BOW, 0xFFAA00, "rainbow", "chime");
        add(list, "fiery_burst", "Fiery Burst Rune III", RuneCategory.BOW, 0xFF5555, "flame", "fire");
        add(list, "jerry", "Jerry Rune III", RuneCategory.BOW, 0xFFAA00, "spark", "villager");


        add(list, "blooming", "Blooming Rune III", RuneCategory.CHESTPLATE, 0x55FF55, "heart", "chime");
        add(list, "enchant_chest", "Enchant Rune III", RuneCategory.CHESTPLATE, 0xAAAAAA, "enchant", "chime");
        add(list, "grand_freezing_chest", "Grand Freezing Rune III", RuneCategory.CHESTPLATE, 0x55FFFF, "snow", "snow");
        add(list, "grand_gardening", "Grand Gardening Rune III", RuneCategory.CHESTPLATE, 0xFF5555, "dust", "chime");
        add(list, "grand_leafing", "Grand Leaf-ing Rune III", RuneCategory.CHESTPLATE, 0x55FF55, "dust", "none");
        add(list, "grand_searing_chest", "Grand Searing Rune III", RuneCategory.CHESTPLATE, 0xFF5555, "flame", "fire");
        add(list, "harmony", "Harmony Rune III", RuneCategory.CHESTPLATE, 0xFF55FF, "note", "note");
        add(list, "ornamental", "Ornamental Rune III", RuneCategory.CHESTPLATE, 0xFFAA00, "spark", "chime");
        add(list, "peafowl", "Peafowl Rune III", RuneCategory.CHESTPLATE, 0x55FFFF, "spark", "chime");
        add(list, "prancing_pumpkin", "Prancin' Pumpkin Rune III", RuneCategory.CHESTPLATE, 0xFFAA00, "flame", "fire");
        add(list, "primal_fear", "Primal Fear Rune III", RuneCategory.CHESTPLATE, 0xAA00AA, "portal", "ender");
        add(list, "snowrider", "Snowrider Rune III", RuneCategory.CHESTPLATE, 0x55FFFF, "snow", "snow");
        add(list, "sunny_spiral", "Sunny Spiral Rune III", RuneCategory.CHESTPLATE, 0xFFAA00, "flame", "chime");
        add(list, "super_pumpkin", "Super Pumpkin Rune III", RuneCategory.CHESTPLATE, 0xFFAA00, "flame", "fire");
        add(list, "turkey", "Turkey Rune III", RuneCategory.CHESTPLATE, 0xFFAA00, "dust", "none");
        add(list, "hearts_chest", "Hearts Rune III", RuneCategory.CHESTPLATE, 0xFF5555, "heart", "chime");
        add(list, "clouds_chest", "Clouds Rune III", RuneCategory.CHESTPLATE, 0xFFFFFF, "cloud", "none");


        add(list, "antlers", "Antlers Rune III", RuneCategory.HELMET, 0xFFAA00, "dust", "none");
        add(list, "blazing_sun", "Blazing Sun Rune III", RuneCategory.HELMET, 0xFFFF55, "flame", "fire");
        add(list, "crowned", "Crowned Rune III", RuneCategory.HELMET, 0xFFAA00, "spark", "chime");
        add(list, "rainy_day", "Rainy Day Rune III", RuneCategory.HELMET, 0x5555FF, "rain", "none");
        add(list, "smitten", "Smitten Rune III", RuneCategory.HELMET, 0xFF5555, "heart", "chime");
        add(list, "spellbound_helmet", "Spellbound Rune III", RuneCategory.HELMET, 0xFF5555, "enchant", "ender");


        add(list, "music", "Music Rune III", RuneCategory.WEAPON, 0x55FFFF, "note", "note");
        add(list, "blood", "Blood Rune III", RuneCategory.WEAPON, 0xAA0000, "dust", "crit");
        add(list, "lightning", "Lightning Rune III", RuneCategory.WEAPON, 0xFFFF55, "spark", "thunder");
        add(list, "hearts", "Hearts Rune III", RuneCategory.WEAPON, 0xFF5555, "heart", "chime");
        add(list, "pestilence", "Pestilence Rune III", RuneCategory.WEAPON, 0x00AA00, "dust", "none");
        add(list, "spirit", "Spirit Rune III", RuneCategory.WEAPON, 0x55FFFF, "soul_flame", "soul");
        add(list, "snow", "Snow Rune III", RuneCategory.WEAPON, 0xFFFFFF, "snow", "snow");
        add(list, "meow_music", "Meow Music Rune III", RuneCategory.WEAPON, 0xFF55FF, "note", "cat");
        add(list, "bark_music", "Bark Tunes Rune III", RuneCategory.WEAPON, 0xFFAA00, "note", "wolf");
        add(list, "jerry_weapon", "Jerry Rune III", RuneCategory.WEAPON, 0x55FF55, "spark", "villager");
        add(list, "explosifall", "Explosifall Rune III", RuneCategory.WEAPON, 0xFFAA00, "flame", "fire");
        add(list, "heartsplosion", "Heartsplosion Rune III", RuneCategory.WEAPON, 0xFF5555, "heart", "chime");
        add(list, "soultwist", "Soultwist Rune III", RuneCategory.WEAPON, 0xAA00AA, "soul_flame", "soul");
        add(list, "fading_blue", "Fading Blue Rune III", RuneCategory.WEAPON, 0x5555FF, "dust", "chime");
        add(list, "fading_green", "Fading Green Rune III", RuneCategory.WEAPON, 0x55FF55, "dust", "chime");
        add(list, "fading_white", "Fading White Rune III", RuneCategory.WEAPON, 0xFFFFFF, "cloud", "chime");
        add(list, "barkshatter", "Barkshatter Rune III", RuneCategory.WEAPON, 0xFFAA00, "dust", "crit");
        add(list, "soul_slice", "Soul Slice Rune III", RuneCategory.WEAPON, 0xFFAA00, "soul_flame", "soul");
        add(list, "fiery_burst_weapon", "Fiery Burst Rune III", RuneCategory.WEAPON, 0xFF5555, "flame", "fire");
        add(list, "gem_weapon", "Gem Rune III", RuneCategory.WEAPON, 0x55FF55, "dust", "xp");
        add(list, "hot_weapon", "Hot Rune III", RuneCategory.WEAPON, 0xFF5555, "flame", "fire");
        add(list, "zap_weapon", "Zap Rune III", RuneCategory.WEAPON, 0xFFFF55, "spark", "thunder");
        add(list, "lava_weapon", "Lava Rune III", RuneCategory.WEAPON, 0xFFAA00, "flame", "fire");
        add(list, "golden_weapon", "Golden Rune III", RuneCategory.WEAPON, 0xFFAA00, "dust", "xp");
        add(list, "bling", "Bling Rune III", RuneCategory.WEAPON, 0x55FFFF, "spark", "chime");
        add(list, "prismatic", "Prismatic Rune III", RuneCategory.WEAPON, 0xFF55FF, "rainbow", "chime");
        add(list, "grand_freezing", "Grand Freezing Rune III", RuneCategory.WEAPON, 0x55FFFF, "snow", "snow");
        add(list, "spellbound", "Spellbound Rune III", RuneCategory.WEAPON, 0xAA00AA, "enchant", "chime");
        add(list, "occult", "Occult Rune III", RuneCategory.WEAPON, 0xAA00AA, "portal", "ender");
        add(list, "lovers", "Lovers Rune III", RuneCategory.WEAPON, 0xFF5555, "heart", "chime");
        add(list, "rose", "Rose Rune III", RuneCategory.WEAPON, 0xFF5555, "heart", "chime");

        ALL_RUNES = List.copyOf(list);
        Map<String, RuneEntry> byId = new LinkedHashMap<>();
        for (RuneEntry entry : ALL_RUNES) {
            byId.put(entry.id().toLowerCase(Locale.ROOT), entry);
        }
        BY_ID = Collections.unmodifiableMap(byId);
    }

    private SkyblockRuneCatalog() {}

    private static void add(List<RuneEntry> list, String id, String name, RuneCategory category, int rgb, String particleStyle, String soundStyle) {
        list.add(new RuneEntry(id, name, category, rgb & 0xFFFFFF, particleStyle, soundStyle));
    }

    public static List<RuneEntry> getAllRunes() {
        return ALL_RUNES;
    }

    public static RuneEntry findById(String runeId) {
        if (runeId == null || runeId.isEmpty()) {
            return null;
        }
        return BY_ID.get(runeId.trim().toLowerCase(Locale.ROOT));
    }

    public static void populateFiltered(RuneCategory category, String query, List<RuneEntry> out) {
        out.clear();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        for (int i = 0, n = ALL_RUNES.size(); i < n; i++) {
            RuneEntry entry = ALL_RUNES.get(i);
            if (category != null && category != RuneCategory.ALL && entry.category() != category) {
                continue;
            }
            if (!q.isEmpty()
                    && !entry.name().toLowerCase(Locale.ROOT).contains(q)
                    && !entry.id().toLowerCase(Locale.ROOT).contains(q)
                    && !entry.category().label().toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            out.add(entry);
        }
    }
}
