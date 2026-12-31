package com.wish.client.features;

import com.google.common.collect.ImmutableMultimap;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.wish.client.util.HttpClientUtils;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SkyblockSkinCatalog {

    private static final Logger LOGGER = LoggerFactory.getLogger("Wish-SkinCatalog");
    private static final String RESOURCE_PATH = "/assets/wish/skyblock_skins.json";

    public enum SkinKind {
        HELMET,
        PET,
        DEPLOYABLE,
        BACKPACK,
        OTHER
    }

    public enum SkinCategory {
        MATCHING_PET("This Pet"),
        PET("All Pets"),
        HELMET("Helmets"),
        DEPLOYABLE("Orbs"),
        BACKPACK("Backpacks"),
        ANIMATED("Animated"),
        VARIANTS("Colors"),
        ALL("All");

        private final String label;

        SkinCategory(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public record SkinVariant(
            String id,
            String label,
            List<String> frames,
            int frameMs
    ) {
        public boolean isAnimated() {
            return frames != null && frames.size() > 1 && frameMs > 0;
        }

        public int resolveFrameIndex(long timeMs) {
            if (!isAnimated()) {
                return 0;
            }
            long totalMs = (long) frameMs * frames.size();
            return (int) (Math.floorMod(timeMs, totalMs) / frameMs);
        }

        public String resolveFrameHash(long timeMs) {
            if (frames == null || frames.isEmpty()) {
                return "";
            }
            return frames.get(resolveFrameIndex(timeMs));
        }
    }

    public record SkinEntry(
            String id,
            String name,
            String tier,
            SkinKind kind,
            String petType,
            List<String> frames,
            int frameMs,
            List<SkinVariant> variants
    ) {
        public String textureHash() {
            return (frames != null && !frames.isEmpty()) ? frames.get(0) : "";
        }

        public boolean isAnimated() {
            return frames != null && frames.size() > 1 && frameMs > 0;
        }

        public boolean hasVariants() {
            return variants != null && variants.size() > 1;
        }

        public int resolveFrameIndex(long timeMs) {
            if (!isAnimated()) {
                return 0;
            }
            long totalMs = (long) frameMs * frames.size();
            return (int) (Math.floorMod(timeMs, totalMs) / frameMs);
        }

        public String resolveFrameHash(long timeMs) {
            if (frames == null || frames.isEmpty()) {
                return "";
            }
            return frames.get(resolveFrameIndex(timeMs));
        }

        public int colorRgb() {
            return resolveTierColorRgb(tier);
        }

        public String tooltipLabel() {
            if (name == null || name.isEmpty()) {
                return id + " Skin";
            }
            if (name.toLowerCase(Locale.ROOT).contains("skin")) {
                return name;
            }
            return name + " Skin";
        }

        public boolean matchesPetType(String targetPetType) {
            if (kind != SkinKind.PET || targetPetType == null || targetPetType.isEmpty()) {
                return false;
            }
            String normTarget = normalizePetType(targetPetType);
            String normEntry = normalizePetType(petType);
            if (normTarget.isEmpty() || normEntry.isEmpty()) {
                return false;
            }
            return normEntry.equals(normTarget)
                    || normEntry.startsWith(normTarget + "_")
                    || normTarget.startsWith(normEntry + "_");
        }
    }

    public record ResolvedSkin(SkinEntry base, SkinVariant variant) {
        public String effectiveId() {
            return variant != null ? variant.id() : base.id();
        }

        public boolean isAnimated() {
            return variant != null ? variant.isAnimated() : base.isAnimated();
        }

        public int resolveFrameIndex(long timeMs) {
            return variant != null ? variant.resolveFrameIndex(timeMs) : base.resolveFrameIndex(timeMs);
        }

        public String resolveFrameHash(long timeMs) {
            return variant != null ? variant.resolveFrameHash(timeMs) : base.resolveFrameHash(timeMs);
        }

        public String tooltipLabel() {
            if (base.kind() == SkinKind.PET) {
                String shortBase = stripPetNameAndSkin(base.name(), base.petType());
                if (variant != null && variant.label() != null && !variant.label().isEmpty()) {
                    String shortVar = stripPetName(variant.label(), base.petType());
                    String[] shared = stripSharedPetPhrase(shortBase, shortVar);
                    shortBase = shared[0];
                    shortVar = shared[1];
                    if (!shortVar.isEmpty()) {
                        return shortBase + " - " + shortVar;
                    }
                }
                return shortBase.toLowerCase(Locale.ROOT).contains("skin") ? shortBase : (shortBase + " Skin");
            }
            if (variant != null && variant.label() != null && !variant.label().isEmpty()) {
                return base.tooltipLabel() + " - " + variant.label();
            }
            return base.tooltipLabel();
        }

        private static String[] stripSharedPetPhrase(String baseText, String varText) {
            if (baseText.isEmpty() || varText.isEmpty()) {
                return new String[]{baseText, varText};
            }
            String[] varTokens = varText.split("\\s+");
            for (int len = Math.min(3, varTokens.length - 1); len >= 1; len--) {
                StringBuilder prefix = new StringBuilder();
                for (int i = 0; i < len; i++) {
                    if (i > 0) prefix.append(' ');
                    prefix.append(varTokens[i]);
                }
                String phrase = prefix.toString();
                if (baseText.toLowerCase(Locale.ROOT).contains(phrase.toLowerCase(Locale.ROOT))) {
                    String newBase = baseText.replaceAll("(?i)\\b" + java.util.regex.Pattern.quote(phrase) + "\\b", " ")
                            .replaceAll("\\s{2,}", " ").replaceAll("^[\\s\\-]+|[\\s\\-]+$", "").trim();
                    String newVar = varText.substring(phrase.length()).replaceAll("^[\\s\\-]+", "").trim();
                    if (!newBase.isEmpty() && !newVar.isEmpty()) {
                        return new String[]{newBase, newVar};
                    }
                }
            }
            return new String[]{baseText, varText};
        }

        private static String stripPetNameAndSkin(String rawName, String petType) {
            if (rawName == null || rawName.isEmpty()) {
                return "Skin";
            }
            String s = stripPetName(rawName, petType);
            s = s.replaceAll("(?i)\\s*skin\\s*$", "").trim();
            return s.isEmpty() ? rawName.trim() : s;
        }

        private static String stripPetName(String text, String petType) {
            if (text == null || text.isEmpty()) {
                return "";
            }
            String s = text.trim();
            if (petType != null && !petType.isEmpty()) {
                String petWords = petType.replace('_', ' ').trim();
                if (!petWords.isEmpty()) {
                    s = s.replaceAll("(?i)\\b" + java.util.regex.Pattern.quote(petWords) + "\\b", " ");
                }
            }
            s = s.replaceAll("\\s{2,}", " ").replaceAll("^[\\s\\-]+|[\\s\\-]+$", "").trim();
            return s;
        }
    }

    private static final List<SkinEntry> ALL_SKINS;
    private static final Map<String, ResolvedSkin> BY_ID;
    private static final Map<String, ResolvableProfile> PROFILE_CACHE = new ConcurrentHashMap<>();

    static {
        List<SkinEntry> loaded = loadFromResource();
        ALL_SKINS = List.copyOf(loaded);
        Map<String, ResolvedSkin> byId = new LinkedHashMap<>();
        for (SkinEntry entry : ALL_SKINS) {
            byId.put(entry.id().toLowerCase(Locale.ROOT), new ResolvedSkin(entry, null));
            for (SkinVariant variant : entry.variants()) {
                byId.putIfAbsent(variant.id().toLowerCase(Locale.ROOT), new ResolvedSkin(entry, variant));
            }
        }
        BY_ID = Collections.unmodifiableMap(byId);
    }

    private SkyblockSkinCatalog() {}

    private static List<SkinEntry> loadFromResource() {
        List<SkinEntry> list = new ArrayList<>();
        try (InputStream is = SkyblockSkinCatalog.class.getResourceAsStream(RESOURCE_PATH)) {
            if (is == null) {
                LOGGER.warn("SkyBlock skins resource {} not found", RESOURCE_PATH);
                return list;
            }
            JsonElement root = JsonParser.parseReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            if (root == null || !root.isJsonArray()) {
                LOGGER.warn("SkyBlock skins resource {} is not a JSON array", RESOURCE_PATH);
                return list;
            }
            JsonArray arr = root.getAsJsonArray();
            for (int i = 0, n = arr.size(); i < n; i++) {
                JsonElement el = arr.get(i);
                if (!el.isJsonObject()) {
                    continue;
                }
                JsonObject obj = el.getAsJsonObject();
                String id = getString(obj, "id");
                String name = getString(obj, "name");
                String tier = getString(obj, "tier");
                String kindRaw = getString(obj, "kind");
                String petType = getString(obj, "petType");
                int frameMs = getInt(obj, "frameMs", 0);
                List<String> frames = readStringArray(obj, "frames");
                if (frames.isEmpty()) {
                    String singleTex = getString(obj, "texture");
                    if (!singleTex.isEmpty()) {
                        frames = List.of(singleTex);
                    }
                }
                if (id.isEmpty() || frames.isEmpty()) {
                    continue;
                }
                List<SkinVariant> variants = readVariants(obj);
                SkinKind kind = parseKind(kindRaw);
                if (name.isEmpty()) {
                    name = id;
                }
                if (tier.isEmpty()) {
                    tier = "RARE";
                }
                list.add(new SkinEntry(
                        id,
                        name,
                        tier.toUpperCase(Locale.ROOT),
                        kind,
                        normalizePetType(petType),
                        List.copyOf(frames),
                        frameMs,
                        List.copyOf(variants)
                ));
            }
        } catch (Exception e) {
            LOGGER.error("Failed to load SkyBlock skins resource", e);
        }
        return list;
    }

    private static SkinKind parseKind(String raw) {
        if (raw == null) {
            return SkinKind.OTHER;
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "PET" -> SkinKind.PET;
            case "HELMET", "ITEM" -> SkinKind.HELMET;
            case "DEPLOYABLE" -> SkinKind.DEPLOYABLE;
            case "BACKPACK" -> SkinKind.BACKPACK;
            default -> SkinKind.OTHER;
        };
    }

    private static List<String> readStringArray(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        if (el == null || !el.isJsonArray()) {
            return List.of();
        }
        JsonArray arr = el.getAsJsonArray();
        List<String> result = new ArrayList<>(arr.size());
        for (int i = 0, n = arr.size(); i < n; i++) {
            JsonElement item = arr.get(i);
            if (item != null && item.isJsonPrimitive()) {
                String s = item.getAsString().trim();
                if (!s.isEmpty()) {
                    result.add(s);
                }
            }
        }
        return result;
    }

    private static List<SkinVariant> readVariants(JsonObject obj) {
        JsonElement el = obj.get("variants");
        if (el == null || !el.isJsonArray()) {
            return List.of();
        }
        JsonArray arr = el.getAsJsonArray();
        List<SkinVariant> variants = new ArrayList<>(arr.size());
        for (int i = 0, n = arr.size(); i < n; i++) {
            JsonElement vEl = arr.get(i);
            if (!vEl.isJsonObject()) {
                continue;
            }
            JsonObject vObj = vEl.getAsJsonObject();
            String vid = getString(vObj, "id");
            String label = getString(vObj, "label");
            int vFrameMs = getInt(vObj, "frameMs", 0);
            List<String> vFrames = readStringArray(vObj, "frames");
            if (!vid.isEmpty() && !vFrames.isEmpty()) {
                variants.add(new SkinVariant(vid, label.isEmpty() ? vid : label, List.copyOf(vFrames), vFrameMs));
            }
        }
        return variants;
    }

    private static String getString(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        if (el == null || !el.isJsonPrimitive()) {
            return "";
        }
        return el.getAsString().trim();
    }

    private static int getInt(JsonObject obj, String key, int fallback) {
        JsonElement el = obj.get(key);
        if (el == null || !el.isJsonPrimitive()) {
            return fallback;
        }
        try {
            return el.getAsInt();
        } catch (Exception e) {
            return fallback;
        }
    }

    private static String normalizePetType(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        return raw.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
    }

    public static String parsePetTypeFromPetInfo(String petInfoJson) {
        if (petInfoJson == null || petInfoJson.isEmpty()) {
            return "";
        }
        JsonObject obj = HttpClientUtils.parseJsonObject(petInfoJson);
        if (obj == null) {
            return "";
        }
        JsonElement el = obj.get("type");
        if (el == null || !el.isJsonPrimitive()) {
            return "";
        }
        return normalizePetType(el.getAsString());
    }

    public static String parsePetUuidFromPetInfo(String petInfoJson) {
        if (petInfoJson == null || petInfoJson.isEmpty()) {
            return "";
        }
        JsonObject obj = HttpClientUtils.parseJsonObject(petInfoJson);
        if (obj == null) {
            return "";
        }
        JsonElement el = obj.get("uuid");
        if (el == null || !el.isJsonPrimitive()) {
            return "";
        }
        return el.getAsString().trim();
    }

    public static int resolveTierColorRgb(String tier) {
        if (tier == null || tier.isEmpty()) {
            return 0x55FFFF;
        }
        return switch (tier.trim().toUpperCase(Locale.ROOT)) {
            case "COMMON" -> 0xFFFFFF;
            case "UNCOMMON" -> 0x55FF55;
            case "RARE" -> 0x5555FF;
            case "EPIC" -> 0xAA00AA;
            case "LEGENDARY" -> 0xFFAA00;
            case "MYTHIC" -> 0xFF55FF;
            case "DIVINE" -> 0x55FFFF;
            case "SPECIAL", "VERY_SPECIAL" -> 0xFF5555;
            case "ULTIMATE" -> 0xAA0000;
            default -> 0x55FFFF;
        };
    }

    public static List<SkinEntry> getAllSkins() {
        return ALL_SKINS;
    }

    public static ResolvedSkin findResolved(String skinOrVariantId) {
        if (skinOrVariantId == null || skinOrVariantId.isEmpty()) {
            return null;
        }
        return BY_ID.get(skinOrVariantId.trim().toLowerCase(Locale.ROOT));
    }

    public static SkinEntry findById(String skinOrVariantId) {
        ResolvedSkin resolved = findResolved(skinOrVariantId);
        return resolved != null ? resolved.base() : null;
    }

    public static boolean isAnimatedSkin(String skinOrVariantId) {
        ResolvedSkin resolved = findResolved(skinOrVariantId);
        return resolved != null && resolved.isAnimated();
    }

    public static int resolveFrameIndex(String skinOrVariantId, long timeMs) {
        ResolvedSkin resolved = findResolved(skinOrVariantId);
        return resolved != null ? resolved.resolveFrameIndex(timeMs) : 0;
    }

    public static boolean hasMatchingPetSkins(String targetPetType) {
        if (targetPetType == null || targetPetType.isEmpty()) {
            return false;
        }
        for (int i = 0, n = ALL_SKINS.size(); i < n; i++) {
            if (ALL_SKINS.get(i).matchesPetType(targetPetType)) {
                return true;
            }
        }
        return false;
    }

    public static void populateFilteredForSlot(
            CustomModelManager.ItemSkinSlot slot,
            SkinCategory filter,
            String targetPetType,
            String query,
            List<SkinEntry> out
    ) {
        out.clear();
        if (slot == null || slot == CustomModelManager.ItemSkinSlot.NONE) {
            return;
        }
        SkinKind requiredKind = switch (slot) {
            case PET -> SkinKind.PET;
            case HELMET -> SkinKind.HELMET;
            case DEPLOYABLE -> SkinKind.DEPLOYABLE;
            case BACKPACK -> SkinKind.BACKPACK;
            case NONE -> SkinKind.OTHER;
        };
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        for (int i = 0, n = ALL_SKINS.size(); i < n; i++) {
            SkinEntry entry = ALL_SKINS.get(i);
            if (entry.kind() != requiredKind) {
                continue;
            }
            if (filter == SkinCategory.MATCHING_PET && !entry.matchesPetType(targetPetType)) {
                continue;
            }
            if (filter == SkinCategory.ANIMATED && !entry.isAnimated()) {
                continue;
            }
            if (filter == SkinCategory.VARIANTS && !entry.hasVariants()) {
                continue;
            }
            if (!q.isEmpty() && !matchesQuery(entry, q)) {
                continue;
            }
            out.add(entry);
        }
    }

    public static void populateFiltered(
            SkinCategory category,
            String targetPetType,
            String query,
            List<SkinEntry> out
    ) {
        out.clear();
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        for (int i = 0, n = ALL_SKINS.size(); i < n; i++) {
            SkinEntry entry = ALL_SKINS.get(i);
            if (!matchesCategory(entry, category, targetPetType)) {
                continue;
            }
            if (!q.isEmpty() && !matchesQuery(entry, q)) {
                continue;
            }
            out.add(entry);
        }
    }

    private static boolean matchesCategory(SkinEntry entry, SkinCategory category, String targetPetType) {
        if (category == null || category == SkinCategory.ALL) {
            return true;
        }
        return switch (category) {
            case HELMET -> entry.kind() == SkinKind.HELMET;
            case PET -> entry.kind() == SkinKind.PET;
            case DEPLOYABLE -> entry.kind() == SkinKind.DEPLOYABLE;
            case BACKPACK -> entry.kind() == SkinKind.BACKPACK;
            case MATCHING_PET -> entry.matchesPetType(targetPetType);
            case ANIMATED -> entry.isAnimated();
            case VARIANTS -> entry.hasVariants();
            case ALL -> true;
        };
    }

    private static boolean matchesQuery(SkinEntry entry, String q) {
        if (entry.name().toLowerCase(Locale.ROOT).contains(q)
                || entry.id().toLowerCase(Locale.ROOT).contains(q)
                || entry.petType().toLowerCase(Locale.ROOT).contains(q)) {
            return true;
        }
        for (int i = 0, n = entry.variants().size(); i < n; i++) {
            if (entry.variants().get(i).label().toLowerCase(Locale.ROOT).contains(q)) {
                return true;
            }
        }
        return false;
    }

    public static ResolvableProfile getOrCreateProfile(String skinOrVariantId) {
        return getOrCreateProfile(skinOrVariantId, System.currentTimeMillis());
    }

    public static ResolvableProfile getOrCreateProfile(String skinOrVariantId, long timeMs) {
        ResolvedSkin resolved = findResolved(skinOrVariantId);
        if (resolved == null) {
            return null;
        }
        int frameIdx = resolved.resolveFrameIndex(timeMs);
        String key = resolved.effectiveId().toLowerCase(Locale.ROOT) + "#" + frameIdx;
        return PROFILE_CACHE.computeIfAbsent(key, k -> buildProfile(resolved, frameIdx, timeMs));
    }

    private static ResolvableProfile buildProfile(ResolvedSkin resolved, int frameIdx, long timeMs) {
        String hash = resolved.resolveFrameHash(timeMs);
        UUID uuid = UUID.nameUUIDFromBytes(("wish-skin:" + resolved.effectiveId() + "#" + frameIdx).getBytes(StandardCharsets.UTF_8));
        String payload = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + hash + "\"}}}";
        String base64 = Base64.getEncoder().encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        PropertyMap props = new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", base64)));
        return ResolvableProfile.createResolved(new GameProfile(uuid, "WishSkin", props));
    }

    public static ItemStack createHeadStack(String skinOrVariantId, int count) {
        return createHeadStack(skinOrVariantId, count, System.currentTimeMillis());
    }

    public static ItemStack createHeadStack(String skinOrVariantId, int count, long timeMs) {
        ResolvableProfile profile = getOrCreateProfile(skinOrVariantId, timeMs);
        if (profile == null) {
            return null;
        }
        ItemStack head = new ItemStack(Items.PLAYER_HEAD, Math.max(1, count));
        head.set(DataComponents.PROFILE, profile);
        return head;
    }
}
