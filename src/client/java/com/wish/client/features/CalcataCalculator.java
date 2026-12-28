package com.wish.client.features;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wish.client.util.HttpClientUtils;

import java.text.NumberFormat;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CalcataCalculator {

    public static final int MIN_TARGET_LEVEL = 1;
    public static final int MAX_TARGET_LEVEL = 99;
    public static final int MAX_HECATOMB_LEVEL = 10;
    public static final int MAX_BONZO_SHARD_LEVEL = 10;
    public static final double EXPERT_RING_BONUS_RATIO = 0.10;
    private static final double OVERFLOW_XP_PER_LEVEL = 200_000_000.0;

    private static final long[] LEVEL_XP_REQUIREMENTS = {
            0L,
            50L,
            75L,
            110L,
            160L,
            230L,
            330L,
            470L,
            670L,
            950L,
            1_340L,
            1_890L,
            2_665L,
            3_760L,
            5_260L,
            7_380L,
            10_300L,
            14_400L,
            20_000L,
            27_600L,
            38_000L,
            52_500L,
            71_500L,
            97_000L,
            132_000L,
            180_000L,
            243_000L,
            328_000L,
            445_000L,
            600_000L,
            800_000L,
            1_065_000L,
            1_410_000L,
            1_900_000L,
            2_500_000L,
            3_300_000L,
            4_300_000L,
            5_600_000L,
            7_200_000L,
            9_200_000L,
            12_000_000L,
            15_000_000L,
            19_000_000L,
            24_000_000L,
            30_000_000L,
            38_000_000L,
            48_000_000L,
            60_000_000L,
            75_000_000L,
            93_000_000L,
            116_250_000L
    };

    private static final double[] CUMULATIVE_LEVEL_XP = buildCumulativeTable();

    private static final Pattern CALCATA_DETECT_PATTERN = Pattern.compile("(?i)(?:^|\\s)!calcata(?:\\s|$)");
    private static final Pattern CALCATA_ARGS_PATTERN = Pattern.compile("(?i)(?:^|\\s)!calcata(?:\\s+(.+))?$");
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{2,16}$");

    private CalcataCalculator() {
    }

    private static double[] buildCumulativeTable() {
        double[] table = new double[LEVEL_XP_REQUIREMENTS.length];
        double total = 0.0;
        for (int i = 1; i < LEVEL_XP_REQUIREMENTS.length; i++) {
            total += LEVEL_XP_REQUIREMENTS[i];
            table[i] = total;
        }
        return table;
    }

    public enum DungeonFloor {
        ENTRANCE("e", "Entrance", false, 0, 55.0, 75),
        F1("f1", "F1", false, 1, 110.0, 75),
        F2("f2", "F2", false, 2, 220.0, 75),
        F3("f3", "F3", false, 3, 560.0, 75),
        F4("f4", "F4", false, 4, 1_420.0, 75),
        F5("f5", "F5", false, 5, 2_400.0, 75),
        F6("f6", "F6", false, 6, 4_880.0, 50),
        F7("f7", "F7", false, 7, 28_000.0, 25),
        M1("m1", "M1", true, 1, 15_000.0, 25),
        M2("m2", "M2", true, 2, 20_000.0, 25),
        M3("m3", "M3", true, 3, 35_000.0, 25),
        M4("m4", "M4", true, 4, 55_000.0, 25),
        M5("m5", "M5", true, 5, 70_000.0, 25),
        M6("m6", "M6", true, 6, 100_000.0, 25),
        M7("m7", "M7", true, 7, 300_000.0, 25);

        private final String key;
        private final String displayName;
        private final boolean masterMode;
        private final int tier;
        private final double baseSPlusXp;
        private final int maxBonusCompletions;

        DungeonFloor(String key, String displayName, boolean masterMode, int tier, double baseSPlusXp, int maxBonusCompletions) {
            this.key = key;
            this.displayName = displayName;
            this.masterMode = masterMode;
            this.tier = tier;
            this.baseSPlusXp = baseSPlusXp;
            this.maxBonusCompletions = maxBonusCompletions;
        }

        public String key() {
            return key;
        }

        public String displayName() {
            return displayName;
        }

        public boolean masterMode() {
            return masterMode;
        }

        public int tier() {
            return tier;
        }

        public double baseSPlusXp() {
            return baseSPlusXp;
        }

        public int maxBonusCompletions() {
            return maxBonusCompletions;
        }

        public static DungeonFloor parseFloor(String raw) {
            if (raw == null || raw.isBlank()) {
                return null;
            }
            String norm = raw.trim().toLowerCase(Locale.ROOT);
            if ("entrance".equals(norm)) {
                return ENTRANCE;
            }
            for (DungeonFloor floor : values()) {
                if (floor.key.equals(norm)) {
                    return floor;
                }
            }
            return null;
        }

        public static DungeonFloor fromModeAndTier(boolean master, int tier) {
            for (DungeonFloor floor : values()) {
                if (floor.masterMode == master && floor.tier == tier) {
                    return floor;
                }
            }
            return null;
        }
    }

    public enum DungeonClass {
        ARCHER("archer", "Arch"),
        BERSERK("berserk", "Bers"),
        HEALER("healer", "Heal"),
        MAGE("mage", "Mage"),
        TANK("tank", "Tank");

        private final String apiKey;
        private final String shortLabel;

        DungeonClass(String apiKey, String shortLabel) {
            this.apiKey = apiKey;
            this.shortLabel = shortLabel;
        }

        public String apiKey() {
            return apiKey;
        }

        public String shortLabel() {
            return shortLabel;
        }
    }

    public record CatacombsProfileData(
            String compactUuid,
            String username,
            String profileName,
            double catacombsXp,
            int highestRegularFloor,
            int highestMasterFloor,
            Map<DungeonFloor, Integer> completions,
            boolean hasExpertRing,
            int hecatombLevel,
            int bonzoShardLevel,
            double mayorXpBonusRatio,
            Map<DungeonClass, Double> classXp,
            int scarfAccessoryTier,
            int catacombsGraduateLevel,
            Map<DungeonClass, Integer> classPerkLevels
    ) {
        public CatacombsProfileData {
            completions = completions == null || completions.isEmpty() ? Map.of() : Map.copyOf(completions);
            classXp = classXp == null || classXp.isEmpty() ? Map.of() : Map.copyOf(classXp);
            classPerkLevels = classPerkLevels == null || classPerkLevels.isEmpty() ? Map.of() : Map.copyOf(classPerkLevels);
        }

        public CatacombsProfileData(
                String compactUuid,
                String username,
                String profileName,
                double catacombsXp,
                int highestRegularFloor,
                int highestMasterFloor,
                Map<DungeonFloor, Integer> completions,
                boolean hasExpertRing,
                int hecatombLevel,
                int bonzoShardLevel,
                double mayorXpBonusRatio
        ) {
            this(compactUuid, username, profileName, catacombsXp, highestRegularFloor, highestMasterFloor,
                    completions, hasExpertRing, hecatombLevel, bonzoShardLevel, mayorXpBonusRatio,
                    Map.of(), 0, 0, Map.of());
        }
    }

    public record ParsedCommandArgs(
            double targetLevel,
            DungeonFloor requestedFloor,
            String targetPlayer,
            String errorMessage
    ) {
    }

    public record CalculationResult(
            String playerName,
            double currentLevel,
            double targetLevel,
            DungeonFloor floor,
            long runsNeeded,
            double xpPerRun,
            boolean alreadyReached
    ) {
    }

    public static boolean containsCalcataCommand(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String clean = SkyblockDetector.stripColorCodes(text);
        return CALCATA_DETECT_PATTERN.matcher(clean).find();
    }

    public static ParsedCommandArgs parseCommandArgs(String rawText, String fallbackPlayer) {
        if (rawText == null || rawText.isBlank()) {
            return new ParsedCommandArgs(0, null, null, "Usage: !calcata <level> [floor] [player]");
        }
        String clean = SkyblockDetector.stripColorCodes(rawText).trim();
        Matcher matcher = CALCATA_ARGS_PATTERN.matcher(clean);
        if (!matcher.find()) {
            return new ParsedCommandArgs(0, null, null, "Usage: !calcata <level> [floor] [player]");
        }
        String tail = matcher.group(1);
        if (tail == null || tail.isBlank()) {
            return new ParsedCommandArgs(0, null, null, "Usage: !calcata <level> [floor] [player]");
        }

        String[] tokens = WHITESPACE_PATTERN.split(tail.trim());
        double targetLevel;
        try {
            targetLevel = Double.parseDouble(tokens[0].replace(',', '.'));
        } catch (NumberFormatException e) {
            return new ParsedCommandArgs(0, null, null, "Usage: !calcata <level> [floor] [player]");
        }
        if (!Double.isFinite(targetLevel) || targetLevel < MIN_TARGET_LEVEL || targetLevel > MAX_TARGET_LEVEL) {
            return new ParsedCommandArgs(0, null, null,
                    "Target Catacombs level must be between " + MIN_TARGET_LEVEL + " and " + MAX_TARGET_LEVEL + ".");
        }

        DungeonFloor requestedFloor = null;
        String targetPlayer = null;
        for (int i = 1; i < Math.min(tokens.length, 3); i++) {
            String token = tokens[i];
            if (token.isEmpty()) {
                continue;
            }
            DungeonFloor floorCandidate = DungeonFloor.parseFloor(token);
            if (floorCandidate != null && requestedFloor == null) {
                requestedFloor = floorCandidate;
            } else if (USERNAME_PATTERN.matcher(token).matches() && targetPlayer == null) {
                targetPlayer = token;
            } else {
                return new ParsedCommandArgs(0, null, null, "Invalid argument '" + token + "'. Usage: !calcata <level> [floor] [player]");
            }
        }

        if (targetPlayer == null || targetPlayer.isBlank()) {
            targetPlayer = (fallbackPlayer != null && !fallbackPlayer.isBlank()) ? fallbackPlayer.trim() : null;
        }
        if (targetPlayer == null || !USERNAME_PATTERN.matcher(targetPlayer).matches()) {
            return new ParsedCommandArgs(0, null, null, "Could not determine target player. Usage: !calcata <level> [floor] [player]");
        }

        return new ParsedCommandArgs(targetLevel, requestedFloor, targetPlayer, null);
    }

    public static double getCumulativeXpForLevel(double level) {
        if (!Double.isFinite(level) || level <= 0.0) {
            return 0.0;
        }
        if (level <= 50.0) {
            int baseLevel = (int) Math.floor(level);
            double fraction = level - baseLevel;
            double baseXp = CUMULATIVE_LEVEL_XP[baseLevel];
            if (baseLevel == 50 || fraction <= 0.0) {
                return baseXp;
            }
            return baseXp + fraction * LEVEL_XP_REQUIREMENTS[baseLevel + 1];
        }
        return CUMULATIVE_LEVEL_XP[50] + (level - 50.0) * OVERFLOW_XP_PER_LEVEL;
    }

    public static double getLevelForXp(double xp) {
        if (!Double.isFinite(xp) || xp <= 0.0) {
            return 0.0;
        }
        double lvl50Xp = CUMULATIVE_LEVEL_XP[50];
        if (xp >= lvl50Xp) {
            return 50.0 + (xp - lvl50Xp) / OVERFLOW_XP_PER_LEVEL;
        }
        for (int lvl = 1; lvl < CUMULATIVE_LEVEL_XP.length; lvl++) {
            if (xp < CUMULATIVE_LEVEL_XP[lvl]) {
                double prevXp = CUMULATIVE_LEVEL_XP[lvl - 1];
                double span = LEVEL_XP_REQUIREMENTS[lvl];
                return (lvl - 1) + (xp - prevXp) / span;
            }
        }
        return 50.0;
    }

    public static double getCompletionBonusRatio(DungeonFloor floor, int completions) {
        if (floor == null || completions <= 0) {
            return 0.0;
        }
        int capped = Math.min(completions, floor.maxBonusCompletions());
        return capped * 0.02;
    }

    public static double getHecatombBonusRatio(int hecatombLevel) {
        if (hecatombLevel <= 0) {
            return 0.0;
        }
        int clamped = Math.min(MAX_HECATOMB_LEVEL, hecatombLevel);

        return (0.40 + 0.16 * clamped) / 100.0;
    }

    public static double getBonzoShardBonusRatio(int bonzoShardLevel) {
        if (bonzoShardLevel <= 0) {
            return 0.0;
        }
        int clamped = Math.min(MAX_BONZO_SHARD_LEVEL, bonzoShardLevel);

        return clamped * 0.01;
    }

    public static double computeRunXp(
            DungeonFloor floor,
            int completions,
            boolean expertRing,
            int hecatombLevel,
            int bonzoShardLevel,
            double mayorXpBonusRatio
    ) {
        if (floor == null) {
            return 0.0;
        }
        double completionMult = 1.0 + getCompletionBonusRatio(floor, completions);
        double additiveBoosts = 1.0
                + (expertRing ? EXPERT_RING_BONUS_RATIO : 0.0)
                + getHecatombBonusRatio(hecatombLevel)
                + getBonzoShardBonusRatio(bonzoShardLevel)
                + Math.max(0.0, mayorXpBonusRatio);
        return floor.baseSPlusXp() * completionMult * additiveBoosts;
    }

    public static DungeonFloor resolveHighestFloor(CatacombsProfileData profile) {
        if (profile == null) {
            return null;
        }
        Map<DungeonFloor, Integer> completions = profile.completions();
        if (completions != null && !completions.isEmpty()) {
            for (int tier = 7; tier >= 1; tier--) {
                DungeonFloor master = DungeonFloor.fromModeAndTier(true, tier);
                if (master != null && completions.getOrDefault(master, 0) > 0) {
                    return master;
                }
            }
        }
        if (profile.highestMasterFloor() >= 1 && profile.highestMasterFloor() <= 7) {
            return DungeonFloor.fromModeAndTier(true, profile.highestMasterFloor());
        }
        if (completions != null && !completions.isEmpty()) {
            for (int tier = 7; tier >= 0; tier--) {
                DungeonFloor regular = DungeonFloor.fromModeAndTier(false, tier);
                if (regular != null && completions.getOrDefault(regular, 0) > 0) {
                    return regular;
                }
            }
        }
        if (profile.highestRegularFloor() >= 0 && profile.highestRegularFloor() <= 7) {
            return DungeonFloor.fromModeAndTier(false, profile.highestRegularFloor());
        }
        return null;
    }

    public static CalculationResult calculateRunsNeeded(
            CatacombsProfileData profile,
            double targetLevel,
            DungeonFloor explicitFloor
    ) {
        if (profile == null) {
            return null;
        }
        DungeonFloor floor = explicitFloor != null ? explicitFloor : resolveHighestFloor(profile);
        if (floor == null) {
            return null;
        }

        double currentXp = Math.max(0.0, profile.catacombsXp());
        double currentLevel = getLevelForXp(currentXp);
        double targetXp = getCumulativeXpForLevel(targetLevel);
        String playerName = (profile.username() != null && !profile.username().isBlank()) ? profile.username() : "Player";

        if (currentXp >= targetXp) {
            return new CalculationResult(playerName, currentLevel, targetLevel, floor, 0L, 0.0, true);
        }

        int currentCompletions = profile.completions() != null
                ? Math.max(0, profile.completions().getOrDefault(floor, 0))
                : 0;
        boolean expertRing = profile.hasExpertRing();
        int hecatombLevel = Math.max(0, Math.min(MAX_HECATOMB_LEVEL, profile.hecatombLevel()));
        int bonzoShardLevel = Math.max(0, Math.min(MAX_BONZO_SHARD_LEVEL, profile.bonzoShardLevel()));
        double mayorBonus = Math.max(0.0, profile.mayorXpBonusRatio());

        double remainingXp = targetXp - currentXp;
        long runs = 0L;

        while (remainingXp > 0.0 && currentCompletions < floor.maxBonusCompletions()) {
            double xpThisRun = computeRunXp(floor, currentCompletions, expertRing, hecatombLevel, bonzoShardLevel, mayorBonus);
            remainingXp -= xpThisRun;
            currentCompletions++;
            runs++;
        }

        double cappedXpPerRun = computeRunXp(floor, floor.maxBonusCompletions(), expertRing, hecatombLevel, bonzoShardLevel, mayorBonus);
        if (remainingXp > 0.0 && cappedXpPerRun > 0.0) {
            runs += (long) Math.ceil(remainingXp / cappedXpPerRun);
        }

        double effectiveXpPerRun = runs > 0 ? (targetXp - currentXp) / runs : cappedXpPerRun;
        return new CalculationResult(playerName, currentLevel, targetLevel, floor, runs, effectiveXpPerRun, false);
    }

    public static String formatResponseMessage(CalculationResult result) {
        if (result == null) {
            return "";
        }
        String targetStr = formatLevel(result.targetLevel());
        if (result.alreadyReached()) {
            return result.playerName() + " is already Cata " + targetStr + " (Current: " + formatLevel(result.currentLevel()) + ")";
        }
        String runsStr = NumberFormat.getIntegerInstance(Locale.US).format(result.runsNeeded());
        String runWord = result.runsNeeded() == 1L ? "run" : "runs";
        return result.playerName() + " needs " + runsStr + " " + result.floor().displayName() + " " + runWord + " to reach Cata " + targetStr;
    }

    public static String formatLevel(double level) {
        double rounded = Math.round(level * 100.0) / 100.0;
        if (Math.abs(rounded - Math.rint(rounded)) < 1e-6) {
            return Long.toString((long) Math.rint(rounded));
        }
        String formatted = String.format(Locale.ROOT, "%.2f", rounded);
        if (formatted.endsWith("0")) {
            formatted = formatted.substring(0, formatted.length() - 1);
        }
        return formatted;
    }

    public static CatacombsProfileData parseWorkerCatacombsResponse(String json) {
        JsonObject root = HttpClientUtils.parseJsonObject(json);
        if (root == null || !getBooleanOrFalse(root, "ok")) {
            return null;
        }
        JsonObject data = HttpClientUtils.getObjectOrNull(root, "data");
        if (data == null) {
            return null;
        }
        String uuid = HttpClientUtils.getStringOrEmpty(data, "uuid");
        String username = HttpClientUtils.getStringOrEmpty(data, "username");
        String profileName = HttpClientUtils.getStringOrEmpty(data, "profileName");
        double catacombsXp = Math.max(0.0, getDoubleOrZero(data, "catacombsXp"));
        int highestRegular = getIntOrDefault(data, "highestRegularFloor", -1);
        int highestMaster = getIntOrDefault(data, "highestMasterFloor", -1);
        boolean hasExpertRing = getBooleanOrFalse(data, "hasExpertRing");
        int scarfAccessoryTier = Math.max(0, Math.min(3, getIntOrDefault(data, "scarfAccessoryTier", 0)));
        int hecatombLevel = Math.max(0, Math.min(MAX_HECATOMB_LEVEL, getIntOrDefault(data, "hecatombLevel", 0)));
        int bonzoShardLevel = Math.max(0, Math.min(MAX_BONZO_SHARD_LEVEL, getIntOrDefault(data, "bonzoShardLevel", 0)));
        int catacombsGraduateLevel = Math.max(0, Math.min(10, getIntOrDefault(data, "catacombsGraduateLevel", 0)));
        double mayorXpBonusRatio = Math.max(0.0, Math.min(5.0, getDoubleOrZero(data, "mayorXpBonusRatio")));

        Map<DungeonFloor, Integer> completions = new EnumMap<>(DungeonFloor.class);
        JsonObject compObj = HttpClientUtils.getObjectOrNull(data, "completions");
        if (compObj != null) {
            for (Map.Entry<String, JsonElement> entry : compObj.entrySet()) {
                DungeonFloor floor = DungeonFloor.parseFloor(entry.getKey());
                if (floor == null || entry.getValue() == null || !entry.getValue().isJsonPrimitive()) {
                    continue;
                }
                int count = safeJsonInt(entry.getValue());
                if (count > 0) {
                    completions.put(floor, count);
                }
            }
        }

        Map<DungeonClass, Double> classXp = new EnumMap<>(DungeonClass.class);
        JsonObject classXpObj = HttpClientUtils.getObjectOrNull(data, "classXp");
        if (classXpObj != null) {
            for (DungeonClass dungeonClass : DungeonClass.values()) {
                double xp = Math.max(0.0, getDoubleOrZero(classXpObj, dungeonClass.apiKey()));
                if (xp > 0.0) {
                    classXp.put(dungeonClass, xp);
                }
            }
        }

        Map<DungeonClass, Integer> classPerkLevels = new EnumMap<>(DungeonClass.class);
        JsonObject classPerksObj = HttpClientUtils.getObjectOrNull(data, "classPerks");
        if (classPerksObj != null) {
            for (DungeonClass dungeonClass : DungeonClass.values()) {
                int lvl = Math.max(0, Math.min(5, getIntOrDefault(classPerksObj, dungeonClass.apiKey(), 0)));
                if (lvl > 0) {
                    classPerkLevels.put(dungeonClass, lvl);
                }
            }
        }

        return new CatacombsProfileData(
                uuid,
                username,
                profileName,
                catacombsXp,
                highestRegular,
                highestMaster,
                completions,
                hasExpertRing,
                hecatombLevel,
                bonzoShardLevel,
                mayorXpBonusRatio,
                classXp,
                scarfAccessoryTier,
                catacombsGraduateLevel,
                classPerkLevels
        );
    }

    private static boolean getBooleanOrFalse(JsonObject obj, String key) {
        if (obj == null || key == null || !obj.has(key)) {
            return false;
        }
        JsonElement el = obj.get(key);
        return el != null && el.isJsonPrimitive() && el.getAsBoolean();
    }

    private static double getDoubleOrZero(JsonObject obj, String key) {
        if (obj == null || key == null || !obj.has(key)) {
            return 0.0;
        }
        JsonElement el = obj.get(key);
        if (el == null || !el.isJsonPrimitive()) {
            return 0.0;
        }
        try {
            double val = el.getAsDouble();
            return Double.isFinite(val) ? val : 0.0;
        } catch (Exception ignored) {
            return 0.0;
        }
    }

    private static int getIntOrDefault(JsonObject obj, String key, int def) {
        if (obj == null || key == null || !obj.has(key)) {
            return def;
        }
        JsonElement el = obj.get(key);
        if (el == null || !el.isJsonPrimitive()) {
            return def;
        }
        try {
            return el.getAsInt();
        } catch (Exception ignored) {
            return def;
        }
    }

    private static int safeJsonInt(JsonElement el) {
        try {
            double val = el.getAsDouble();
            if (!Double.isFinite(val) || val < 0.0) {
                return 0;
            }
            return (int) Math.min(Integer.MAX_VALUE, Math.floor(val));
        } catch (Exception ignored) {
            return 0;
        }
    }
}
