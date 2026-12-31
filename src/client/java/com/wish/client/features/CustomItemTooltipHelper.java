package com.wish.client.features;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class CustomItemTooltipHelper {

    private static final String DYE_SYMBOL = "\u273F";
    private static final String SKIN_SYMBOL = "\u2726";
    private static final String RUNE_SYMBOL = "\u25C6";
    private static final String CUSTOM_SUFFIX = " (Custom)";

    private static final Pattern RARITY_PATTERN = Pattern.compile(
            "\\b(VERY SPECIAL|COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL|ULTIMATE)\\b"
    );
    private static final Pattern SEPARATOR_PATTERN = Pattern.compile("^[\\-\\u2500\\u2501_=]{6,}$");

    private CustomItemTooltipHelper() {}

    public static Component formatDyeTooltipLine(ArmorDyeCatalog.DyeEntry entry, long timeMs) {
        String dyeName = entry.name().replace(" Dye", "");
        int rgb = entry.resolveRgb(timeMs) & 0xFFFFFF;
        MutableComponent colored = Component.literal(DYE_SYMBOL + " " + dyeName + " Dyed")
                .setStyle(Style.EMPTY.withItalic(false).withColor(TextColor.fromRgb(rgb)));
        MutableComponent tag = Component.literal(CUSTOM_SUFFIX)
                .setStyle(Style.EMPTY.withItalic(false).withColor(ChatFormatting.GRAY));
        return colored.append(tag);
    }

    public static Component formatSkinTooltipLine(SkyblockSkinCatalog.SkinEntry entry) {
        int rgb = entry.colorRgb() & 0xFFFFFF;
        MutableComponent colored = Component.literal(SKIN_SYMBOL + " " + entry.tooltipLabel())
                .setStyle(Style.EMPTY.withItalic(false).withColor(TextColor.fromRgb(rgb)));
        MutableComponent tag = Component.literal(CUSTOM_SUFFIX)
                .setStyle(Style.EMPTY.withItalic(false).withColor(ChatFormatting.GRAY));
        return colored.append(tag);
    }

    public static Component formatSkinTooltipLine(SkyblockSkinCatalog.ResolvedSkin resolved) {
        int rgb = resolved.base().colorRgb() & 0xFFFFFF;
        MutableComponent colored = Component.literal(SKIN_SYMBOL + " " + resolved.tooltipLabel())
                .setStyle(Style.EMPTY.withItalic(false).withColor(TextColor.fromRgb(rgb)));
        MutableComponent tag = Component.literal(CUSTOM_SUFFIX)
                .setStyle(Style.EMPTY.withItalic(false).withColor(ChatFormatting.GRAY));
        return colored.append(tag);
    }

    public static Component formatRuneTooltipLine(SkyblockRuneCatalog.RuneEntry entry) {
        int rgb = entry.colorRgb() & 0xFFFFFF;
        MutableComponent colored = Component.literal(RUNE_SYMBOL + " " + entry.name())
                .setStyle(Style.EMPTY.withItalic(false).withColor(TextColor.fromRgb(rgb)));
        MutableComponent tag = Component.literal(CUSTOM_SUFFIX)
                .setStyle(Style.EMPTY.withItalic(false).withColor(ChatFormatting.GRAY));
        return colored.append(tag);
    }

    public static List<Component> appendCustomCosmeticTooltip(ItemStack stack, List<Component> lines) {
        if (stack == null || stack.isEmpty() || lines == null || !CustomModelManager.hasActiveTooltipOverrides()) {
            return lines;
        }
        String dyeId = CustomModelManager.isArmorItem(stack) ? CustomModelManager.resolveDyeIdForStack(stack) : null;
        String skinId = CustomModelManager.resolveSkinIdForStack(stack);
        String runeId = CustomModelManager.resolveRuneIdForStack(stack);

        ArmorDyeCatalog.DyeEntry dye = dyeId != null ? ArmorDyeCatalog.findById(dyeId) : null;
        SkyblockSkinCatalog.ResolvedSkin skin = skinId != null ? SkyblockSkinCatalog.findResolved(skinId) : null;
        SkyblockRuneCatalog.RuneEntry rune = runeId != null ? SkyblockRuneCatalog.findById(runeId) : null;

        if (dye == null && skin == null && rune == null) {
            return lines;
        }
        return applyCustomCosmeticLinesResolved(lines, dye, System.currentTimeMillis(), skin, rune);
    }

    public static List<Component> applyCustomCosmeticLines(
            List<Component> lines,
            ArmorDyeCatalog.DyeEntry dye,
            long timeMs,
            SkyblockSkinCatalog.SkinEntry skin,
            SkyblockRuneCatalog.RuneEntry rune
    ) {
        SkyblockSkinCatalog.ResolvedSkin resolved = skin != null ? new SkyblockSkinCatalog.ResolvedSkin(skin, null) : null;
        return applyCustomCosmeticLinesResolved(lines, dye, timeMs, resolved, rune);
    }

    public static List<Component> applyCustomCosmeticLinesResolved(
            List<Component> lines,
            ArmorDyeCatalog.DyeEntry dye,
            long timeMs,
            SkyblockSkinCatalog.ResolvedSkin skin,
            SkyblockRuneCatalog.RuneEntry rune
    ) {
        if (lines == null || (dye == null && skin == null && rune == null)) {
            return lines;
        }
        List<Component> result = new ArrayList<>(lines);

        if (dye != null && !result.isEmpty()) {
            String titleText = stripColorCodes(result.get(0).getString());
            if (!titleText.startsWith(DYE_SYMBOL)) {
                int rgb = dye.resolveRgb(timeMs) & 0xFFFFFF;
                MutableComponent prefix = Component.literal(DYE_SYMBOL + " ")
                        .setStyle(Style.EMPTY.withItalic(false).withColor(TextColor.fromRgb(rgb)));
                result.set(0, prefix.append(result.get(0)));
            }
        }

        List<Component> toInsert = new ArrayList<>(3);

        if (rune != null) {
            Component runeLine = formatRuneTooltipLine(rune);
            int existingRuneIdx = findLineIndex(result, s -> s.contains(RUNE_SYMBOL) && s.contains("Rune"));
            if (existingRuneIdx >= 0) {
                result.set(existingRuneIdx, runeLine);
            } else {
                toInsert.add(runeLine);
            }
        }

        if (skin != null) {
            toInsert.add(formatSkinTooltipLine(skin));
        }

        if (dye != null) {
            Component dyeLine = formatDyeTooltipLine(dye, timeMs);
            int existingDyeIdx = findLineIndex(result, s -> s.contains(DYE_SYMBOL) && s.contains("Dyed"));
            if (existingDyeIdx >= 0) {
                result.set(existingDyeIdx, dyeLine);
            } else {
                toInsert.add(dyeLine);
            }
        }

        if (!toInsert.isEmpty()) {
            int insertAt = findInsertionIndex(result);
            result.addAll(insertAt, toInsert);
        }

        return result;
    }

    private static int findLineIndex(List<Component> lines, java.util.function.Predicate<String> predicate) {
        for (int i = 1, n = lines.size(); i < n; i++) {
            String stripped = stripColorCodes(lines.get(i).getString());
            if (predicate.test(stripped)) {
                return i;
            }
        }
        return -1;
    }

    public static int findInsertionIndex(List<Component> lines) {
        int fallbackSep = -1;
        for (int i = 1, n = lines.size(); i < n; i++) {
            String stripped = stripColorCodes(lines.get(i).getString()).trim();
            if (stripped.isEmpty()) {
                continue;
            }
            String lower = stripped.toLowerCase(Locale.ROOT);
            if (lower.startsWith("seller:") || lower.startsWith("buy it now:")
                    || lower.startsWith("bidder:") || lower.startsWith("ends in:")) {
                if (fallbackSep < 0) {
                    fallbackSep = i;
                }
                continue;
            }
            if (RARITY_PATTERN.matcher(stripped.toUpperCase(Locale.ROOT)).find()) {
                return i;
            }
            if (fallbackSep < 0 && (SEPARATOR_PATTERN.matcher(stripped).matches()
                    || lower.startsWith("minecraft:")
                    || lower.startsWith("npc price:")
                    || lower.startsWith("craft price:")
                    || lower.startsWith("bin price:")
                    || lower.startsWith("lbin:")
                    || lower.contains("estimated item value")
                    || lower.contains("to summon!")
                    || lower.contains("click to summon")
                    || lower.contains("to convert to an item!")
                    || lower.contains("to toggle as favorite!"))) {
                fallbackSep = i;
            }
        }
        return fallbackSep >= 0 ? fallbackSep : lines.size();
    }

    private static String stripColorCodes(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(input.length());
        for (int i = 0, len = input.length(); i < len; i++) {
            char c = input.charAt(i);
            if (c == '\u00A7' && i + 1 < len) {
                i++;
                continue;
            }
            sb.append(c == '\u00A0' ? ' ' : c);
        }
        return sb.toString();
    }
}
