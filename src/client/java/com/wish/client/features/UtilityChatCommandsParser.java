package com.wish.client.features;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public final class UtilityChatCommandsParser {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{2,16}$");
    private static final Pattern BRACKETS_PATTERN = Pattern.compile("\\[.*?\\]");
    private static final Pattern PARENS_PATTERN = Pattern.compile("\\(.*?\\)");
    private static final Pattern NON_USERNAME_CHARS_PATTERN = Pattern.compile("[^a-zA-Z0-9_\\s]");
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");
    private static final Pattern LEADING_CHAT_CMD_PATTERN = Pattern.compile("(?i)^/(?:pc|gc|ac|p|g|o)\\s+");
    private static final String PARTY_INVITE_MARKER = "has invited you to join their party!";
    private static final int MIN_SUBSTRING_MATCH_LEN = 3;

    private static final Set<String> NON_PLAYER_TAB_WORDS = Set.of(
            "party", "players", "offline", "online", "none", "empty",
            "leader", "server", "area", "profile", "skills", "stats", "info"
    );

    private static final Map<String, String> QUEUE_INSTANCES = Map.ofEntries(
            Map.entry("!f1", "catacombs_floor_one"),
            Map.entry("!f2", "catacombs_floor_two"),
            Map.entry("!f3", "catacombs_floor_three"),
            Map.entry("!f4", "catacombs_floor_four"),
            Map.entry("!f5", "catacombs_floor_five"),
            Map.entry("!f6", "catacombs_floor_six"),
            Map.entry("!f7", "catacombs_floor_seven"),
            Map.entry("!m1", "master_catacombs_floor_one"),
            Map.entry("!m2", "master_catacombs_floor_two"),
            Map.entry("!m3", "master_catacombs_floor_three"),
            Map.entry("!m4", "master_catacombs_floor_four"),
            Map.entry("!m5", "master_catacombs_floor_five"),
            Map.entry("!m6", "master_catacombs_floor_six"),
            Map.entry("!m7", "master_catacombs_floor_seven"),
            Map.entry("!t1", "kuudra_normal"),
            Map.entry("!t2", "kuudra_hot"),
            Map.entry("!t3", "kuudra_burning"),
            Map.entry("!t4", "kuudra_fiery"),
            Map.entry("!t5", "kuudra_infernal")
    );

    public record ParsedCommand(String command, String firstArg, String restArgs) {
    }

    private UtilityChatCommandsParser() {
    }

    public static ParsedCommand parseMessageBody(String rawText) {
        if (rawText == null || rawText.isEmpty()) {
            return null;
        }
        String clean = SkyblockDetector.stripColorCodes(rawText).replace('\u00A0', ' ').trim();
        if (clean.isEmpty()) {
            return null;
        }

        int colonIdx = clean.indexOf(':');
        String body;
        if (colonIdx != -1 && colonIdx + 1 < clean.length()) {
            body = clean.substring(colonIdx + 1).trim();
        } else {
            body = LEADING_CHAT_CMD_PATTERN.matcher(clean).replaceFirst("").trim();
        }

        if (body.isEmpty() || body.charAt(0) != '!') {
            return null;
        }

        String[] parts = WHITESPACE_PATTERN.split(body, 2);
        String cmd = parts[0].toLowerCase(Locale.ROOT);
        if (cmd.length() < 2) {
            return null;
        }

        String rest = parts.length > 1 ? parts[1].trim() : "";
        String firstArg = "";
        if (!rest.isEmpty()) {
            String[] argParts = WHITESPACE_PATTERN.split(rest, 2);
            firstArg = argParts[0];
        }
        return new ParsedCommand(cmd, firstArg, rest);
    }

    public static boolean isValidUsername(String name) {
        return name != null && USERNAME_PATTERN.matcher(name).matches();
    }

    public static boolean isStrictPartyChatMessage(String rawText, boolean outgoing) {
        if (rawText == null || rawText.isEmpty()) {
            return false;
        }
        String clean = SkyblockDetector.stripColorCodes(rawText).replace('\u00A0', ' ').trim();
        if (clean.isEmpty()) {
            return false;
        }
        String lower = clean.toLowerCase(Locale.ROOT);
        if (outgoing) {
            return lower.startsWith("/pc ");
        }
        int colonIdx = lower.indexOf(':');
        if (colonIdx <= 0) {
            return false;
        }
        String header = lower.substring(0, colonIdx).trim();
        return header.startsWith("party >") || header.startsWith("p >");
    }

    public static boolean isSamePlayer(String target, String localPlayerName) {
        return target != null && !target.isEmpty()
                && localPlayerName != null && !localPlayerName.isEmpty()
                && target.equalsIgnoreCase(localPlayerName);
    }

    public static String resolveTargetUsername(String rawArg, Iterable<String> onlineNames) {
        return resolveTargetUsername(rawArg, onlineNames, null, null);
    }

    public static String resolveTargetUsername(
            String rawArg,
            Iterable<String> primaryCandidates,
            Iterable<String> secondaryCandidates,
            Iterable<String> fallbackCandidates
    ) {
        if (rawArg == null || rawArg.isEmpty()) {
            return null;
        }
        String trimmed = rawArg.trim();
        if (!isValidUsername(trimmed)) {
            return null;
        }
        String lowerArg = trimmed.toLowerCase(Locale.ROOT);
        String resolved = matchInTier(trimmed, lowerArg, primaryCandidates);
        if (resolved != null) {
            return resolved;
        }
        resolved = matchInTier(trimmed, lowerArg, secondaryCandidates);
        if (resolved != null) {
            return resolved;
        }
        resolved = matchInTier(trimmed, lowerArg, fallbackCandidates);
        return resolved != null ? resolved : trimmed;
    }

    private static String matchInTier(String trimmed, String lowerArg, Iterable<String> candidates) {
        if (candidates == null) {
            return null;
        }
        String prefixMatch = null;
        String uniqueSubstringMatch = null;
        String uniqueSubstringKey = null;
        boolean ambiguousSubstring = false;

        for (String candidate : candidates) {
            if (candidate == null || !isValidUsername(candidate)) {
                continue;
            }
            if (candidate.equalsIgnoreCase(trimmed)) {
                return candidate;
            }
            String lowerCandidate = candidate.toLowerCase(Locale.ROOT);
            if (prefixMatch == null && lowerCandidate.startsWith(lowerArg)) {
                prefixMatch = candidate;
            }
            if (trimmed.length() >= MIN_SUBSTRING_MATCH_LEN && !ambiguousSubstring && lowerCandidate.contains(lowerArg)) {
                if (uniqueSubstringKey == null) {
                    uniqueSubstringKey = lowerCandidate;
                    uniqueSubstringMatch = candidate;
                } else if (!uniqueSubstringKey.equals(lowerCandidate)) {
                    ambiguousSubstring = true;
                    uniqueSubstringMatch = null;
                }
            }
        }
        if (prefixMatch != null) {
            return prefixMatch;
        }
        return ambiguousSubstring ? null : uniqueSubstringMatch;
    }

    public static List<String> extractTabListUsernames(Iterable<String> rawTabDisplayNames) {
        if (rawTabDisplayNames == null) {
            return List.of();
        }
        Set<String> extracted = new LinkedHashSet<>();
        boolean inPlayerSection = false;

        for (String raw : rawTabDisplayNames) {
            if (raw == null || raw.isEmpty()) {
                inPlayerSection = false;
                continue;
            }
            String clean = SkyblockDetector.stripColorCodes(raw).replace('\u00A0', ' ').trim();
            if (clean.isEmpty()) {
                inPlayerSection = false;
                continue;
            }

            String lower = clean.toLowerCase(Locale.ROOT);
            if (lower.startsWith("party") || lower.startsWith("players")) {
                inPlayerSection = true;
                continue;
            }
            if (clean.indexOf(':') >= 0 && !inPlayerSection) {
                continue;
            }

            boolean hasTag = (clean.indexOf('[') >= 0 && clean.indexOf(']') > clean.indexOf('['))
                    || (clean.indexOf('(') >= 0 && clean.indexOf(')') > clean.indexOf('('));
            if (!hasTag && !inPlayerSection) {
                continue;
            }

            if (clean.indexOf(':') >= 0 && inPlayerSection) {
                inPlayerSection = false;
                continue;
            }

            String stripped = BRACKETS_PATTERN.matcher(clean).replaceAll(" ");
            stripped = PARENS_PATTERN.matcher(stripped).replaceAll(" ");
            stripped = NON_USERNAME_CHARS_PATTERN.matcher(stripped).replaceAll(" ").trim();
            if (stripped.isEmpty()) {
                continue;
            }
            String[] tokens = WHITESPACE_PATTERN.split(stripped);
            if (tokens.length == 0) {
                continue;
            }
            String candidate = tokens[tokens.length - 1];
            if (isValidUsername(candidate) && !NON_PLAYER_TAB_WORDS.contains(candidate.toLowerCase(Locale.ROOT))) {
                extracted.add(candidate);
            }
        }
        return extracted.isEmpty() ? List.of() : new ArrayList<>(extracted);
    }

    public static String resolveQueueInstance(String command) {
        if (command == null || command.isEmpty()) {
            return null;
        }
        return QUEUE_INSTANCES.get(command.toLowerCase(Locale.ROOT));
    }

    public static boolean isRunEndLine(String cleanText) {
        if (cleanText == null || cleanText.isEmpty()) {
            return false;
        }
        String trimmed = cleanText.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        return lower.contains("> extra stats <")
                || lower.contains("kuudra down!")
                || lower.equals("defeat")
                || (lower.contains("defeated") && lower.contains(" in "));
    }

    public static String extractPartyInviter(String cleanText) {
        if (cleanText == null || cleanText.isEmpty()) {
            return null;
        }
        String[] lines = cleanText.split("\\r?\\n");
        for (String line : lines) {
            String lower = line.toLowerCase(Locale.ROOT);
            int idx = lower.indexOf(PARTY_INVITE_MARKER);
            if (idx < 0) {
                continue;
            }
            String before = BRACKETS_PATTERN.matcher(line.substring(0, idx)).replaceAll("").trim();
            if (before.isEmpty()) {
                continue;
            }
            String[] words = WHITESPACE_PATTERN.split(before);
            if (words.length > 0) {
                String candidate = words[words.length - 1];
                if (isValidUsername(candidate)) {
                    return candidate;
                }
            }
        }
        return null;
    }
}
