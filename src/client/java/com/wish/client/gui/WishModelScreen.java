package com.wish.client.gui;

import com.wish.client.color.ColorUtils;
import com.wish.client.config.ModConfig;
import com.wish.client.features.CustomModelManager;
import com.wish.client.features.SkyblockRuneCatalog;
import com.wish.client.features.SkyblockSkinCatalog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.*;
import java.util.regex.Pattern;

public class WishModelScreen extends Screen {

    private static final Pattern NEWLINE_PATTERN = Pattern.compile("[\\n\\r]");
    private static final Pattern LINE_SPLIT_PATTERN = Pattern.compile("\n");

    private final Screen lastScreen;
    private final ItemStack heldStack;
    private final String targetKey;
    private final String targetDisplayName;

    private String searchQuery = "";
    private boolean searchFocused = false;

    private int currentPage = 0;
    private static final int COLS = 8;
    private static final int ROWS = 4;
    private static final int ITEMS_PER_PAGE = COLS * ROWS;
    private static final int PREVIEW_W = 152;
    private static final int PAGE_JUMP_STEP = 5;
    private static final int PAGE_BTN_W = 22;
    private static final int PAGE_JUMP_BTN_W = 28;
    private static final int PAGE_BTN_H = 16;
    private static final int PAGE_BTN_GAP = 4;
    private static final int PAGE_CENTER_HALF_GAP = 28;

    private int activeSectionTab = 0;
    private final boolean isArmorTarget;
    private final CustomModelManager.ItemSkinSlot itemSkinSlot;
    private final CustomModelManager.ItemRuneSlot itemRuneSlot;
    private final boolean isPetTarget;
    private final String targetPetType;
    private final WishModelNameTab nameTab;
    private final WishModelSkinTab skinTab;
    private final WishModelRuneTab runeTab;
    private final WishModelDyeTab dyeTab;

    private String cachedPreviewModelId = null;
    private ItemStack cachedPreviewStack = null;
    private Boolean cachedPreviewGlow = null;
    private String cachedPreviewDyeId = null;
    private String cachedPreviewSkinId = null;
    private int cachedPreviewSkinFrameIdx = -1;
    private int cachedPreviewDyeRgb = -1;
    private boolean cachedPreviewHasOverride = false;
    private ItemStack cachedPreviewDisplayStack = null;
    private String cachedPreviewName = null;
    private int cachedPreviewNameWidth = 0;
    private String cachedPreviewCustomRaw = null;
    private Component cachedPreviewCustomComp = null;
    private int cachedPreviewCustomWidth = 0;

    private String hoveredTooltipTitle = null;
    private String hoveredTooltipDesc = null;

    private final List<WishModelCatalog.ModelOption> filteredOptions = new ArrayList<>();

    public WishModelScreen(Screen lastScreen) {
        super(Component.literal("Item Model Customizer"));
        this.lastScreen = lastScreen;

        WishModelCatalog.ensurePackModelsLoaded();

        var player = Minecraft.getInstance().player;
        if (player != null && !player.getMainHandItem().isEmpty()) {
            this.heldStack = player.getMainHandItem().copy();
        } else {
            this.heldStack = new ItemStack(Items.DIAMOND_PICKAXE);
        }

        this.targetKey = CustomModelManager.getItemTargetKey(this.heldStack);
        this.targetDisplayName = CustomModelManager.getItemDisplayName(this.heldStack);
        this.isArmorTarget = CustomModelManager.isArmorItem(this.heldStack);
        this.itemSkinSlot = CustomModelManager.resolveItemSkinSlot(this.heldStack);
        this.itemRuneSlot = CustomModelManager.resolveItemRuneSlot(this.heldStack);
        this.isPetTarget = this.itemSkinSlot == CustomModelManager.ItemSkinSlot.PET;
        this.targetPetType = CustomModelManager.getPetType(this.heldStack);
        this.nameTab = new WishModelNameTab(this.targetKey, this.targetDisplayName);
        this.skinTab = this.itemSkinSlot != CustomModelManager.ItemSkinSlot.NONE
                ? new WishModelSkinTab(this.targetKey, this.itemSkinSlot, this.targetPetType)
                : null;
        this.runeTab = this.itemRuneSlot != CustomModelManager.ItemRuneSlot.NONE
                ? new WishModelRuneTab(this.targetKey, this.itemRuneSlot)
                : null;
        this.dyeTab = this.isArmorTarget ? new WishModelDyeTab(this.targetKey) : null;
        if (this.isPetTarget && this.skinTab != null) {
            this.activeSectionTab = 2;
        }

        updateFilteredOptions();
    }

    private void updateFilteredOptions() {
        WishModelCatalog.populateFilteredOptions(searchQuery, heldStack, filteredOptions);
        currentPage = 0;
    }

    private int getAccentColor() {
        String accent = ModConfig.INSTANCE.menuAccentColor;
        if (accent != null && accent.startsWith("#")) {
            int rgb = ColorUtils.parseHexRgb(accent, -1);
            if (rgb >= 0) {
                return 0xFF000000 | rgb;
            }
        }
        return 0xFF9D00FF;
    }

    @Override
    public boolean isInGameUi() {
        return this.minecraft != null && this.minecraft.level != null;
    }

    @Override
    public void extractTransparentBackground(GuiGraphicsExtractor g) {
        g.blurBeforeThisStratum();
        g.fillGradient(0, 0, this.width, this.height, 0x10080A10, 0x1C080A10);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
        CustomModelManager.bypassReplacement = true;
        try {
            renderScreenContent(g, mx, my);
        } finally {
            CustomModelManager.bypassReplacement = false;
        }
    }

    private int getWinW() {
        return Math.max(420, Math.min(this.width - 28, Math.min(620, (int) (this.width * 0.78f))));
    }

    private int getWinH() {
        return Math.max(260, Math.min(this.height - 28, Math.min(390, (int) (this.height * 0.80f))));
    }

    private boolean isItemGlowActive() {
        Boolean customGlow = CustomModelManager.getGlowOverride(targetKey);
        if (customGlow != null) {
            return customGlow;
        }
        return heldStack.isEnchanted()
                || (heldStack.has(DataComponents.ENCHANTMENT_GLINT_OVERRIDE)
                        && Boolean.TRUE.equals(heldStack.get(DataComponents.ENCHANTMENT_GLINT_OVERRIDE)));
    }

    private Component resolveCachedCustomName(String customNameRaw) {
        if (customNameRaw == null || customNameRaw.isEmpty()) {
            cachedPreviewCustomRaw = null;
            cachedPreviewCustomComp = null;
            cachedPreviewCustomWidth = 0;
            return null;
        }
        if (!customNameRaw.equals(cachedPreviewCustomRaw)) {
            cachedPreviewCustomRaw = customNameRaw;
            cachedPreviewCustomComp = CustomModelManager.getCompiledNameComponent(customNameRaw);
            cachedPreviewCustomWidth = cachedPreviewCustomComp != null ? font.width(cachedPreviewCustomComp) : 0;
        }
        return cachedPreviewCustomComp;
    }

    private void renderScreenContent(GuiGraphicsExtractor g, int mx, int my) {
        hoveredTooltipTitle = null;
        hoveredTooltipDesc = null;

        int colAccent = getAccentColor();
        int colAccentDim = (colAccent & 0x00FFFFFF) | 0x44000000;

        int winW = getWinW();
        int winH = getWinH();
        int winX = (this.width - winW) / 2;
        int winY = (this.height - winH) / 2;

        RenderUtils.drawLiquidGlassPanel(g, winX, winY, winW, winH, 12, colAccent);

        g.text(font, "§lITEM MODEL CUSTOMIZER", winX + 16, winY + 13, colAccent);

        int closeBtnSize = 18;
        int closeX = winX + winW - closeBtnSize - 12;
        int closeY = winY + 10;

        int tabBtnH = 16;
        int tabBtnY = winY + 11;
        int tabGap = 4;
        int tabModelsW = 44;
        int tabNameW = 36;
        String skinTabLabel = isPetTarget ? "Pet Skins" : "Skins";
        int tabSkinsW = isPetTarget ? 54 : 36;
        int tabRunesW = 38;
        int tabDyesW = 34;
        int cursorRight = closeX - 8;
        if (isArmorTarget) {
            cursorRight -= tabDyesW;
            renderTopTabButton(g, cursorRight, tabBtnY, tabDyesW, tabBtnH, "Dyes", activeSectionTab == 4, mx, my, colAccent, colAccentDim);
            cursorRight -= tabGap;
        }
        if (runeTab != null) {
            cursorRight -= tabRunesW;
            renderTopTabButton(g, cursorRight, tabBtnY, tabRunesW, tabBtnH, "Runes", activeSectionTab == 3, mx, my, colAccent, colAccentDim);
            cursorRight -= tabGap;
        }
        if (skinTab != null) {
            cursorRight -= tabSkinsW;
            renderTopTabButton(g, cursorRight, tabBtnY, tabSkinsW, tabBtnH, skinTabLabel, activeSectionTab == 2, mx, my, colAccent, colAccentDim);
            cursorRight -= tabGap;
        }
        cursorRight -= tabNameW;
        renderTopTabButton(g, cursorRight, tabBtnY, tabNameW, tabBtnH, "Name", activeSectionTab == 1, mx, my, colAccent, colAccentDim);
        cursorRight -= (tabGap + tabModelsW);
        renderTopTabButton(g, cursorRight, tabBtnY, tabModelsW, tabBtnH, "Models", activeSectionTab == 0, mx, my, colAccent, colAccentDim);

        boolean closeHover = mx >= closeX && mx <= closeX + closeBtnSize && my >= closeY && my <= closeY + closeBtnSize;
        RenderUtils.fillRoundedRect(g, closeX, closeY, closeBtnSize, closeBtnSize, 5, closeHover ? 0xAAEE3344 : 0x28FFFFFF);
        RenderUtils.drawGradientOutline(g, closeX, closeY, closeBtnSize, closeBtnSize, 5, closeHover ? 0xFFFF5566 : 0x44FFFFFF, closeHover ? 0x88CC2233 : 0x18FFFFFF);
        g.text(font, "✕", closeX + (closeBtnSize - font.width("✕")) / 2 + 1, closeY + 4, 0xFFFFFFFF);

        int bannerY = winY + 32;
        int bannerH = 38;
        int bannerW = winW - 28;
        int bannerX = winX + 14;

        RenderUtils.fillRoundedRect(g, bannerX, bannerY, bannerW, bannerH, 7, 0x44181A24);
        RenderUtils.drawGradientOutline(g, bannerX, bannerY, bannerW, bannerH, 7, 0x32FFFFFF, 0x14FFFFFF);

        g.pose().pushMatrix();
        g.pose().translate(bannerX + 6, bannerY + 3);
        g.pose().scale(2.0f, 2.0f);
        g.fakeItem(heldStack, 0, 0);
        g.pose().popMatrix();

        String assignedModelId = CustomModelManager.getOverride(targetKey);
        boolean hasOverride = (assignedModelId != null && !assignedModelId.isEmpty() && !"default".equalsIgnoreCase(assignedModelId));
        Component customNameComp = resolveCachedCustomName(CustomModelManager.getNameOverride(targetKey));
        String assignedSkinId = CustomModelManager.getSkinOverride(targetKey);
        boolean hasSkin = assignedSkinId != null && !assignedSkinId.isEmpty();
        String assignedRuneId = CustomModelManager.getRuneOverride(targetKey);
        boolean hasRune = assignedRuneId != null && !assignedRuneId.isEmpty();
        String assignedDyeId = isArmorTarget ? CustomModelManager.getDyeOverride(targetKey) : null;
        boolean hasDye = assignedDyeId != null && !assignedDyeId.isEmpty();
        boolean hasAnyOverride = CustomModelManager.hasAnyOverride(targetKey);

        int resetBtnW = 54;
        int resetBtnH = 22;
        int resetBtnX = bannerX + bannerW - resetBtnW - 8;
        int resetBtnY = bannerY + (bannerH - resetBtnH) / 2;

        int infoTextX = bannerX + 44;
        int targetLabelEnd = resetBtnX - 6;
        g.enableScissor(infoTextX, bannerY + 3, targetLabelEnd, bannerY + 20);
        if (customNameComp != null) {
            int prefixW = font.width("Target: ");
            g.text(font, "Target: ", infoTextX, bannerY + 7, 0xFFFFFFFF);
            g.text(font, customNameComp, infoTextX + prefixW, bannerY + 7, 0xFFFFFFFF);
        } else {
            g.text(font, "Target: §f" + targetDisplayName, infoTextX, bannerY + 7, 0xFFFFFFFF);
        }
        g.disableScissor();

        String modelStatus;
        if (hasOverride) {
            String mName = assignedModelId;
            Identifier mid = Identifier.tryParse(assignedModelId.contains(":") ? assignedModelId : "minecraft:" + assignedModelId);
            if (mid != null) {
                Item mItem = BuiltInRegistries.ITEM.getValue(mid);
                if (mItem != null && mItem != Items.AIR) {
                    mName = CustomModelManager.getOriginalHoverName(new ItemStack(mItem)).getString();
                }
            }
            modelStatus = "Model: §a" + mName;
        } else {
            modelStatus = "Model: §7Original / None";
        }
        if (customNameComp != null) {
            modelStatus += "  §7|  Name: §dCustom";
        }
        if (hasSkin) {
            SkyblockSkinCatalog.ResolvedSkin resolved = SkyblockSkinCatalog.findResolved(assignedSkinId);
            String label = resolved != null ? resolved.tooltipLabel().replace(" Skin", "") : assignedSkinId;
            modelStatus += "  §7|  Skin: §e" + label;
        }
        if (hasRune) {
            SkyblockRuneCatalog.RuneEntry runeEntry = SkyblockRuneCatalog.findById(assignedRuneId);
            modelStatus += "  §7|  Rune: §5" + (runeEntry != null ? runeEntry.name().replace(" Rune III", "") : assignedRuneId);
        }
        if (hasDye) {
            var dyeEntry = com.wish.client.features.ArmorDyeCatalog.findById(assignedDyeId);
            modelStatus += "  §7|  Dye: §b" + (dyeEntry != null ? dyeEntry.name().replace(" Dye", "") : assignedDyeId);
        }
        g.enableScissor(infoTextX, bannerY + 19, targetLabelEnd, bannerY + 35);
        g.text(font, modelStatus, infoTextX, bannerY + 21, 0xFFDDDDDD);
        g.disableScissor();

        boolean resetHov = mx >= resetBtnX && mx < resetBtnX + resetBtnW && my >= resetBtnY && my < resetBtnY + resetBtnH;
        RenderUtils.fillRoundedRect(g, resetBtnX, resetBtnY, resetBtnW, resetBtnH, 6, resetHov ? 0x55EE3344 : 0x38181A24);
        RenderUtils.drawGradientOutline(g, resetBtnX, resetBtnY, resetBtnW, resetBtnH, 6, hasAnyOverride ? (resetHov ? 0xFFFF5555 : 0x66FF5555) : 0x2CFFFFFF, 0x14FFFFFF);
        g.text(font, "Reset", resetBtnX + (resetBtnW - font.width("Reset")) / 2, resetBtnY + 6, hasAnyOverride ? 0xFFFF8888 : 0xFF777777);
        if (resetHov && hasAnyOverride) {
            hoveredTooltipTitle = "Reset Item Overrides";
            hoveredTooltipDesc = "Resets custom model, glow & custom name for this item.";
        }

        int ctrlY = bannerY + bannerH + 8;
        int gridW = bannerW - PREVIEW_W - 8;
        int gridX = bannerX;
        int prevX = gridX + gridW + 8;
        boolean isGlowActive = isItemGlowActive();

        int previewPanelY;
        int previewPanelH;

        if (activeSectionTab == 0) {
            int searchH = 20;
            int glowBtnW = 54;
            int glowBtnH = 20;
            int searchX = bannerX;
            int searchW = bannerW - glowBtnW - 6;
            int glowBtnX = searchX + searchW + 6;
            int glowBtnY = ctrlY;

            RenderUtils.fillRoundedRect(g, searchX, ctrlY, searchW, searchH, 6, searchFocused ? 0x64222532 : 0x44181A24);
            RenderUtils.drawGradientOutline(g, searchX, ctrlY, searchW, searchH, 6, searchFocused ? colAccent : 0x32FFFFFF, 0x14FFFFFF);
            String searchPrompt = searchQuery.isEmpty() && !searchFocused
                    ? "§7Search items or pack models..."
                    : searchQuery + (searchFocused && (System.currentTimeMillis() % 1000 < 500) ? "§f|" : "");
            g.text(font, searchPrompt, searchX + 8, ctrlY + 6, 0xFFFFFFFF);

            boolean glowHov = mx >= glowBtnX && mx < glowBtnX + glowBtnW && my >= glowBtnY && my < glowBtnY + glowBtnH;
            int glowBg = isGlowActive ? (glowHov ? 0x66FF55FF : 0x44C844E8) : (glowHov ? 0x64222532 : 0x44181A24);
            int glowBorder = isGlowActive ? 0xCCFF77FF : (glowHov ? 0x4CFFFFFF : 0x30FFFFFF);
            RenderUtils.fillRoundedRect(g, glowBtnX, glowBtnY, glowBtnW, glowBtnH, 6, glowBg);
            RenderUtils.drawGradientOutline(g, glowBtnX, glowBtnY, glowBtnW, glowBtnH, 6, glowBorder, 0x14FFFFFF);
            String glowLabel = isGlowActive ? "Glow: §dON" : "Glow: §7OFF";
            g.text(font, glowLabel, glowBtnX + (glowBtnW - font.width(glowLabel)) / 2, glowBtnY + 6, 0xFFFFFFFF);

            if (glowHov) {
                hoveredTooltipTitle = "Enchantment Glow (Glint)";
                hoveredTooltipDesc = isGlowActive
                        ? "§aGlow is currently ENABLED\n§7Click to remove enchantment glint shimmer."
                        : "§7Glow is currently DISABLED\n§7Click to add purple enchantment shimmer.";
            }

            int contentY = ctrlY + searchH + 6;
            int contentH = winY + winH - contentY - 8;
            previewPanelY = contentY;
            previewPanelH = contentH;

            RenderUtils.fillRoundedRect(g, gridX, contentY, gridW, contentH, 7, 0x44181A24);
            RenderUtils.drawGradientOutline(g, gridX, contentY, gridW, contentH, 7, 0x32FFFFFF, 0x14FFFFFF);

            int totalPages = getTotalPages();
            if (currentPage >= totalPages) currentPage = totalPages - 1;
            if (currentPage < 0) currentPage = 0;

            int tileSize = 30;
            int tileGap = 4;
            int gridInnerX = gridX + (gridW - (COLS * tileSize + (COLS - 1) * tileGap)) / 2;
            int gridInnerY = contentY + 6 + (contentH - 36 - (ROWS * tileSize + (ROWS - 1) * tileGap)) / 2;

            int startIndex = currentPage * ITEMS_PER_PAGE;
            int endIndex = Math.min(filteredOptions.size(), startIndex + ITEMS_PER_PAGE);

            for (int i = startIndex; i < endIndex; i++) {
                int localIdx = i - startIndex;
                int col = localIdx % COLS;
                int row = localIdx / COLS;
                int tx = gridInnerX + col * (tileSize + tileGap);
                int ty = gridInnerY + row * (tileSize + tileGap);

                WishModelCatalog.ModelOption opt = filteredOptions.get(i);
                boolean isCurrentModel = opt.id.equalsIgnoreCase(assignedModelId);
                boolean tileHov = mx >= tx && mx < tx + tileSize && my >= ty && my < ty + tileSize;

                if (isCurrentModel) {
                    RenderUtils.fillRoundedRect(g, tx, ty, tileSize, tileSize, 5, 0x44FFFFFF);
                    RenderUtils.drawGradientOutline(g, tx, ty, tileSize, tileSize, 5, colAccent, 0x33FFFFFF);
                } else if (tileHov) {
                    RenderUtils.fillRoundedRect(g, tx, ty, tileSize, tileSize, 5, 0x26FFFFFF);
                    RenderUtils.drawGradientOutline(g, tx, ty, tileSize, tileSize, 5, 0x55FFFFFF, 0x1AFFFFFF);
                }

                g.fakeItem(opt.stack, tx + 7, ty + 7);

                if (tileHov) {
                    hoveredTooltipTitle = opt.name;
                    String desc = "§bID: §f" + opt.id;
                    if (opt.isTexturePack) {
                        desc = "§d✦ Texture Pack Model\n" + desc;
                    }
                    hoveredTooltipDesc = desc + "\n§aClick to apply as model!";
                }
            }

            int sep2Y = contentY + contentH - 24;
            g.fill(gridX, sep2Y, gridX + gridW, sep2Y + 1, 0x22FFFFFF);

            int pageBarY = sep2Y + 4;
            int centerX = gridX + gridW / 2;
            boolean canPrev = currentPage > 0;
            boolean canNext = currentPage < totalPages - 1;

            renderPageNavButton(g, getPageJumpPrevX(centerX), pageBarY, PAGE_JUMP_BTN_W, PAGE_BTN_H,
                    "\u25C0\u25C0", canPrev, mx, my, colAccentDim, "-5 Pages", "Jump 5 pages backward (or Shift+Scroll)");
            renderPageNavButton(g, getPagePrevX(centerX), pageBarY, PAGE_BTN_W, PAGE_BTN_H,
                    "\u25C0", canPrev, mx, my, colAccentDim, null, null);

            String pageText = (currentPage + 1) + " / " + totalPages;
            g.text(font, pageText, gridX + (gridW - font.width(pageText)) / 2, pageBarY + 3, 0xFFAAAAAA);

            renderPageNavButton(g, getPageNextX(centerX), pageBarY, PAGE_BTN_W, PAGE_BTN_H,
                    "\u25B6", canNext, mx, my, colAccentDim, null, null);
            renderPageNavButton(g, getPageJumpNextX(centerX), pageBarY, PAGE_JUMP_BTN_W, PAGE_BTN_H,
                    "\u25B6\u25B6", canNext, mx, my, colAccentDim, "+5 Pages", "Jump 5 pages forward (or Shift+Scroll)");
        } else if (activeSectionTab == 1) {
            previewPanelY = ctrlY;
            previewPanelH = winY + winH - ctrlY - 8;
            nameTab.render(g, font, gridX, ctrlY, gridW, previewPanelH, mx, my, colAccent, colAccentDim);
        } else if (activeSectionTab == 2 && skinTab != null) {
            previewPanelY = ctrlY;
            previewPanelH = winY + winH - ctrlY - 8;
            skinTab.render(g, font, gridX, ctrlY, gridW, previewPanelH, mx, my, colAccent, colAccentDim);
        } else if (activeSectionTab == 3 && runeTab != null) {
            previewPanelY = ctrlY;
            previewPanelH = winY + winH - ctrlY - 8;
            runeTab.render(g, font, gridX, ctrlY, gridW, previewPanelH, mx, my, colAccent, colAccentDim);
        } else if (activeSectionTab == 4 && dyeTab != null) {
            previewPanelY = ctrlY;
            previewPanelH = winY + winH - ctrlY - 8;
            dyeTab.render(g, font, gridX, ctrlY, gridW, previewPanelH, mx, my, colAccent, colAccentDim);
        } else {
            previewPanelY = ctrlY;
            previewPanelH = winY + winH - ctrlY - 8;
        }

        renderPreviewPanel(g, prevX, previewPanelY, PREVIEW_W, previewPanelH,
                assignedModelId, hasOverride, isGlowActive, assignedSkinId, assignedRuneId, assignedDyeId, customNameComp, mx, my, colAccent);

        if (activeSectionTab == 1) {
            if (hoveredTooltipTitle == null && nameTab.getHoveredTitle() != null) {
                hoveredTooltipTitle = nameTab.getHoveredTitle();
                hoveredTooltipDesc = nameTab.getHoveredDesc();
            }
        } else if (activeSectionTab == 2 && skinTab != null) {
            if (hoveredTooltipTitle == null && skinTab.getHoveredTitle() != null) {
                hoveredTooltipTitle = skinTab.getHoveredTitle();
                hoveredTooltipDesc = skinTab.getHoveredDesc();
            }
        } else if (activeSectionTab == 3 && runeTab != null) {
            if (hoveredTooltipTitle == null && runeTab.getHoveredTitle() != null) {
                hoveredTooltipTitle = runeTab.getHoveredTitle();
                hoveredTooltipDesc = runeTab.getHoveredDesc();
            }
        } else if (activeSectionTab == 4 && dyeTab != null) {
            if (hoveredTooltipTitle == null && dyeTab.getHoveredTitle() != null) {
                hoveredTooltipTitle = dyeTab.getHoveredTitle();
                hoveredTooltipDesc = dyeTab.getHoveredDesc();
            }
        }

        if (hoveredTooltipTitle != null) {
            List<Component> tooltipLines = new ArrayList<>();
            tooltipLines.add(Component.literal("§6" + hoveredTooltipTitle));
            if (hoveredTooltipDesc != null) {
                for (String line : LINE_SPLIT_PATTERN.split(hoveredTooltipDesc)) {
                    tooltipLines.add(Component.literal("§7" + line));
                }
            }
            int tw = 0;
            for (Component c : tooltipLines) tw = Math.max(tw, font.width(c.getString()));
            tw += 12;
            int th = tooltipLines.size() * 11 + 8;
            int tpx = Math.min(this.width - tw - 4, mx + 10);
            int tpy = Math.min(this.height - th - 4, my + 10);

            RenderUtils.fillRoundedRect(g, tpx, tpy, tw, th, 6, 0xCC12141E);
            RenderUtils.drawGradientOutline(g, tpx, tpy, tw, th, 6, 0x46FFFFFF, 0x18FFFFFF);
            for (int i = 0; i < tooltipLines.size(); i++) {
                g.text(font, tooltipLines.get(i).getString(), tpx + 6, tpy + 5 + i * 11, 0xFFFFFFFF);
            }
        }
    }

    private void renderTopTabButton(
            GuiGraphicsExtractor g, int x, int y, int w, int h, String label,
            boolean active, int mx, int my, int colAccent, int colAccentDim) {
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        RenderUtils.fillRoundedRect(g, x, y, w, h, 5, active ? 0x64222532 : (hov ? 0x44181A24 : 0x2814161F));
        RenderUtils.drawGradientOutline(g, x, y, w, h, 5, active ? colAccent : (hov ? 0x4CFFFFFF : 0x28FFFFFF), 0x14FFFFFF);
        g.text(font, label, x + (w - font.width(label)) / 2, y + 4, active ? 0xFFFFFFFF : 0xFFBBBBCC);
    }

    private void renderPageNavButton(
            GuiGraphicsExtractor g, int x, int y, int w, int h, String label,
            boolean enabled, int mx, int my, int colAccentDim, String tipTitle, String tipDesc) {
        boolean hov = isInRect(mx, my, x, y, w, h);
        int bg = (enabled && hov) ? 0x64222532 : (enabled ? 0x38181A24 : 0x1814161F);
        RenderUtils.fillRoundedRect(g, x, y, w, h, 4, bg);
        if (enabled) {
            RenderUtils.drawGradientOutline(g, x, y, w, h, 4, hov ? 0x4CFFFFFF : 0x28FFFFFF, 0x10FFFFFF);
        }
        g.text(font, label, x + (w - font.width(label)) / 2, y + 3, enabled ? 0xFFFFFFFF : 0xFF555555);
        if (hov && tipTitle != null) {
            hoveredTooltipTitle = tipTitle;
            hoveredTooltipDesc = tipDesc;
        }
    }

    private int getTotalPages() { return Math.max(1, (filteredOptions.size() + ITEMS_PER_PAGE - 1) / ITEMS_PER_PAGE); }
    private void stepPage(int delta) { currentPage = Math.max(0, Math.min(getTotalPages() - 1, currentPage + delta)); }
    private static int getPagePrevX(int centerX) { return centerX - PAGE_CENTER_HALF_GAP - PAGE_BTN_W; }
    private static int getPageJumpPrevX(int centerX) { return getPagePrevX(centerX) - PAGE_BTN_GAP - PAGE_JUMP_BTN_W; }
    private static int getPageNextX(int centerX) { return centerX + PAGE_CENTER_HALF_GAP; }
    private static int getPageJumpNextX(int centerX) { return getPageNextX(centerX) + PAGE_BTN_W + PAGE_BTN_GAP; }
    private static boolean isInRect(double mx, double my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }

    private void renderPreviewPanel(
            GuiGraphicsExtractor g, int prevX, int contentY, int previewW, int contentH,
            String assignedModelId, boolean hasOverride, boolean isGlowActive,
            String assignedSkinId, String assignedRuneId, String assignedDyeId,
            Component customNameComp, int mx, int my, int colAccent) {
        RenderUtils.fillRoundedRect(g, prevX, contentY, previewW, contentH, 7, 0x44181A24);
        RenderUtils.drawGradientOutline(g, prevX, contentY, previewW, contentH, 7, 0x38FFFFFF, 0x14FFFFFF);

        g.text(font, "MODEL PREVIEW", prevX + (previewW - font.width("MODEL PREVIEW")) / 2, contentY + 8, colAccent);

        long nowMs = System.currentTimeMillis();
        boolean hasSkin = assignedSkinId != null && !assignedSkinId.isEmpty();
        int currentSkinFrameIdx = hasSkin ? SkyblockSkinCatalog.resolveFrameIndex(assignedSkinId, nowMs) : -1;
        boolean hasRune = assignedRuneId != null && !assignedRuneId.isEmpty();
        boolean hasDye = isArmorTarget && assignedDyeId != null && !assignedDyeId.isEmpty();
        int currentDyeRgb = hasDye ? com.wish.client.features.ArmorDyeCatalog.resolveCurrentRgb(assignedDyeId, nowMs) : -1;

        boolean previewDirty = cachedPreviewDisplayStack == null
                || cachedPreviewHasOverride != hasOverride
                || cachedPreviewGlow == null
                || cachedPreviewGlow.booleanValue() != isGlowActive
                || !Objects.equals(cachedPreviewSkinId, assignedSkinId)
                || cachedPreviewSkinFrameIdx != currentSkinFrameIdx
                || !Objects.equals(cachedPreviewDyeId, assignedDyeId)
                || cachedPreviewDyeRgb != currentDyeRgb
                || (hasOverride && !assignedModelId.equals(cachedPreviewModelId));
        if (previewDirty) {
            cachedPreviewHasOverride = hasOverride;
            cachedPreviewGlow = isGlowActive;
            cachedPreviewSkinId = assignedSkinId;
            cachedPreviewSkinFrameIdx = currentSkinFrameIdx;
            cachedPreviewDyeId = assignedDyeId;
            cachedPreviewDyeRgb = currentDyeRgb;
            ItemStack baseStack;
            if (hasSkin) {
                ItemStack skinHead = SkyblockSkinCatalog.createHeadStack(assignedSkinId, 1, nowMs);
                baseStack = skinHead != null ? skinHead : heldStack.copy();
                cachedPreviewModelId = hasOverride ? assignedModelId : null;
            } else if (hasOverride) {
                cachedPreviewModelId = assignedModelId;
                cachedPreviewStack = CustomModelManager.createItemStackForModel(assignedModelId, heldStack);
                baseStack = (cachedPreviewStack != null) ? cachedPreviewStack.copy() : heldStack.copy();
            } else {
                cachedPreviewModelId = null;
                cachedPreviewStack = null;
                baseStack = heldStack.copy();
            }
            if (!hasSkin && hasDye && currentDyeRgb >= 0) {
                if (!hasOverride) {
                    baseStack = CustomModelManager.createDyedArmorCopy(heldStack, assignedDyeId, System.currentTimeMillis());
                } else if (CustomModelManager.isLeatherArmorItem(baseStack.getItem())) {
                    baseStack.set(DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(currentDyeRgb));
                }
            }
            baseStack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, isGlowActive);
            cachedPreviewDisplayStack = baseStack;
            String rawName = CustomModelManager.getOriginalHoverName(baseStack).getString();
            cachedPreviewName = font.width(rawName) > previewW - 14
                    ? font.plainSubstrByWidth(rawName, previewW - 20) + ".."
                    : rawName;
            cachedPreviewNameWidth = font.width(cachedPreviewName);
        }

        int centerPrevX = prevX + previewW / 2;
        int centerPrevY = contentY + 68;
        float bounce = (float) Math.sin((System.currentTimeMillis() % 2400L) / 2400.0f * Math.PI * 2) * 2.5f;

        g.pose().pushMatrix();
        g.pose().translate(centerPrevX, centerPrevY + bounce);
        g.pose().scale(3.2f, 3.2f);
        g.fakeItem(cachedPreviewDisplayStack, -8, -8);
        g.pose().popMatrix();

        int nameY = contentY + 110;
        if (customNameComp != null) {
            g.enableScissor(prevX + 5, nameY - 2, prevX + previewW - 5, nameY + 12);
            int nameDrawX = cachedPreviewCustomWidth <= previewW - 12
                    ? prevX + (previewW - cachedPreviewCustomWidth) / 2
                    : prevX + 6;
            g.text(font, customNameComp, nameDrawX, nameY, 0xFFFFFFFF);
            g.disableScissor();
        } else {
            g.text(font, cachedPreviewName, prevX + (previewW - cachedPreviewNameWidth) / 2, nameY, 0xFFFFFFFF);
        }

        String statusTxt = hasOverride ? "§a✓ Custom Model Active" : "§7Original Texture";
        g.text(font, statusTxt, prevX + (previewW - font.width(statusTxt)) / 2, contentY + 125, 0xFFFFFFFF);
        int badgeY = contentY + 137;
        if (customNameComp != null) {
            String nameBadge = "§d✦ Custom Name Active";
            g.text(font, nameBadge, prevX + (previewW - font.width(nameBadge)) / 2, badgeY, 0xFFFFFFFF);
            badgeY += 12;
        }
        if (hasSkin) {
            String skinBadge = "§e✦ Custom Skin Active";
            g.text(font, skinBadge, prevX + (previewW - font.width(skinBadge)) / 2, badgeY, 0xFFFFFFFF);
            badgeY += 12;
        }
        if (hasRune) {
            String runeBadge = "§5◆ Custom Rune Active";
            g.text(font, runeBadge, prevX + (previewW - font.width(runeBadge)) / 2, badgeY, 0xFFFFFFFF);
            badgeY += 12;
        }
        if (hasDye) {
            String dyeBadge = "§b✦ Custom Dye Active";
            g.text(font, dyeBadge, prevX + (previewW - font.width(dyeBadge)) / 2, badgeY, 0xFFFFFFFF);
        }

        int togW = previewW - 16;
        int togH = 20;
        int togX = prevX + 8;
        int togY = contentY + contentH - 26;
        boolean togHov = mx >= togX && mx < togX + togW && my >= togY && my < togY + togH;
        boolean isModEnabled = ModConfig.INSTANCE.enableCustomItemModels;

        RenderUtils.fillRoundedRect(g, togX, togY, togW, togH, 6, togHov ? 0x64222532 : 0x44181A24);
        RenderUtils.drawGradientOutline(g, togX, togY, togW, togH, 6, togHov ? 0x4CFFFFFF : 0x30FFFFFF, 0x14FFFFFF);
        g.text(font, "Models", togX + 8, togY + 6, isModEnabled ? 0xFFFFFFFF : 0xFFD0D4E0);
        RenderUtils.drawCompactPillSwitch(g, togX + togW - 26, togY + 5, 18, 10, isModEnabled, togHov, colAccent);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean focused) {
        try {
            return handleMouseClicked(event, focused);
        } finally {
            syncTextInputState(true);
        }
    }

    private boolean handleMouseClicked(MouseButtonEvent event, boolean focused) {
        if (event == null || event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, focused);
        double mx = event.x();
        double my = event.y();

        int winW = getWinW();
        int winH = getWinH();
        int winX = (this.width - winW) / 2;
        int winY = (this.height - winH) / 2;

        int closeBtnSize = 18;
        int closeX = winX + winW - closeBtnSize - 12;
        int closeY = winY + 10;
        if (mx >= closeX && mx <= closeX + closeBtnSize && my >= closeY && my <= closeY + closeBtnSize) {
            this.onClose();
            return true;
        }

        int bannerY = winY + 32;
        int bannerH = 38;
        int bannerW = winW - 28;
        int bannerX = winX + 14;
        int ctrlY = bannerY + bannerH + 8;
        int gridW = bannerW - PREVIEW_W - 8;
        int gridX = bannerX;

        int previewPanelHForTab = winY + winH - ctrlY - 8;
        if (activeSectionTab == 1 && nameTab.mouseClicked(gridX, ctrlY, gridW, mx, my)) {
            searchFocused = false;
            return true;
        }
        if (activeSectionTab == 2 && skinTab != null && skinTab.mouseClicked(gridX, ctrlY, gridW, previewPanelHForTab, mx, my)) {
            searchFocused = false;
            return true;
        }
        if (activeSectionTab == 3 && runeTab != null && runeTab.mouseClicked(gridX, ctrlY, gridW, previewPanelHForTab, mx, my)) {
            searchFocused = false;
            return true;
        }
        if (activeSectionTab == 4 && dyeTab != null && dyeTab.mouseClicked(gridX, ctrlY, gridW, previewPanelHForTab, mx, my)) {
            searchFocused = false;
            return true;
        }

        int tabBtnH = 16;
        int tabBtnY = winY + 11;
        int tabGap = 4;
        int tabModelsW = 44;
        int tabNameW = 36;
        int tabSkinsW = isPetTarget ? 54 : 36;
        int tabRunesW = 38;
        int tabDyesW = 34;
        int cursorRight = closeX - 8;
        int tabDyesX = -1;
        if (isArmorTarget) {
            cursorRight -= tabDyesW;
            tabDyesX = cursorRight;
            cursorRight -= tabGap;
        }
        int tabRunesX = -1;
        if (runeTab != null) {
            cursorRight -= tabRunesW;
            tabRunesX = cursorRight;
            cursorRight -= tabGap;
        }
        int tabSkinsX = -1;
        if (skinTab != null) {
            cursorRight -= tabSkinsW;
            tabSkinsX = cursorRight;
            cursorRight -= tabGap;
        }
        cursorRight -= tabNameW;
        int tabNameX = cursorRight;
        cursorRight -= (tabGap + tabModelsW);
        int tabModelsX = cursorRight;

        if (mx >= tabModelsX && mx < tabModelsX + tabModelsW && my >= tabBtnY && my < tabBtnY + tabBtnH) {
            activeSectionTab = 0;
            nameTab.blurInput();
            if (skinTab != null) skinTab.blurSearch();
            if (runeTab != null) runeTab.blurSearch();
            if (dyeTab != null) dyeTab.blurSearch();
            return true;
        }
        if (mx >= tabNameX && mx < tabNameX + tabNameW && my >= tabBtnY && my < tabBtnY + tabBtnH) {
            activeSectionTab = 1;
            searchFocused = false;
            if (skinTab != null) skinTab.blurSearch();
            if (runeTab != null) runeTab.blurSearch();
            if (dyeTab != null) dyeTab.blurSearch();
            nameTab.syncFromConfig();
            nameTab.focusInput();
            return true;
        }
        if (skinTab != null && mx >= tabSkinsX && mx < tabSkinsX + tabSkinsW && my >= tabBtnY && my < tabBtnY + tabBtnH) {
            activeSectionTab = 2;
            searchFocused = false;
            nameTab.blurInput();
            if (runeTab != null) runeTab.blurSearch();
            if (dyeTab != null) dyeTab.blurSearch();
            return true;
        }
        if (runeTab != null && mx >= tabRunesX && mx < tabRunesX + tabRunesW && my >= tabBtnY && my < tabBtnY + tabBtnH) {
            activeSectionTab = 3;
            searchFocused = false;
            nameTab.blurInput();
            if (skinTab != null) skinTab.blurSearch();
            if (dyeTab != null) dyeTab.blurSearch();
            return true;
        }
        if (isArmorTarget && mx >= tabDyesX && mx < tabDyesX + tabDyesW && my >= tabBtnY && my < tabBtnY + tabBtnH) {
            activeSectionTab = 4;
            searchFocused = false;
            nameTab.blurInput();
            if (skinTab != null) skinTab.blurSearch();
            if (runeTab != null) runeTab.blurSearch();
            return true;
        }

        int resetBtnW = 54;
        int resetBtnH = 22;
        int resetBtnX = bannerX + bannerW - resetBtnW - 8;
        int resetBtnY = bannerY + (bannerH - resetBtnH) / 2;
        if (mx >= resetBtnX && mx < resetBtnX + resetBtnW && my >= resetBtnY && my < resetBtnY + resetBtnH) {
            CustomModelManager.removeOverride(targetKey);
            nameTab.syncFromConfig();
            return true;
        }

        int searchH = 20;
        int previewPanelY = activeSectionTab == 0 ? (ctrlY + searchH + 6) : ctrlY;
        int previewPanelH = winY + winH - previewPanelY - 8;
        int prevX = gridX + gridW + 8;
        int togW = PREVIEW_W - 16;
        int togH = 20;
        int togX = prevX + 8;
        int togY = previewPanelY + previewPanelH - 26;
        if (mx >= togX && mx < togX + togW && my >= togY && my < togY + togH) {
            ModConfig.INSTANCE.enableCustomItemModels = !ModConfig.INSTANCE.enableCustomItemModels;
            ModConfig.INSTANCE.save();
            return true;
        }

        if (activeSectionTab >= 1) {
            searchFocused = false;
            return super.mouseClicked(event, focused);
        }

        int glowBtnW = 54;
        int glowBtnH = 20;
        int searchX = bannerX;
        int searchW = bannerW - glowBtnW - 6;
        int glowBtnX = searchX + searchW + 6;
        int glowBtnY = ctrlY;

        if (mx >= searchX && mx < searchX + searchW && my >= ctrlY && my < ctrlY + searchH) {
            searchFocused = true;
            return true;
        }

        if (mx >= glowBtnX && mx < glowBtnX + glowBtnW && my >= glowBtnY && my < glowBtnY + glowBtnH) {
            CustomModelManager.setGlowOverride(targetKey, !isItemGlowActive());
            return true;
        }

        int contentY = ctrlY + searchH + 6;
        int contentH = winY + winH - contentY - 8;

        int sep2Y = contentY + contentH - 24;
        int pageBarY = sep2Y + 4;
        int centerX = gridX + gridW / 2;
        int stepClick = event.hasShiftDown() ? PAGE_JUMP_STEP : 1;

        if (isInRect(mx, my, getPageJumpPrevX(centerX), pageBarY, PAGE_JUMP_BTN_W, PAGE_BTN_H)) {
            stepPage(-PAGE_JUMP_STEP);
            return true;
        }
        if (isInRect(mx, my, getPagePrevX(centerX), pageBarY, PAGE_BTN_W, PAGE_BTN_H)) {
            stepPage(-stepClick);
            return true;
        }
        if (isInRect(mx, my, getPageNextX(centerX), pageBarY, PAGE_BTN_W, PAGE_BTN_H)) {
            stepPage(stepClick);
            return true;
        }
        if (isInRect(mx, my, getPageJumpNextX(centerX), pageBarY, PAGE_JUMP_BTN_W, PAGE_BTN_H)) {
            stepPage(PAGE_JUMP_STEP);
            return true;
        }

        int tileSize = 30;
        int tileGap = 4;
        int gridInnerX = gridX + (gridW - (COLS * tileSize + (COLS - 1) * tileGap)) / 2;
        int gridInnerY = contentY + 6 + (contentH - 36 - (ROWS * tileSize + (ROWS - 1) * tileGap)) / 2;

        int startIndex = currentPage * ITEMS_PER_PAGE;
        int endIndex = Math.min(filteredOptions.size(), startIndex + ITEMS_PER_PAGE);

        for (int i = startIndex; i < endIndex; i++) {
            int localIdx = i - startIndex;
            int col = localIdx % COLS;
            int row = localIdx / COLS;
            int tx = gridInnerX + col * (tileSize + tileGap);
            int ty = gridInnerY + row * (tileSize + tileGap);

            if (mx >= tx && mx < tx + tileSize && my >= ty && my < ty + tileSize) {
                WishModelCatalog.ModelOption opt = filteredOptions.get(i);
                if (opt.id.equals("wish:custom_pack_input")) {
                    searchFocused = true;
                    searchQuery = "";
                    updateFilteredOptions();
                    return true;
                }
                CustomModelManager.setOverride(targetKey, opt.id);
                return true;
            }
        }

        searchFocused = false;
        return super.mouseClicked(event, focused);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (activeSectionTab == 0) {
            int step = (this.minecraft != null && this.minecraft.hasShiftDown()) ? PAGE_JUMP_STEP : 1;
            if (scrollY < 0) {
                stepPage(step);
            } else if (scrollY > 0) {
                stepPage(-step);
            }
            return true;
        }
        if (activeSectionTab == 2 && skinTab != null) {
            if (scrollY < 0) {
                skinTab.stepPage(1);
            } else if (scrollY > 0) {
                skinTab.stepPage(-1);
            }
            return true;
        }
        if (activeSectionTab == 3 && runeTab != null) {
            if (scrollY < 0) {
                runeTab.stepPage(1);
            } else if (scrollY > 0) {
                runeTab.stepPage(-1);
            }
            return true;
        }
        if (activeSectionTab == 4 && dyeTab != null) {
            if (scrollY < 0) {
                dyeTab.stepPage(1);
            } else if (scrollY > 0) {
                dyeTab.stepPage(-1);
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
        if (activeSectionTab == 1 && nameTab.charTyped(event)) {
            return true;
        }
        if (activeSectionTab == 2 && skinTab != null && skinTab.charTyped(event)) {
            return true;
        }
        if (activeSectionTab == 3 && runeTab != null && runeTab.charTyped(event)) {
            return true;
        }
        if (activeSectionTab == 4 && dyeTab != null && dyeTab.charTyped(event)) {
            return true;
        }
        char chr = (char) event.codepoint();
        if (activeSectionTab == 0 && searchFocused && chr >= 32 && chr <= 126) {
            searchQuery += chr;
            updateFilteredOptions();
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        try {
            return handleKeyPressed(event);
        } finally {
            syncTextInputState(false);
        }
    }

    private boolean handleKeyPressed(net.minecraft.client.input.KeyEvent event) {
        if (activeSectionTab == 1 && nameTab.keyPressed(event)) {
            return true;
        }
        if (activeSectionTab == 2 && skinTab != null && skinTab.keyPressed(event)) {
            return true;
        }
        if (activeSectionTab == 3 && runeTab != null && runeTab.keyPressed(event)) {
            return true;
        }
        if (activeSectionTab == 4 && dyeTab != null && dyeTab.keyPressed(event)) {
            return true;
        }
        if (activeSectionTab == 1 && nameTab.isCapturingKeyboard()) {
            return true;
        }
        if (activeSectionTab == 2 && skinTab != null && skinTab.isCapturingKeyboard()) {
            return true;
        }
        if (activeSectionTab == 3 && runeTab != null && runeTab.isCapturingKeyboard()) {
            return true;
        }
        if (activeSectionTab == 4 && dyeTab != null && dyeTab.isCapturingKeyboard()) {
            return true;
        }
        int key = event.key();

        if (activeSectionTab == 0 && event.isPaste()) {
            String clip = this.minecraft.keyboardHandler.getClipboard();
            if (clip != null && !clip.isEmpty()) {
                clip = NEWLINE_PATTERN.matcher(clip).replaceAll("");
                if (searchFocused) {
                    searchQuery += clip;
                    updateFilteredOptions();
                    return true;
                }
            }
        }

        if (key == InputConstants.KEY_BACKSPACE) {
            if (activeSectionTab == 0 && searchFocused && !searchQuery.isEmpty()) {
                searchQuery = searchQuery.substring(0, searchQuery.length() - 1);
                updateFilteredOptions();
                return true;
            }
        }

        if (key == InputConstants.KEY_ESCAPE) {
            if (activeSectionTab == 0 && searchFocused) {
                searchFocused = false;
                return true;
            }
            this.onClose();
            return true;
        }

        if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
            searchFocused = false;
            return true;
        }

        if (activeSectionTab == 0) {
            int step = event.hasShiftDown() ? PAGE_JUMP_STEP : 1;
            if (key == InputConstants.KEY_PAGEUP || (!searchFocused && key == InputConstants.KEY_LEFT)) {
                stepPage(key == InputConstants.KEY_PAGEUP ? -PAGE_JUMP_STEP : -step);
                return true;
            }
            if (key == InputConstants.KEY_PAGEDOWN || (!searchFocused && key == InputConstants.KEY_RIGHT)) {
                stepPage(key == InputConstants.KEY_PAGEDOWN ? PAGE_JUMP_STEP : step);
                return true;
            }
        }

        return super.keyPressed(event);
    }

    private boolean textInputActive = false;

    private boolean hasFocusedTextInput() {
        return (activeSectionTab == 0 && searchFocused)
                || (activeSectionTab == 1 && nameTab.isCapturingKeyboard())
                || (activeSectionTab == 2 && skinTab != null && skinTab.isCapturingKeyboard())
                || (activeSectionTab == 3 && runeTab != null && runeTab.isCapturingKeyboard())
                || (activeSectionTab == 4 && dyeTab != null && dyeTab.isCapturingKeyboard());
    }

    private void syncTextInputState(boolean forceRestart) {
        boolean wantActive = hasFocusedTextInput();
        if (this.minecraft == null) {
            return;
        }
        if (wantActive) {
            if (activeSectionTab == 1) {
                int[] b = nameTab.getInputBounds();
                if (b[2] > 0 && b[3] > 0) {
                    this.minecraft.textInputManager().setTextInputArea(b[0], b[1], b[0] + b[2], b[1] + b[3]);
                }
            } else if (activeSectionTab == 2 && skinTab != null) {
                int[] b = skinTab.getSearchBounds();
                if (b[2] > 0 && b[3] > 0) {
                    this.minecraft.textInputManager().setTextInputArea(b[0], b[1], b[0] + b[2], b[1] + b[3]);
                }
            } else if (activeSectionTab == 3 && runeTab != null) {
                int[] b = runeTab.getSearchBounds();
                if (b[2] > 0 && b[3] > 0) {
                    this.minecraft.textInputManager().setTextInputArea(b[0], b[1], b[0] + b[2], b[1] + b[3]);
                }
            } else if (activeSectionTab == 4 && dyeTab != null) {
                int[] b = dyeTab.getSearchBounds();
                if (b[2] > 0 && b[3] > 0) {
                    this.minecraft.textInputManager().setTextInputArea(b[0], b[1], b[0] + b[2], b[1] + b[3]);
                }
            }
            if (!textInputActive || forceRestart) {
                textInputActive = true;
                this.minecraft.onTextInputFocusChange(this, true);
            }
        } else if (textInputActive) {
            textInputActive = false;
            this.minecraft.onTextInputFocusChange(this, false);
        }
    }

    @Override
    public boolean isInputCaptured() {
        return hasFocusedTextInput() || super.isInputCaptured();
    }

    @Override
    public void tick() {
        super.tick();
        syncTextInputState(false);
    }

    @Override
    public void removed() {
        if (this.minecraft != null) {
            this.minecraft.onTextInputFocusChange(this, false);
        }
        textInputActive = false;
        super.removed();
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return !hasFocusedTextInput();
    }

    @Override
    public void onClose() {
        if (this.minecraft != null && this.lastScreen != null) {
            this.minecraft.gui.setScreen(this.lastScreen);
        } else {
            super.onClose();
        }
    }
}
