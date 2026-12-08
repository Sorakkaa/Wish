package com.wish.client.color;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ComponentTargetIndexTest {

    @Test
    void prefilterDetectsCaseInsensitiveSectionFormattedAndSplitSiblingTargets() {
        ComponentTargetIndex index = ComponentTargetIndex.compile(List.of("ILoveMayline", "Sorakkaa", "\u273F"));

        assertFalse(index.mightMatchAnyTargetOrTag(Component.literal("[Lv100] Voidgloom Seraph 210M/210M"), false, NameColorManager.FONT_BADGES));
        assertFalse(index.mightMatchAnyTargetOrTag(
                Component.empty().append(Component.literal("[Lv50] ")).append(Component.literal("Zealot 13k/13k")),
                false,
                NameColorManager.FONT_BADGES
        ));

        assertTrue(index.mightMatchAnyTargetOrTag(Component.literal("[VIP] sorakkaa"), false, NameColorManager.FONT_BADGES));
        assertTrue(index.mightMatchAnyTargetOrTag(Component.literal("[487] \u273F"), false, NameColorManager.FONT_BADGES));
        assertTrue(index.mightMatchAnyTargetOrTag(
                Component.literal("[4] \u00A7lI\u00A7lL\u00A7love\u00A7lMayline"),
                false,
                NameColorManager.FONT_BADGES
        ));

        MutableComponent split = Component.empty()
                .append(Component.literal("[4] "))
                .append(Component.literal("ILove"))
                .append(Component.literal("Mayline"));
        assertTrue(index.mightMatchAnyTargetOrTag(split, false, NameColorManager.FONT_BADGES));

        Component translatable = Component.translatable("chat.type.text", Component.literal("Sorakkaa"), "hello");
        assertTrue(index.mightMatchAnyTargetOrTag(translatable, false, NameColorManager.FONT_BADGES));
    }

    @Test
    void prefilterDetectsAngleBracketsAndTabBadges() {
        ComponentTargetIndex index = ComponentTargetIndex.compile(List.of("Sorakkaa"));

        assertTrue(index.mightMatchAnyTargetOrTag(Component.literal("<#529BEC>SomePlayer"), false, NameColorManager.FONT_BADGES));

        Component tabWithBadge = Component.empty()
                .append(Component.literal("\uE001").withStyle(Style.EMPTY.withFont(NameColorManager.FONT_BADGES)))
                .append(Component.literal("OtherPlayer"));
        assertFalse(index.mightMatchAnyTargetOrTag(tabWithBadge, false, NameColorManager.FONT_BADGES));
        assertTrue(index.mightMatchAnyTargetOrTag(tabWithBadge, true, NameColorManager.FONT_BADGES));
    }
}
