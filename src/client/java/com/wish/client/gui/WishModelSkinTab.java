package com.wish.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.wish.client.features.CustomModelManager;
import com.wish.client.features.SkyblockSkinCatalog;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class WishModelSkinTab {

    private static final int COLS = 6;
    private static final int ROWS = 4;
    private static final int PER_PAGE = COLS * ROWS;
    private static final int FILTER_H = 16;
    private static final int SEARCH_H = 18;
    private static final int VARIANT_BAR_H = 18;
    private static final int PAGE_BAR_H = 22;

    private static final SkyblockSkinCatalog.SkinCategory[] PET_CATEGORIES = {
            SkyblockSkinCatalog.SkinCategory.MATCHING_PET,
            SkyblockSkinCatalog.SkinCategory.PET,
            SkyblockSkinCatalog.SkinCategory.ANIMATED,
            SkyblockSkinCatalog.SkinCategory.VARIANTS
    };

    private static final SkyblockSkinCatalog.SkinCategory[] SLOT_CATEGORIES = {
            SkyblockSkinCatalog.SkinCategory.ALL,
            SkyblockSkinCatalog.SkinCategory.ANIMATED,
            SkyblockSkinCatalog.SkinCategory.VARIANTS
    };

    private final String targetKey;
    private final CustomModelManager.ItemSkinSlot skinSlot;
    private final String targetPetType;
    private final SkyblockSkinCatalog.SkinCategory[] categories;
    private SkyblockSkinCatalog.SkinCategory activeCategory;
    private String searchQuery = "";
    private boolean searchFocused = false;
    private int currentPage = 0;

    private final List<SkyblockSkinCatalog.SkinEntry> filteredSkins = new ArrayList<>();

    private String hoveredTitle = null;
    private String hoveredDesc = null;

    private int lastSearchX, lastSearchY, lastSearchW, lastSearchH;

    public WishModelSkinTab(String targetKey, CustomModelManager.ItemSkinSlot skinSlot, String targetPetType) {
        this.targetKey = targetKey != null ? targetKey : "";
        this.skinSlot = skinSlot != null ? skinSlot : CustomModelManager.ItemSkinSlot.NONE;
        this.targetPetType = targetPetType != null ? targetPetType : "";
        if (this.skinSlot == CustomModelManager.ItemSkinSlot.PET) {
            this.categories = PET_CATEGORIES;
            this.activeCategory = SkyblockSkinCatalog.hasMatchingPetSkins(this.targetPetType)
                    ? SkyblockSkinCatalog.SkinCategory.MATCHING_PET
                    : SkyblockSkinCatalog.SkinCategory.PET;
        } else {
            this.categories = SLOT_CATEGORIES;
            this.activeCategory = SkyblockSkinCatalog.SkinCategory.ALL;
        }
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
        SkyblockSkinCatalog.populateFilteredForSlot(skinSlot, activeCategory, targetPetType, searchQuery, filteredSkins);
        int totalPages = getTotalPages();
        if (currentPage >= totalPages) {
            currentPage = totalPages - 1;
        }
        if (currentPage < 0) {
            currentPage = 0;
        }
    }

    private int getTotalPages() {
        return Math.max(1, (filteredSkins.size() + PER_PAGE - 1) / PER_PAGE);
    }

    public void stepPage(int delta) {
        currentPage = Math.max(0, Math.min(getTotalPages() - 1, currentPage + delta));
    }

    private SkyblockSkinCatalog.ResolvedSkin getActiveResolvedSkin() {
        String activeSkinId = CustomModelManager.getSkinOverride(targetKey);
        return (activeSkinId != null && !activeSkinId.isEmpty())
                ? SkyblockSkinCatalog.findResolved(activeSkinId)
                : null;
    }

    private int getVariantIndex(SkyblockSkinCatalog.ResolvedSkin resolved) {
        if (resolved == null || !resolved.base().hasVariants()) {
            return -1;
        }
        List<SkyblockSkinCatalog.SkinVariant> variants = resolved.base().variants();
        if (resolved.variant() != null) {
            String vid = resolved.variant().id();
            for (int i = 0; i < variants.size(); i++) {
                if (variants.get(i).id().equalsIgnoreCase(vid)) {
                    return i;
                }
            }
        }
        return 0;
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
        int filterW = (filtersTotalW - (categories.length - 1) * filterGap) / categories.length;

        for (int i = 0; i < categories.length; i++) {
            SkyblockSkinCatalog.SkinCategory cat = categories[i];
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

        SkyblockSkinCatalog.ResolvedSkin activeResolved = getActiveResolvedSkin();
        String activeSkinId = activeResolved != null ? activeResolved.effectiveId() : null;
        String activeBaseId = activeResolved != null ? activeResolved.base().id() : null;
        boolean hasSkin = activeSkinId != null;
        boolean showVariantBar = activeResolved != null && activeResolved.base().hasVariants();

        int clearX = inX + inW - clearW;
        boolean clearHov = isInside(mx, my, clearX, curY, clearW, FILTER_H);
        RenderUtils.fillRoundedRect(g, clearX, curY, clearW, FILTER_H, 3,
                hasSkin && clearHov ? 0x44FF3333 : 0x16181822);
        RenderUtils.drawGradientOutline(g, clearX, curY, clearW, FILTER_H, 3,
                hasSkin ? (clearHov ? 0xFFFF5555 : 0x88FF5555) : 0x33555566, 0x22000000);
        g.text(font, "Clear", clearX + (clearW - font.width("Clear")) / 2, curY + 4, hasSkin ? 0xFFFF8888 : 0xFF666677);
        if (clearHov && hasSkin) {
            hoveredTitle = "Clear Custom Skin";
            hoveredDesc = "Restores this item's original appearance.";
        }

        curY += FILTER_H + 5;

        lastSearchX = inX;
        lastSearchY = curY;
        lastSearchW = inW;
        lastSearchH = SEARCH_H;
        RenderUtils.fillRoundedRect(g, inX, curY, inW, SEARCH_H, 3, searchFocused ? 0x22FFFFFF : 0x16101018);
        RenderUtils.drawGradientOutline(g, inX, curY, inW, SEARCH_H, 3,
                searchFocused ? colAccent : 0x44FFFFFF, 0x11000000);
        String slotPrompt = switch (skinSlot) {
            case PET -> "§7Search skins for this pet...";
            case HELMET -> "§7Search helmet skins (Sentinel Warden, etc.)...";
            case DEPLOYABLE -> "§7Search power orb / flare skins...";
            case BACKPACK -> "§7Search backpack skins...";
            case NONE -> "§7No compatible skins";
        };
        String prompt = searchQuery.isEmpty() && !searchFocused
                ? slotPrompt
                : searchQuery + (searchFocused && ((System.currentTimeMillis() / 500L) & 1L) == 0L ? "§f|" : "");
        g.text(font, prompt, inX + 6, curY + 5, 0xFFFFFFFF);

        curY += SEARCH_H + 6;

        int reservedBottom = PAGE_BAR_H + (showVariantBar ? VARIANT_BAR_H + 2 : 0);
        int gridBottom = y + h - reservedBottom - 2;
        int gridH = Math.max(40, gridBottom - curY);
        int cellGap = 4;
        int cellW = (inW - (COLS - 1) * cellGap) / COLS;
        int cellH = Math.max(24, (gridH - (ROWS - 1) * cellGap) / ROWS);

        long now = System.currentTimeMillis();
        int totalPages = getTotalPages();
        if (currentPage >= totalPages) currentPage = totalPages - 1;
        int start = currentPage * PER_PAGE;
        int end = Math.min(filteredSkins.size(), start + PER_PAGE);

        if (filteredSkins.isEmpty()) {
            String emptyMsg = "No skins found";
            g.text(font, "§7" + emptyMsg, x + (w - font.width(emptyMsg)) / 2, curY + gridH / 2 - 4, 0xFFAAAAAA);
        }

        for (int i = start; i < end; i++) {
            int local = i - start;
            int col = local % COLS;
            int row = local / COLS;
            int cx = inX + col * (cellW + cellGap);
            int cy = curY + row * (cellH + cellGap);

            SkyblockSkinCatalog.SkinEntry entry = filteredSkins.get(i);
            boolean selected = entry.id().equalsIgnoreCase(activeBaseId);
            boolean hov = isInside(mx, my, cx, cy, cellW, cellH);

            RenderUtils.fillRoundedRect(g, cx, cy, cellW, cellH, 3,
                    selected ? 0x44FFFFFF : (hov ? 0x30FFFFFF : 0x22161620));
            RenderUtils.drawGradientOutline(g, cx, cy, cellW, cellH, 3,
                    selected ? colAccent : (hov ? colAccentDim : 0x33666677), 0x22000000);

            String previewId = selected && activeSkinId != null ? activeSkinId : entry.id();
            ItemStack headIcon = SkyblockSkinCatalog.createHeadStack(previewId, 1, now);
            if (headIcon != null) {
                int iconX = cx + (cellW - 16) / 2;
                int iconY = cy + Math.max(1, (cellH - 25) / 2);
                g.fakeItem(headIcon, iconX, iconY);
            }

            if (entry.isAnimated()) {
                g.text(font, "\u2726", cx + cellW - 8, cy + 2, 0xFF55FFFF);
            }
            if (entry.hasVariants()) {
                g.text(font, "\u25C8", cx + 2, cy + 2, 0xFFFFAA00);
            }

            String shortLabel = entry.name().replace(" Skin", "").replace(" Pet", "");
            int maxLabelW = cellW - 6;
            if (font.width(shortLabel) > maxLabelW) {
                shortLabel = font.plainSubstrByWidth(shortLabel, Math.max(8, maxLabelW - 4)) + "..";
            }
            g.text(font, shortLabel, cx + (cellW - font.width(shortLabel)) / 2, cy + cellH - 9,
                    selected ? 0xFFFFFFFF : 0xFFCCCCDD);

            if (hov) {
                hoveredTitle = entry.name();
                StringBuilder desc = new StringBuilder();
                if (entry.kind() == SkyblockSkinCatalog.SkinKind.PET) {
                    desc.append("§dPet Skin").append(!entry.petType().isEmpty() ? " (" + entry.petType() + ")" : "");
                } else {
                    desc.append("§b").append(entry.kind().name()).append(" Skin");
                }
                desc.append("\n§7Tier: §f").append(entry.tier());
                if (entry.isAnimated()) {
                    desc.append("\n§b\u2726 Animated (").append(entry.frames().size()).append(" frames)");
                }
                if (entry.hasVariants()) {
                    desc.append("\n§6\u25C8 ").append(entry.variants().size()).append(" Colors/Variants");
                }
                desc.append("\n§aClick to apply skin!");
                hoveredDesc = desc.toString();
            }
        }

        if (showVariantBar) {
            int varY = y + h - PAGE_BAR_H - VARIANT_BAR_H;
            renderVariantBar(g, font, x, varY, w, VARIANT_BAR_H, activeResolved, mx, my, colAccentDim);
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

    private void renderVariantBar(
            GuiGraphicsExtractor g, Font font, int x, int varY, int w, int barH,
            SkyblockSkinCatalog.ResolvedSkin resolved, int mx, int my, int colAccentDim
    ) {
        List<SkyblockSkinCatalog.SkinVariant> variants = resolved.base().variants();
        int idx = Math.max(0, getVariantIndex(resolved));
        SkyblockSkinCatalog.SkinVariant current = variants.get(idx);

        g.fill(x, varY, x + w, varY + 1, 0x22FFFFFF);
        int btnW = 18;
        int btnH = 13;
        int btnY = varY + 3;
        int prevX = x + 8;
        int nextX = x + w - 8 - btnW;
        renderNavBtn(g, font, prevX, btnY, btnW, btnH, "\u25C0", true, mx, my, colAccentDim);
        renderNavBtn(g, font, nextX, btnY, btnW, btnH, "\u25B6", true, mx, my, colAccentDim);

        String text = "§6Color: §f" + current.label() + " §7(" + (idx + 1) + "/" + variants.size() + ")";
        g.text(font, text, x + (w - font.width(text)) / 2, btnY + 2, 0xFFFFFFFF);
    }

    public boolean mouseClicked(int x, int y, int w, int h, double mx, double my) {
        int inX = x + 8;
        int inW = w - 16;
        int curY = y + 7;

        int clearW = 48;
        int filterGap = 3;
        int filtersTotalW = inW - clearW - 6;
        int filterW = (filtersTotalW - (categories.length - 1) * filterGap) / categories.length;

        for (int i = 0; i < categories.length; i++) {
            int fx = inX + i * (filterW + filterGap);
            if (isInside(mx, my, fx, curY, filterW, FILTER_H)) {
                activeCategory = categories[i];
                currentPage = 0;
                refreshFiltered();
                searchFocused = false;
                return true;
            }
        }

        int clearX = inX + inW - clearW;
        if (isInside(mx, my, clearX, curY, clearW, FILTER_H)) {
            CustomModelManager.setSkinOverride(targetKey, null);
            searchFocused = false;
            return true;
        }

        curY += FILTER_H + 5;
        if (isInside(mx, my, inX, curY, inW, SEARCH_H)) {
            searchFocused = true;
            return true;
        }

        SkyblockSkinCatalog.ResolvedSkin activeResolved = getActiveResolvedSkin();
        boolean showVariantBar = activeResolved != null && activeResolved.base().hasVariants();
        if (showVariantBar) {
            int varY = y + h - PAGE_BAR_H - VARIANT_BAR_H;
            int btnW = 18;
            int btnH = 13;
            int btnY = varY + 3;
            int prevX = x + 8;
            int nextX = x + w - 8 - btnW;
            List<SkyblockSkinCatalog.SkinVariant> variants = activeResolved.base().variants();
            int idx = Math.max(0, getVariantIndex(activeResolved));
            if (isInside(mx, my, prevX, btnY, btnW, btnH)) {
                int newIdx = Math.floorMod(idx - 1, variants.size());
                CustomModelManager.setSkinOverride(targetKey, variants.get(newIdx).id());
                searchFocused = false;
                return true;
            }
            if (isInside(mx, my, nextX, btnY, btnW, btnH)) {
                int newIdx = Math.floorMod(idx + 1, variants.size());
                CustomModelManager.setSkinOverride(targetKey, variants.get(newIdx).id());
                searchFocused = false;
                return true;
            }
        }

        curY += SEARCH_H + 6;
        int reservedBottom = PAGE_BAR_H + (showVariantBar ? VARIANT_BAR_H + 2 : 0);
        int gridBottom = y + h - reservedBottom - 2;
        int gridH = Math.max(40, gridBottom - curY);
        int cellGap = 4;
        int cellW = (inW - (COLS - 1) * cellGap) / COLS;
        int cellH = Math.max(24, (gridH - (ROWS - 1) * cellGap) / ROWS);

        int start = currentPage * PER_PAGE;
        int end = Math.min(filteredSkins.size(), start + PER_PAGE);
        for (int i = start; i < end; i++) {
            int local = i - start;
            int col = local % COLS;
            int row = local / COLS;
            int cx = inX + col * (cellW + cellGap);
            int cy = curY + row * (cellH + cellGap);
            if (isInside(mx, my, cx, cy, cellW, cellH)) {
                SkyblockSkinCatalog.SkinEntry entry = filteredSkins.get(i);
                String targetId = entry.hasVariants() ? entry.variants().get(0).id() : entry.id();
                CustomModelManager.setSkinOverride(targetKey, targetId);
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
