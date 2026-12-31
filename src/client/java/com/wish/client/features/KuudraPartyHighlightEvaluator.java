package com.wish.client.features;

import com.wish.client.color.ColorUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


public final class KuudraPartyHighlightEvaluator {

    public enum PartyJoinStatus {
        NONE,
        OWN_PARTY,
        JOINABLE,
        WARNING,
        UNJOINABLE
    }

    public record ParsedPartyLore(
            boolean isKuudraParty,
            KuudraKeyTracker.KuudraTier tier,
            String note,
            int requiredCombatLevel,
            int memberCount,
            int emptySlots,
            boolean full,
            boolean hypixelBlocked,
            String hypixelBlockReason,
            List<String> memberNames
    ) {
        public ParsedPartyLore {
            memberNames = memberNames != null ? List.copyOf(memberNames) : Collections.emptyList();
        }
    }

    public record ParsedNoteRequirements(
            int minCompletions,
            int minMagicalPower,
            boolean requiresRend,
            boolean explicitlyNonRend,
            boolean requiresStun,
            boolean isCarry,
            boolean requiresVc
    ) {}

    public record PlayerSelfProfile(
            int combatLevel,
            int completions,
            int magicalPower,
            boolean hasRend,
            boolean canStun,
            boolean statsLoaded,
            String playerName
    ) {
        public PlayerSelfProfile(
                int combatLevel,
                int completions,
                int magicalPower,
                boolean hasRend,
                boolean canStun,
                boolean statsLoaded
        ) {
            this(combatLevel, completions, magicalPower, hasRend, canStun, statsLoaded, "");
        }
    }

    public record HighlightConfig(
            String tierFilter,
            String modeFilter,
            boolean blockFullParties,
            boolean blockCarryNotes,
            boolean warnOnVc,
            boolean warnOnStunNeed,
            String blockedKeywords,
            String requiredKeywords
    ) {}

    public record EvaluationResult(
            PartyJoinStatus status,
            List<String> reasons
    ) {
        public EvaluationResult {
            reasons = reasons != null ? List.copyOf(reasons) : Collections.emptyList();
        }
    }

    public static final float MIN_ALPHA = 0.15f;
    public static final float MAX_ALPHA = 0.90f;
    public static final int DEFAULT_OWN_PARTY_RGB = 0x38BDF8;
    public static final int DEFAULT_JOINABLE_RGB = 0x22CC55;
    public static final int DEFAULT_WARNING_RGB = 0xFFAA00;
    public static final int DEFAULT_UNJOINABLE_RGB = 0xEE3333;

    private static final int MAX_COMPLETIONS_CLAMP = 50000;
    private static final int MIN_VALID_MP = 200;
    private static final int MIN_STANDALONE_K_COMPS = 100;
    private static final int MIN_STANDALONE_PLUS_COMPS = 25;
    private static final int MAX_STANDALONE_PLUS_COMPS = 10000;

    private static final Pattern PARTY_TITLE_PATTERN = Pattern.compile(
            "(?i)^(?:\\[[^\\]]+\\]\\s*)?([A-Za-z0-9_]{1,16})['\u2019]s\\s+party$"
    );
    private static final Pattern NOTE_LINE_PATTERN = Pattern.compile("(?i)^note\\s*:\\s*(.+)$");
    private static final Pattern COMBAT_REQ_PATTERN = Pattern.compile(
            "(?i)(?:minimum\\s+combat\\s+level|combat\\s+level\\s+required|requires\\s+combat\\s+level)\\s*:?\\s*(\\d+)"
    );
    private static final Pattern HYPIXEL_BLOCK_PATTERN = Pattern.compile(
            "(?i)(?:party\\s+is\\s+full|this\\s+party\\s+is\\s+full|requires\\s+combat\\s+level|you\\s+do\\s+not\\s+meet|requires\\s+.+\\s+completion|requires\\s+.+\\s+reputation|cannot\\s+join)"
    );

    private static final Pattern MP_REQ_PATTERN = Pattern.compile(
            "(?i)(?<![a-z0-9/])(\\d+(?:\\.\\d+)?)\\s*(k)?\\+?\\s*mp\\b"
    );
    private static final Pattern RUN_TIME_PATTERN = Pattern.compile("\\b\\d+:\\d+\\b");
    private static final Pattern SUB_TIME_PATTERN = Pattern.compile("(?i)\\bsub\\s*\\d+(?:\\.\\d+)?\\b");
    private static final Pattern FRACTION_PATTERN = Pattern.compile("\\b\\d+\\s*/\\s*\\d+\\b");
    private static final Pattern LEVEL_TOKEN_PATTERN = Pattern.compile(
            "(?i)\\b(?:sb|sblvl|lvl|lv|level|combat|cata|c)\\s*\\d+\\+?"
    );
    private static final Pattern TIER_PHASE_PATTERN = Pattern.compile("(?i)\\b[tp][1-5]\\b");
    private static final Pattern PRICE_TOKEN_PATTERN = Pattern.compile("(?i)\\b\\d+(?:\\.\\d+)?\\s*m\\b");

    private static final Pattern EXPLICIT_COMPS_PATTERN = Pattern.compile(
            "(?i)(?<![a-z0-9])(\\d+(?:\\.\\d+)?)\\s*(k)?\\+?\\s*(?:comps?|runs?|kc|kills?)\\b"
    );
    private static final Pattern STANDALONE_K_PATTERN = Pattern.compile(
            "(?i)(?<![a-z0-9])(\\d+(?:\\.\\d+)?)\\s*k\\+?(?![a-z0-9])"
    );
    private static final Pattern STANDALONE_PLUS_PATTERN = Pattern.compile(
            "(?<![a-z0-9])(\\d{2,4})\\+(?![a-z0-9])"
    );

    private static final Pattern NON_REND_PATTERN = Pattern.compile(
            "(?i)\\b(?:no[\\s-]?rend|non[\\s-]?rend|duplex|drain)\\b"
    );
    private static final Pattern REND_PATTERN = Pattern.compile("(?i)\\brend\\b");
    private static final Pattern STUN_PATTERN = Pattern.compile("(?i)\\bstun\\b");
    private static final Pattern STUN_NEGATED_PATTERN = Pattern.compile(
            "(?i)\\b(?:no|have|got|has|with)\\s+stun\\b"
    );
    private static final Pattern CARRY_PATTERN = Pattern.compile(
            "(?i)\\b(?:carry|carries|free\\s*carry|paid|paying|selling|buy(?:ing)?\\s*carry)\\b"
    );
    private static final Pattern VC_PATTERN = Pattern.compile("(?i)\\bvc\\b");
    private static final Pattern NO_VC_PATTERN = Pattern.compile("(?i)\\bno\\s*vc\\b");

    private KuudraPartyHighlightEvaluator() {}

    public static ParsedPartyLore parsePartyLore(List<String> cleanLines) {
        if (!KuudraPartyAnalyzer.isKuudraPartyTooltip(cleanLines)) {
            return new ParsedPartyLore(false, null, "", 0, 0, 0, false, false, "", List.of());
        }
        KuudraKeyTracker.KuudraTier tier = KuudraPartyAnalyzer.parseTooltipKuudraTier(cleanLines);
        String note = "";
        int reqCombat = 0;
        int memberCount = 0;
        int emptySlots = 0;
        boolean inMembers = false;
        boolean hypixelBlocked = false;
        String blockReason = "";
        List<String> memberNames = new ArrayList<>(4);

        for (int i = 0; i < cleanLines.size(); i++) {
            String raw = cleanLines.get(i);
            if (raw == null) {
                continue;
            }
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                if (inMembers) {
                    inMembers = false;
                }
                continue;
            }

            if (note.isEmpty()) {
                Matcher noteMatcher = NOTE_LINE_PATTERN.matcher(trimmed);
                if (noteMatcher.find()) {
                    note = noteMatcher.group(1).trim();
                }
            }

            if (reqCombat == 0) {
                Matcher combatMatcher = COMBAT_REQ_PATTERN.matcher(trimmed);
                if (combatMatcher.find()) {
                    reqCombat = safeParseInt(combatMatcher.group(1), 0);
                }
            }

            if (!hypixelBlocked && HYPIXEL_BLOCK_PATTERN.matcher(trimmed).find()) {
                hypixelBlocked = true;
                blockReason = trimmed;
            }

            if (trimmed.equalsIgnoreCase("Members:")) {
                inMembers = true;
                continue;
            }

            if (inMembers) {
                String lower = trimmed.toLowerCase(Locale.ROOT);
                if (lower.contains("to join")) {
                    inMembers = false;
                } else if (lower.equals("empty")) {
                    emptySlots++;
                } else {
                    String memberName = KuudraPartyAnalyzer.parseTooltipMemberName(trimmed);
                    if (!memberName.isEmpty()) {
                        memberCount++;
                        memberNames.add(memberName);
                    }
                }
            }
        }

        boolean full = memberCount >= 4 || (memberCount > 0 && emptySlots == 0);
        return new ParsedPartyLore(true, tier, note, reqCombat, memberCount, emptySlots, full, hypixelBlocked, blockReason, memberNames);
    }

    public static ParsedNoteRequirements parseNoteRequirements(String note) {
        if (note == null || note.isBlank()) {
            return new ParsedNoteRequirements(0, 0, false, false, false, false, false);
        }

        int minMp = 0;
        Matcher mpMatcher = MP_REQ_PATTERN.matcher(note);
        StringBuffer withoutMp = new StringBuffer();
        while (mpMatcher.find()) {
            double val = safeParseDouble(mpMatcher.group(1), 0.0);
            if (mpMatcher.group(2) != null) {
                val *= 1000.0;
            }
            int parsedMp = (int) Math.round(val);
            if (parsedMp >= MIN_VALID_MP && parsedMp > minMp) {
                minMp = parsedMp;
            }
            mpMatcher.appendReplacement(withoutMp, " ");
        }
        mpMatcher.appendTail(withoutMp);

        String working = withoutMp.toString();
        working = RUN_TIME_PATTERN.matcher(working).replaceAll(" ");
        working = SUB_TIME_PATTERN.matcher(working).replaceAll(" ");
        working = FRACTION_PATTERN.matcher(working).replaceAll(" ");
        working = LEVEL_TOKEN_PATTERN.matcher(working).replaceAll(" ");
        working = TIER_PHASE_PATTERN.matcher(working).replaceAll(" ");
        working = PRICE_TOKEN_PATTERN.matcher(working).replaceAll(" ");

        int minComps = extractMaxCompletions(working);

        boolean explicitlyNonRend = NON_REND_PATTERN.matcher(note).find();
        boolean requiresRend = !explicitlyNonRend && REND_PATTERN.matcher(note).find();
        boolean requiresStun = STUN_PATTERN.matcher(note).find() && !STUN_NEGATED_PATTERN.matcher(note).find();
        boolean isCarry = CARRY_PATTERN.matcher(note).find();
        boolean requiresVc = VC_PATTERN.matcher(note).find() && !NO_VC_PATTERN.matcher(note).find();

        return new ParsedNoteRequirements(
                minComps, minMp, requiresRend, explicitlyNonRend, requiresStun, isCarry, requiresVc
        );
    }

    public static EvaluationResult evaluate(
            List<String> cleanLines,
            PlayerSelfProfile self,
            HighlightConfig cfg
    ) {
        return evaluate(cleanLines, self, cfg, null);
    }

    public static EvaluationResult evaluate(
            List<String> cleanLines,
            PlayerSelfProfile self,
            HighlightConfig cfg,
            Map<String, KuudraPartyAnalyzer.KuudraPartyProfile> memberProfiles
    ) {
        ParsedPartyLore lore = parsePartyLore(cleanLines);
        if (!lore.isKuudraParty()) {
            return new EvaluationResult(PartyJoinStatus.NONE, List.of());
        }
        if (isOwnParty(lore, cleanLines, self != null ? self.playerName() : "")) {
            return new EvaluationResult(PartyJoinStatus.OWN_PARTY, List.of());
        }

        ParsedNoteRequirements noteReq = parseNoteRequirements(lore.note());
        List<String> hardFails = new ArrayList<>();
        collectHardFails(lore, noteReq, self, cfg, hardFails);
        if (!hardFails.isEmpty()) {
            return new EvaluationResult(PartyJoinStatus.UNJOINABLE, hardFails);
        }

        List<String> warnings = new ArrayList<>();
        collectWarnings(lore, noteReq, self, cfg, memberProfiles, warnings);
        if (!warnings.isEmpty()) {
            return new EvaluationResult(PartyJoinStatus.WARNING, warnings);
        }

        return new EvaluationResult(PartyJoinStatus.JOINABLE, List.of());
    }

    private static void collectHardFails(
            ParsedPartyLore lore,
            ParsedNoteRequirements noteReq,
            PlayerSelfProfile self,
            HighlightConfig cfg,
            List<String> hardFails
    ) {
        if (lore.hypixelBlocked()) {
            hardFails.add(lore.hypixelBlockReason());
        }
        if (cfg.blockFullParties() && lore.full()) {
            hardFails.add("Party full");
        }
        String tierFilter = cfg.tierFilter() != null ? cfg.tierFilter().trim().toUpperCase(Locale.ROOT) : "ANY";
        if (!"ANY".equals(tierFilter) && lore.tier() != null && !tierFilter.equals(lore.tier().name())) {
            hardFails.add("Tier " + lore.tier().shortLabel());
        }
        if (lore.requiredCombatLevel() > 0 && self.combatLevel() < lore.requiredCombatLevel()) {
            hardFails.add("Combat " + lore.requiredCombatLevel() + " req (you: " + self.combatLevel() + ")");
        }
        if (cfg.blockCarryNotes() && noteReq.isCarry()) {
            hardFails.add("Carry / paid note");
        }

        String noteLower = lore.note().toLowerCase(Locale.ROOT);
        checkKeywordFilters(noteLower, cfg.blockedKeywords(), cfg.requiredKeywords(), hardFails);

        String modeFilter = cfg.modeFilter() != null ? cfg.modeFilter().trim().toUpperCase(Locale.ROOT) : "ANY";
        if ("REND".equals(modeFilter) && noteReq.explicitlyNonRend()) {
            hardFails.add("Non-Rend note");
        } else if ("NON_REND".equals(modeFilter) && noteReq.requiresRend()) {
            hardFails.add("Rend note");
        }

        if (noteReq.requiresRend() && self.statsLoaded() && !self.hasRend()) {
            hardFails.add("Note requires Rend");
        }
        if (noteReq.minCompletions() > 0 && self.completions() >= 0 && self.completions() < noteReq.minCompletions()) {
            hardFails.add("Note req " + noteReq.minCompletions() + "+ comps (you: " + self.completions() + ")");
        }
        if (noteReq.minMagicalPower() > 0 && self.magicalPower() >= 0 && self.magicalPower() < noteReq.minMagicalPower()) {
            hardFails.add("Note req " + noteReq.minMagicalPower() + "+ MP (you: " + self.magicalPower() + ")");
        }
    }

    private static void checkKeywordFilters(
            String noteLower,
            String blockedKeywords,
            String requiredKeywords,
            List<String> hardFails
    ) {
        if (blockedKeywords != null && !blockedKeywords.isBlank()) {
            String[] parts = blockedKeywords.split(",");
            for (int i = 0; i < parts.length; i++) {
                String kw = parts[i].trim();
                if (!kw.isEmpty() && noteLower.contains(kw.toLowerCase(Locale.ROOT))) {
                    hardFails.add("Blocked: " + kw);
                    break;
                }
            }
        }
        if (requiredKeywords != null && !requiredKeywords.isBlank()) {
            String[] parts = requiredKeywords.split(",");
            boolean hasAnyValid = false;
            boolean matched = false;
            for (int i = 0; i < parts.length; i++) {
                String kw = parts[i].trim();
                if (!kw.isEmpty()) {
                    hasAnyValid = true;
                    if (noteLower.contains(kw.toLowerCase(Locale.ROOT))) {
                        matched = true;
                        break;
                    }
                }
            }
            if (hasAnyValid && !matched) {
                hardFails.add("Missing required keyword");
            }
        }
    }

    public static boolean isOwnParty(ParsedPartyLore lore, List<String> cleanLines, String playerName) {
        if (playerName == null || playerName.isBlank()) {
            return false;
        }
        String target = playerName.trim();
        for (int i = 0; i < lore.memberNames().size(); i++) {
            if (target.equalsIgnoreCase(lore.memberNames().get(i))) {
                return true;
            }
        }
        if (cleanLines != null) {
            for (int i = 0; i < Math.min(3, cleanLines.size()); i++) {
                String line = cleanLines.get(i);
                if (line == null) {
                    continue;
                }
                Matcher m = PARTY_TITLE_PATTERN.matcher(line.trim());
                if (m.find() && target.equalsIgnoreCase(m.group(1))) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean shouldCheckMembersRend(ParsedPartyLore lore, HighlightConfig cfg) {
        if (lore == null || !lore.isKuudraParty() || lore.memberNames().isEmpty()) {
            return false;
        }
        ParsedNoteRequirements noteReq = parseNoteRequirements(lore.note());
        String modeFilter = cfg.modeFilter() != null ? cfg.modeFilter().trim().toUpperCase(Locale.ROOT) : "ANY";
        return !noteReq.explicitlyNonRend()
                && !"NON_REND".equals(modeFilter)
                && (noteReq.requiresRend() || "REND".equals(modeFilter) || lore.tier() == KuudraKeyTracker.KuudraTier.INFERNAL);
    }

    private static void collectWarnings(
            ParsedPartyLore lore,
            ParsedNoteRequirements noteReq,
            PlayerSelfProfile self,
            HighlightConfig cfg,
            Map<String, KuudraPartyAnalyzer.KuudraPartyProfile> memberProfiles,
            List<String> warnings
    ) {
        if (cfg.warnOnVc() && noteReq.requiresVc()) {
            warnings.add("Note asks for VC");
        }
        if (cfg.warnOnStunNeed() && noteReq.requiresStun() && (!self.statsLoaded() || !self.canStun())) {
            warnings.add("Note asks for Stun");
        }

        String modeFilter = cfg.modeFilter() != null ? cfg.modeFilter().trim().toUpperCase(Locale.ROOT) : "ANY";
        boolean checkMembersRend = memberProfiles != null
                && !lore.memberNames().isEmpty()
                && !noteReq.explicitlyNonRend()
                && !"NON_REND".equals(modeFilter)
                && (noteReq.requiresRend() || "REND".equals(modeFilter) || lore.tier() == KuudraKeyTracker.KuudraTier.INFERNAL);
        if (checkMembersRend) {
            List<String> noRendMembers = new ArrayList<>();
            List<String> apiOffMembers = new ArrayList<>();
            int uncheckedCount = 0;
            for (int i = 0; i < lore.memberNames().size(); i++) {
                String memberName = lore.memberNames().get(i);
                KuudraPartyAnalyzer.KuudraPartyProfile profile = memberProfiles.get(memberName.toLowerCase(Locale.ROOT));
                if (profile == null) {
                    uncheckedCount++;
                } else if (!profile.inventoryApiOn()) {
                    apiOffMembers.add(memberName);
                } else if (!profile.hasRendTerm() || !profile.hasRendBone()) {
                    noRendMembers.add(memberName);
                }
            }
            if (!noRendMembers.isEmpty()) {
                warnings.add(noRendMembers.size() == 1
                        ? noRendMembers.get(0) + " has no Rend"
                        : String.join(", ", noRendMembers) + " have no Rend");
            }
            if (!apiOffMembers.isEmpty()) {
                warnings.add(String.join(", ", apiOffMembers) + " API OFF");
            }
            if (noRendMembers.isEmpty() && apiOffMembers.isEmpty() && uncheckedCount > 0) {
                warnings.add("Checking members Rend...");
            }
        }

        boolean waitingStats = (noteReq.minCompletions() > 0 && self.completions() < 0)
                || (noteReq.minMagicalPower() > 0 && self.magicalPower() < 0)
                || (noteReq.requiresRend() && !self.statsLoaded());
        if (waitingStats) {
            warnings.add("Loading your stats...");
        }
    }

    private static int extractMaxCompletions(String working) {
        int best = 0;

        Matcher explicit = EXPLICIT_COMPS_PATTERN.matcher(working);
        while (explicit.find()) {
            double val = safeParseDouble(explicit.group(1), 0.0);
            if (explicit.group(2) != null) {
                val *= 1000.0;
            }
            int parsed = (int) Math.round(val);
            if (parsed > best) {
                best = parsed;
            }
        }

        Matcher standaloneK = STANDALONE_K_PATTERN.matcher(working);
        while (standaloneK.find()) {
            double val = safeParseDouble(standaloneK.group(1), 0.0) * 1000.0;
            int parsed = (int) Math.round(val);
            if (parsed >= MIN_STANDALONE_K_COMPS && parsed > best) {
                best = parsed;
            }
        }

        Matcher standalonePlus = STANDALONE_PLUS_PATTERN.matcher(working);
        while (standalonePlus.find()) {
            int parsed = safeParseInt(standalonePlus.group(1), 0);
            if (parsed >= MIN_STANDALONE_PLUS_COMPS && parsed <= MAX_STANDALONE_PLUS_COMPS && parsed > best) {
                best = parsed;
            }
        }

        return Math.max(0, Math.min(MAX_COMPLETIONS_CLAMP, best));
    }

    public static String sanitizeColorHex(String hex, String fallback) {
        int parsed = ColorUtils.parseHexRgb(hex, -1);
        if (parsed >= 0) {
            return ColorUtils.formatHexRgb(parsed);
        }
        int fallbackRgb = ColorUtils.parseHexRgb(fallback, DEFAULT_JOINABLE_RGB);
        return ColorUtils.formatHexRgb(fallbackRgb >= 0 ? fallbackRgb : DEFAULT_JOINABLE_RGB);
    }

    public static float clampAlpha(float alpha) {
        if (Float.isNaN(alpha) || Float.isInfinite(alpha)) {
            return 0.45f;
        }
        return Math.max(MIN_ALPHA, Math.min(MAX_ALPHA, alpha));
    }

    public static int packArgb(String hex, float alpha, int fallbackRgb) {
        int rgb = ColorUtils.parseHexRgb(hex, fallbackRgb);
        if (rgb < 0) {
            rgb = fallbackRgb & 0x00FFFFFF;
        }
        int a = Math.round(clampAlpha(alpha) * 255.0f) & 0xFF;
        return (a << 24) | (rgb & 0x00FFFFFF);
    }

    private static int safeParseInt(String s, int fallback) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static double safeParseDouble(String s, double fallback) {
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
}
