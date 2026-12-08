package com.wish.client.features.cosmetic.remote;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.wish.client.color.ColorUtils;
import com.wish.client.features.cosmetic.PlayerCosmeticsManager;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public record RemoteCosmeticDefinition(
        String id,
        String name,
        Slot slot,
        Anchor anchor,
        int accentRgb,
        String modelUrl,
        String modelSha256,
        String textureUrl,
        String textureSha256,
        String glowTextureUrl,
        String glowTextureSha256,
        float scale,
        float offsetX,
        float offsetY,
        float offsetZ,
        AnimationSpec animation,
        boolean localSource
) {
    public static final int MAX_CATALOG_ITEMS = 256;
    private static final Pattern ID_PATTERN = Pattern.compile("^[a-z0-9][a-z0-9_-]{0,47}$");
    private static final Pattern SHA256_PATTERN = Pattern.compile("^[0-9a-f]{64}$");
    private static final Pattern SAFE_RELATIVE_PATH = Pattern.compile("^[A-Za-z0-9._/-]{1,180}$");

    public enum Slot {
        BACK("back"),
        HAT("hat");

        private final String wireName;

        Slot(String wireName) {
            this.wireName = wireName;
        }

        public String wireName() {
            return wireName;
        }

        public static Slot parse(String raw) {
            if (raw == null) return null;
            return switch (raw.trim().toLowerCase(Locale.ROOT)) {
                case "back", "wing", "wings" -> BACK;
                case "hat", "halo", "head" -> HAT;
                default -> null;
            };
        }
    }

    public enum Anchor {
        HEAD("head"),
        BODY("body"),
        LEFT_ARM("left_arm"),
        RIGHT_ARM("right_arm"),
        LEFT_LEG("left_leg"),
        RIGHT_LEG("right_leg");

        private final String wireName;

        Anchor(String wireName) {
            this.wireName = wireName;
        }

        public String wireName() {
            return wireName;
        }

        public static Anchor parse(String raw, Slot fallbackSlot) {
            if (raw != null && !raw.isBlank()) {
                switch (raw.trim().toLowerCase(Locale.ROOT)) {
                    case "head" -> { return HEAD; }
                    case "body" -> { return BODY; }
                    case "left_arm" -> { return LEFT_ARM; }
                    case "right_arm" -> { return RIGHT_ARM; }
                    case "left_leg" -> { return LEFT_LEG; }
                    case "right_leg" -> { return RIGHT_LEG; }
                    default -> {  }
                }
            }
            return fallbackSlot == Slot.HAT ? HEAD : BODY;
        }
    }

    public enum AnimationType {
        NONE("none"),
        FLOAT("float"),
        SPIN("spin"),
        WING_FLAP("wing_flap"),
        BOB_SPIN("bob_spin");

        private final String wireName;

        AnimationType(String wireName) {
            this.wireName = wireName;
        }

        public String wireName() {
            return wireName;
        }

        public static AnimationType parse(String raw) {
            if (raw == null) return NONE;
            return switch (raw.trim().toLowerCase(Locale.ROOT)) {
                case "float", "bob" -> FLOAT;
                case "spin", "rotate" -> SPIN;
                case "wing_flap", "flap", "wings" -> WING_FLAP;
                case "bob_spin", "float_spin" -> BOB_SPIN;
                default -> NONE;
            };
        }
    }

    public record AnimationSpec(AnimationType type, float speed, float amplitude) {
        public static final AnimationSpec NONE = new AnimationSpec(AnimationType.NONE, 1.0f, 0.0f);
    }

    public static String sanitizeId(String raw) {
        if (raw == null) return "";
        String cleaned = raw.trim().toLowerCase(Locale.ROOT);
        return ID_PATTERN.matcher(cleaned).matches() ? cleaned : "";
    }

    public static boolean isValidId(String raw) {
        return !sanitizeId(raw).isEmpty();
    }

    public static String sanitizeSha256(String raw) {
        if (raw == null) return null;
        String cleaned = raw.trim().toLowerCase(Locale.ROOT);
        return SHA256_PATTERN.matcher(cleaned).matches() ? cleaned : null;
    }

    public static String validateCatalogUrl(String rawUrl) {
        if (rawUrl == null) return null;
        String trimmed = rawUrl.trim();
        if (trimmed.isEmpty() || trimmed.length() > 512) return null;
        try {
            URI uri = URI.create(trimmed);
            if (uri.getUserInfo() != null || uri.getFragment() != null) {
                return null;
            }
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null || host.isBlank()) {
                return null;
            }
            String lowerScheme = scheme.toLowerCase(Locale.ROOT);
            String lowerHost = host.toLowerCase(Locale.ROOT);
            boolean isLoopback = "127.0.0.1".equals(lowerHost) || "localhost".equals(lowerHost);
            if ("https".equals(lowerScheme) || ("http".equals(lowerScheme) && isLoopback)) {
                return uri.toString();
            }
            return null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static String resolveAssetUrl(String rawAsset, String catalogUrl, boolean localSource) {
        if (rawAsset == null) return null;
        String trimmed = rawAsset.trim();
        if (trimmed.isEmpty() || trimmed.length() > 512) return null;

        if (localSource) {
            String normalized = trimmed.replace('\\', '/');
            if (normalized.startsWith("/") || normalized.contains("..") || !SAFE_RELATIVE_PATH.matcher(normalized).matches()) {
                return null;
            }
            return normalized;
        }

        try {
            URI candidate = URI.create(trimmed);
            URI resolved;
            if (candidate.isAbsolute()) {
                resolved = candidate;
            } else {
                if (catalogUrl == null || catalogUrl.isBlank()) return null;
                resolved = URI.create(catalogUrl).resolve(candidate);
            }
            return validateCatalogUrl(resolved.toString());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static List<RemoteCosmeticDefinition> parseCatalog(String json, String catalogUrl, boolean localSource) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            JsonElement rootEl = JsonParser.parseString(json);
            if (!rootEl.isJsonObject()) {
                return List.of();
            }
            JsonObject root = rootEl.getAsJsonObject();
            if (!root.has("cosmetics") || !root.get("cosmetics").isJsonArray()) {
                return List.of();
            }
            JsonArray arr = root.getAsJsonArray("cosmetics");
            Map<String, RemoteCosmeticDefinition> byId = new LinkedHashMap<>();
            for (JsonElement el : arr) {
                if (byId.size() >= MAX_CATALOG_ITEMS) {
                    break;
                }
                if (!el.isJsonObject()) continue;
                RemoteCosmeticDefinition def = parseEntry(el.getAsJsonObject(), catalogUrl, localSource);
                if (def != null) {
                    byId.putIfAbsent(def.id(), def);
                }
            }
            return Collections.unmodifiableList(new ArrayList<>(byId.values()));
        } catch (Exception e) {
            return List.of();
        }
    }

    private static RemoteCosmeticDefinition parseEntry(JsonObject obj, String catalogUrl, boolean localSource) {
        String id = sanitizeId(getString(obj, "id"));
        if (id.isEmpty()) return null;

        Slot slot = Slot.parse(getString(obj, "slot"));
        if (slot == null) return null;

        String rawName = getString(obj, "name");
        String name = sanitizeDisplayName(rawName, id);
        Anchor anchor = Anchor.parse(getString(obj, "anchor"), slot);

        int accentRgb = ColorUtils.parseHexRgb(getString(obj, "color"), PlayerCosmeticsManager.DEFAULT_ACCENT_RGB);

        String modelUrl = resolveAssetUrl(getString(obj, "modelUrl"), catalogUrl, localSource);
        String textureUrl = resolveAssetUrl(getString(obj, "textureUrl"), catalogUrl, localSource);
        if (modelUrl == null || textureUrl == null) {
            return null;
        }

        String glowTextureUrl = resolveAssetUrl(getString(obj, "glowTextureUrl"), catalogUrl, localSource);
        String modelSha256 = sanitizeSha256(getString(obj, "modelSha256"));
        String textureSha256 = sanitizeSha256(getString(obj, "textureSha256"));
        String glowTextureSha256 = sanitizeSha256(getString(obj, "glowTextureSha256"));

        float scale = clampFloat(getFloat(obj, "scale", 1.0f), 0.05f, 4.0f);
        float ox = 0.0f;
        float oy = 0.0f;
        float oz = 0.0f;
        if (obj.has("offset") && obj.get("offset").isJsonArray()) {
            JsonArray off = obj.getAsJsonArray("offset");
            if (off.size() >= 3) {
                ox = clampFloat(getArrayFloat(off, 0, 0.0f), -4.0f, 4.0f);
                oy = clampFloat(getArrayFloat(off, 1, 0.0f), -4.0f, 4.0f);
                oz = clampFloat(getArrayFloat(off, 2, 0.0f), -4.0f, 4.0f);
            }
        }

        AnimationSpec animation = parseAnimation(obj);

        return new RemoteCosmeticDefinition(
                id,
                name,
                slot,
                anchor,
                accentRgb,
                modelUrl,
                modelSha256,
                textureUrl,
                textureSha256,
                glowTextureUrl,
                glowTextureSha256,
                scale,
                ox,
                oy,
                oz,
                animation,
                localSource
        );
    }

    private static AnimationSpec parseAnimation(JsonObject obj) {
        if (!obj.has("animation") || !obj.get("animation").isJsonObject()) {
            return AnimationSpec.NONE;
        }
        JsonObject anim = obj.getAsJsonObject("animation");
        AnimationType type = AnimationType.parse(getString(anim, "type"));
        if (type == AnimationType.NONE) {
            return AnimationSpec.NONE;
        }
        float speed = clampFloat(getFloat(anim, "speed", 1.0f), 0.05f, 10.0f);
        float defaultAmp = switch (type) {
            case FLOAT, BOB_SPIN -> 0.05f;
            case WING_FLAP -> 0.35f;
            case SPIN -> 1.0f;
            case NONE -> 0.0f;
        };
        float amplitude = clampFloat(getFloat(anim, "amplitude", defaultAmp), 0.0f, 4.0f);
        return new AnimationSpec(type, speed, amplitude);
    }

    private static String sanitizeDisplayName(String raw, String fallbackId) {
        if (raw == null || raw.isBlank()) {
            return fallbackId;
        }
        StringBuilder sb = new StringBuilder(Math.min(48, raw.length()));
        for (int i = 0; i < raw.length() && sb.length() < 48; i++) {
            char c = raw.charAt(i);
            if (c >= 0x20 && c != 0x7F && c != '\u00A7') {
                sb.append(c);
            }
        }
        String cleaned = sb.toString().trim();
        return cleaned.isEmpty() ? fallbackId : cleaned;
    }

    private static String getString(JsonObject obj, String key) {
        if (!obj.has(key) || !obj.get(key).isJsonPrimitive()) return null;
        try {
            return obj.get(key).getAsString();
        } catch (Exception e) {
            return null;
        }
    }

    private static float getFloat(JsonObject obj, String key, float fallback) {
        if (!obj.has(key) || !obj.get(key).isJsonPrimitive()) return fallback;
        try {
            float v = obj.get(key).getAsFloat();
            return Float.isFinite(v) ? v : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    private static float getArrayFloat(JsonArray arr, int idx, float fallback) {
        if (idx < 0 || idx >= arr.size() || !arr.get(idx).isJsonPrimitive()) return fallback;
        try {
            float v = arr.get(idx).getAsFloat();
            return Float.isFinite(v) ? v : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    private static float clampFloat(float v, float min, float max) {
        if (!Float.isFinite(v)) return min;
        return Math.max(min, Math.min(max, v));
    }
}
