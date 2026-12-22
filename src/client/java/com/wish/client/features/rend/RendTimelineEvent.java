package com.wish.client.features.rend;

import java.util.Locale;

/**
 * Immutable timeline entry recorded during a Kuudra T5 P4 Rend attempt.
 */
public record RendTimelineEvent(
        long offsetMs,
        Severity severity,
        Category category,
        String label,
        String detail
) {
    public enum Severity {
        OK("\u2714", "\u00A7a"),
        WARN("\u26A0", "\u00A7e"),
        ERROR("\u2716", "\u00A7c"),
        INFO("\u2022", "\u00A77");

        private final String icon;
        private final String colorCode;

        Severity(String icon, String colorCode) {
            this.icon = icon;
            this.colorCode = colorCode;
        }

        public String icon() {
            return icon;
        }

        public String colorCode() {
            return colorCode;
        }
    }

    public enum Category {
        PRE_P4,
        BONE_THROW,
        BONE_RETURN,
        WARDROBE,
        ARMOR_SWAP,
        RIGHT_CLICK,
        PULL_CLICK,
        CHAT_ERROR,
        PET_BUFF,
        RESULT
    }

    public RendTimelineEvent {
        if (severity == null) {
            severity = Severity.INFO;
        }
        if (category == null) {
            category = Category.RESULT;
        }
        label = label != null ? label : "";
        detail = detail != null ? detail : "";
    }

    public String formatTimestamp() {
        double seconds = offsetMs / 1000.0;
        return String.format(Locale.ROOT, "%.2fs", Math.max(0.0, seconds));
    }

    public String formatChatLine() {
        String ts = formatTimestamp();
        if (detail.isEmpty()) {
            return "\u00A78" + ts + " " + severity.colorCode() + severity.icon() + " \u00A7f" + label;
        }
        return "\u00A78" + ts + " " + severity.colorCode() + severity.icon() + " \u00A7f" + label + " \u00A77(" + detail + ")";
    }
}
