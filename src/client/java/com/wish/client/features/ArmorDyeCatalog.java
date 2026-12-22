package com.wish.client.features;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Catalog of Minecraft vanilla dyes (16) and Hypixel SkyBlock dyes matching
 * hypixelskyblock.minecraft.wiki/w/Dyes: 42 Static Dyes + 27 Animated Dyes.
 */
public final class ArmorDyeCatalog {

    public enum DyeCategory {
        ALL("All"),
        MINECRAFT("Minecraft"),
        HYPIXEL("Hypixel"),
        ANIMATED("Animated");

        private final String label;

        DyeCategory(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public record DyeEntry(
            String id,
            String name,
            DyeCategory category,
            int[] paletteRgb,
            int cycleMs
    ) {
        public boolean isAnimated() {
            return cycleMs > 0 && paletteRgb != null && paletteRgb.length > 1;
        }

        public int primaryRgb() {
            return (paletteRgb != null && paletteRgb.length > 0) ? (paletteRgb[0] & 0xFFFFFF) : 0xFFFFFF;
        }

        public int resolveRgb(long timeMs) {
            if (paletteRgb == null || paletteRgb.length == 0) {
                return 0xFFFFFF;
            }
            if (!isAnimated()) {
                return paletteRgb[0] & 0xFFFFFF;
            }
            return sampleAnimatedPalette(paletteRgb, cycleMs, timeMs);
        }

        public String formatHex(long timeMs) {
            int rgb = resolveRgb(timeMs);
            return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
        }
    }

    private static final List<DyeEntry> ALL_DYES;
    private static final Map<String, DyeEntry> BY_ID;

    static {
        List<DyeEntry> list = new ArrayList<>();

        // Minecraft Vanilla Dyes (16)
        addStatic(list, "mc_white", "White Dye", DyeCategory.MINECRAFT, 0xF9FFFE);
        addStatic(list, "mc_light_gray", "Light Gray Dye", DyeCategory.MINECRAFT, 0x9D9D97);
        addStatic(list, "mc_gray", "Gray Dye", DyeCategory.MINECRAFT, 0x474F52);
        addStatic(list, "mc_black", "Black Dye", DyeCategory.MINECRAFT, 0x1D1D21);
        addStatic(list, "mc_brown", "Brown Dye", DyeCategory.MINECRAFT, 0x835432);
        addStatic(list, "mc_red", "Red Dye", DyeCategory.MINECRAFT, 0xB02E26);
        addStatic(list, "mc_orange", "Orange Dye", DyeCategory.MINECRAFT, 0xF9801D);
        addStatic(list, "mc_yellow", "Yellow Dye", DyeCategory.MINECRAFT, 0xFED83D);
        addStatic(list, "mc_lime", "Lime Dye", DyeCategory.MINECRAFT, 0x80C71F);
        addStatic(list, "mc_green", "Green Dye", DyeCategory.MINECRAFT, 0x5E7C16);
        addStatic(list, "mc_cyan", "Cyan Dye", DyeCategory.MINECRAFT, 0x169C9C);
        addStatic(list, "mc_light_blue", "Light Blue Dye", DyeCategory.MINECRAFT, 0x3AB3DA);
        addStatic(list, "mc_blue", "Blue Dye", DyeCategory.MINECRAFT, 0x3C44AA);
        addStatic(list, "mc_purple", "Purple Dye", DyeCategory.MINECRAFT, 0x8932B8);
        addStatic(list, "mc_magenta", "Magenta Dye", DyeCategory.MINECRAFT, 0xC74EBD);
        addStatic(list, "mc_pink", "Pink Dye", DyeCategory.MINECRAFT, 0xF38BAA);

        // Hypixel SkyBlock Static Dyes (42 - exact wiki list & hex codes)
        addStatic(list, "hp_aquamarine", "Aquamarine Dye", DyeCategory.HYPIXEL, 0x7FFFD4);
        addStatic(list, "hp_archfiend", "Archfiend Dye", DyeCategory.HYPIXEL, 0xB80036);
        addStatic(list, "hp_bingo_blue", "Bingo Blue Dye", DyeCategory.HYPIXEL, 0x002FA7);
        addStatic(list, "hp_bone", "Bone Dye", DyeCategory.HYPIXEL, 0xE3DAC9);
        addStatic(list, "hp_brass", "Brass Dye", DyeCategory.HYPIXEL, 0xB87333);
        addStatic(list, "hp_brick_red", "Brick Red Dye", DyeCategory.HYPIXEL, 0xCB4154);
        addStatic(list, "hp_byzantium", "Byzantium Dye", DyeCategory.HYPIXEL, 0x702963);
        addStatic(list, "hp_carmine", "Carmine Dye", DyeCategory.HYPIXEL, 0x960018);
        addStatic(list, "hp_celadon", "Celadon Dye", DyeCategory.HYPIXEL, 0xACE1AF);
        addStatic(list, "hp_celeste", "Celeste Dye", DyeCategory.HYPIXEL, 0xB2FFFF);
        addStatic(list, "hp_chocolate", "Chocolate Dye", DyeCategory.HYPIXEL, 0x7B3F00);
        addStatic(list, "hp_cyclamen", "Cyclamen Dye", DyeCategory.HYPIXEL, 0xF56FA1);
        addStatic(list, "hp_dark_purple", "Dark Purple Dye", DyeCategory.HYPIXEL, 0x301934);
        addStatic(list, "hp_dung", "Dung Dye", DyeCategory.HYPIXEL, 0x4F2A2A);
        addStatic(list, "hp_emerald", "Emerald Dye", DyeCategory.HYPIXEL, 0x50C878);
        addStatic(list, "hp_flame", "Flame Dye", DyeCategory.HYPIXEL, 0xE25822);
        addStatic(list, "hp_fossil", "Fossil Dye", DyeCategory.HYPIXEL, 0x866F12);
        addStatic(list, "hp_frostbitten", "Frostbitten Dye", DyeCategory.HYPIXEL, 0x09D8EB);
        addStatic(list, "hp_holly", "Holly Dye", DyeCategory.HYPIXEL, 0x3C6746);
        addStatic(list, "hp_iceberg", "Iceberg Dye", DyeCategory.HYPIXEL, 0x71A6D2);
        addStatic(list, "hp_jade", "Jade Dye", DyeCategory.HYPIXEL, 0x00A86B);
        addStatic(list, "hp_livid", "Livid Dye", DyeCategory.HYPIXEL, 0xCEB7AA);
        addStatic(list, "hp_mango", "Mango Dye", DyeCategory.HYPIXEL, 0xFDBE02);
        addStatic(list, "hp_matcha", "Matcha Dye", DyeCategory.HYPIXEL, 0x74A12E);
        addStatic(list, "hp_midnight", "Midnight Dye", DyeCategory.HYPIXEL, 0x50216C);
        addStatic(list, "hp_mocha", "Mocha Dye", DyeCategory.HYPIXEL, 0x967969);
        addStatic(list, "hp_mythological", "Mythological Dye", DyeCategory.HYPIXEL, 0x6F6F0C);
        addStatic(list, "hp_nadeshiko", "Nadeshiko Dye", DyeCategory.HYPIXEL, 0xF6ADC6);
        addStatic(list, "hp_necron", "Necron Dye", DyeCategory.HYPIXEL, 0xE7413C);
        addStatic(list, "hp_nyanza", "Nyanza Dye", DyeCategory.HYPIXEL, 0xE9FFDB);
        addStatic(list, "hp_pearlescent", "Pearlescent Dye", DyeCategory.HYPIXEL, 0x115555);
        addStatic(list, "hp_pelt", "Pelt Dye", DyeCategory.HYPIXEL, 0x50414C);
        addStatic(list, "hp_periwinkle", "Periwinkle Dye", DyeCategory.HYPIXEL, 0xCCCCFF);
        addStatic(list, "hp_pure_black", "Pure Black Dye", DyeCategory.HYPIXEL, 0x000000);
        addStatic(list, "hp_pure_blue", "Pure Blue Dye", DyeCategory.HYPIXEL, 0x0013FF);
        addStatic(list, "hp_pure_white", "Pure White Dye", DyeCategory.HYPIXEL, 0xFFFFFF);
        addStatic(list, "hp_pure_yellow", "Pure Yellow Dye", DyeCategory.HYPIXEL, 0xFFF700);
        addStatic(list, "hp_sangria", "Sangria Dye", DyeCategory.HYPIXEL, 0xD40808);
        addStatic(list, "hp_secret", "Secret Dye", DyeCategory.HYPIXEL, 0x7D7D7D);
        addStatic(list, "hp_tentacle", "Tentacle Dye", DyeCategory.HYPIXEL, 0x324D6C);
        addStatic(list, "hp_treasure", "Treasure Dye", DyeCategory.HYPIXEL, 0xFCD12A);
        addStatic(list, "hp_wild_strawberry", "Wild Strawberry Dye", DyeCategory.HYPIXEL, 0xFF43A4);

        // Hypixel SkyBlock Animated Dyes (27 - exact wiki list)
        addAnimated(list, "anim_aurora", "Aurora Dye", 4200,
                0x048F95, 0x00D4AA, 0x5A3EC8, 0xB537F2, 0x088D97, 0x048F95);
        addAnimated(list, "anim_beach", "Beach Dye", 4000,
                0x43ECC6, 0x57ECC7, 0xF4E285, 0x4CC9F0, 0x43ECC6);
        addAnimated(list, "anim_black_ice", "Black Ice Dye", 3800,
                0x0B2031, 0x091B2C, 0x26547C, 0x74C0FC, 0x0B2031);
        addAnimated(list, "anim_black_opal", "Black Opal Dye", 4000,
                0x0B1C5D, 0x0E1B5C, 0x480CA8, 0x4CC9F0, 0x7209B7, 0x0B1C5D);
        addAnimated(list, "anim_charcoal", "Charcoal Dye", 3600,
                0x21262A, 0x202429, 0x495057, 0x16191D, 0x21262A);
        addAnimated(list, "anim_dusk", "Dusk Dye", 4200,
                0x4F238A, 0x524594, 0x9D4EDD, 0xE07A5F, 0x4F238A);
        addAnimated(list, "anim_forest", "Forest Dye", 4000,
                0x1D3451, 0x1E3953, 0x2D6A4F, 0x52B788, 0x1D3451);
        addAnimated(list, "anim_frog", "Frog Dye", 3400,
                0x64D400, 0x65D400, 0x2B9348, 0xAACC00, 0x64D400);
        addAnimated(list, "anim_hellebore", "Hellebore Dye", 3800,
                0xE20F99, 0xE3179D, 0x800F2F, 0xFF758F, 0xE20F99);
        addAnimated(list, "anim_jerry", "Jerry Dye", 3600,
                0x65F753, 0x715854, 0xC49A6C, 0x8D6E63, 0x65F753);
        addAnimated(list, "anim_kingfisher", "Kingfisher Dye", 4000,
                0x004C57, 0x014F59, 0x00A8E8, 0xFF7B00, 0x004C57);
        addAnimated(list, "anim_lava", "Lava Dye", 3200,
                0xCA3B00, 0xC63900, 0xFF6D00, 0xFFBA08, 0x6A040F, 0xCA3B00);
        addAnimated(list, "anim_lucky", "Lucky Dye", 3400,
                0x87FF37, 0x006944, 0x2EC4B6, 0xB5E48C, 0x87FF37);
        addAnimated(list, "anim_marine", "Marine Dye", 4000,
                0x162875, 0x162876, 0x0077B6, 0x48CAE4, 0x162875);
        addAnimated(list, "anim_oasis", "Oasis Dye", 4200,
                0xBAFF81, 0xB7FF84, 0x48CAE4, 0xF4D35E, 0xBAFF81);
        addAnimated(list, "anim_ocean", "Ocean Dye", 4000,
                0x064DC3, 0x0554C9, 0x00B4D8, 0x90E0EF, 0x064DC3);
        addAnimated(list, "anim_pastel_sky", "Pastel Sky Dye", 4400,
                0xFB87FF, 0xED77FF, 0xA8DADC, 0xBDB2FF, 0xFFC6FF, 0xFB87FF);
        addAnimated(list, "anim_portal", "Portal Dye", 3800,
                0x5909C1, 0xD412F0, 0x9D4EDD, 0x3C096C, 0x5909C1);
        addAnimated(list, "anim_red_tulip", "Red Tulip Dye", 3600,
                0x8C0014, 0x8B0015, 0xE63946, 0xFF758F, 0x8C0014);
        addAnimated(list, "anim_rose", "Rose Dye", 3800,
                0xF06766, 0x310417, 0xA4133C, 0xFF758F, 0xF06766);
        addAnimated(list, "anim_sludge", "Sludge Dye", 3600,
                0x72D159, 0x6FCD58, 0x386641, 0xA7C957, 0x72D159);
        addAnimated(list, "anim_snowflake", "Snowflake Dye", 3600,
                0xACE5FF, 0xB2EAFE, 0xFFFFFF, 0x90E0EF, 0xACE5FF);
        addAnimated(list, "anim_spooky", "Spooky Dye", 3800,
                0x5118A5, 0x5219A8, 0xFF6D00, 0x70E000, 0x5118A5);
        addAnimated(list, "anim_spirit", "Spirit Dye", 3800,
                0x00AFB9, 0x00A9B4, 0x90E0EF, 0xE0FBFC, 0x00AFB9);
        addAnimated(list, "anim_sunflower", "Sunflower Dye", 3600,
                0xFFE507, 0xFFE107, 0xFF9F1C, 0xFFF3B0, 0xFFE507);
        addAnimated(list, "anim_sunset", "Sunset Dye", 4200,
                0xFFCC00, 0xFFC910, 0xF77F00, 0xEF476F, 0x7209B7, 0xFFCC00);
        addAnimated(list, "anim_warden", "Warden Dye", 3600,
                0x034150, 0x009295, 0x00B4D8, 0x022B3A, 0x034150);

        ALL_DYES = List.copyOf(list);
        Map<String, DyeEntry> map = new LinkedHashMap<>();
        for (DyeEntry entry : ALL_DYES) {
            map.put(entry.id().toLowerCase(Locale.ROOT), entry);
        }
        BY_ID = Collections.unmodifiableMap(map);
    }

    private ArmorDyeCatalog() {}

    private static void addStatic(List<DyeEntry> list, String id, String name, DyeCategory category, int rgb) {
        list.add(new DyeEntry(id, name, category, new int[]{rgb & 0xFFFFFF}, 0));
    }

    private static void addAnimated(List<DyeEntry> list, String id, String name, int cycleMs, int... stops) {
        int[] copy = new int[stops.length];
        for (int i = 0; i < stops.length; i++) {
            copy[i] = stops[i] & 0xFFFFFF;
        }
        list.add(new DyeEntry(id, name, DyeCategory.ANIMATED, copy, Math.max(400, cycleMs)));
    }

    public static List<DyeEntry> getAllDyes() {
        return ALL_DYES;
    }

    public static DyeEntry findById(String dyeId) {
        if (dyeId == null || dyeId.isEmpty()) {
            return null;
        }
        return BY_ID.get(dyeId.trim().toLowerCase(Locale.ROOT));
    }

    public static int resolveCurrentRgb(String dyeId, long timeMs) {
        DyeEntry entry = findById(dyeId);
        return entry != null ? entry.resolveRgb(timeMs) : -1;
    }

    public static boolean isAnimatedDye(String dyeId) {
        DyeEntry entry = findById(dyeId);
        return entry != null && entry.isAnimated();
    }

    public static void populateFiltered(DyeCategory category, String query, List<DyeEntry> out) {
        out.clear();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        for (int i = 0, n = ALL_DYES.size(); i < n; i++) {
            DyeEntry entry = ALL_DYES.get(i);
            if (category != DyeCategory.ALL && entry.category() != category) {
                continue;
            }
            if (!q.isEmpty() && !entry.name().toLowerCase(Locale.ROOT).contains(q)
                    && !entry.id().toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            out.add(entry);
        }
    }

    public static int sampleAnimatedPalette(int[] palette, int cycleMs, long timeMs) {
        int count = palette.length;
        if (count == 1) {
            return palette[0] & 0xFFFFFF;
        }
        int segments = count - 1;
        long wrapped = Math.floorMod(timeMs, cycleMs);
        double progress = ((double) wrapped / (double) cycleMs) * segments;
        int idx = Math.min(segments - 1, (int) progress);
        double t = progress - idx;

        int c1 = palette[idx];
        int c2 = palette[idx + 1];
        int r1 = (c1 >> 16) & 0xFF;
        int g1 = (c1 >> 8) & 0xFF;
        int b1 = c1 & 0xFF;
        int r2 = (c2 >> 16) & 0xFF;
        int g2 = (c2 >> 8) & 0xFF;
        int b2 = c2 & 0xFF;

        int r = (int) Math.round(r1 + (r2 - r1) * t);
        int g = (int) Math.round(g1 + (g2 - g1) * t);
        int b = (int) Math.round(b1 + (b2 - b1) * t);
        return ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }
}
