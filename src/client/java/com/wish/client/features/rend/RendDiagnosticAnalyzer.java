package com.wish.client.features.rend;

import com.wish.client.features.SkyblockDetector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class RendDiagnosticAnalyzer {

    public static final float SIGNIFICANT_HP_DROP_RATIO = 0.15f;
    public static final float SIGNIFICANT_HP_DROP_ABS = 3500.0f;

    public static final long IDEAL_SWAP_MAX_MS = 1000L;
    public static final long IDEAL_SWAP_MARGIN_BEFORE_BB_MS = 150L;
    public static final long IDEAL_PULL_AFTER_BB_MIN_MS = 40L;
    public static final long IDEAL_PULL_AFTER_BB_MAX_MS = 800L;
    public static final double IDEAL_CAM_ANGLE_MAX_DEG = 25.0;
    public static final double IDEAL_SURF_MAX_M = 6.5;
    public static final double IDEAL_THROW_SURF_MAX_M = 11.5;
    public static final double IDEAL_DY_MIN_M = -3.0;
    public static final double IDEAL_DY_MAX_M = 3.0;
    public static final double STATS_DELTA_DISPLAY_THRESHOLD = 10.0;
    public static final double STATS_DROP_TIP_THRESHOLD = 50.0;

    private static final Pattern STRENGTH_TAB_PATTERN = Pattern.compile("(?i)strength\\s*:\\s*[^0-9\\-]*([0-9][0-9,]*(?:\\.[0-9]+)?)");
    private static final Pattern CRIT_DAMAGE_TAB_PATTERN = Pattern.compile("(?i)crit\\s+damage\\s*:\\s*[^0-9\\-]*([0-9][0-9,]*(?:\\.[0-9]+)?)");
    private static final Pattern PLAYER_CHAT_PREFIX_PATTERN = Pattern.compile("(?i)^(?:party|guild|co-op|officer|from|to)\\s*>|^\\s*(?:\\[[^\\]]+\\]\\s*)*[a-z0-9_]{3,16}\\s*:");
    private static final Pattern TERROR_STACKS_PATTERN = Pattern.compile("(?<![A-Za-z0-9])(T[1-3]!?)(?![A-Za-z0-9])");
    private static final Pattern CASTING_PATTERN = Pattern.compile("(?i)(?<![A-Za-z0-9])CASTING(?![A-Za-z0-9])");
    private static final Pattern STRENGTH_BUFF_PATTERN = Pattern.compile("(?i)you buffed yourself for \\+([0-9,]+)[^\\s]*\\s*strength");
    private static final Pattern AUTOPET_PATTERN = Pattern.compile("(?i)autopet equipped your\\s+(.+?)(?:!|\\s+view rule|$)");
    private static final Pattern SUMMON_PET_PATTERN = Pattern.compile("(?i)you summoned your\\s+(.+?)!");
    private static final Pattern EQUIPPED_PATTERN = Pattern.compile("(?i)you equipped\\s+(.+?)(?:!|$)");
    private static final Pattern TAB_PET_PATTERN = Pattern.compile("(?i)^\\s*(?:pet\\s*:\\s*)?(\\[lvl\\s*\\d+\\]\\s+.+)$");
    private static final Pattern SPAWN_DIR_PATTERN = Pattern.compile("(?i)\\b(LEFT|RIGHT|FRONT|BACK)!");
    private static final Pattern REND_CHAT_DAMAGE_PATTERN = Pattern.compile("(?i)(rend|pull).*?([0-9][0-9.,]*\\s*[kmb]?)");
    private static final Pattern COMMAND_COOLDOWN_PATTERN = Pattern.compile("(?i)command\\s+is\\s+on\\s+cooldown|try\\s+again\\s+in\\s+about\\s+a\\s+second");
    private static final Pattern LEADING_TAG_PATTERN = Pattern.compile("^\\s*(?:\\[[^\\]]+\\]\\s*)+");
    private static final Pattern SELF_PRONOUN_PATTERN = Pattern.compile("(?i)\\b(?:you|your)\\b");

    public record RendAttemptData(
            String spawnDirection,
            SkyBlockItemParser.ParsedItem throwWeapon,
            SkyBlockItemParser.ParsedItem pullWeapon,
            SkyBlockItemParser.ParsedItem backboneWeapon,
            long boneReturnMs,
            long armorSwapMs,
            long wardrobeDurationMs,
            boolean startedInReaper,
            String pullArmorSetSummary,
            boolean petUnverifiedAfterLoadout,
            String equippedSetName,
            boolean wardrobeOpenAtBackbone,
            int parasiticRightClicks,
            long pullClickMs,
            boolean ragnarockActive,
            int ragnarockStrength,
            boolean sotbActive,
            int sotbStrength,
            boolean reaperActive,
            boolean toxicPoisonActive,
            String activePetAtBackbone,
            String terrorStacksSeen,
            int preBoneArrowsFired,
            boolean mysticalForceError,
            boolean commandCooldownError,
            KuudraTracker.PositionMetrics throwPosition,
            KuudraTracker.PositionMetrics pullPosition,
            float kuudraHpAtPull,
            float kuudraMaxHp,
            float kuudraMinHpAfterPull,
            boolean rendDamageChatSeen,
            String rendDamageChatSnippet,
            long pullDamageDealt,
            double strengthAtPull,
            double critDamageAtPull,
            double bestStrength,
            double bestCritDamage,
            boolean kuudraDefeated,
            String terminationReason,
            boolean showSetupBuffs,
            boolean showImproveTips,
            List<RendTimelineEvent> timeline
    ) {
        public RendAttemptData(
                String spawnDirection,
                SkyBlockItemParser.ParsedItem throwWeapon,
                SkyBlockItemParser.ParsedItem pullWeapon,
                SkyBlockItemParser.ParsedItem backboneWeapon,
                long boneReturnMs,
                long armorSwapMs,
                long wardrobeDurationMs,
                boolean startedInReaper,
                String equippedSetName,
                boolean wardrobeOpenAtBackbone,
                int parasiticRightClicks,
                long pullClickMs,
                boolean ragnarockActive,
                int ragnarockStrength,
                boolean sotbActive,
                int sotbStrength,
                boolean reaperActive,
                boolean toxicPoisonActive,
                String activePetAtBackbone,
                String terrorStacksSeen,
                int preBoneArrowsFired,
                boolean mysticalForceError,
                boolean commandCooldownError,
                KuudraTracker.PositionMetrics throwPosition,
                KuudraTracker.PositionMetrics pullPosition,
                float kuudraHpAtPull,
                float kuudraMaxHp,
                float kuudraMinHpAfterPull,
                boolean rendDamageChatSeen,
                String rendDamageChatSnippet,
                long pullDamageDealt,
                double strengthAtPull,
                double critDamageAtPull,
                double bestStrength,
                double bestCritDamage,
                boolean kuudraDefeated,
                String terminationReason,
                boolean showSetupBuffs,
                boolean showImproveTips,
                List<RendTimelineEvent> timeline
        ) {
            this(
                    spawnDirection, throwWeapon, pullWeapon, backboneWeapon,
                    boneReturnMs, armorSwapMs, wardrobeDurationMs, startedInReaper,
                    "", false,
                    equippedSetName, wardrobeOpenAtBackbone, parasiticRightClicks, pullClickMs,
                    ragnarockActive, ragnarockStrength, sotbActive, sotbStrength,
                    reaperActive, toxicPoisonActive, activePetAtBackbone, terrorStacksSeen,
                    preBoneArrowsFired, mysticalForceError, commandCooldownError,
                    throwPosition, pullPosition, kuudraHpAtPull, kuudraMaxHp, kuudraMinHpAfterPull,
                    rendDamageChatSeen, rendDamageChatSnippet, pullDamageDealt,
                    strengthAtPull, critDamageAtPull, bestStrength, bestCritDamage,
                    kuudraDefeated, terminationReason, showSetupBuffs, showImproveTips, timeline
            );
        }

        public RendAttemptData(
                String spawnDirection,
                SkyBlockItemParser.ParsedItem throwWeapon,
                SkyBlockItemParser.ParsedItem pullWeapon,
                SkyBlockItemParser.ParsedItem backboneWeapon,
                long boneReturnMs,
                long armorSwapMs,
                String equippedSetName,
                boolean wardrobeOpenAtBackbone,
                int parasiticRightClicks,
                long pullClickMs,
                boolean ragnarockActive,
                int ragnarockStrength,
                boolean sotbActive,
                int sotbStrength,
                boolean reaperActive,
                boolean toxicPoisonActive,
                String activePetAtBackbone,
                String terrorStacksSeen,
                int preBoneArrowsFired,
                boolean mysticalForceError,
                boolean commandCooldownError,
                KuudraTracker.PositionMetrics throwPosition,
                KuudraTracker.PositionMetrics pullPosition,
                float kuudraHpAtPull,
                float kuudraMaxHp,
                float kuudraMinHpAfterPull,
                boolean rendDamageChatSeen,
                String rendDamageChatSnippet,
                long pullDamageDealt,
                double strengthAtPull,
                double critDamageAtPull,
                double bestStrength,
                double bestCritDamage,
                boolean kuudraDefeated,
                String terminationReason,
                boolean showSetupBuffs,
                boolean showImproveTips,
                List<RendTimelineEvent> timeline
        ) {
            this(
                    spawnDirection, throwWeapon, pullWeapon, backboneWeapon,
                    boneReturnMs, armorSwapMs, -1L, false,
                    "", false,
                    equippedSetName, wardrobeOpenAtBackbone, parasiticRightClicks, pullClickMs,
                    ragnarockActive, ragnarockStrength, sotbActive, sotbStrength,
                    reaperActive, toxicPoisonActive, activePetAtBackbone, terrorStacksSeen,
                    preBoneArrowsFired, mysticalForceError, commandCooldownError,
                    throwPosition, pullPosition, kuudraHpAtPull, kuudraMaxHp, kuudraMinHpAfterPull,
                    rendDamageChatSeen, rendDamageChatSnippet, pullDamageDealt,
                    strengthAtPull, critDamageAtPull, bestStrength, bestCritDamage,
                    kuudraDefeated, terminationReason, showSetupBuffs, showImproveTips, timeline
            );
        }

        public float hpDelta() {
            if (kuudraHpAtPull <= 0f || kuudraMinHpAfterPull < 0f) {
                return 0f;
            }
            return Math.max(0f, kuudraHpAtPull - kuudraMinHpAfterPull);
        }

        public float hpDropRatio() {
            float effectiveMax = Math.max(kuudraHpAtPull, Math.max(kuudraMaxHp, 25_000f));
            if (effectiveMax <= 0f) {
                return 0f;
            }
            return Math.min(1.0f, hpDelta() / effectiveMax);
        }
    }

    public record RendReport(
            boolean pullSucceeded,
            String probableCause,
            List<String> chatLines
    ) {
        public RendReport {
            probableCause = probableCause != null ? probableCause : "";
            chatLines = chatLines != null ? Collections.unmodifiableList(chatLines) : List.of();
        }
    }

    private RendDiagnosticAnalyzer() {
    }

    public static RendReport analyze(RendAttemptData data) {
        boolean hasPull = data.pullClickMs() >= 0L;
        float hpDelta = data.hpDelta();
        float hpDropRatio = data.hpDropRatio();
        boolean noBossTracked = data.kuudraHpAtPull() < 0f && !data.kuudraDefeated() && !data.rendDamageChatSeen();
        boolean pullSucceeded = data.kuudraDefeated()
                || data.rendDamageChatSeen()
                || data.pullDamageDealt() >= 10_000_000L
                || hpDropRatio >= SIGNIFICANT_HP_DROP_RATIO
                || hpDelta >= SIGNIFICANT_HP_DROP_ABS;
        boolean practiceOk = false;

        List<String> lines = new ArrayList<>(12);
        String dirTag = data.spawnDirection() != null && !data.spawnDirection().isEmpty()
                ? " \u00A78[" + data.spawnDirection() + "]"
                : "";
        String dmgTag = data.pullDamageDealt() > 0L
                ? " \u00A77(" + KuudraTracker.formatCompactDamage(data.pullDamageDealt()) + ")"
                : "";

        String probableCause = "";
        if (!pullSucceeded && noBossTracked) {
            String cause = determineProbableCause(data, hasPull);
            if (cause.startsWith("Check P3 arrows")) {
                pullSucceeded = true;
                practiceOk = true;
            }
        }

        if (pullSucceeded) {
            if (practiceOk) {
                lines.add("\u00A7d\u00A7lRend Kuudra T5" + dirTag + " \u00A78| \u00A7a\u00A7l\u2714 Practice Pull OK" + dmgTag);
            } else if (data.kuudraDefeated()) {
                lines.add("\u00A7d\u00A7lRend Kuudra T5" + dirTag + " \u00A78| \u00A7a\u00A7l\u2714 Kuudra Defeated!" + dmgTag);
            } else if (data.rendDamageChatSeen()) {
                String suffix = !dmgTag.isEmpty() ? dmgTag : " \u00A77(" + data.rendDamageChatSnippet() + ")";
                lines.add("\u00A7d\u00A7lRend Kuudra T5" + dirTag + " \u00A78| \u00A7a\u00A7l\u2714 Pull OK" + suffix);
            } else if (!dmgTag.isEmpty()) {
                lines.add("\u00A7d\u00A7lRend Kuudra T5" + dirTag + " \u00A78| \u00A7a\u00A7l\u2714 Pull OK" + dmgTag);
            } else {
                lines.add(String.format(
                        Locale.ROOT,
                        "\u00A7d\u00A7lRend Kuudra T5%s \u00A78| \u00A7a\u00A7l\u2714 Pull OK \u00A77(-%.0f%% HP)",
                        dirTag, hpDropRatio * 100f
                ));
            }
        } else {
            probableCause = determineProbableCause(data, hasPull);
            lines.add("\u00A7d\u00A7lRend Kuudra T5" + dirTag + " \u00A78| \u00A7c\u00A7l\u2716 Failed" + dmgTag);
            lines.add("\u00A7c\u2716 \u00A7f" + probableCause);
        }

        String timingLine = formatTimingSummary(data, hasPull);
        if (!timingLine.isEmpty()) {
            lines.add(timingLine);
        }

        if (data.showSetupBuffs()) {
            lines.add(formatSetupSummary(data));
            String statsLine = formatStatsSummary(data);
            if (!statsLine.isEmpty()) {
                lines.add(statsLine);
            }
        }

        if (data.showImproveTips()) {
            lines.addAll(buildImprovementTipLines(data, hasPull));
        }

        return new RendReport(pullSucceeded, probableCause, lines);
    }

    public static String formatTimingSummary(RendAttemptData data, boolean hasPull) {
        boolean hasSwap = data.armorSwapMs() >= 0L;
        boolean hasBb = data.boneReturnMs() >= 0L;
        boolean hasPullTiming = hasPull && hasBb;
        if (!hasSwap && !hasBb && !hasPullTiming) {
            return "";
        }

        String label = (data.startedInReaper() || data.reaperActive()) ? "Reaper\u2192Rend" : "Swap";
        List<String> parts = new ArrayList<>(3);

        if (hasSwap) {
            if (hasBb) {
                long margin = data.boneReturnMs() - data.armorSwapMs();
                String col;
                String marginText;
                if (margin < 0L) {
                    col = "\u00A7c";
                    marginText = " \u00A7c(+" + (-margin) + "ms LATE)";
                } else if (margin < IDEAL_SWAP_MARGIN_BEFORE_BB_MS) {
                    col = "\u00A7e";
                    marginText = " \u00A7e(+" + margin + "ms avant BB)";
                } else {
                    col = "\u00A7a";
                    marginText = " \u00A7a(+" + margin + "ms avant BB)";
                }
                parts.add("\u00A77" + label + ": " + col + data.armorSwapMs() + "ms" + marginText);
            } else {
                String col = data.armorSwapMs() <= IDEAL_SWAP_MAX_MS ? "\u00A7a" : "\u00A7e";
                parts.add("\u00A77" + label + ": " + col + data.armorSwapMs() + "ms");
            }
            if (data.wardrobeDurationMs() >= 0L) {
                parts.add("\u00A77/wd: \u00A7f" + data.wardrobeDurationMs() + "ms");
            }
        } else if (hasBb) {
            parts.add("\u00A77Swap: \u00A78-- \u00A78| \u00A77BB: \u00A7f" + data.boneReturnMs() + "ms");
        }

        if (hasPullTiming) {
            long pullDelta = data.pullClickMs() - data.boneReturnMs();
            String col;
            if (pullDelta < 0L) {
                col = "\u00A7c";
            } else if (pullDelta >= IDEAL_PULL_AFTER_BB_MIN_MS && pullDelta <= IDEAL_PULL_AFTER_BB_MAX_MS) {
                col = "\u00A7a";
            } else {
                col = "\u00A7e";
            }
            String sign = pullDelta >= 0L ? "+" : "";
            parts.add("\u00A77Pull: " + col + sign + pullDelta + "ms");
        }

        return String.join(" \u00A78| ", parts);
    }

    public static boolean isReaperArmorFingerprint(String fingerprint) {
        if (fingerprint == null || fingerprint.isEmpty()) {
            return false;
        }
        String up = fingerprint.toUpperCase(Locale.ROOT);
        return up.contains("REAPER_CHESTPLATE")
                || up.contains("REAPER_LEGGINGS")
                || up.contains("REAPER_BOOTS");
    }

    public static String summarizeEquippedArmorFingerprint(String fingerprint) {
        if (fingerprint == null || fingerprint.isEmpty()) {
            return "";
        }
        String[] slots = fingerprint.split("\\|", -1);
        int terrorCount = 0;
        int crimsonCount = 0;
        int reaperCount = 0;
        int auroraCount = 0;
        int hollowCount = 0;
        int fervorCount = 0;
        int necronCount = 0;
        int tuxedoCount = 0;
        String headLabel = "";
        boolean headIsTerror = false;

        for (int i = 0; i < slots.length && i < 4; i++) {
            String s = slots[i].trim().toUpperCase(Locale.ROOT);
            if (s.isEmpty() || s.equals("AIR") || s.equals("MINECRAFT:AIR")) {
                continue;
            }
            if (s.contains("TERROR_")) {
                terrorCount++;
                if (i == 0) headIsTerror = true;
            } else if (s.contains("CRIMSON_")) {
                crimsonCount++;
            } else if (s.contains("REAPER_")) {
                reaperCount++;
            } else if (s.contains("AURORA_")) {
                auroraCount++;
            } else if (s.contains("HOLLOW_")) {
                hollowCount++;
            } else if (s.contains("FERVOR_")) {
                fervorCount++;
            } else if (s.contains("NECRON_")) {
                necronCount++;
            } else if (s.contains("TUXEDO")) {
                tuxedoCount++;
            }

            if (i == 0) {
                if (s.contains("WARDEN_HELMET")) headLabel = "Warden";
                else if (s.contains("PRIMORDIAL")) headLabel = "Primordial";
                else if (s.contains("PRECURSOR_EYE")) headLabel = "Precursor";
                else if (s.contains("WITHER_GOGGLES")) headLabel = "Goggles";
                else if (s.contains("CLOVER_HELMET")) headLabel = "Clover";
            }
        }

        if (reaperCount > 0) {
            return "Reaper (" + reaperCount + "/4)!";
        }
        if (tuxedoCount > 0) {
            String base = tuxedoCount + "/4 Tux";
            if (!headLabel.isEmpty()) {
                return base + " + " + headLabel;
            }
            return base;
        }
        if (terrorCount > 0) {
            String base = terrorCount + "/4 Terror";
            if (!headIsTerror && !headLabel.isEmpty()) {
                return base + " + " + headLabel;
            }
            return base;
        }
        if (crimsonCount > 0) return crimsonCount + "/4 Crimson";
        if (auroraCount > 0) return auroraCount + "/4 Aurora";
        if (hollowCount > 0) return hollowCount + "/4 Hollow";
        if (fervorCount > 0) return fervorCount + "/4 Fervor";
        if (necronCount > 0) return necronCount + "/4 Necron";
        return "";
    }

    public static boolean isGoldenDragonPet(String petName) {
        return petName != null && petName.toLowerCase(Locale.ROOT).contains("golden dragon");
    }

    private static String formatSetupSummary(RendAttemptData data) {
        StringBuilder sb = new StringBuilder("\u00A77Buffs: ");
        sb.append(data.reaperActive() ? "\u00A7aReaper" : "\u00A78Reaper").append(" \u00A78/ ");
        sb.append(data.ragnarockActive() ? "\u00A7aRag" : "\u00A78Rag");
        sb.append(" \u00A78/ ").append(data.sotbActive() ? "\u00A7aSOTB" : "\u00A78SOTB");
        sb.append(" \u00A78/ ").append(data.toxicPoisonActive() ? "\u00A7aTox" : "\u00A78Tox");

        String rawTerror = data.terrorStacksSeen() != null ? data.terrorStacksSeen() : "";
        String terror = rawTerror.isEmpty() ? "\u00A78No T" : "\u00A7a" + rawTerror;
        sb.append(" \u00A78| ").append(terror);

        String setSummary = data.pullArmorSetSummary() != null ? data.pullArmorSetSummary() : "";
        if (!setSummary.isEmpty()) {
            String setCol = setSummary.contains("Reaper") ? "\u00A7c"
                    : (setSummary.contains("Tux") || setSummary.contains("Terror") ? "\u00A7a" : "\u00A7e");
            sb.append(" \u00A78| ").append(setCol).append(setSummary);
        }

        String rawPet = data.activePetAtBackbone() != null ? data.activePetAtBackbone() : "";
        String pet;
        if (data.petUnverifiedAfterLoadout() && !isGoldenDragonPet(rawPet)) {
            pet = "\u00A77Pet: Loadout (Tab lag)";
        } else if (rawPet.isEmpty()) {
            pet = "\u00A78Pet ?";
        } else if (isGoldenDragonPet(rawPet)) {
            pet = "\u00A7b" + rawPet;
        } else {
            pet = "\u00A7c" + rawPet;
        }
        sb.append(" \u00A78| ").append(pet);
        return sb.toString();
    }

    private static String formatStatsSummary(RendAttemptData data) {
        boolean compareBest = isGoldenDragonPet(data.activePetAtBackbone());
        List<String> segments = new ArrayList<>(3);
        if (data.strengthAtPull() >= 0.0) {
            String strPart = String.format(Locale.US, "\u00A7c\u2741%,.0f", data.strengthAtPull());
            if (compareBest && data.bestStrength() > 0.0) {
                double diff = data.strengthAtPull() - data.bestStrength();
                if (diff <= -STATS_DELTA_DISPLAY_THRESHOLD) {
                    strPart += String.format(Locale.US, " \u00A7c(-%,.0f)", -diff);
                } else if (diff >= STATS_DELTA_DISPLAY_THRESHOLD) {
                    strPart += String.format(Locale.US, " \u00A7a(+%,.0f)", diff);
                }
            }
            segments.add(strPart);
        }
        if (data.critDamageAtPull() >= 0.0) {
            String cdPart = String.format(Locale.US, "\u00A79\u2620%,.0f%%", data.critDamageAtPull());
            if (compareBest && data.bestCritDamage() > 0.0) {
                double diff = data.critDamageAtPull() - data.bestCritDamage();
                if (diff <= -STATS_DELTA_DISPLAY_THRESHOLD) {
                    cdPart += String.format(Locale.US, " \u00A7c(-%,.0f%%)", -diff);
                } else if (diff >= STATS_DELTA_DISPLAY_THRESHOLD) {
                    cdPart += String.format(Locale.US, " \u00A7a(+%,.0f%%)", diff);
                }
            }
            segments.add(cdPart);
        }
        if (segments.isEmpty()) {
            return "";
        }
        return "\u00A77Stats: " + String.join(" \u00A78| ", segments);
    }

    public static List<String> buildImprovementTipLines(RendAttemptData data, boolean hasPull) {
        List<String> tips = new ArrayList<>(6);

        if (hasPull && data.pullWeapon() != null && data.pullWeapon().hasUltimateDuplex()) {
            tips.add("Use Rend weapon (not Duplex)");
        } else if (hasPull && (data.pullWeapon() == null || !data.pullWeapon().hasUltimateRend())) {
            tips.add("Pull with a Rend weapon");
        }
        if (data.wardrobeOpenAtBackbone()) {
            tips.add("Close /wd before backbone");
        }
        if (data.commandCooldownError()) {
            tips.add("Avoid /wd cooldown before drop");
        }
        if (data.backboneWeapon() != null && !data.backboneWeapon().isEmpty()
                && !data.backboneWeapon().isBackboneHoldWeapon()
                && !data.backboneWeapon().hasUltimateRend()
                && !data.backboneWeapon().isBonemerang()) {
            tips.add("Bad hand at BB (was " + data.backboneWeapon().formatSummary() + ")");
        }
        if (data.parasiticRightClicks() > 0) {
            tips.add("No extra right-click after bone");
        }
        if (data.activePetAtBackbone() != null && !data.activePetAtBackbone().isEmpty()
                && !data.petUnverifiedAfterLoadout()
                && !isGoldenDragonPet(data.activePetAtBackbone())) {
            tips.add("Wrong pet (" + data.activePetAtBackbone() + " -> GDrag)");
        }
        if (data.pullArmorSetSummary() != null && data.pullArmorSetSummary().contains("Reaper")) {
            tips.add("Still wearing Reaper at pull!");
        }

        if (data.boneReturnMs() >= 0L && data.armorSwapMs() > data.boneReturnMs()) {
            tips.add("Swap earlier (" + (data.armorSwapMs() - data.boneReturnMs()) + "ms late)");
        } else if (data.boneReturnMs() >= 0L && data.armorSwapMs() >= 0L
                && (data.boneReturnMs() - data.armorSwapMs()) < IDEAL_SWAP_MARGIN_BEFORE_BB_MS) {
            long margin = data.boneReturnMs() - data.armorSwapMs();
            tips.add("Swap earlier (only " + margin + "ms before BB)");
        } else if (data.boneReturnMs() < 0L && data.armorSwapMs() > IDEAL_SWAP_MAX_MS) {
            tips.add(String.format(Locale.ROOT, "Swap faster (%.2fs -> <1.0s)", data.armorSwapMs() / 1000.0));
        }
        if (hasPull && !data.kuudraDefeated() && data.boneReturnMs() >= 0L && data.pullClickMs() < data.boneReturnMs()) {
            long early = data.boneReturnMs() - data.pullClickMs();
            tips.add("Pull later (+" + (early + 100) + "ms for backbone)");
        } else if (hasPull && data.boneReturnMs() >= 0L && (data.pullClickMs() - data.boneReturnMs()) > IDEAL_PULL_AFTER_BB_MAX_MS) {
            long late = data.pullClickMs() - data.boneReturnMs();
            tips.add("Pull faster (+" + late + "ms -> <" + IDEAL_PULL_AFTER_BB_MAX_MS + "ms)");
        }

        if (data.throwPosition() != null && data.throwPosition().valid()
                && data.throwPosition().distanceToSurface() > IDEAL_THROW_SURF_MAX_M) {
            tips.add(String.format(Locale.ROOT, "Throw bone closer (%.1fm -> <11m)", data.throwPosition().distanceToSurface()));
        }

        KuudraTracker.PositionMetrics pos = hasPull ? data.pullPosition() : data.throwPosition();
        if (pos != null && pos.valid()) {
            if (pos.lookAngleDeg() > IDEAL_CAM_ANGLE_MAX_DEG || pos.offCenterAngle()) {
                String dirHint = pos.formatCameraDirectionHint();
                if (!dirHint.isEmpty()) {
                    tips.add(dirHint);
                } else {
                    tips.add(String.format(Locale.ROOT, "Aim Kuudra face (%.0f\u00B0 -> <25\u00B0)", pos.lookAngleDeg()));
                }
            }
            if (pos.distanceToSurface() > IDEAL_SURF_MAX_M) {
                tips.add(String.format(Locale.ROOT, "Move closer (%.1fm -> 3-6m)", pos.distanceToSurface()));
            }
            if (pos.aboveRoof() || pos.deltaY() > IDEAL_DY_MAX_M) {
                tips.add(String.format(Locale.ROOT, "Go lower (too high, dY %+.1fm -> 0m)", pos.deltaY()));
            } else if (pos.tooLowInLava() || pos.deltaY() < IDEAL_DY_MIN_M) {
                tips.add(String.format(Locale.ROOT, "Go higher (too low, dY %+.1fm -> 0m)", pos.deltaY()));
            }
        }

        if (isGoldenDragonPet(data.activePetAtBackbone())) {
            List<String> dropParts = new ArrayList<>(2);
            if (data.bestStrength() > 0.0 && data.strengthAtPull() >= 0.0
                    && (data.bestStrength() - data.strengthAtPull()) >= STATS_DROP_TIP_THRESHOLD) {
                dropParts.add("Str -" + Math.round(data.bestStrength() - data.strengthAtPull()));
            }
            if (data.bestCritDamage() > 0.0 && data.critDamageAtPull() >= 0.0
                    && (data.bestCritDamage() - data.critDamageAtPull()) >= STATS_DROP_TIP_THRESHOLD) {
                dropParts.add("CD -" + Math.round(data.bestCritDamage() - data.critDamageAtPull()) + "%");
            }
            if (!dropParts.isEmpty()) {
                tips.add("Stats below Best (" + String.join(", ", dropParts) + ")");
            }
        }

        List<String> missingBuffs = new ArrayList<>(2);
        if (!data.ragnarockActive()) {
            missingBuffs.add("Rag");
        }
        if (!data.reaperActive()) {
            missingBuffs.add("Reaper");
        }
        if (!missingBuffs.isEmpty()) {
            tips.add("Missing buffs: " + String.join(", ", missingBuffs));
        }

        if (tips.isEmpty()) {
            return List.of("\u00A7a\u2605 Optimal timing, camera & pos!");
        }
        int limit = Math.min(5, tips.size());
        List<String> result = new ArrayList<>(limit);
        for (int i = 0; i < limit; i++) {
            result.add("\u00A7e\u2192 \u00A7f" + tips.get(i));
        }
        return result;
    }

    public static String determineProbableCause(RendAttemptData data, boolean hasPull) {
        if (!hasPull) {
            return "No pull left-click detected (" + data.terminationReason() + ")";
        }
        SkyBlockItemParser.ParsedItem pull = data.pullWeapon();
        if (pull != null && pull.hasUltimateDuplex()) {
            return "Pulled with Duplex (" + pull.formatSummary() + ") instead of Rend";
        }
        if (pull == null || !pull.hasUltimateRend()) {
            return "Held weapon missing ultimate_rend (" + (pull != null ? pull.formatSummary() : "Empty") + ")";
        }
        if (data.wardrobeOpenAtBackbone()) {
            return "Wardrobe/Loadouts still open at backbone";
        }
        if (data.boneReturnMs() >= 0L && data.armorSwapMs() > data.boneReturnMs()) {
            long lateMs = data.armorSwapMs() - data.boneReturnMs();
            if (data.commandCooldownError()) {
                return "Armor swap too late (+" + lateMs + "ms after backbone, /wd on cooldown)";
            }
            return "Armor swap too late (+" + lateMs + "ms after backbone)";
        }
        if (data.boneReturnMs() >= 0L && data.pullClickMs() < data.boneReturnMs()) {
            long earlyMs = data.boneReturnMs() - data.pullClickMs();
            return "Pulled " + earlyMs + "ms before backbone returned";
        }
        if (data.parasiticRightClicks() > 0) {
            return "Extra right-click after bone (crit overwritten)";
        }
        if (data.mysticalForceError()) {
            return "Ability blocked by Kuudra (mystical force)";
        }
        KuudraTracker.PositionMetrics pullPos = data.pullPosition();
        if (pullPos != null && pullPos.valid()) {
            if (pullPos.isOutOfPullRange()) {
                return String.format(Locale.ROOT, "Out of pull range (%.1fm from face)", pullPos.distanceToSurface());
            }
            if (pullPos.tooLowInLava()) {
                return String.format(Locale.ROOT, "Too low in lava at pull (dY %+.1fm)", pullPos.deltaY());
            }
            if (pullPos.offCenterAngle()) {
                String dirHint = pullPos.formatCameraDirectionHint();
                if (!dirHint.isEmpty()) {
                    return String.format(Locale.ROOT, "Off-center camera angle (%.0f\u00B0) (%s)", pullPos.lookAngleDeg(), dirHint);
                }
                return String.format(Locale.ROOT, "Off-center camera angle (%.0f\u00B0)", pullPos.lookAngleDeg());
            }
        }
        if (data.throwPosition() != null && data.throwPosition().valid() && data.throwPosition().aboveRoof()) {
            return String.format(Locale.ROOT, "Bone thrown above roof (dY %+.1fm)", data.throwPosition().deltaY());
        }
        if (data.boneReturnMs() < 0L) {
            return "Bonemerang return (backbone) not detected";
        }
        if (data.armorSwapMs() < 0L) {
            if (data.commandCooldownError()) {
                return "Armor swap blocked (/wd command on cooldown)";
            }
            return "No armor swap detected before backbone";
        }
        return "Check P3 arrows, server TPS, or teammate pull";
    }

    public static double parseStrengthFromTabLine(String rawLine) {
        return parseTabStatByPattern(rawLine, STRENGTH_TAB_PATTERN);
    }

    public static double parseCritDamageFromTabLine(String rawLine) {
        return parseTabStatByPattern(rawLine, CRIT_DAMAGE_TAB_PATTERN);
    }

    private static double parseTabStatByPattern(String rawLine, Pattern pattern) {
        if (rawLine == null || rawLine.isEmpty()) {
            return -1.0;
        }
        String clean = SkyblockDetector.stripColorCodes(rawLine).trim();
        Matcher m = pattern.matcher(clean);
        if (m.find()) {
            return parseTabNumberSafe(m.group(1), -1.0);
        }
        return -1.0;
    }

    public static String parsePetFromTabLine(String rawLine) {
        if (rawLine == null || rawLine.isEmpty()) {
            return "";
        }
        String clean = SkyblockDetector.stripColorCodes(rawLine).trim();
        Matcher m = TAB_PET_PATTERN.matcher(clean);
        if (m.find()) {
            return m.group(1).trim();
        }
        return "";
    }

    public static String parseTerrorStacks(String rawActionBar) {
        if (rawActionBar == null || rawActionBar.isEmpty()) {
            return "";
        }
        String clean = SkyblockDetector.stripColorCodes(rawActionBar);
        Matcher m = TERROR_STACKS_PATTERN.matcher(clean);
        if (m.find()) {
            return m.group(1);
        }
        return "";
    }

    public static boolean isRagnarockCastingActionBar(String rawActionBar) {
        if (rawActionBar == null || rawActionBar.isEmpty()) {
            return false;
        }
        String clean = SkyblockDetector.stripColorCodes(rawActionBar);
        return CASTING_PATTERN.matcher(clean).find();
    }

    public static int parseRagnarockStrength(String cleanChat) {
        int strength = parseStrengthBuffValue(cleanChat);
        return strength >= 200 ? strength : -1;
    }

    public static int parseSotbStrength(String cleanChat) {
        int strength = parseStrengthBuffValue(cleanChat);
        return (strength > 0 && strength < 200) ? strength : -1;
    }

    private static int parseStrengthBuffValue(String cleanChat) {
        if (cleanChat == null || cleanChat.isEmpty()) {
            return -1;
        }
        Matcher m = STRENGTH_BUFF_PATTERN.matcher(cleanChat);
        if (m.find()) {
            try {
                return Integer.parseInt(m.group(1).replace(",", ""));
            } catch (NumberFormatException ignored) {
                return -1;
            }
        }
        return -1;
    }

    public static boolean isToxicArrowPoisonChat(String cleanChat) {
        return cleanChat != null && cleanChat.toLowerCase(Locale.ROOT).contains("toxic arrow poison");
    }

    public static boolean isReaperSetName(String equippedSet) {
        return equippedSet != null && equippedSet.toLowerCase(Locale.ROOT).contains("reaper");
    }

    public static String parsePetChangeChat(String cleanChat) {
        if (cleanChat == null || cleanChat.isEmpty()) {
            return "";
        }
        Matcher auto = AUTOPET_PATTERN.matcher(cleanChat);
        if (auto.find()) {
            return auto.group(1).trim();
        }
        Matcher summon = SUMMON_PET_PATTERN.matcher(cleanChat);
        if (summon.find()) {
            return summon.group(1).trim();
        }
        return "";
    }

    public static String parseEquippedSet(String cleanChat) {
        if (cleanChat == null || cleanChat.isEmpty()) {
            return "";
        }
        Matcher m = EQUIPPED_PATTERN.matcher(cleanChat);
        if (m.find()) {
            return m.group(1).trim();
        }
        return "";
    }

    public static boolean isRagnarockCancelledChat(String cleanChat) {
        return cleanChat != null && cleanChat.toLowerCase(Locale.ROOT).contains("ragnarock was cancelled");
    }

    public static boolean isMysticalForceError(String cleanChat) {
        return cleanChat != null && cleanChat.toLowerCase(Locale.ROOT)
                .contains("a mystical force in this chamber prevents you from using that ability");
    }

    public static boolean isCommandCooldownError(String cleanChat) {
        return cleanChat != null && !cleanChat.isEmpty() && COMMAND_COOLDOWN_PATTERN.matcher(cleanChat).find();
    }

    public static boolean isKuudraDefeatedChat(String cleanChat) {
        if (cleanChat == null || cleanChat.isEmpty()) {
            return false;
        }
        String lower = cleanChat.toLowerCase(Locale.ROOT);
        return lower.contains("kuudra has been beaten")
                || lower.contains("kuudra down!")
                || lower.contains("good job everyone. a hard fought battle");
    }

    public static boolean isRendDamageChat(String cleanChat) {
        return isRendDamageChatForPlayer(cleanChat, "", "");
    }

    public static boolean isRendDamageChatForPlayer(String cleanChat, String playerName, String playerDisplayName) {
        if (cleanChat == null || cleanChat.isEmpty()) {
            return false;
        }
        if (PLAYER_CHAT_PREFIX_PATTERN.matcher(cleanChat).find()) {
            return false;
        }
        String lower = cleanChat.toLowerCase(Locale.ROOT);
        boolean isPulledFor = lower.contains("pulled for") && lower.contains("damage");
        boolean isRendDmg = lower.contains("rend")
                && (lower.contains("damage") || lower.contains("dealt") || REND_CHAT_DAMAGE_PATTERN.matcher(lower).find());
        if (!isPulledFor && !isRendDmg) {
            return false;
        }

        String subject = isPulledFor
                ? cleanChat.substring(0, lower.indexOf("pulled for"))
                : cleanChat;
        subject = LEADING_TAG_PATTERN.matcher(subject).replaceFirst("").trim();

        if (SELF_PRONOUN_PATTERN.matcher(subject).find()) {
            return true;
        }
        if (containsNameToken(subject, playerName)) {
            return true;
        }
        String cleanDisplay = stripRankPrefix(playerDisplayName);
        return containsNameToken(subject, cleanDisplay);
    }

    private static String stripRankPrefix(String name) {
        if (name == null || name.isEmpty()) {
            return "";
        }
        return LEADING_TAG_PATTERN.matcher(name).replaceFirst("").trim();
    }

    private static boolean containsNameToken(String text, String name) {
        if (text == null || text.isEmpty() || name == null) {
            return false;
        }
        String trimmedName = name.trim();
        if (trimmedName.length() < 2) {
            return false;
        }
        String lowerText = text.toLowerCase(Locale.ROOT);
        String lowerName = trimmedName.toLowerCase(Locale.ROOT);
        int nameLen = lowerName.length();
        int idx = 0;
        while ((idx = lowerText.indexOf(lowerName, idx)) >= 0) {
            boolean leftOk = idx == 0 || !isNameChar(lowerText.charAt(idx - 1));
            int end = idx + nameLen;
            boolean rightOk = end >= lowerText.length() || !isNameChar(lowerText.charAt(end));
            if (leftOk && rightOk) {
                return true;
            }
            idx += 1;
        }
        return false;
    }

    private static boolean isNameChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }

    public static String parseSpawnDirection(String cleanText) {
        if (cleanText == null || cleanText.isEmpty()) {
            return "";
        }
        Matcher m = SPAWN_DIR_PATTERN.matcher(cleanText);
        if (m.find()) {
            return m.group(1).toUpperCase(Locale.ROOT);
        }
        return "";
    }

    public static boolean isWardrobeOrLoadoutTitle(String cleanTitle) {
        if (cleanTitle == null || cleanTitle.isEmpty()) {
            return false;
        }
        String lower = cleanTitle.toLowerCase(Locale.ROOT);
        return lower.contains("wardrobe") || lower.contains("loadout");
    }

    private static double parseTabNumberSafe(String raw, double fallback) {
        if (raw == null || raw.isEmpty()) {
            return fallback;
        }
        try {
            return Double.parseDouble(raw.replace(",", ""));
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static double parseDoubleSafe(String raw, double fallback) {
        if (raw == null || raw.isEmpty()) {
            return fallback;
        }
        try {
            return Double.parseDouble(raw.replace(",", "."));
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
}
