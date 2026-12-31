package com.wish.client.features;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PartyRosterTracker {

    private static final Pattern LINE_SPLIT_PATTERN = Pattern.compile("\\r?\\n");
    private static final Pattern BRACKETS_PATTERN = Pattern.compile("\\[.*?\\]");
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");
    private static final Pattern LIST_SPLIT_PATTERN = Pattern.compile("[●,]");
    private static final Pattern NON_USERNAME_CHARS_PATTERN = Pattern.compile("[^a-zA-Z0-9_\\s]");

    private static final Pattern PARTY_CHAT_PATTERN = Pattern.compile(
            "^(?:Party|P)\\s*>\\s*([^:]+):", Pattern.CASE_INSENSITIVE);
    private static final Pattern JOINED_PARTY_PATTERN = Pattern.compile(
            "^(.+?) joined the party\\.$", Pattern.CASE_INSENSITIVE);
    private static final Pattern YOU_JOINED_PARTY_PATTERN = Pattern.compile(
            "^You have joined (.+?)'s party!$", Pattern.CASE_INSENSITIVE);
    private static final Pattern PARTYING_WITH_PATTERN = Pattern.compile(
            "^You'll be partying with:\\s*(.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern PARTY_FINDER_JOIN_PATTERN = Pattern.compile(
            "^Party Finder\\s*>\\s*([a-zA-Z0-9_]{2,16})\\s+joined the (?:dungeon )?group!", Pattern.CASE_INSENSITIVE);
    private static final Pattern PARTY_LIST_LINE_PATTERN = Pattern.compile(
            "^Party (?:Leader|Moderators|Members):\\s*(.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern PARTY_LEADER_LINE_PATTERN = Pattern.compile(
            "^Party Leader:\\s*(.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern PROMOTED_TO_LEADER_PATTERN = Pattern.compile(
            "^.+? has promoted (.+?) to Party Leader\\.?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern LEADER_DISCONNECTED_PATTERN = Pattern.compile(
            "^The party leader,\\s*(.+?),", Pattern.CASE_INSENSITIVE);
    private static final Pattern PF_QUEUED_PATTERN = Pattern.compile(
            "^Party Finder\\s*>\\s*Your (?:party|group) has been queued", Pattern.CASE_INSENSITIVE);
    private static final Pattern TRANSFERRED_BY_PATTERN = Pattern.compile(
            "^The party was transferred to (.+?) by (.+?)\\.?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern TRANSFERRED_LEFT_PATTERN = Pattern.compile(
            "^The party was transferred to (.+?) because (.+?) left$", Pattern.CASE_INSENSITIVE);
    private static final Pattern PROMOTE_DEMOTE_PATTERN = Pattern.compile(
            "^(.+?) has (?:promoted|demoted) (.+?) to ", Pattern.CASE_INSENSITIVE);

    private static final Pattern LEFT_PARTY_PATTERN = Pattern.compile(
            "^(.+?) has left the party\\.$", Pattern.CASE_INSENSITIVE);
    private static final Pattern REMOVED_FROM_PARTY_PATTERN = Pattern.compile(
            "^(.+?) has been removed from the party\\.$", Pattern.CASE_INSENSITIVE);
    private static final Pattern KICKED_OFFLINE_PATTERN = Pattern.compile(
            "^Kicked (.+?) because they were offline\\.$", Pattern.CASE_INSENSITIVE);
    private static final Pattern DISCONNECTED_REMOVED_PATTERN = Pattern.compile(
            "^(.+?) was removed from your party because they disconnected\\.$", Pattern.CASE_INSENSITIVE);

    private static final ConcurrentHashMap<String, String> MEMBERS = new ConcurrentHashMap<>();
    private static volatile String partyLeader = "";

    private PartyRosterTracker() {
    }

    public static void reset() {
        MEMBERS.clear();
        partyLeader = "";
    }

    public static String getPartyLeader() {
        return partyLeader;
    }

    public static boolean isSelfPartyLeader(String selfName) {
        if (selfName == null || selfName.isBlank() || partyLeader.isEmpty()) {
            return false;
        }
        return partyLeader.equalsIgnoreCase(selfName.trim());
    }

    public static List<String> getMembersSnapshot() {
        return List.copyOf(MEMBERS.values());
    }

    public static void onChatMessage(String cleanText) {
        onChatMessage(cleanText, "");
    }

    public static void onChatMessage(String cleanText, String selfName) {
        if (cleanText == null || cleanText.isEmpty()) {
            return;
        }
        String[] lines = LINE_SPLIT_PATTERN.split(cleanText);
        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (!line.isEmpty()) {
                processLine(line, selfName);
            }
        }
    }

    private static void processLine(String line, String selfName) {
        String lower = line.toLowerCase(Locale.ROOT);
        if (isClearLine(lower)) {
            MEMBERS.clear();
            partyLeader = "";
            return;
        }

        if (PF_QUEUED_PATTERN.matcher(line).find()) {
            if (UtilityChatCommandsParser.isValidUsername(selfName)) {
                partyLeader = selfName.trim();
            }
            return;
        }

        Matcher transferredLeft = TRANSFERRED_LEFT_PATTERN.matcher(line);
        if (transferredLeft.matches()) {
            String newLeader = extractUsername(transferredLeft.group(1));
            if (newLeader != null) {
                partyLeader = newLeader;
                addMember(newLeader);
            }
            removeFromSegment(transferredLeft.group(2));
            return;
        }

        if (tryRemoveSingle(LEFT_PARTY_PATTERN, line)
                || tryRemoveSingle(REMOVED_FROM_PARTY_PATTERN, line)
                || tryRemoveSingle(KICKED_OFFLINE_PATTERN, line)
                || tryRemoveSingle(DISCONNECTED_REMOVED_PATTERN, line)) {
            return;
        }

        Matcher leaderDisconnected = LEADER_DISCONNECTED_PATTERN.matcher(line);
        if (leaderDisconnected.find()) {
            String leader = extractUsername(leaderDisconnected.group(1));
            if (leader != null) {
                partyLeader = leader;
                addMember(leader);
            }
            return;
        }

        Matcher partyChat = PARTY_CHAT_PATTERN.matcher(line);
        if (partyChat.find()) {
            addFromSegment(partyChat.group(1));
            return;
        }

        Matcher pfJoin = PARTY_FINDER_JOIN_PATTERN.matcher(line);
        if (pfJoin.find()) {
            addMember(pfJoin.group(1));
            return;
        }

        Matcher joined = JOINED_PARTY_PATTERN.matcher(line);
        if (joined.matches()) {
            addFromSegment(joined.group(1));
            return;
        }

        Matcher youJoined = YOU_JOINED_PARTY_PATTERN.matcher(line);
        if (youJoined.matches()) {
            String host = extractUsername(youJoined.group(1));
            if (host != null) {
                partyLeader = host;
                addMember(host);
            }
            return;
        }

        Matcher partyingWith = PARTYING_WITH_PATTERN.matcher(line);
        if (partyingWith.matches()) {
            addMembersFromList(partyingWith.group(1));
            return;
        }

        Matcher partyLeaderLine = PARTY_LEADER_LINE_PATTERN.matcher(line);
        if (partyLeaderLine.matches()) {
            String leader = extractUsername(partyLeaderLine.group(1));
            if (leader != null) {
                partyLeader = leader;
                addMember(leader);
            }
            return;
        }

        Matcher partyList = PARTY_LIST_LINE_PATTERN.matcher(line);
        if (partyList.matches()) {
            addMembersFromList(partyList.group(1));
            return;
        }

        Matcher transferredBy = TRANSFERRED_BY_PATTERN.matcher(line);
        if (transferredBy.matches()) {
            String newLeader = extractUsername(transferredBy.group(1));
            if (newLeader != null) {
                partyLeader = newLeader;
                addMember(newLeader);
            }
            addFromSegment(transferredBy.group(2));
            return;
        }

        Matcher promotedToLeader = PROMOTED_TO_LEADER_PATTERN.matcher(line);
        if (promotedToLeader.matches()) {
            String newLeader = extractUsername(promotedToLeader.group(1));
            if (newLeader != null) {
                partyLeader = newLeader;
                addMember(newLeader);
            }
            return;
        }

        Matcher promoteDemote = PROMOTE_DEMOTE_PATTERN.matcher(line);
        if (promoteDemote.find()) {
            addFromSegment(promoteDemote.group(1));
            addFromSegment(promoteDemote.group(2));
        }
    }

    private static boolean isClearLine(String lower) {
        return lower.contains("you left the party.")
                || lower.contains("you have been kicked from the party")
                || lower.contains("the party was disbanded")
                || lower.contains("has disbanded the party!")
                || lower.contains("you are not currently in a party.");
    }

    private static boolean tryRemoveSingle(Pattern pattern, String line) {
        Matcher matcher = pattern.matcher(line);
        if (!matcher.matches()) {
            return false;
        }
        removeFromSegment(matcher.group(1));
        return true;
    }

    private static void addMembersFromList(String rawList) {
        if (rawList == null || rawList.isEmpty()) {
            return;
        }
        String[] entries = LIST_SPLIT_PATTERN.split(rawList);
        for (String entry : entries) {
            addFromSegment(entry);
        }
    }

    private static void addFromSegment(String segment) {
        String name = extractUsername(segment);
        if (name != null) {
            addMember(name);
        }
    }

    private static void removeFromSegment(String segment) {
        String name = extractUsername(segment);
        if (name != null) {
            MEMBERS.remove(name.toLowerCase(Locale.ROOT));
        }
    }

    private static void addMember(String name) {
        if (UtilityChatCommandsParser.isValidUsername(name)) {
            MEMBERS.put(name.toLowerCase(Locale.ROOT), name);
        }
    }

    private static String extractUsername(String segment) {
        if (segment == null || segment.isEmpty()) {
            return null;
        }
        String withoutBrackets = BRACKETS_PATTERN.matcher(segment).replaceAll(" ");
        String sanitized = NON_USERNAME_CHARS_PATTERN.matcher(withoutBrackets).replaceAll(" ").trim();
        if (sanitized.isEmpty()) {
            return null;
        }
        String[] tokens = WHITESPACE_PATTERN.split(sanitized);
        if (tokens.length == 0) {
            return null;
        }
        String candidate = tokens[tokens.length - 1];
        return UtilityChatCommandsParser.isValidUsername(candidate) ? candidate : null;
    }
}
