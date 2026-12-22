package com.wish.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.wish.client.features.ArmorDyeCatalog;
import com.wish.client.features.CustomModelManager;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;

import java.util.ArrayList;
import java.util.List;

public final class WishModelDyeTab {

    private static final int COLS = 6;
    private static final int ROWS = 4;
    private static final int PER_PAGE = COLS * ROWS;
    private static final int FILTER_H = 16;
    private static final int SEARCH_H = 18;
    private static final int PAGE_BAR_H = 22;

    private static final ArmorDyeCatalog.DyeCategory[] CATEGORIES = {
            ArmorDyeCatalog.DyeCategory.ALL,
            ArmorDyeCatalog.DyeCategory.MINECRAFT,
            ArmorDyeCatalog.DyeCategory.HYPIXEL,
            ArmorDyeCatalog.DyeCategory.ANIMATED
    };

    private final String targetKey;
    private ArmorDyeCatalog.DyeCategory activeCategory = ArmorDyeCatalog.DyeCategory.ALL;
    private String searchQuery = "";
    private boolean searchFocused = false;
    private int currentPage = 0;

    private final List<ArmorDyeCatalog.DyeEntry> filteredDyes = new ArrayList<>();

    private String hoveredTitle = null;
    private String hoveredDesc = null;

    private int lastSearchX, lastSearchY, lastSearchW, lastSearchH;

    public WishModelDyeTab(String targetKey) {
        this.targetKey = targetKey != null ? targetKey : "";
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
        ArmorDyeCatalog.populateFiltered(activeCategory, searchQuery, filteredDyes);
        int totalPages = getTotalPages();
        if (currentPage >= totalPages) {
            currentPage = totalPages - 1;
        }
        if (currentPage < 0) {
            currentPage = 0;
        }
    }

    private int getTotalPages() {
        return Math.max(1, (filteredDyes.size() + PER_PAGE - 1) / PER_PAGE);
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
        int filterGap = 3;
        int filtersTotalW = inW - clearW - 6;
        int filterW = (filtersTotalW - (CATEGORIES.length - 1) * filterGap) / CATEGORIES.length;

        for (int i = 0; i < CATEGORIES.length; i++) {
            ArmorDyeCatalog.DyeCategory cat = CATEGORIES[i];
            int fx = inX + i * (filterW + filterGap);
            boolean active = (activeCategory == cat);
            boolean hov = isInside(mx, my, fx, curY, filterW, FILTER_H);
            RenderUtils.fillRoundedRect(g, fx, curY, filterW, FILTER_H, 3,
                    active ? colAccentDim : (hov ? 0x26FFFFFF : 0x16181822));
            RenderUtils.drawGradientOutline(g, fx, curY, filterW, FILTER_H, 3,
                    active ? colAccent : (hov ? 0x88FFFFFF : 0x33666677), 0x22000000);
            String label = cat.label();
            g.text(font, label, fx + (filterW - font.width(label)) / 2, curY + 4, active ? 0xFFFFFFFF : 0xFFBBBBCC);
        }

        String activeDyeId = CustomModelManager.getDyeOverride(targetKey);
        boolean hasDye = activeDyeId != null && !activeDyeId.isEmpty();
        int clearX = inX + inW - clearW;
        boolean clearHov = isInside(mx, my, clearX, curY, clearW, FILTER_H);
        RenderUtils.fillRoundedRect(g, clearX, curY, clearW, FILTER_H, 3,
                hasDye && clearHov ? 0x44FF3333 : 0x16181822);
        RenderUtils.drawGradientOutline(g, clearX, curY, clearW, FILTER_H, 3,
                hasDye ? (clearHov ? 0xFFFF5555 : 0x88FF5555) : 0x33555566, 0x22000000);
        g.text(font, "Clear", clearX + (clearW - font.width("Clear")) / 2, curY + 4, hasDye ? 0xFFFF8888 : 0xFF666677);
        if (clearHov && hasDye) {
            hoveredTitle = "Clear Armor Dye";
            hoveredDesc = "Restores this armor piece's original color.";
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
                ? "§7Search Minecraft / Hypixel dyes..."
                : searchQuery + (searchFocused && ((System.currentTimeMillis() / 500L) & 1L) == 0L ? "§f|" : "");
        g.text(font, prompt, inX + 6, curY + 5, 0xFFFFFFFF);

        curY += SEARCH_H + 6;

        int gridBottom = y + h - PAGE_BAR_H - 2;
        int gridH = Math.max(40, gridBottom - curY);
        int cellGap = 4;
        int cellW = (inW - (COLS - 1) * cellGap) / COLS;
        int cellH = Math.max(24, (gridH - (ROWS - 1) * cellGap) / ROWS);

        long now = System.currentTimeMillis();
        int totalPages = getTotalPages();
        if (currentPage >= totalPages) currentPage = totalPages - 1;
        int start = currentPage * PER_PAGE;
        int end = Math.min(filteredDyes.size(), start + PER_PAGE);

        for (int i = start; i < end; i++) {
            int local = i - start;
            int col = local % COLS;
            int row = local / COLS;
            int cx = inX + col * (cellW + cellGap);
            int cy = curY + row * (cellH + cellGap);

            ArmorDyeCatalog.DyeEntry entry = filteredDyes.get(i);
            boolean selected = entry.id().equalsIgnoreCase(activeDyeId);
            boolean hov = isInside(mx, my, cx, cy, cellW, cellH);
            int rgb = entry.resolveRgb(now);

            RenderUtils.fillRoundedRect(g, cx, cy, cellW, cellH, 3,
                    selected ? 0x44FFFFFF : (hov ? 0x30FFFFFF : 0x22161620));
            RenderUtils.drawGradientOutline(g, cx, cy, cellW, cellH, 3,
                    selected ? colAccent : (hov ? colAccentDim : 0x33666677), 0x22000000);

            int swatchH = Math.max(10, cellH - 13);
            RenderUtils.fillRoundedRect(g, cx + 3, cy + 3, cellW - 6, swatchH, 2, 0xFF000000 | rgb);
            if (rgb == 0x000000) {
                RenderUtils.drawGradientOutline(g, cx + 3, cy + 3, cellW - 6, swatchH, 2, 0x88888888, 0x88888888);
            }

            if (entry.isAnimated()) {
                g.text(font, "\u2726", cx + cellW - 10, cy + 4, 0xFFFFFFFF);
            }

            String shortLabel = entry.name().replace(" Dye", "");
            int maxLabelW = cellW - 6;
            if (font.width(shortLabel) > maxLabelW) {
                shortLabel = font.plainSubstrByWidth(shortLabel, Math.max(8, maxLabelW - 4)) + "..";
            }
            g.text(font, shortLabel, cx + (cellW - font.width(shortLabel)) / 2, cy + cellH - 9,
                    selected ? 0xFFFFFFFF : 0xFFCCCCDD);

            if (hov) {
                hoveredTitle = entry.name();
                String catTag = entry.isAnimated() ? "§d\u2726 Animated Hypixel Dye"
                        : (entry.category() == ArmorDyeCatalog.DyeCategory.MINECRAFT ? "§aMinecraft Dye" : "§6Hypixel SkyBlock Dye");
                hoveredDesc = catTag + "\n§7Color: §f" + entry.formatHex(now) + "\n§aClick to apply to armor!";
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

        int prevX = centerX - 28 - btnW;
        int nextX = centerX + 28;
        renderNavBtn(g, font, prevX, pageBarY, btnW, btnH, "\u25C0", canPrev, mx, my, colAccentDim);
        renderNavBtn(g, font, nextX, pageBarY, btnW, btnH, "\u25B6", canNext, mx, my, colAccentDim);

        String pageTxt = (currentPage + 1) + " / " + totalPages;
        g.text(font, pageTxt, x + (w - font.width(pageTxt)) / 2, pageBarY + 3, 0xFFAAAAAA);
    }

    public boolean mouseClicked(int x, int y, int w, int h, double mx, double my) {
        int inX = x + 8;
        int inW = w - 16;
        int curY = y + 7;

        int clearW = 48;
        int filterGap = 3;
        int filtersTotalW = inW - clearW - 6;
        int filterW = (filtersTotalW - (CATEGORIES.length - 1) * filterGap) / CATEGORIES.length;

        for (int i = 0; i < CATEGORIES.length; i++) {
            int fx = inX + i * (filterW + filterGap);
            if (isInside(mx, my, fx, curY, filterW, FILTER_H)) {
                activeCategory = CATEGORIES[i];
                currentPage = 0;
                refreshFiltered();
                searchFocused = false;
                return true;
            }
        }

        int clearX = inX + inW - clearW;
        if (isInside(mx, my, clearX, curY, clearW, FILTER_H)) {
            CustomModelManager.setDyeOverride(targetKey, null);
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
        int end = Math.min(filteredDyes.size(), start + PER_PAGE);
        for (int i = start; i < end; i++) {
            int local = i - start;
            int col = local % COLS;
            int row = local / COLS;
            int cx = inX + col * (cellW + cellGap);
            int cy = curY + row * (cellH + cellGap);
            if (isInside(mx, my, cx, cy, cellW, cellH)) {
                ArmorDyeCatalog.DyeEntry entry = filteredDyes.get(i);
                CustomModelManager.setDyeOverride(targetKey, entry.id());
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
