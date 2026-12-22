package com.wish.client.features;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class UtilityChatCommandsParser {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{2,16}$");
    private static final Pattern BRACKETS_PATTERN = Pattern.compile("\\[.*?\\]");
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");
    private static final Pattern LEADING_CHAT_CMD_PATTERN = Pattern.compile("(?i)^/(?:pc|gc|ac|p|g|o)\\s+");
    private static final String PARTY_INVITE_MARKER = "has invited you to join their party!";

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
        if (rawArg == null || rawArg.isEmpty()) {
            return null;
        }
        String trimmed = rawArg.trim();
        if (!isValidUsername(trimmed)) {
            return null;
        }
        if (onlineNames == null) {
            return trimmed;
        }
        String lowerArg = trimmed.toLowerCase(Locale.ROOT);
        String prefixMatch = null;
        for (String candidate : onlineNames) {
            if (candidate == null || !isValidUsername(candidate)) {
                continue;
            }
            if (candidate.equalsIgnoreCase(trimmed)) {
                return candidate;
            }
            if (prefixMatch == null && candidate.toLowerCase(Locale.ROOT).startsWith(lowerArg)) {
                prefixMatch = candidate;
            }
        }
        return prefixMatch != null ? prefixMatch : trimmed;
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
        String lower = cleanText.toLowerCase(Locale.ROOT);
        return lower.contains("> extra stats <")
                || lower.contains("kuudra down!")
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
