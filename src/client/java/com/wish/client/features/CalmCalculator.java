package com.wish.client.features;

import com.wish.client.features.CalcataCalculator.CatacombsProfileData;
import com.wish.client.features.CalcataCalculator.DungeonFloor;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CalmCalculator {

    public static final int MAX_BOSS_COLLECTION = 1_000;
    public static final int FIRST_BOSS_TIER = 1;
    public static final int LAST_BOSS_TIER = 7;

    private static final String[] BOSS_NAMES = {
            "",
            "Bonzo",
            "Scarf",
            "The Professor",
            "Thorn",
            "Livid",
            "Sadan",
            "Necron"
    };

    private static final Pattern CALM_DETECT_PATTERN = Pattern.compile("(?i)(?:^|\\s)!calm([1-7])(?:\\s|$)");
    private static final Pattern CALM_ARGS_PATTERN = Pattern.compile("(?i)(?:^|\\s)!calm([1-7])(?:\\s+(.+))?$");
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{2,16}$");

    private CalmCalculator() {
    }

    public enum CollectionMode {
        MASTER("Master", true),
        NORMAL("Normal", false);

        private final String displayName;
        private final boolean master;

        CollectionMode(String displayName, boolean master) {
            this.displayName = displayName;
            this.master = master;
        }

        public String displayName() {
            return displayName;
        }

        public boolean master() {
            return master;
        }

        public static CollectionMode parseMode(String raw) {
            if (raw == null || raw.isBlank()) {
                return null;
            }
            return switch (raw.trim().toLowerCase(Locale.ROOT)) {
                case "master", "mm" -> MASTER;
                case "normal", "nm" -> NORMAL;
                default -> null;
            };
        }
    }

    public record ParsedCommandArgs(
            int tier,
            String targetPlayer,
            CollectionMode mode,
            String errorMessage
    ) {
    }

    public record CalculationResult(
            String playerName,
            int tier,
            String bossName,
            DungeonFloor floor,
            long currentPoints,
            long runsNeeded,
            boolean alreadyCompleted
    ) {
    }

    public static boolean containsCalmCommand(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String clean = SkyblockDetector.stripColorCodes(text);
        return CALM_DETECT_PATTERN.matcher(clean).find();
    }

    public static String bossNameForTier(int tier) {
        if (tier < FIRST_BOSS_TIER || tier > LAST_BOSS_TIER) {
            return "Boss";
        }
        return BOSS_NAMES[tier];
    }

    public static ParsedCommandArgs parseCommandArgs(String rawText, String fallbackPlayer) {
        if (rawText == null || rawText.isBlank()) {
            return new ParsedCommandArgs(0, null, CollectionMode.MASTER, "Usage: !calm<1-7> [player] [normal|master]");
        }
        String clean = SkyblockDetector.stripColorCodes(rawText).trim();
        Matcher matcher = CALM_ARGS_PATTERN.matcher(clean);
        if (!matcher.find()) {
            return new ParsedCommandArgs(0, null, CollectionMode.MASTER, "Usage: !calm<1-7> [player] [normal|master]");
        }

        int tier = Integer.parseInt(matcher.group(1));
        String usage = "Usage: !calm" + tier + " [player] [normal|master]";

        String targetPlayer = null;
        CollectionMode requestedMode = null;
        String tail = matcher.group(2);
        if (tail != null && !tail.isBlank()) {
            String[] tokens = WHITESPACE_PATTERN.split(tail.trim());
            if (tokens.length > 2) {
                return new ParsedCommandArgs(tier, null, CollectionMode.MASTER, usage);
            }
            for (String token : tokens) {
                if (token.isEmpty()) {
                    continue;
                }
                CollectionMode modeCandidate = CollectionMode.parseMode(token);
                if (modeCandidate != null && requestedMode == null) {
                    requestedMode = modeCandidate;
                } else if (USERNAME_PATTERN.matcher(token).matches() && targetPlayer == null) {
                    targetPlayer = token;
                } else {
                    return new ParsedCommandArgs(tier, null, CollectionMode.MASTER,
                            "Invalid argument '" + token + "'. " + usage);
                }
            }
        }

        if (targetPlayer == null || targetPlayer.isBlank()) {
            targetPlayer = (fallbackPlayer != null && !fallbackPlayer.isBlank()) ? fallbackPlayer.trim() : null;
        }
        if (targetPlayer == null || !USERNAME_PATTERN.matcher(targetPlayer).matches()) {
            return new ParsedCommandArgs(tier, null, CollectionMode.MASTER,
                    "Could not determine target player. " + usage);
        }

        CollectionMode effectiveMode = requestedMode != null ? requestedMode : CollectionMode.MASTER;
        return new ParsedCommandArgs(tier, targetPlayer, effectiveMode, null);
    }

    public static CalculationResult calculateRemainingCollection(
            CatacombsProfileData profile,
            int tier,
            CollectionMode mode
    ) {
        if (profile == null || tier < FIRST_BOSS_TIER || tier > LAST_BOSS_TIER) {
            return null;
        }
        CollectionMode effectiveMode = mode != null ? mode : CollectionMode.MASTER;
        DungeonFloor normalFloor = DungeonFloor.fromModeAndTier(false, tier);
        DungeonFloor masterFloor = DungeonFloor.fromModeAndTier(true, tier);
        if (normalFloor == null || masterFloor == null) {
            return null;
        }

        Map<DungeonFloor, Integer> completions = profile.completions() != null ? profile.completions() : Map.of();
        long normalComps = Math.max(0L, completions.getOrDefault(normalFloor, 0));
        long masterComps = Math.max(0L, completions.getOrDefault(masterFloor, 0));
        long currentPoints = normalComps + (2L * masterComps);
        long remainingPoints = Math.max(0L, MAX_BOSS_COLLECTION - currentPoints);
        long runsNeeded = effectiveMode.master() ? ((remainingPoints + 1L) / 2L) : remainingPoints;
        DungeonFloor targetFloor = effectiveMode.master() ? masterFloor : normalFloor;

        String playerName = (profile.username() != null && !profile.username().isBlank()) ? profile.username() : "Player";
        return new CalculationResult(
                playerName,
                tier,
                bossNameForTier(tier),
                targetFloor,
                currentPoints,
                runsNeeded,
                remainingPoints == 0L
        );
    }

    public static String formatResponseMessage(CalculationResult result) {
        if (result == null) {
            return "";
        }
        NumberFormat nf = NumberFormat.getIntegerInstance(Locale.US);
        String progressSuffix = " (" + nf.format(result.currentPoints()) + "/1,000)";
        if (result.alreadyCompleted()) {
            return result.playerName() + " already finished " + result.bossName() + " boss collection" + progressSuffix;
        }
        String runsStr = nf.format(result.runsNeeded());
        String runWord = result.runsNeeded() == 1L ? "run" : "runs";
        return result.playerName()
                + " needs "
                + runsStr
                + ' '
                + result.floor().displayName()
                + ' '
                + runWord
                + " to finish "
                + result.bossName()
                + " boss collection"
                + progressSuffix;
    }
}
