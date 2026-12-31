package com.wish.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.wish.client.features.CustomModelManager;
import com.wish.client.features.SkyblockRuneCatalog;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;

import java.util.ArrayList;
import java.util.List;

public final class WishModelRuneTab {

    private static final int COLS = 6;
    private static final int ROWS = 4;
    private static final int PER_PAGE = COLS * ROWS;
    private static final int FILTER_H = 16;
    private static final int SEARCH_H = 18;
    private static final int PAGE_BAR_H = 22;

    private final String targetKey;
    private final SkyblockRuneCatalog.RuneCategory lockedCategory;
    private final String headerLabel;
    private String searchQuery = "";
    private boolean searchFocused = false;
    private int currentPage = 0;

    private final List<SkyblockRuneCatalog.RuneEntry> filteredRunes = new ArrayList<>();

    private String hoveredTitle = null;
    private String hoveredDesc = null;

    private int lastSearchX, lastSearchY, lastSearchW, lastSearchH;

    public WishModelRuneTab(String targetKey, CustomModelManager.ItemRuneSlot runeSlot) {
        this.targetKey = targetKey != null ? targetKey : "";
        this.lockedCategory = switch (runeSlot) {
            case BOOTS -> SkyblockRuneCatalog.RuneCategory.BOOTS;
            case CHESTPLATE -> SkyblockRuneCatalog.RuneCategory.CHESTPLATE;
            case HELMET -> SkyblockRuneCatalog.RuneCategory.HELMET;
            case BOW -> SkyblockRuneCatalog.RuneCategory.BOW;
            case WEAPON -> SkyblockRuneCatalog.RuneCategory.WEAPON;
            case NONE -> SkyblockRuneCatalog.RuneCategory.ALL;
        };
        this.headerLabel = switch (runeSlot) {
            case BOOTS -> "Boots Runes";
            case CHESTPLATE -> "Chestplate Runes";
            case HELMET -> "Helmet Runes";
            case BOW -> "Bow Runes";
            case WEAPON -> "Weapon Runes";
            case NONE -> "Runes";
        };
        refreshFiltered();
    }

    public boolean isCapturingKeyboard() {
        return searchFocused;
    }

    public void blurSearch() {
        searchFocused = false;
    }

    public String getHoveredTitle() {
        return hoveredTitle;
    }

    public String getHoveredDesc() {
        return hoveredDesc;
    }

    public int[] getSearchBounds() {
        return new int[]{lastSearchX, lastSearchY, lastSearchW, lastSearchH};
    }

    private void refreshFiltered() {
        SkyblockRuneCatalog.populateFiltered(lockedCategory, searchQuery, filteredRunes);
        int totalPages = getTotalPages();
        if (currentPage >= totalPages) {
            currentPage = totalPages - 1;
        }
        if (currentPage < 0) {
            currentPage = 0;
        }
    }

    private int getTotalPages() {
        return Math.max(1, (filteredRunes.size() + PER_PAGE - 1) / PER_PAGE);
    }

    public void stepPage(int delta) {
        currentPage = Math.max(0, Math.min(getTotalPages() - 1, currentPage + delta));
    }

    public void render(
            GuiGraphicsExtractor g,
            Font font,
            int x,
            int y,
            int w,
            int h,
            int mx,
            int my,
            int colAccent,
            int colAccentDim
    ) {
        hoveredTitle = null;
        hoveredDesc = null;

        RenderUtils.fillRoundedRect(g, x, y, w, h, 4, 0x00000000);
        RenderUtils.drawGradientOutline(g, x, y, w, h, 4, 0x44FFFFFF, 0x44FFFFFF);

        int inX = x + 8;
        int inW = w - 16;
        int curY = y + 7;

        int clearW = 48;
        g.text(font, "§5\u25C6 §f" + headerLabel + " §7(" + filteredRunes.size() + ")", inX + 2, curY + 4, 0xFFFFFFFF);

        String activeRuneId = CustomModelManager.getRuneOverride(targetKey);
        boolean hasRune = activeRuneId != null && !activeRuneId.isEmpty();
        int clearX = inX + inW - clearW;
        boolean clearHov = isInside(mx, my, clearX, curY, clearW, FILTER_H);
        RenderUtils.fillRoundedRect(g, clearX, curY, clearW, FILTER_H, 3,
                hasRune && clearHov ? 0x44FF3333 : 0x16181822);
        RenderUtils.drawGradientOutline(g, clearX, curY, clearW, FILTER_H, 3,
                hasRune ? (clearHov ? 0xFFFF5555 : 0x88FF5555) : 0x33555566, 0x22000000);
        g.text(font, "Clear", clearX + (clearW - font.width("Clear")) / 2, curY + 4, hasRune ? 0xFFFF8888 : 0xFF666677);
        if (clearHov && hasRune) {
            hoveredTitle = "Clear Custom Rune";
            hoveredDesc = "Removes this item's custom rune effect.";
        }

        curY += FILTER_H + 5;

        lastSearchX = inX;
        lastSearchY = curY;
        lastSearchW = inW;
        lastSearchH = SEARCH_H;
        RenderUtils.fillRoundedRect(g, inX, curY, inW, SEARCH_H, 3, searchFocused ? 0x22FFFFFF : 0x16101018);
        RenderUtils.drawGradientOutline(g, inX, curY, inW, SEARCH_H, 3,
                searchFocused ? colAccent : 0x44FFFFFF, 0x11000000);
        String prompt = searchQuery.isEmpty() && !searchFocused
                ? "§7Search " + headerLabel.toLowerCase() + "..."
                : searchQuery + (searchFocused && ((System.currentTimeMillis() / 500L) & 1L) == 0L ? "§f|" : "");
        g.text(font, prompt, inX + 6, curY + 5, 0xFFFFFFFF);

        curY += SEARCH_H + 6;

        int gridBottom = y + h - PAGE_BAR_H - 2;
        int gridH = Math.max(40, gridBottom - curY);
        int cellGap = 4;
        int cellW = (inW - (COLS - 1) * cellGap) / COLS;
        int cellH = Math.max(24, (gridH - (ROWS - 1) * cellGap) / ROWS);

        int totalPages = getTotalPages();
        if (currentPage >= totalPages) currentPage = totalPages - 1;
        int start = currentPage * PER_PAGE;
        int end = Math.min(filteredRunes.size(), start + PER_PAGE);

        for (int i = start; i < end; i++) {
            int local = i - start;
            int col = local % COLS;
            int row = local / COLS;
            int cx = inX + col * (cellW + cellGap);
            int cy = curY + row * (cellH + cellGap);

            SkyblockRuneCatalog.RuneEntry entry = filteredRunes.get(i);
            boolean selected = entry.id().equalsIgnoreCase(activeRuneId);
            boolean hov = isInside(mx, my, cx, cy, cellW, cellH);
            int rgb = entry.colorRgb();

            RenderUtils.fillRoundedRect(g, cx, cy, cellW, cellH, 3,
                    selected ? 0x44FFFFFF : (hov ? 0x30FFFFFF : 0x22161620));
            RenderUtils.drawGradientOutline(g, cx, cy, cellW, cellH, 3,
                    selected ? colAccent : (hov ? colAccentDim : 0x33666677), 0x22000000);

            int barH = Math.max(10, cellH - 13);
            RenderUtils.fillRoundedRect(g, cx + 3, cy + 3, cellW - 6, barH, 2, 0x2A000000 | rgb);
            String diamond = "\u25C6";
            g.text(font, diamond, cx + (cellW - font.width(diamond)) / 2, cy + 3 + (barH - 8) / 2, 0xFF000000 | rgb);

            String shortLabel = entry.name().replace(" Rune III", "");
            int maxLabelW = cellW - 6;
            if (font.width(shortLabel) > maxLabelW) {
                shortLabel = font.plainSubstrByWidth(shortLabel, Math.max(8, maxLabelW - 4)) + "..";
            }
            g.text(font, shortLabel, cx + (cellW - font.width(shortLabel)) / 2, cy + cellH - 9,
                    selected ? 0xFFFFFFFF : 0xFFCCCCDD);

            if (hov) {
                hoveredTitle = entry.name();
                String soundInfo = "none".equals(entry.soundStyle()) ? "none" : entry.soundStyle();
                hoveredDesc = "§5Slot: §f" + entry.category().label()
                        + "\n§7Particles: §f" + entry.particleStyle()
                        + "\n§7Sound: §f" + soundInfo
                        + "\n§aClick to apply rune!";
            }
        }

        int sepY = y + h - PAGE_BAR_H;
        g.fill(x, sepY, x + w, sepY + 1, 0x22FFFFFF);

        int pageBarY = sepY + 4;
        int centerX = x + w / 2;
        int btnW = 22;
        int btnH = 14;
        boolean canPrev = currentPage > 0;
        boolean canNext = currentPage < totalPages - 1;

        renderNavBtn(g, font, centerX - 28 - btnW, pageBarY, btnW, btnH, "\u25C0", canPrev, mx, my, colAccentDim);
        renderNavBtn(g, font, centerX + 28, pageBarY, btnW, btnH, "\u25B6", canNext, mx, my, colAccentDim);

        String pageTxt = (currentPage + 1) + " / " + totalPages;
        g.text(font, pageTxt, x + (w - font.width(pageTxt)) / 2, pageBarY + 3, 0xFFAAAAAA);
    }

    public boolean mouseClicked(int x, int y, int w, int h, double mx, double my) {
        int inX = x + 8;
        int inW = w - 16;
        int curY = y + 7;

        int clearW = 48;
        int clearX = inX + inW - clearW;
        if (isInside(mx, my, clearX, curY, clearW, FILTER_H)) {
            CustomModelManager.setRuneOverride(targetKey, null);
            searchFocused = false;
            return true;
        }

        curY += FILTER_H + 5;
        if (isInside(mx, my, inX, curY, inW, SEARCH_H)) {
            searchFocused = true;
            return true;
        }

        curY += SEARCH_H + 6;
        int gridBottom = y + h - PAGE_BAR_H - 2;
        int gridH = Math.max(40, gridBottom - curY);
        int cellGap = 4;
        int cellW = (inW - (COLS - 1) * cellGap) / COLS;
        int cellH = Math.max(24, (gridH - (ROWS - 1) * cellGap) / ROWS);

        int start = currentPage * PER_PAGE;
        int end = Math.min(filteredRunes.size(), start + PER_PAGE);
        for (int i = start; i < end; i++) {
            int local = i - start;
            int col = local % COLS;
            int row = local / COLS;
            int cx = inX + col * (cellW + cellGap);
            int cy = curY + row * (cellH + cellGap);
            if (isInside(mx, my, cx, cy, cellW, cellH)) {
                SkyblockRuneCatalog.RuneEntry entry = filteredRunes.get(i);
                CustomModelManager.setRuneOverride(targetKey, entry.id());
                searchFocused = false;
                return true;
            }
        }

        int sepY = y + h - PAGE_BAR_H;
        int pageBarY = sepY + 4;
        int centerX = x + w / 2;
        int btnW = 22;
        int btnH = 14;
        if (isInside(mx, my, centerX - 28 - btnW, pageBarY, btnW, btnH)) {
            stepPage(-1);
            searchFocused = false;
            return true;
        }
        if (isInside(mx, my, centerX + 28, pageBarY, btnW, btnH)) {
            stepPage(1);
            searchFocused = false;
            return true;
        }

        searchFocused = false;
        return false;
    }

    public boolean charTyped(CharacterEvent event) {
        if (!searchFocused) {
            return false;
        }
        char chr = (char) event.codepoint();
        if (chr >= 32 && chr != 127) {
            searchQuery += chr;
            currentPage = 0;
            refreshFiltered();
            return true;
        }
        return false;
    }

    public boolean keyPressed(KeyEvent event) {
        if (!searchFocused) {
            return false;
        }
        int key = event.key();
        if (key == InputConstants.KEY_BACKSPACE) {
            if (!searchQuery.isEmpty()) {
                searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
                currentPage = 0;
                refreshFiltered();
            }
            return true;
        }
        if (key == InputConstants.KEY_ESCAPE || key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
            searchFocused = false;
            return true;
        }
        return false;
    }

    private void renderNavBtn(
            GuiGraphicsExtractor g, Font font, int x, int y, int w, int h,
            String label, boolean enabled, int mx, int my, int colAccentDim
    ) {
        boolean hov = isInside(mx, my, x, y, w, h);
        int bg = (enabled && hov) ? colAccentDim : (enabled ? 0x16FFFFFF : 0x08FFFFFF);
        RenderUtils.fillRoundedRect(g, x, y, w, h, 2, bg);
        g.text(font, label, x + (w - font.width(label)) / 2, y + 3, enabled ? 0xFFFFFFFF : 0xFF555555);
    }

    private static boolean isInside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
