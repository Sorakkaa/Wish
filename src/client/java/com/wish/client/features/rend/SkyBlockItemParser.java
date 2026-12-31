package com.wish.client.features.rend;

import com.wish.client.features.SkyblockDetector;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SkyBlockItemParser {

    public static final String ID_BONEMERANG = "BONE_BOOMERANG";
    public static final String ID_TERMINATOR = "TERMINATOR";
    public static final String ENCHANT_ULTIMATE_REND = "ultimate_rend";
    public static final String ENCHANT_ULTIMATE_DUPLEX = "ultimate_duplex";
    private static final Pattern LORE_STRENGTH_PATTERN = Pattern.compile("(?i)strength\\s*:\\s*\\+?([0-9,]+)");

    public record ParsedItem(
            String skyblockId,
            String uuid,
            String displayName,
            String vanillaItemId,
            Map<String, Integer> enchantments
    ) {
        public static final ParsedItem EMPTY = new ParsedItem("", "", "", "", Map.of());

        public ParsedItem {
            skyblockId = skyblockId != null ? skyblockId : "";
            uuid = uuid != null ? uuid : "";
            displayName = displayName != null ? displayName : "";
            vanillaItemId = vanillaItemId != null ? vanillaItemId : "";
            enchantments = enchantments != null ? Collections.unmodifiableMap(enchantments) : Map.of();
        }

        public boolean isEmpty() {
            return skyblockId.isEmpty() && vanillaItemId.isEmpty();
        }

        public boolean isBonemerang() {
            return skyblockId.toUpperCase(Locale.ROOT).contains(ID_BONEMERANG);
        }

        public boolean isTerminator() {
            return skyblockId.toUpperCase(Locale.ROOT).contains(ID_TERMINATOR);
        }

        public boolean isIceSpray() {
            return skyblockId.toUpperCase(Locale.ROOT).contains("ICE_SPRAY_WAND");
        }

        public boolean isBladeOfVolcano() {
            return skyblockId.toUpperCase(Locale.ROOT).contains("BLADE_OF_THE_VOLCANO");
        }

        public boolean isRagnarockAxe() {
            return skyblockId.toUpperCase(Locale.ROOT).contains("RAGNAROCK_AXE");
        }

        public boolean isBackboneHoldWeapon() {
            if (isIceSpray() || isBladeOfVolcano()) {
                return true;
            }
            if (enchantments.getOrDefault("ultimate_swarm", 0) > 0) {
                return true;
            }
            String upper = skyblockId.toUpperCase(Locale.ROOT);
            return upper.contains("HALBERD") || upper.contains("FLAMING_FLAY") || upper.contains("PITCHFORK");
        }

        public int getRendLevel() {
            return enchantments.getOrDefault(ENCHANT_ULTIMATE_REND, 0);
        }

        public int getDuplexLevel() {
            return enchantments.getOrDefault(ENCHANT_ULTIMATE_DUPLEX, 0);
        }

        public boolean hasUltimateRend() {
            return getRendLevel() > 0;
        }

        public boolean hasUltimateDuplex() {
            return getDuplexLevel() > 0;
        }

        public String getUltimateEnchantName() {
            for (String key : enchantments.keySet()) {
                if (key.startsWith("ultimate_")) {
                    return key;
                }
            }
            return "";
        }

        public boolean isBoneItem() {
            return "minecraft:bone".equals(vanillaItemId) || "bone".equals(vanillaItemId);
        }

        public boolean isGhastTearItem() {
            return "minecraft:ghast_tear".equals(vanillaItemId) || "ghast_tear".equals(vanillaItemId);
        }

        public boolean isBowLike() {
            if ("minecraft:bow".equals(vanillaItemId) || "bow".equals(vanillaItemId)) {
                return true;
            }
            String upper = skyblockId.toUpperCase(Locale.ROOT);
            return upper.contains("TERMINATOR")
                    || upper.contains("JUJU")
                    || upper.contains("BOW")
                    || upper.contains("LAST_BREATH");
        }

        public String formatSummary() {
            String base;
            if (isBonemerang()) {
                base = "Bone";
            } else if (isTerminator()) {
                base = "Term";
            } else if (isIceSpray()) {
                base = "Ice Spray";
            } else if (isBladeOfVolcano()) {
                base = "Volcano";
            } else {
                base = !skyblockId.isEmpty() ? skyblockId : (!displayName.isEmpty() ? displayName : vanillaItemId);
            }
            if (base.isEmpty()) {
                return "Empty";
            }
            if (hasUltimateRend()) {
                return base + " Rend " + getRendLevel();
            }
            if (hasUltimateDuplex()) {
                return base + " Duplex " + getDuplexLevel();
            }
            String ult = getUltimateEnchantName();
            if (!ult.isEmpty()) {
                String cleanUlt = ult.replace("ultimate_", "");
                return base + " (" + cleanUlt + " " + enchantments.getOrDefault(ult, 0) + ")";
            }
            return base;
        }
    }

    private SkyBlockItemParser() {
    }

    public static ParsedItem parse(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return ParsedItem.EMPTY;
        }

        Item item = stack.getItem();
        Identifier itemKey = BuiltInRegistries.ITEM.getKey(item);
        String vanillaId = itemKey != null ? itemKey.toString() : "";
        String displayName = "";
        try {
            displayName = SkyblockDetector.stripColorCodes(stack.getHoverName().getString()).trim();
        } catch (Exception ignored) {
        }

        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null || customData.isEmpty()) {
            return new ParsedItem("", "", displayName, vanillaId, Map.of());
        }

        try {
            CompoundTag root = customData.copyTag();
            CompoundTag attrs = resolveAttributesCompound(root);
            String id = attrs.getStringOr("id", "");
            if (id.isEmpty()) {
                id = root.getStringOr("id", "");
            }
            String uuid = attrs.getStringOr("uuid", "");
            if (uuid.isEmpty()) {
                uuid = root.getStringOr("uuid", "");
            }
            Map<String, Integer> enchants = extractEnchantments(attrs, root);
            return new ParsedItem(id, uuid, displayName, vanillaId, enchants);
        } catch (Exception ignored) {
            return new ParsedItem("", "", displayName, vanillaId, Map.of());
        }
    }

    public static ParsedItem fromRawAttributes(
            String skyblockId,
            String uuid,
            String displayName,
            String vanillaItemId,
            Map<String, Integer> rawEnchantments
    ) {
        Map<String, Integer> normalized = new HashMap<>();
        if (rawEnchantments != null) {
            for (Map.Entry<String, Integer> entry : rawEnchantments.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null && entry.getValue() > 0) {
                    normalized.put(entry.getKey().toLowerCase(Locale.ROOT).trim(), entry.getValue());
                }
            }
        }
        return new ParsedItem(skyblockId, uuid, displayName, vanillaItemId, normalized);
    }

    public static int parseRagnarockBuffStrengthFromLore(List<String> loreLines) {
        if (loreLines == null || loreLines.isEmpty()) {
            return 0;
        }
        for (int i = 0; i < loreLines.size(); i++) {
            String raw = loreLines.get(i);
            if (raw == null || raw.isEmpty()) {
                continue;
            }
            String clean = SkyblockDetector.stripColorCodes(raw).trim();
            Matcher m = LORE_STRENGTH_PATTERN.matcher(clean);
            if (m.find()) {
                try {
                    int baseStr = Integer.parseInt(m.group(1).replace(",", ""));
                    if (baseStr > 0) {
                        return (int) Math.round(baseStr * 1.5);
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return 0;
    }

    public static int parseRagnarockBuffStrength(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore == null || lore.lines().isEmpty()) {
            return 0;
        }
        List<String> lines = new ArrayList<>(lore.lines().size());
        for (var comp : lore.lines()) {
            if (comp != null) {
                lines.add(comp.getString());
            }
        }
        return parseRagnarockBuffStrengthFromLore(lines);
    }

    public static boolean isBoneOrGhastTear(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        return item == Items.BONE || item == Items.GHAST_TEAR;
    }

    private static CompoundTag resolveAttributesCompound(CompoundTag root) {
        if (root.contains("ExtraAttributes")) {
            return root.getCompoundOrEmpty("ExtraAttributes");
        }
        if (root.contains("id") || root.contains("enchantments")) {
            return root;
        }
        for (String key : root.keySet()) {
            var sub = root.get(key);
            if (sub instanceof CompoundTag subTag && (subTag.contains("id") || subTag.contains("enchantments"))) {
                return subTag;
            }
        }
        return root;
    }

    private static Map<String, Integer> extractEnchantments(CompoundTag attrs, CompoundTag root) {
        CompoundTag enchTag = null;
        if (attrs.contains("enchantments")) {
            enchTag = attrs.getCompoundOrEmpty("enchantments");
        } else if (root.contains("enchantments")) {
            enchTag = root.getCompoundOrEmpty("enchantments");
        }
        if (enchTag == null || enchTag.isEmpty()) {
            return Map.of();
        }

        Map<String, Integer> result = new HashMap<>(enchTag.size());
        for (String key : enchTag.keySet()) {
            int level = enchTag.getIntOr(key, 0);
            if (level > 0) {
                result.put(key.toLowerCase(Locale.ROOT), level);
            }
        }
        return result;
    }
}
