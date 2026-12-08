package com.wish.client.features;

import com.wish.client.features.CalcataCalculator.CatacombsProfileData;
import com.wish.client.features.CalcataCalculator.DungeonClass;
import com.wish.client.features.CalcataCalculator.DungeonFloor;

import java.text.NumberFormat;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Calca50Calculator {

    public static final double TARGET_CA50_LEVEL = 50.0;
    public static final double TARGET_CA50_XP = CalcataCalculator.getCumulativeXpForLevel(TARGET_CA50_LEVEL);
    public static final int MAX_SCARF_ACCESSORY_TIER = 3;
    public static final int MAX_CATACOMBS_GRADUATE_LEVEL = 10;
    public static final int MAX_CLASS_PERK_LEVEL = 5;
    private static final double PASSIVE_CLASS_XP_SHARE = 0.25;
    private static final double MAX_MAYOR_CLASS_BONUS = 0.50;
    private static final long MAX_SIMULATION_RUNS = 30_000_000L;

    private static final Pattern CALCA50_DETECT_PATTERN = Pattern.compile("(?i)(?:^|\\s)!cal(?:ca|ac)50(?:\\s|$)");
    private static final Pattern CALCA50_ARGS_PATTERN = Pattern.compile("(?i)(?:^|\\s)!cal(?:ca|ac)50(?:\\s+(.+))?$");
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{2,16}$");

    private Calca50Calculator() {
    }

    public record ParsedCommandArgs(
            String targetPlayer,
            String errorMessage
    ) {
    }

    public record CalculationResult(
            String playerName,
            DungeonFloor floor,
            long totalRuns,
            Map<DungeonClass, Long> runsPerClass,
            boolean alreadyReached
    ) {
    }

    public static boolean containsCalca50Command(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String clean = SkyblockDetector.stripColorCodes(text);
        return CALCA50_DETECT_PATTERN.matcher(clean).find();
    }

    public static ParsedCommandArgs parseCommandArgs(String rawText, String fallbackPlayer) {
        if (rawText == null || rawText.isBlank()) {
            return new ParsedCommandArgs(null, "Usage: !calca50 [player]");
        }
        String clean = SkyblockDetector.stripColorCodes(rawText).trim();
        Matcher matcher = CALCA50_ARGS_PATTERN.matcher(clean);
        if (!matcher.find()) {
            return new ParsedCommandArgs(null, "Usage: !calca50 [player]");
        }

        String targetPlayer = null;
        boolean sawRedundantM7 = false;
        String tail = matcher.group(1);
        if (tail != null && !tail.isBlank()) {
            String[] tokens = WHITESPACE_PATTERN.split(tail.trim());
            if (tokens.length > 2) {
                return new ParsedCommandArgs(null, "Usage: !calca50 [player]");
            }
            for (String token : tokens) {
                if (token.isEmpty()) {
                    continue;
                }
                if ("m7".equalsIgnoreCase(token) && !sawRedundantM7) {
                    sawRedundantM7 = true;
                } else if (DungeonFloor.parseFloor(token) != null) {
                    return new ParsedCommandArgs(null, "!calca50 always calculates using M7. Usage: !calca50 [player]");
                } else if (USERNAME_PATTERN.matcher(token).matches() && targetPlayer == null) {
                    targetPlayer = token;
                } else {
                    return new ParsedCommandArgs(null,
                            "Invalid argument '" + token + "'. Usage: !calca50 [player]");
                }
            }
        }

        if (targetPlayer == null || targetPlayer.isBlank()) {
            targetPlayer = (fallbackPlayer != null && !fallbackPlayer.isBlank()) ? fallbackPlayer.trim() : null;
        }
        if (targetPlayer == null || !USERNAME_PATTERN.matcher(targetPlayer).matches()) {
            return new ParsedCommandArgs(null, "Could not determine target player. Usage: !calca50 [player]");
        }

        return new ParsedCommandArgs(targetPlayer, null);
    }

    public static double getScarfAccessoryBonusRatio(int scarfAccessoryTier) {
        return switch (Math.max(0, Math.min(MAX_SCARF_ACCESSORY_TIER, scarfAccessoryTier))) {
            case 1 -> 0.02;
            case 2 -> 0.04;
            case 3 -> 0.06;
            default -> 0.0;
        };
    }

    public static double getCatacombsGraduateBonusRatio(int graduateLevel) {
        if (graduateLevel <= 0) {
            return 0.0;
        }
        int clamped = Math.min(MAX_CATACOMBS_GRADUATE_LEVEL, graduateLevel);

        return clamped * 0.02;
    }

    public static double getClassPerkBonusRatio(int perkLevel) {
        if (perkLevel <= 0) {
            return 0.0;
        }
        int clamped = Math.min(MAX_CLASS_PERK_LEVEL, perkLevel);

        return clamped * 0.02;
    }

    public static double computeSelectedClassXpPerRun(
            DungeonFloor floor,
            int hecatombLevel,
            int classPerkLevel,
            int scarfAccessoryTier,
            int catacombsGraduateLevel,
            double mayorXpBonusRatio
    ) {
        if (floor == null) {
            return 0.0;
        }

        double hecatombClassBonus = 2.0 * CalcataCalculator.getHecatombBonusRatio(hecatombLevel);
        double additiveMult = 1.0
                + hecatombClassBonus
                + getClassPerkBonusRatio(classPerkLevel)
                + getScarfAccessoryBonusRatio(scarfAccessoryTier)
                + getCatacombsGraduateBonusRatio(catacombsGraduateLevel);
        double mayorMult = 1.0 + Math.min(MAX_MAYOR_CLASS_BONUS, Math.max(0.0, mayorXpBonusRatio));
        return floor.baseSPlusXp() * additiveMult * mayorMult;
    }

    public static CalculationResult calculateRunsToCa50(CatacombsProfileData profile) {
        return calculateRunsToCa50(profile, DungeonFloor.M7);
    }

    public static CalculationResult calculateRunsToCa50(CatacombsProfileData profile, DungeonFloor explicitFloor) {
        if (profile == null) {
            return null;
        }
        DungeonFloor floor = explicitFloor != null ? explicitFloor : DungeonFloor.M7;

        DungeonClass[] classes = DungeonClass.values();
        double[] remainingXp = new double[classes.length];
        double[] xpPerRun = new double[classes.length];
        long[] runsDone = new long[classes.length];
        boolean anyRemaining = false;

        Map<DungeonClass, Double> currentClassXpMap = profile.classXp();
        Map<DungeonClass, Integer> classPerkMap = profile.classPerkLevels();
        for (int i = 0; i < classes.length; i++) {
            DungeonClass cls = classes[i];
            double current = currentClassXpMap != null ? Math.max(0.0, currentClassXpMap.getOrDefault(cls, 0.0)) : 0.0;
            remainingXp[i] = Math.max(0.0, TARGET_CA50_XP - current);
            if (remainingXp[i] > 0.0) {
                anyRemaining = true;
            }
            int perkLevel = classPerkMap != null ? classPerkMap.getOrDefault(cls, 0) : 0;
            xpPerRun[i] = computeSelectedClassXpPerRun(
                    floor,
                    profile.hecatombLevel(),
                    perkLevel,
                    profile.scarfAccessoryTier(),
                    profile.catacombsGraduateLevel(),
                    profile.mayorXpBonusRatio()
            );
        }

        String playerName = (profile.username() != null && !profile.username().isBlank()) ? profile.username() : "Player";
        if (!anyRemaining) {
            return new CalculationResult(playerName, floor, 0L, Map.of(), true);
        }

        long totalRuns = 0L;
        while (totalRuns < MAX_SIMULATION_RUNS) {
            int maxIndex = -1;
            double maxRemaining = 0.0;
            for (int i = 0; i < classes.length; i++) {
                if (remainingXp[i] > maxRemaining) {
                    maxRemaining = remainingXp[i];
                    maxIndex = i;
                }
            }
            if (maxIndex < 0) {
                break;
            }
            totalRuns++;
            runsDone[maxIndex]++;
            for (int i = 0; i < classes.length; i++) {
                double gained = (i == maxIndex) ? xpPerRun[i] : (xpPerRun[i] * PASSIVE_CLASS_XP_SHARE);
                remainingXp[i] -= gained;
            }
        }

        Map<DungeonClass, Long> runsMap = new EnumMap<>(DungeonClass.class);
        for (int i = 0; i < classes.length; i++) {
            if (runsDone[i] > 0L) {
                runsMap.put(classes[i], runsDone[i]);
            }
        }
        return new CalculationResult(playerName, floor, totalRuns, Map.copyOf(runsMap), false);
    }

    public static String formatResponseMessage(CalculationResult result) {
        if (result == null) {
            return "";
        }
        if (result.alreadyReached()) {
            return result.playerName() + " is already Class Avg 50";
        }
        NumberFormat nf = NumberFormat.getIntegerInstance(Locale.US);
        String runsStr = nf.format(result.totalRuns());
        String runWord = result.totalRuns() == 1L ? "run" : "runs";

        StringBuilder breakdown = new StringBuilder();
        for (DungeonClass cls : DungeonClass.values()) {
            long count = result.runsPerClass().getOrDefault(cls, 0L);
            if (count <= 0L) {
                continue;
            }
            if (!breakdown.isEmpty()) {
                breakdown.append(", ");
            }
            breakdown.append(nf.format(count)).append(' ').append(cls.shortLabel());
        }

        StringBuilder out = new StringBuilder();
        out.append(result.playerName())
                .append(" needs ")
                .append(runsStr)
                .append(' ')
                .append(result.floor().displayName())
                .append(' ')
                .append(runWord)
                .append(" to reach Class Avg 50");
        if (!breakdown.isEmpty()) {
            out.append(" (").append(breakdown).append(')');
        }
        return out.toString();
    }
}
