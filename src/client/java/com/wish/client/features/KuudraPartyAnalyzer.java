package com.wish.client.features;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;


public final class KuudraPartyAnalyzer {

    public record KuudraPartyProfile(
            String playerName,
            int tierCompletions,
            int magicalPower,
            boolean inventoryApiOn,
            boolean hasRendTerm,
            boolean hasRendBone,
            boolean hasTerminator,
            boolean hasWitherBlade,
            boolean canStun
    ) {}

    public record CheckResult(
            KuudraPartyProfile profile,
            boolean whitelisted,
            List<String> failReasons
    ) {
        public CheckResult {
            failReasons = failReasons != null ? List.copyOf(failReasons) : Collections.emptyList();
        }
    }

    private static final class GearFlags {
        boolean hasRendTerm;
        boolean hasRendBone;
        boolean hasTerminator;
        boolean hasWitherBlade;
        boolean hasHollowWand;
        int hollowMask;
        boolean hasPickaxe;

        boolean canStun() {
            return hasHollowWand && hollowMask == 15 && hasPickaxe;
        }
    }

    private static final class ExtraCtx {
        String itemId = "";
        boolean hasRend;
    }

    private static final Pattern PF_JOIN_PATTERN = Pattern.compile(
            "(?i)^Party Finder > (?:\\[[^\\]]+\\]\\s*)?([A-Za-z0-9_]{1,16}) joined the (?:dungeon )?group!"
    );
    private static final Pattern TOOLTIP_TIER_PATTERN = Pattern.compile("(?i)^tier\\s*:\\s*(.+)$");
    private static final Pattern TOOLTIP_MEMBER_PATTERN = Pattern.compile(
            "^\\s*(?:\\[[^\\]]+\\]\\s*)?([A-Za-z0-9_]{1,16})(?:\\s*\\(\\d+\\)|\\s*:\\s*Combat\\s+\\d+).*$",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern TOOLTIP_COMBAT_SUFFIX_PATTERN = Pattern.compile(
            "(?i)(?:\\s*\\(\\d+\\)|\\s*:\\s*Combat\\s+\\d+)\\s*$"
    );
    private static final Pattern PLAYER_NAME_PATTERN = Pattern.compile("^[A-Za-z0-9_]{1,16}$");
    private static final int MAX_DECOMPRESSED_BYTES = 2 * 1024 * 1024;
    private static final int READ_BUFFER_SIZE = 4096;
    private static final int MAX_NBT_DEPTH = 32;

    private KuudraPartyAnalyzer() {}

    public static boolean isValidPlayerName(String name) {
        return name != null && PLAYER_NAME_PATTERN.matcher(name.trim()).matches();
    }

    public static String parseJoinPlayerName(String cleanChat) {
        if (cleanChat == null || cleanChat.isEmpty()) {
            return "";
        }
        Matcher m = PF_JOIN_PATTERN.matcher(cleanChat.trim());
        if (m.find()) {
            String name = m.group(1);
            return isValidPlayerName(name) ? name : "";
        }
        return "";
    }

    public static String tierApiKey(KuudraKeyTracker.KuudraTier tier) {
        if (tier == null) {
            return "infernal";
        }
        return switch (tier) {
            case BASIC -> "none";
            case HOT -> "hot";
            case BURNING -> "burning";
            case FIERY -> "fiery";
            case INFERNAL -> "infernal";
        };
    }

    public static String tierWorkerKey(KuudraKeyTracker.KuudraTier tier) {
        if (tier == null) {
            return "infernal";
        }
        return switch (tier) {
            case BASIC -> "basic";
            case HOT -> "hot";
            case BURNING -> "burning";
            case FIERY -> "fiery";
            case INFERNAL -> "infernal";
        };
    }

    public static KuudraKeyTracker.KuudraTier parseTooltipKuudraTier(List<String> cleanLines) {
        if (cleanLines == null || cleanLines.isEmpty()) {
            return null;
        }
        for (int i = 0; i < cleanLines.size(); i++) {
            String line = cleanLines.get(i);
            if (line == null) {
                continue;
            }
            Matcher m = TOOLTIP_TIER_PATTERN.matcher(line.trim());
            if (m.find()) {
                return KuudraKeyTracker.KuudraTier.detectFromScoreboardLine(m.group(1).toLowerCase(Locale.ROOT));
            }
        }
        return null;
    }

    public static boolean isKuudraPartyTooltip(List<String> cleanLines) {
        if (cleanLines == null || cleanLines.size() < 3) {
            return false;
        }
        if (parseTooltipKuudraTier(cleanLines) == null) {
            return false;
        }
        for (int i = 0; i < cleanLines.size(); i++) {
            String line = cleanLines.get(i);
            if (line != null && line.trim().equalsIgnoreCase("Members:")) {
                return true;
            }
        }
        return false;
    }

    public static String parseTooltipMemberName(String cleanLine) {
        if (cleanLine == null || cleanLine.isEmpty()) {
            return "";
        }
        String trimmed = cleanLine.trim();
        if (trimmed.equalsIgnoreCase("Empty")) {
            return "";
        }
        Matcher m = TOOLTIP_MEMBER_PATTERN.matcher(trimmed);
        if (m.find()) {
            String name = m.group(1);
            return isValidPlayerName(name) ? name : "";
        }
        return "";
    }

    public static String stripTooltipCombatLevel(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        return TOOLTIP_COMBAT_SUFFIX_PATTERN.matcher(text).replaceFirst("");
    }

    public static boolean isStunPickaxeId(String itemId) {
        if (itemId == null || itemId.isEmpty()) {
            return false;
        }
        return itemId.contains("PICKAXE")
                || itemId.contains("PICKONIMBUS")
                || itemId.contains("DRILL")
                || "GEMSTONE_GAUNTLET".equals(itemId)
                || "STONK".equals(itemId);
    }

    public static String formatTooltipMemberSuffix(KuudraPartyProfile p, KuudraKeyTracker.KuudraTier tier) {
        String comps = String.format(Locale.US, "%,d", p.tierCompletions());
        String mp = String.format(Locale.US, "%,d", p.magicalPower());
        if (!p.inventoryApiOn()) {
            return " \u00A78| \u00A7f" + comps
                    + " \u00A78\u2022 \u00A7e" + mp + " MP \u00A78\u2022 \u00A7cAPI OFF";
        }
        String rendBadge = (p.hasRendTerm() && p.hasRendBone()) ? "\u00A7aRend \u2714" : "\u00A7cRend \u2716";
        String stunBadge = p.canStun() ? "\u00A7bStun \u2714" : "\u00A78Stun \u2716";
        return " \u00A78| \u00A7f" + comps
                + " \u00A78\u2022 \u00A7e" + mp + " MP \u00A78\u2022 " + rendBadge
                + " \u00A78\u2022 " + stunBadge;
    }

    public static KuudraPartyProfile parseWorkerKuudraDataObject(
            String fallbackPlayerName, JsonObject data, KuudraKeyTracker.KuudraTier tier
    ) {
        if (data == null) {
            return null;
        }
        String name = readString(data, "username");
        if (name == null || name.isEmpty()) {
            name = fallbackPlayerName != null ? fallbackPlayerName : "";
        }
        int comps = readIntPath(data, "completions", tierWorkerKey(tier));
        int mp = readIntPath(data, "magicalPower");
        boolean apiOn = readBoolean(data, "inventoryApiOn");
        return new KuudraPartyProfile(
                name,
                Math.max(0, comps),
                Math.max(0, mp),
                apiOn,
                readBoolean(data, "hasRendTerm"),
                readBoolean(data, "hasRendBone"),
                readBoolean(data, "hasTerminator"),
                readBoolean(data, "hasWitherBlade"),
                readBoolean(data, "canStun")
        );
    }

    public static Map<String, KuudraPartyProfile> parseWorkerKuudraBatchResponse(
            String json, KuudraKeyTracker.KuudraTier tier
    ) {
        Map<String, KuudraPartyProfile> out = new HashMap<>();
        if (json == null || json.isEmpty()) {
            return out;
        }
        JsonElement rootEl = JsonParser.parseString(json);
        if (!rootEl.isJsonObject()) {
            return out;
        }
        JsonObject root = rootEl.getAsJsonObject();
        if (!root.has("ok") || !root.get("ok").getAsBoolean()) {
            return out;
        }
        JsonObject results = getObject(root, "results");
        if (results == null) {
            return out;
        }
        for (Map.Entry<String, JsonElement> entry : results.entrySet()) {
            if (entry.getValue() != null && entry.getValue().isJsonObject()) {
                KuudraPartyProfile profile = parseWorkerKuudraDataObject(
                        entry.getKey(), entry.getValue().getAsJsonObject(), tier
                );
                if (profile != null) {
                    out.put(entry.getKey().toLowerCase(Locale.ROOT), profile);
                }
            }
        }
        return out;
    }

    public static KuudraPartyProfile parseWorkerKuudraResponse(
            String fallbackPlayerName, String json, KuudraKeyTracker.KuudraTier tier
    ) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        JsonElement rootEl = JsonParser.parseString(json);
        if (!rootEl.isJsonObject()) {
            return null;
        }
        JsonObject root = rootEl.getAsJsonObject();
        if (!root.has("ok") || !root.get("ok").getAsBoolean()) {
            return null;
        }
        return parseWorkerKuudraDataObject(fallbackPlayerName, getObject(root, "data"), tier);
    }

    public static KuudraPartyProfile parseProfileJson(
            String playerName, String uuidNoDashes, String json, KuudraKeyTracker.KuudraTier tier
    ) {
        if (json == null || json.isEmpty() || uuidNoDashes == null || uuidNoDashes.isEmpty()) {
            return emptyProfile(playerName);
        }
        JsonElement rootEl = JsonParser.parseString(json);
        if (!rootEl.isJsonObject()) {
            return emptyProfile(playerName);
        }
        JsonObject root = rootEl.getAsJsonObject();
        if (!root.has("profiles") || !root.get("profiles").isJsonArray()) {
            return emptyProfile(playerName);
        }
        JsonArray profiles = root.getAsJsonArray("profiles");
        if (profiles.isEmpty()) {
            return emptyProfile(playerName);
        }

        JsonObject selectedProfile = null;
        for (JsonElement el : profiles) {
            if (!el.isJsonObject()) {
                continue;
            }
            JsonObject p = el.getAsJsonObject();
            if (p.has("selected") && p.get("selected").isJsonPrimitive() && p.get("selected").getAsBoolean()) {
                selectedProfile = p;
                break;
            }
        }
        if (selectedProfile == null) {
            JsonElement first = profiles.get(0);
            if (!first.isJsonObject()) {
                return emptyProfile(playerName);
            }
            selectedProfile = first.getAsJsonObject();
        }

        JsonObject member = findMember(selectedProfile, uuidNoDashes.replace("-", ""));
        if (member == null) {
            return emptyProfile(playerName);
        }

        int comps = readIntPath(member, "nether_island_player_data", "kuudra_completed_tiers", tierApiKey(tier));
        int mp = readIntPath(member, "accessory_bag_storage", "highest_magical_power");

        JsonObject inv = getObject(member, "inventory");
        String invContents = readNestedDataString(inv, "inv_contents");
        boolean apiOn = invContents != null && !invContents.isEmpty();

        GearFlags flags = new GearFlags();
        if (apiOn && inv != null) {
            List<String> blobs = new ArrayList<>();
            blobs.add(invContents);
            addIfPresent(blobs, readNestedDataString(inv, "inv_armor"));
            addIfPresent(blobs, readNestedDataString(inv, "ender_chest_contents"));
            addIfPresent(blobs, readNestedDataString(inv, "wardrobe_contents"));
            addIfPresent(blobs, readNestedDataString(inv, "personal_vault_contents"));
            JsonObject backpacks = getObject(inv, "backpack_contents");
            if (backpacks != null) {
                for (Map.Entry<String, JsonElement> entry : backpacks.entrySet()) {
                    if (entry.getValue() != null && entry.getValue().isJsonObject()) {
                        addIfPresent(blobs, readString(entry.getValue().getAsJsonObject(), "data"));
                    }
                }
            }

            for (int i = 0; i < blobs.size(); i++) {
                byte[] nbtBytes = decompressGzipBase64(blobs.get(i));
                if (nbtBytes.length == 0) {
                    continue;
                }
                scanNbtForKuudraGear(nbtBytes, flags);
                if (flags.hasRendTerm && flags.hasRendBone && flags.hasTerminator && flags.hasWitherBlade && flags.canStun()) {
                    break;
                }
            }
        }

        return new KuudraPartyProfile(
                playerName, comps, mp, apiOn,
                flags.hasRendTerm, flags.hasRendBone, flags.hasTerminator, flags.hasWitherBlade,
                flags.canStun()
        );
    }

    public static CheckResult evaluate(
            KuudraPartyProfile profile,
            KuudraKeyTracker.KuudraTier tier,
            int minCompletions,
            boolean flagApiOff,
            boolean rendMode,
            boolean whitelisted
    ) {
        if (whitelisted) {
            return new CheckResult(profile, true, List.of());
        }
        List<String> fails = new ArrayList<>();
        KuudraKeyTracker.KuudraTier safeTier = tier != null ? tier : KuudraKeyTracker.KuudraTier.INFERNAL;
        if (minCompletions > 0 && profile.tierCompletions() < minCompletions) {
            fails.add(safeTier.shortLabel() + " comps (" + profile.tierCompletions() + "/" + minCompletions + ")");
        }
        if (!profile.inventoryApiOn()) {
            if (flagApiOff) {
                fails.add("Inventory API is off");
            }
        } else if (rendMode) {
            if (!profile.hasRendTerm() || !profile.hasRendBone()) {
                fails.add("Missing Rend");
            }
        } else {
            if (!profile.hasTerminator() || !profile.hasWitherBlade()) {
                fails.add("Missing Duplex");
            }
        }
        return new CheckResult(profile, false, fails);
    }

    public static String formatGearSummary(KuudraPartyProfile p, boolean rendMode) {
        if (!p.inventoryApiOn()) {
            return "\u00A7cAPI OFF";
        }
        StringBuilder sb = new StringBuilder();
        if (rendMode) {
            boolean hasRend = p.hasRendTerm() && p.hasRendBone();
            sb.append(hasRend ? "\u00A7aRend \u2714" : "\u00A7cRend \u2716");
        } else {
            appendGearFlag(sb, "Term", p.hasTerminator());
            sb.append(" \u00A78\u2022 ");
            appendGearFlag(sb, "Hype", p.hasWitherBlade());
        }
        sb.append(" \u00A78\u2022 ").append(p.canStun() ? "\u00A7bStun \u2714" : "\u00A78Stun \u2716");
        return sb.toString();
    }

    public static String formatInformPartyMessage(String playerName, List<String> failReasons) {
        String safeName = playerName != null ? playerName.trim() : "player";
        if (failReasons == null || failReasons.isEmpty()) {
            return "Kicked " + safeName + ": did not meet party requirements";
        }
        return "Kicked " + safeName + ": " + String.join(", ", failReasons);
    }

    private static void appendGearFlag(StringBuilder sb, String label, boolean present) {
        sb.append(present ? "\u00A7a" : "\u00A7c").append(label).append(" ").append(present ? "\u2714" : "\u2716");
    }

    private static KuudraPartyProfile emptyProfile(String playerName) {
        return new KuudraPartyProfile(playerName, 0, 0, false, false, false, false, false, false);
    }

    private static void addIfPresent(List<String> list, String value) {
        if (value != null && !value.isEmpty()) {
            list.add(value);
        }
    }

    private static JsonObject findMember(JsonObject profile, String uuidNoDashes) {
        JsonObject members = getObject(profile, "members");
        if (members == null) {
            return null;
        }
        for (Map.Entry<String, JsonElement> entry : members.entrySet()) {
            if (entry.getKey().replace("-", "").equalsIgnoreCase(uuidNoDashes) && entry.getValue().isJsonObject()) {
                return entry.getValue().getAsJsonObject();
            }
        }
        return null;
    }

    private static JsonObject getObject(JsonObject parent, String key) {
        if (parent == null || !parent.has(key) || !parent.get(key).isJsonObject()) {
            return null;
        }
        return parent.getAsJsonObject(key);
    }

    private static String readString(JsonObject parent, String key) {
        if (parent == null || !parent.has(key) || !parent.get(key).isJsonPrimitive()) {
            return null;
        }
        return parent.get(key).getAsString();
    }

    private static boolean readBoolean(JsonObject parent, String key) {
        if (parent == null || !parent.has(key) || !parent.get(key).isJsonPrimitive()) {
            return false;
        }
        return parent.get(key).getAsBoolean();
    }

    private static String readNestedDataString(JsonObject inv, String containerKey) {
        JsonObject container = getObject(inv, containerKey);
        return readString(container, "data");
    }

    private static int readIntPath(JsonObject root, String... keys) {
        JsonElement cur = root;
        for (int i = 0; i < keys.length; i++) {
            if (cur == null || !cur.isJsonObject()) {
                return 0;
            }
            cur = cur.getAsJsonObject().get(keys[i]);
        }
        if (cur != null && cur.isJsonPrimitive()) {
            try {
                return cur.getAsInt();
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }
        return 0;
    }

    private static byte[] decompressGzipBase64(String base64) {
        if (base64 == null || base64.isEmpty()) {
            return new byte[0];
        }
        try {
            byte[] compressed = Base64.getDecoder().decode(base64);
            try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(compressed));
                 ByteArrayOutputStream out = new ByteArrayOutputStream(Math.min(compressed.length * 4, 65536))) {
                byte[] buf = new byte[READ_BUFFER_SIZE];
                int total = 0;
                int n;
                while ((n = gzip.read(buf)) != -1) {
                    total += n;
                    if (total > MAX_DECOMPRESSED_BYTES) {
                        break;
                    }
                    out.write(buf, 0, n);
                }
                return out.toByteArray();
            }
        } catch (Exception ignored) {
            return new byte[0];
        }
    }

    private static void scanNbtForKuudraGear(byte[] bytes, GearFlags out) {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            int rootTag = in.readUnsignedByte();
            if (rootTag != 10) {
                return;
            }
            in.readUTF();
            walkNbtTag(in, 10, false, false, 0, null, out);
        } catch (IOException ignored) {

        }
    }

    private static void walkNbtTag(
            DataInputStream in, int tagId, boolean inExtraAttrs, boolean inEnchants,
            int depth, ExtraCtx extraCtx, GearFlags out
    ) throws IOException {
        if (depth > MAX_NBT_DEPTH) {
            throw new IOException("Max NBT depth exceeded");
        }
        switch (tagId) {
            case 0 -> {}
            case 1 -> in.skipBytes(1);
            case 2 -> in.skipBytes(2);
            case 3, 5 -> in.skipBytes(4);
            case 4, 6 -> in.skipBytes(8);
            case 7 -> {
                int len = in.readInt();
                if (len > 0) {
                    in.skipBytes(len);
                }
            }
            case 8 -> in.readUTF();
            case 9 -> {
                int elemId = in.readUnsignedByte();
                int count = in.readInt();
                for (int i = 0; i < count; i++) {
                    walkNbtTag(in, elemId, inExtraAttrs, inEnchants, depth + 1, extraCtx, out);
                }
            }
            case 10 -> {
                ExtraCtx ctx = (inExtraAttrs && !inEnchants && extraCtx == null) ? new ExtraCtx() : extraCtx;
                while (true) {
                    int childId = in.readUnsignedByte();
                    if (childId == 0) {
                        break;
                    }
                    String name = in.readUTF();
                    if (inExtraAttrs && "id".equals(name) && childId == 8) {
                        String itemId = in.readUTF();
                        if (ctx != null) {
                            ctx.itemId = itemId;
                        }
                        if ("TERMINATOR".equals(itemId) || "STARRED_TERMINATOR".equals(itemId)) {
                            out.hasTerminator = true;
                        } else if ("HYPERION".equals(itemId) || "ASTRAEA".equals(itemId)
                                || "SCYLLA".equals(itemId) || "VALKYRIE".equals(itemId)) {
                            out.hasWitherBlade = true;
                        } else if ("HOLLOW_WAND".equals(itemId)) {
                            out.hasHollowWand = true;
                        } else if (isStunPickaxeId(itemId)) {
                            out.hasPickaxe = true;
                        } else if (itemId.contains("HOLLOW_")) {
                            if (itemId.endsWith("_HELMET")) {
                                out.hollowMask |= 1;
                            } else if (itemId.endsWith("_CHESTPLATE")) {
                                out.hollowMask |= 2;
                            } else if (itemId.endsWith("_LEGGINGS")) {
                                out.hollowMask |= 4;
                            } else if (itemId.endsWith("_BOOTS")) {
                                out.hollowMask |= 8;
                            }
                        }
                    } else if (inEnchants && "ultimate_rend".equals(name) && childId >= 1 && childId <= 6) {
                        int lvl = (int) Math.floor(readNbtNumber(in, childId));
                        if (lvl >= 1 && ctx != null) {
                            ctx.hasRend = true;
                        }
                    } else if (childId == 10) {
                        boolean isExtra = "ExtraAttributes".equals(name) || "minecraft:custom_data".equals(name);
                        boolean nextEnchants = inExtraAttrs && "enchantments".equals(name);
                        walkNbtTag(in, 10, isExtra, nextEnchants, depth + 1,
                                isExtra ? new ExtraCtx() : (nextEnchants ? ctx : null), out);
                    } else {
                        walkNbtTag(in, childId, inExtraAttrs, inEnchants, depth + 1, ctx, out);
                    }
                }
                if (inExtraAttrs && !inEnchants && ctx != null && ctx.hasRend) {
                    if ("TERMINATOR".equals(ctx.itemId) || "STARRED_TERMINATOR".equals(ctx.itemId)) {
                        out.hasRendTerm = true;
                    } else if ("BONE_BOOMERANG".equals(ctx.itemId) || "STARRED_BONE_BOOMERANG".equals(ctx.itemId)) {
                        out.hasRendBone = true;
                    }
                }
            }
            case 11 -> {
                int len = in.readInt();
                if (len > 0) {
                    in.skipBytes(len * 4);
                }
            }
            case 12 -> {
                int len = in.readInt();
                if (len > 0) {
                    in.skipBytes(len * 8);
                }
            }
            default -> throw new IOException("Unknown NBT tag " + tagId);
        }
    }

    private static double readNbtNumber(DataInputStream in, int tagId) throws IOException {
        return switch (tagId) {
            case 1 -> in.readByte();
            case 2 -> in.readShort();
            case 3 -> in.readInt();
            case 4 -> in.readLong();
            case 5 -> in.readFloat();
            case 6 -> in.readDouble();
            default -> 0.0;
        };
    }
}
