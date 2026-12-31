package com.wish.client.gui;

import com.wish.client.color.ColorUtils;
import com.wish.client.config.ModConfig;
import com.wish.client.features.GhostBlockManager;
import com.wish.client.features.KuudraManager;
import com.wish.client.features.visual.LyricsManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.regex.Pattern;

public class WishConfigScreen extends Screen {

    private static final Logger LOGGER = LoggerFactory.getLogger("Wish-ConfigScreen");
    private static final Pattern NEWLINE_PATTERN = Pattern.compile("[\\n\\r]");
    private static final Pattern NON_HEX_PATTERN = Pattern.compile("[^#0-9A-F]");
    private final Screen lastScreen;
    private final float[] hsbScratch = new float[3];
    private final float[] wheelScratch = new float[4];

    private static final int ROW_H = 22;
    static final int SWATCH_W = 28;
    static final int SWATCH_H = 12;
    private static final int COLOR_POPUP_NONE = 0;
    private static final int COLOR_POPUP_SLAYER = 1;
    private static final int COLOR_POPUP_AUTOMATON = 2;
    private static final int COLOR_POPUP_LYRICS = 3;
    private static final int COLOR_POPUP_MINESHAFT_PORTAL = 4;
    private static final int COLOR_POPUP_CAT_PAW = 5;
    private static final int COLOR_POPUP_KUUDRA_LAVA = 6;
    private static final int COLOR_POPUP_REND_BONE_SPOT = 7;
    private static final int COLOR_POPUP_W = ColorWheelPicker.WIDGET_W + 20;
    private static final int COLOR_POPUP_H = 26 + ColorWheelPicker.WIDGET_H + 6;

    private static final int COL_TEXT       = 0xFFFFFFFF;
    private static final int COL_TEXT_DIM   = 0xFFAAAAAA;
    private static final int COL_OFF        = 0xFFFF3344;

    private int activeTab = -1;
    private long tabTransitionStartTime = 0;
    private int commandsScrollY = 0;
    private int customPlayerScrollY = 0;
    private int miscScrollY = 0;
    private int pseudoSubScrollY = 0;
    private int miningScrollY = 0;
    private int visualScrollY = 0;
    private int slayerScrollY = 0;
    private int dungeonScrollY = 0;
    private int kuudraScrollY = 0;
    private static boolean lyricsSectionOpen = false;
    private static boolean timeChangerSectionOpen = false;
    private static boolean weatherChangerSectionOpen = false;
    private static boolean customSkySectionOpen = false;
    private static boolean otherPlayersSizeSectionOpen = false;
    private static boolean catPawTrailsSectionOpen = false;
    private final WordReplacerSectionController wordReplacerSection = new WordReplacerSectionController();
    private final ViewmodelSectionController viewmodelSection = new ViewmodelSectionController();
    private final CosmeticSectionController cosmeticSection = new CosmeticSectionController();
    private final MiningAbilitySectionController miningAbilitySection = new MiningAbilitySectionController();

    private static boolean chatChannelsOpen = false;
    private static boolean funCommandsOpen = false;
    private static boolean utilityCommandsOpen = false;
    private static boolean autoRequeueSectionOpen = false;
    private static boolean ragnarockSectionOpen = false;
    private static boolean dungeonCustomBlocksOpen = false;
    private static boolean slayerCarryOpen = false;
    private static boolean lagTimeLostOpen = false;
    private static boolean miningAutomatonOpen = false;
    private static boolean miningMineshaftOpen = false;
    private static boolean kuudraLavaSectionOpen = false;
    private static boolean kuudraLagSectionOpen = false;
    private static boolean kuudraRadarSectionOpen = false;
    private static boolean kuudraRendSectionOpen = false;
    private static boolean kuudraKeySectionOpen = false;
    private static boolean kuudraPfSectionOpen = false;
    private static boolean kuudraPfHighlightSectionOpen = false;
    private static boolean kuudraPullTimerOpen = false;
    private static boolean kuudraBoneSpotOpen = false;
    private static boolean songSettingsOpen = false;
    private static final int UTILITY_COMMAND_COUNT = 20;
    private boolean hexInputFocused = false;
    private boolean spoofInputFocused = false;
    private boolean pullTextInputFocused = false;
    private boolean pfBlockedKwFocused = false;
    private boolean pfRequiredKwFocused = false;
    private int spoofCursor = 0;
    private boolean textInputActive = false;
    private boolean editingColor2 = false;
    private boolean providerDropdownOpen = false;
    private boolean cosmeticDropdownOpen = false;
    private int activeKuudraKeyDropdown = 0;
    private int kuudraKeyDropX = 0;
    private int kuudraKeyDropY = 0;
    private int kuudraKeyDropW = 136;
    private int activeKuudraPfDropdown = 0;
    private int kuudraPfDropX = 0;
    private int kuudraPfDropY = 0;
    private int kuudraPfDropW = 136;
    private int activeKuudraPfHighlightDropdown = 0;
    private int kuudraPfHlDropX = 0;
    private int kuudraPfHlDropY = 0;
    private int kuudraPfHlDropW = 136;
    private static final int VISUAL_DROP_W = 110;
    private static final String[] MUSIC_PROVIDER_OPTIONS = {"None", "YTM", "Spotify", "Deezer"};
    private static final String[] LYRICS_SHOW_OPTIONS = {"Word by word", "Line by line"};
    private int activeVisualDropdown = 0;
    private int activeDropX = 0;
    private int activeDropY = 0;
    private int activeDropW = VISUAL_DROP_W;
    private String[] activeDropOptions = new String[0];
    private int activeDropSelected = 0;
    private static int pseudoSubWindow = 0;
    private int draggingSlider = -1;

    private int openCategoryPopup = 0;
    private int activeSubMenuCategory = 0;
    private float barAnimProgress = 0.0f;
    private float barAnimStartProgress = 0.0f;
    private float barAnimTargetProgress = 0.0f;
    private long barAnimStartTime = 0;

    private void setCategoryPopup(int target) {
        if (this.openCategoryPopup == target) {
            target = 0;
        }
        this.openCategoryPopup = target;
        if (target > 0) {
            this.activeSubMenuCategory = target;
            this.openColorPopupTarget = COLOR_POPUP_NONE;
            this.wordReplacerSection.resetTransientState();
        }
        this.barAnimStartProgress = this.barAnimProgress;
        this.barAnimTargetProgress = (target > 0) ? 1.0f : 0.0f;
        this.barAnimStartTime = System.currentTimeMillis();
    }

    private float getBarAnimProgress() {
        if (barAnimStartTime <= 0) {
            return barAnimTargetProgress;
        }
        long now = System.currentTimeMillis();
        float elapsed = (now - barAnimStartTime) / 180.0f;
        if (elapsed >= 1.0f) {
            barAnimProgress = barAnimTargetProgress;
            if (barAnimProgress <= 0.001f && openCategoryPopup == 0) {
                activeSubMenuCategory = 0;
            }
            return barAnimProgress;
        }
        float ease = 1.0f - (float) Math.pow(1.0f - elapsed, 3);
        barAnimProgress = barAnimStartProgress + (barAnimTargetProgress - barAnimStartProgress) * ease;
        return barAnimProgress;
    }

    private float selectedHue = 0.0f;
    private float selectedSat = 1.0f;
    private float selectedVal = 1.0f;
    private float selectedAlpha = 1.0f;
    private int activeColorPickerX = 0;
    private int activeColorPickerY = 0;
    private int activeColorPickerW = 0;
    private boolean activeColorPickerAlpha = false;
    private int openColorPopupTarget = COLOR_POPUP_NONE;
    private final int[] colorPopupPosScratch = new int[2];

    private String hoveredTooltipTitle = null;
    private String hoveredTooltipDesc = null;

    public WishConfigScreen(Screen lastScreen) {
        super(Component.literal("Wish Settings"));
        this.lastScreen = lastScreen;
        updateHSBFromConfig();
    }

    @Override
    protected void init() {
        super.init();
        LyricsManager.setConfigScreenOpen(true);
        activeTab = -1;
        tabTransitionStartTime = System.currentTimeMillis();
        openCategoryPopup = 0;
        openColorPopupTarget = COLOR_POPUP_NONE;
        wordReplacerSection.resetTransientState();
        activeSubMenuCategory = 0;
        barAnimProgress = 0.0f;
        barAnimStartProgress = 0.0f;
        barAnimTargetProgress = 0.0f;
        barAnimStartTime = 0;
    }

    @Override
    public void onClose() {
        if (openColorPopupTarget != COLOR_POPUP_NONE) {
            closeColorPopup(true);
        }
        wordReplacerSection.resetTransientState();
        LyricsManager.setConfigScreenOpen(false);
        super.onClose();
    }

    @Override
    public void removed() {
        if (this.minecraft != null) {
            this.minecraft.textInputManager().stopTextInput(this);
        }
        textInputActive = false;
        LyricsManager.setConfigScreenOpen(false);
        super.removed();
    }

    private boolean hasFocusedTextInput() {
        return spoofInputFocused
                || hexInputFocused
                || pullTextInputFocused
                || pfBlockedKwFocused
                || pfRequiredKwFocused
                || (activeTab == 7 && wordReplacerSection.isInputFocused());
    }

    private void syncTextInputState() {
        boolean wantActive = hasFocusedTextInput();
        if (wantActive == textInputActive || this.minecraft == null) {
            return;
        }
        textInputActive = wantActive;
        if (wantActive) {
            this.minecraft.textInputManager().startTextInput(this);
        } else {
            this.minecraft.textInputManager().stopTextInput(this);
        }
    }

    @Override
    public boolean isInputCaptured() {
        return hasFocusedTextInput() || super.isInputCaptured();
    }

    @Override
    public void tick() {
        super.tick();
        syncTextInputState();
    }

    private int getAccentColor() {
        return parseHex(ModConfig.INSTANCE.menuAccentColor, 0xFF9D00FF);
    }

    private int getAccentDimColor() {
        int acc = getAccentColor() & 0x00FFFFFF;
        return 0xAA000000 | acc;
    }

    private int getHoverColor() {
        int acc = getAccentColor() & 0x00FFFFFF;
        return 0x33000000 | acc;
    }

    private int getActiveColorTarget() {
        if (openColorPopupTarget != COLOR_POPUP_NONE) {
            return openColorPopupTarget;
        }
        if (activeTab == 3) return COLOR_POPUP_SLAYER;
        if (activeTab == 6) return COLOR_POPUP_AUTOMATON;
        if (activeTab == 7) return COLOR_POPUP_LYRICS;
        if (activeTab == 9) return COLOR_POPUP_KUUDRA_LAVA;
        return 0;
    }

    private String getHexForColorTarget(int target) {
        if (target == COLOR_POPUP_SLAYER) {
            return ModConfig.INSTANCE.slayerGlowColor;
        }
        if (target == COLOR_POPUP_AUTOMATON) {
            return ModConfig.INSTANCE.automatonGlowColor;
        }
        if (target == COLOR_POPUP_MINESHAFT_PORTAL) {
            return ModConfig.INSTANCE.mineshaftPortalGlowColor;
        }
        if (target == COLOR_POPUP_LYRICS) {
            return ModConfig.INSTANCE.lyricsColor;
        }
        if (target == COLOR_POPUP_CAT_PAW) {
            return ModConfig.INSTANCE.catPawTrailColor;
        }
        if (target == COLOR_POPUP_KUUDRA_LAVA) {
            return ModConfig.INSTANCE.kuudraLavaColor;
        }
        if (target == COLOR_POPUP_REND_BONE_SPOT) {
            return ModConfig.INSTANCE.rendBoneAimSpotColor;
        }
        return editingColor2 && ModConfig.INSTANCE.pseudoAnimation >= 2 && ModConfig.INSTANCE.pseudoAnimation != 11
                ? ModConfig.INSTANCE.customHexColor2
                : ModConfig.INSTANCE.customHexColor;
    }

    private void setHexForColorTarget(int target, String hex) {
        if (target == COLOR_POPUP_SLAYER) {
            ModConfig.INSTANCE.slayerGlowColor = hex;
        } else if (target == COLOR_POPUP_AUTOMATON) {
            ModConfig.INSTANCE.automatonGlowColor = hex;
        } else if (target == COLOR_POPUP_MINESHAFT_PORTAL) {
            ModConfig.INSTANCE.mineshaftPortalGlowColor = hex;
        } else if (target == COLOR_POPUP_LYRICS) {
            ModConfig.INSTANCE.lyricsColor = hex;
        } else if (target == COLOR_POPUP_CAT_PAW) {
            ModConfig.INSTANCE.catPawTrailColor = hex;
        } else if (target == COLOR_POPUP_KUUDRA_LAVA) {
            ModConfig.INSTANCE.kuudraLavaColor = hex;
            KuudraManager.syncFromConfig(false);
        } else if (target == COLOR_POPUP_REND_BONE_SPOT) {
            ModConfig.INSTANCE.rendBoneAimSpotColor = hex;
        } else if (editingColor2 && ModConfig.INSTANCE.pseudoAnimation >= 2 && ModConfig.INSTANCE.pseudoAnimation != 11) {
            ModConfig.INSTANCE.customHexColor2 = hex;
        } else {
            ModConfig.INSTANCE.customHexColor = hex;
        }
    }

    private void closeColorPopup(boolean saveConfig) {
        boolean wasKuudraLava = (openColorPopupTarget == COLOR_POPUP_KUUDRA_LAVA);
        boolean wasBoneSpot = (openColorPopupTarget == COLOR_POPUP_REND_BONE_SPOT);
        openColorPopupTarget = COLOR_POPUP_NONE;
        hexInputFocused = false;
        if (wasKuudraLava) {
            ModConfig.INSTANCE.kuudraLavaColor = KuudraManager.sanitizeLavaColorHex(ModConfig.INSTANCE.kuudraLavaColor);
            ModConfig.INSTANCE.kuudraLavaAlpha = KuudraManager.clampLavaAlpha(ModConfig.INSTANCE.kuudraLavaAlpha);
            KuudraManager.syncFromConfig(true);
        }
        if (wasBoneSpot) {
            ModConfig.INSTANCE.rendBoneAimSpotColor = com.wish.client.features.rend.RendBoneAimSpotMath.sanitizeColorHex(ModConfig.INSTANCE.rendBoneAimSpotColor);
            ModConfig.INSTANCE.rendBoneAimSpotAlpha = com.wish.client.features.rend.RendBoneAimSpotMath.clampAlpha(ModConfig.INSTANCE.rendBoneAimSpotAlpha);
        }
        if (saveConfig) {
            ModConfig.INSTANCE.save();
        }
    }

    private void updateHSBFromConfig() {
        int target = getActiveColorTarget();
        String hex = getHexForColorTarget(target);
        int rgb = (hex != null && hex.startsWith("#")) ? ColorUtils.parseHexRgb(hex, -1) : -1;
        if (rgb >= 0) {
            ColorUtils.rgbIntToHsb(rgb, hsbScratch);
            selectedHue = hsbScratch[0];
            selectedSat = hsbScratch[1];
            selectedVal = hsbScratch[2];
        }
        if (target == COLOR_POPUP_LYRICS) {
            float rawAlpha = ModConfig.INSTANCE.lyricsAlpha;
            selectedAlpha = Float.isNaN(rawAlpha) ? 1.0f : Math.max(0.0f, Math.min(1.0f, rawAlpha));
        } else if (target == COLOR_POPUP_KUUDRA_LAVA) {
            selectedAlpha = KuudraManager.clampLavaAlpha(ModConfig.INSTANCE.kuudraLavaAlpha);
        } else if (target == COLOR_POPUP_REND_BONE_SPOT) {
            selectedAlpha = com.wish.client.features.rend.RendBoneAimSpotMath.clampAlpha(ModConfig.INSTANCE.rendBoneAimSpotAlpha);
        } else {
            selectedAlpha = 1.0f;
        }
    }

    private int parseHex(String hex, int defaultColor) {
        if (hex != null && hex.startsWith("#")) {
            int rgb = ColorUtils.parseHexRgb(hex, -1);
            if (rgb >= 0) {
                return 0xFF000000 | rgb;
            }
        }
        return defaultColor;
    }

    private static int computeColorSwatchX(int rowX, int rowW, boolean nextToOnOffDot) {
        if (nextToOnOffDot) {
            int pillX = rowX + rowW - RenderUtils.PILL_W - 8;
            return pillX - SWATCH_W - 8;
        }
        return rowX + rowW - SWATCH_W - 10;
    }

    private static boolean isColorSwatchClicked(double mx, double my, int rowX, int rowY, int rowW, boolean nextToOnOffDot) {
        int sx = computeColorSwatchX(rowX, rowW, nextToOnOffDot);
        int sy = rowY + (ROW_H - SWATCH_H) / 2;
        return mx >= sx - 2 && mx < sx + SWATCH_W + 2 && my >= sy - 2 && my < sy + SWATCH_H + 2;
    }

    private void renderColorSwatchButton(
            GuiGraphicsExtractor g,
            int sx,
            int sy,
            int argbColor,
            boolean isOpen,
            boolean drawBackdrop,
            int accentColor,
            int mx,
            int my
    ) {
        boolean hover = mx >= sx - 1 && mx < sx + SWATCH_W + 1 && my >= sy - 1 && my < sy + SWATCH_H + 1;
        if (drawBackdrop) {
            RenderUtils.fillRoundedRect(g, sx, sy, SWATCH_W, SWATCH_H, 4, 0xFF282832);
        }
        RenderUtils.fillRoundedRect(g, sx, sy, SWATCH_W, SWATCH_H, 4, argbColor);
        int borderCol = isOpen ? accentColor : (hover ? 0xFFFFFFFF : 0xAAFFFFFF);
        RenderUtils.drawGradientOutline(g, sx, sy, SWATCH_W, SWATCH_H, 4, borderCol, 0x66FFFFFF);
        if (hover) {
            hoveredTooltipTitle = "Change Color";
            hoveredTooltipDesc = "Click to open the color wheel window.";
        }
    }

    private void openOrToggleColorPopup(int prevTarget, int target) {
        if (prevTarget == target) {
            closeColorPopup(true);
            return;
        }
        openColorPopupTarget = target;
        wordReplacerSection.resetTransientState();
        activeVisualDropdown = 0;
        hexInputFocused = false;
        spoofInputFocused = false;
        pullTextInputFocused = false;
        pfBlockedKwFocused = false;
        pfRequiredKwFocused = false;
        updateHSBFromConfig();
    }

    private int computeBaseVertX() {
        return Math.max(108, Math.min(168, (int) (this.width * 0.18f)));
    }

    private int computeSubMenuShift() {
        return Math.max(76, Math.min(96, (int) (this.width * 0.11f)));
    }

    private int computeVertX(float barAnim) {
        return computeBaseVertX() + (int) (computeSubMenuShift() * barAnim);
    }

    private int computeMainWinH() {
        return Math.max(200, Math.min(this.height - 56, Math.min(440, (int) (this.height * 0.78f))));
    }

    private int computeMainWinY(int mainWinH) {
        return (this.height - mainWinH) / 2;
    }

    private int computeStandardContentW(int vertX) {
        return Math.max(260, Math.min(this.width - vertX - 36, Math.min(520, (int) (this.width * 0.56f))));
    }

    private int computeStandardContentX(int vertX, int cw) {
        return Math.max(vertX + 16, (this.width - cw) / 2);
    }

    private int computePseudoContentW(int vertX) {
        return Math.max(240, Math.min(340, this.width - vertX - 40));
    }

    private int computePseudoContentX(int vertX, int cw) {
        return Math.max(vertX + 16, (this.width - cw) / 2);
    }

    private int computeSidePanelW(int vertX) {
        return Math.max(200, Math.min(280, (int) ((this.width - vertX) * 0.44f)));
    }

    private int computeSidePreviewW(int vertX) {
        return Math.max(120, Math.min(165, (int) ((this.width - vertX) * 0.25f)));
    }

    private int computeSideGap(int vertX) {
        return Math.max(32, Math.min(56, (int) ((this.width - vertX) * 0.065f)));
    }

    private int computeSidePanelX(int vertX, int cw) {
        int previewW = computeSidePreviewW(vertX);
        int gap = computeSideGap(vertX);
        int groupLeft = vertX + Math.max(14, (this.width - vertX - (previewW + gap + cw)) / 2);
        return groupLeft + previewW + gap;
    }

    private int computePlayerPreviewCenterX(int vertX, int sidePanelX) {
        int previewW = computeSidePreviewW(vertX);
        int gap = computeSideGap(vertX);
        return sidePanelX - gap - previewW / 2;
    }

    private int computePlayerPreviewSize(boolean large) {
        return large
                ? Math.max(48, Math.min(82, (int) (this.height * 0.16f)))
                : Math.max(36, Math.min(52, (int) (this.height * 0.11f)));
    }

    private void computeColorPopupPos(int[] outXY) {
        int mainWinH = computeMainWinH();
        int mainWinY = computeMainWinY(mainWinH);
        int boxCenterX;
        if (activeTab != -1 && activeTab != 1 && activeTab != 5 && activeTab != 8) {
            int vertX = computeVertX(getBarAnimProgress());
            boxCenterX = vertX + (this.width - vertX) / 2;
        } else {
            boxCenterX = this.width / 2;
        }
        int boxCenterY = mainWinY + mainWinH / 2;
        outXY[0] = Math.max(8, Math.min(this.width - COLOR_POPUP_W - 8, boxCenterX - COLOR_POPUP_W / 2));
        outXY[1] = Math.max(8, Math.min(this.height - COLOR_POPUP_H - 8, boxCenterY - COLOR_POPUP_H / 2));
    }

    private void renderFloatingColorPopup(GuiGraphicsExtractor g, int mx, int my, int colAccent, int colAccentDim) {
        if (openColorPopupTarget == COLOR_POPUP_NONE) {
            return;
        }
        computeColorPopupPos(colorPopupPosScratch);
        int popX = colorPopupPosScratch[0];
        int popY = colorPopupPosScratch[1];

        if (mx >= popX && mx < popX + COLOR_POPUP_W && my >= popY && my < popY + COLOR_POPUP_H) {
            hoveredTooltipTitle = null;
            hoveredTooltipDesc = null;
        }

        RenderUtils.fillRoundedRect(g, popX, popY, COLOR_POPUP_W, COLOR_POPUP_H, 6, 0x660B0B11);
        RenderUtils.drawGradientOutline(g, popX, popY, COLOR_POPUP_W, COLOR_POPUP_H, 6, colAccent, colAccentDim);

        String title = switch (openColorPopupTarget) {
            case COLOR_POPUP_SLAYER -> "Slayer Glow Color";
            case COLOR_POPUP_AUTOMATON -> "Automaton Glow Color";
            case COLOR_POPUP_MINESHAFT_PORTAL -> "Mineshaft Glow Color";
            case COLOR_POPUP_LYRICS -> "3D Lyrics Color";
            case COLOR_POPUP_CAT_PAW -> "Cat Paw Trail Color";
            case COLOR_POPUP_KUUDRA_LAVA -> "Kuudra Lava Water Color";
            case COLOR_POPUP_REND_BONE_SPOT -> "Bonemerang Aim Spot Color";
            default -> "Color";
        };
        g.text(font, title, popX + 10, popY + 8, 0xFFFFFFFF);

        int closeSize = 12;
        int closeX = popX + COLOR_POPUP_W - closeSize - 8;
        int closeY = popY + 7;
        boolean closeHover = mx >= closeX && mx < closeX + closeSize && my >= closeY && my < closeY + closeSize;
        RenderUtils.fillRoundedRect(g, closeX, closeY, closeSize, closeSize, 3, closeHover ? 0xAAFF3333 : 0x22FFFFFF);
        RenderUtils.drawGradientOutline(g, closeX, closeY, closeSize, closeSize, 3, 0x44FFFFFF, 0x11000000);
        for (int i = 0; i < 6; i++) {
            g.fill(closeX + 3 + i, closeY + 3 + i, closeX + 4 + i, closeY + 4 + i, 0xFFFFFFFF);
            g.fill(closeX + 8 - i, closeY + 3 + i, closeX + 9 - i, closeY + 4 + i, 0xFFFFFFFF);
        }

        String curHex = getHexForColorTarget(openColorPopupTarget);
        if (curHex == null || curHex.isEmpty()) {
            curHex = "#FFFFFF";
        }
        boolean supportsAlpha = (openColorPopupTarget == COLOR_POPUP_LYRICS || openColorPopupTarget == COLOR_POPUP_KUUDRA_LAVA || openColorPopupTarget == COLOR_POPUP_REND_BONE_SPOT);
        renderColorWheelBlock(g, popX + 10, popY + 26, COLOR_POPUP_W - 20, curHex, supportsAlpha, colAccent, mx, my);
    }

    private int renderColorWheelBlock(
            GuiGraphicsExtractor g,
            int x,
            int y,
            int width,
            String hexValue,
            boolean supportsAlpha,
            int accentColor,
            int mx,
            int my
    ) {
        String hoverTip = ColorWheelPicker.render(
                g, font, x, y, width,
                selectedHue, selectedSat, selectedVal, selectedAlpha,
                supportsAlpha, hexValue, hexInputFocused, accentColor, mx, my
        );
        if (hoverTip != null) {
            hoveredTooltipTitle = "Opacity N/A";
            hoveredTooltipDesc = hoverTip;
        }
        return y + ColorWheelPicker.WIDGET_H + 4;
    }

    private boolean handleColorWheelClick(int x, int y, int width, int mx, int my, boolean supportsAlpha) {
        wheelScratch[0] = selectedHue;
        wheelScratch[1] = selectedSat;
        wheelScratch[2] = selectedVal;
        wheelScratch[3] = selectedAlpha;
        int action = ColorWheelPicker.handleClick(x, y, width, mx, my, supportsAlpha, wheelScratch);
        if (action == ColorWheelPicker.CLICK_NONE) {
            return false;
        }
        if (action == ColorWheelPicker.CLICK_HEX) {
            hexInputFocused = true;
            spoofInputFocused = false;
            return true;
        }
        hexInputFocused = false;
        activeColorPickerX = x;
        activeColorPickerY = y;
        activeColorPickerW = width;
        activeColorPickerAlpha = supportsAlpha;

        if (action == ColorWheelPicker.CLICK_WHEEL) {
            draggingSlider = 3;
            selectedHue = wheelScratch[0];
            selectedSat = wheelScratch[1];
        } else if (action == ColorWheelPicker.CLICK_BRIGHTNESS) {
            draggingSlider = 4;
            selectedVal = wheelScratch[2];
        } else if (action == ColorWheelPicker.CLICK_ALPHA) {
            draggingSlider = 5;
            selectedAlpha = wheelScratch[3];
        }
        updateColorFromSliders();
        return true;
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
        com.wish.client.features.visual.WordReplacerManager.beginGuiBypass();
        try {
        super.extractRenderState(g, mx, my, pt);

        int colAccent = getAccentColor();
        int colAccentDim = getAccentDimColor();
        int colHover = getHoverColor();
        var font = Minecraft.getInstance().font;

        int lineX = 0;
        float barAnim = getBarAnimProgress();
        int baseVertX = computeBaseVertX();
        int vertX = computeVertX(barAnim);

        g.fillGradient(0, 0, vertX, this.height, 0x320D0E14, 0x240A0B10);

        String[] menuCategories = {"Cosmetic", "Feature", "Misc Setting"};
        int categorySpacing = 32;
        int sidebarStartY = (this.height - (menuCategories.length * categorySpacing)) / 2;

        int headerPillX = Math.max(10, Math.min(20, baseVertX / 8));
        int headerPillW = Math.max(76, Math.min(92, baseVertX - headerPillX - 18));
        int brandX = headerPillX + 8;
        int brandY = Math.max(18, sidebarStartY - 38);
        g.pose().pushMatrix();
        g.pose().translate(brandX, brandY);
        g.pose().scale(1.5f, 1.5f);
        g.text(font, "§lWISH", 0, 0, 0xFFFFFFFF);
        g.pose().popMatrix();
        String verText = "v" + com.wish.client.WishClient.MOD_VERSION;
        int verPillW = font.width(verText) + 10;
        int verX = brandX + Math.round(font.width("§lWISH") * 1.5f) + 6;
        int verY = brandY + 1;
        RenderUtils.fillRoundedRect(g, verX, verY, verPillW, 12, 6, 0x28FFFFFF);
        RenderUtils.drawGradientOutline(g, verX, verY, verPillW, 12, 6, 0x55FFFFFF, 0x22FFFFFF);
        g.text(font, verText, verX + 5, verY + 2, 0xFFFFFFFF);
        g.fill(headerPillX, brandY + 20, headerPillX + headerPillW, brandY + 21, 0x26FFFFFF);

        renderSubMenuChoices(g, font, mx, my, sidebarStartY, categorySpacing, colAccent, colAccentDim, colHover, barAnim);

        int divTop = Math.max(36, (int) (this.height * 0.14f));
        int divBot = this.height - divTop;
        int divMid = this.height / 2;
        int fadeTransparent = colAccent & 0x00FFFFFF;
        g.fillGradient(vertX, divTop, vertX + 1, divMid, fadeTransparent, colAccent);
        g.fillGradient(vertX, divMid, vertX + 1, divBot, colAccent, fadeTransparent);

        var player = Minecraft.getInstance().player;
        String baseName = player != null ? player.getName().getString() : "Player";
        boolean hasSpoof = ModConfig.INSTANCE.spoofedName != null && !ModConfig.INSTANCE.spoofedName.trim().isEmpty();
        if (hasSpoof) {
            baseName = ModConfig.INSTANCE.spoofedName.trim();
        }

        String customPseudo = baseName;
        int pseudoColor = 0xFFFFFFFF;

        if (ModConfig.INSTANCE.enableNameColor) {
            pseudoColor = parseHex(ModConfig.INSTANCE.customHexColor, 0xFFFFFFFF);
        }

        if (openCategoryPopup == 0 && barAnim <= 0.05f && (activeTab == 1 || activeTab == 5 || activeTab == 8)) {
            int sidePanelW = computeSidePanelW(vertX);
            int sliderBoxX = computeSidePanelX(vertX, sidePanelW);
            int targetCrossX = (activeTab == 5 || activeTab == 8) ? computePlayerPreviewCenterX(vertX, sliderBoxX) : (lineX - 120);
            int targetVisualCenterY = (activeTab == 8)
                    ? (this.height / 2 + 42)
                    : (activeTab == 5 ? (this.height / 2 + 35) : (this.height / 2 + 45));

            int crossX = targetCrossX;
            int visualCenterY = targetVisualCenterY;

            int pseudoW = getPseudoWidth(font, customPseudo);

            float skinScale = 1.0f;
            int baseSize = computePlayerPreviewSize(activeTab == 5 || activeTab == 8);
            int renderSize = (int)(baseSize * skinScale);
            int absRenderSize = Math.max(1, Math.abs(renderSize));
            int totalHeight = 15 + (int)(absRenderSize * 2.2f);
            int skinFeetY = visualCenterY + totalHeight / 2;
            int skinHeadY = skinFeetY - (int)(absRenderSize * 2.2f);
            int skinHalfW = Math.max(20, (int)(absRenderSize * 0.7f));

            int hitWRight = (int)(skinHalfW * 0.8f);
            int hitWLeft = (int)(skinHalfW * 1.2f);
            boolean skinHover = mx >= crossX - hitWLeft && mx <= crossX + hitWRight && my >= skinHeadY - 60 && my <= skinFeetY - 50;

            int pseudoY = skinHeadY - 75;
            boolean pseudoHover = mx >= crossX - pseudoW / 2 - 10 && mx <= crossX + pseudoW / 2 + 10 && my >= pseudoY - 5 && my <= pseudoY + 15;
            if (activeTab == 5 || activeTab == 8) {
                pseudoHover = false;
                skinHover = false;
            }

            if (pseudoHover) {
                g.text(font, "✎", crossX + pseudoW / 2 + 1, pseudoY + 1, 0xFFFFFFFF);
            }
            if (skinHover) {
                g.text(font, "✎", crossX + (int)(skinHalfW * 1.2f), skinHeadY - 45, 0xFFFFFFFF);
            }

            if (activeTab == 5 || activeTab == 8) {
                if (player != null) {
                    boolean isolatePreviewSize = (activeTab == 8);
                    if (isolatePreviewSize) {
                        com.wish.client.features.cosmetic.PlayerCosmeticsManager.beginPreviewIgnoreSize();
                    }
                    try {
                        net.minecraft.client.gui.screens.inventory.InventoryScreen.extractEntityInInventoryFollowsMouse(g, crossX - skinHalfW * 6, skinHeadY - 100, crossX + skinHalfW * 6, skinFeetY, renderSize, 0.0625F, mx, my, player);
                    } catch (Exception e) {
                        g.text(font, "SKIN", crossX - font.width("SKIN") / 2, skinFeetY - 30, 0xFFFFFFFF);
                    } finally {
                        if (isolatePreviewSize) {
                            com.wish.client.features.cosmetic.PlayerCosmeticsManager.endPreviewIgnoreSize();
                        }
                    }
                } else {
                    g.text(font, "SKIN", crossX - font.width("SKIN") / 2, skinFeetY - 30, 0xFFFFFFFF);
                }
            }
        }

        int pillX = Math.max(10, Math.min(20, baseVertX / 8));
        int tabX = pillX + 8;
        int pillW = Math.max(76, Math.min(92, baseVertX - pillX - 18));

        for (int i = 0; i < menuCategories.length; i++) {
            int catY = sidebarStartY + i * categorySpacing;
            boolean isCategoryActive = false;
            boolean isPopupOpen = false;
            if (i == 0) {
                isCategoryActive = (activeTab == 1 || activeTab == 5 || activeTab == 8);
                isPopupOpen = (openCategoryPopup == 1);
            } else if (i == 1) {
                isCategoryActive = (activeTab == 0 || activeTab == 2 || activeTab == 3 || activeTab == 6 || activeTab == 7 || activeTab == 9);
                isPopupOpen = (openCategoryPopup == 2);
            } else if (i == 2) {
                isCategoryActive = (activeTab == 4);
            }

            boolean hover = (mx >= pillX && mx < pillX + pillW && my >= catY - 6 && my < catY + 16);
            boolean activeOrOpen = (openCategoryPopup > 0) ? isPopupOpen : isCategoryActive;

            if (activeOrOpen) {
                RenderUtils.fillRoundedRect(g, pillX, catY - 5, pillW, 18, 6, 0x881B1D28);
                RenderUtils.drawGradientOutline(g, pillX, catY - 5, pillW, 18, 6, 0x48FFFFFF, 0x18FFFFFF);
                RenderUtils.fillRoundedRect(g, pillX + 2, catY - 2, 2, 12, 1, colAccent);
            } else if (hover) {
                RenderUtils.fillRoundedRect(g, pillX, catY - 5, pillW, 18, 6, 0x4A181A24);
            }

            g.text(font, menuCategories[i], tabX, catY, activeOrOpen ? 0xFFFFFFFF : (hover ? 0xFFE6E8F0 : 0xFFB0B4C2));

            if (activeOrOpen) {
                long now = System.currentTimeMillis();
                float tabRaw = tabTransitionStartTime > 0 ? Math.min(1.0f, (now - tabTransitionStartTime) / 180.0f) : 1.0f;
                float tabAnim = 1.0f - (float) Math.pow(1.0f - tabRaw, 3);
                int indicatorOffset = (int)((1.0f - tabAnim) * 4);
                g.text(font, "›", pillX + pillW - 9 + indicatorOffset, catY, colAccent);
            }
        }

        if (activeTab != -1 && openCategoryPopup == 0) {
            int cw = computeStandardContentW(vertX);
            int cx = computeStandardContentX(vertX, cw);

            int mainWinH = computeMainWinH();
            int mainWinY = computeMainWinY(mainWinH);
            int cy = mainWinY + 12;

            int py = mainWinY - 5;
            int WIN_H = mainWinH;

            long now = System.currentTimeMillis();
            float tabRaw = tabTransitionStartTime > 0 ? Math.min(1.0f, (now - tabTransitionStartTime) / 180.0f) : 1.0f;
            float tabAnim = 1.0f - (float) Math.pow(1.0f - tabRaw, 3);
            int contentSlideY = (int) ((1.0f - tabAnim) * 6);

            if (activeTab != 1 && activeTab != 5 && activeTab != 8) {

                RenderUtils.drawLiquidGlassPanel(g, cx - 10, mainWinY, cw + 20, mainWinH, 12, colAccent);
            } else if (activeTab == 1) {
                cw = computePseudoContentW(vertX);
                cx = computePseudoContentX(vertX, cw);
                cy = Math.max(44, this.height / 2 - 80);
            } else if (activeTab == 5 || activeTab == 8) {
                cw = computeSidePanelW(vertX);
                cx = computeSidePanelX(vertX, cw);
                cy = Math.max(44, this.height / 2 - 80);
            }

            int closeBtnSize = 20;
            int closeX = this.width - closeBtnSize - 20;
            int closeY = 20;
            boolean closeHover = mx >= closeX && mx <= closeX + closeBtnSize && my >= closeY && my <= closeY + closeBtnSize;
            RenderUtils.fillRoundedRect(g, closeX, closeY, closeBtnSize, closeBtnSize, 5, closeHover ? 0xAAEE3344 : 0x28FFFFFF);
            RenderUtils.drawGradientOutline(g, closeX, closeY, closeBtnSize, closeBtnSize, 5, closeHover ? 0xFFFF5566 : 0x44FFFFFF, closeHover ? 0x88CC2233 : 0x18FFFFFF);
            g.text(font, "X", closeX + (closeBtnSize - font.width("X"))/2 + 1, closeY + (closeBtnSize - 8)/2, 0xFFFFFFFF);

            if (activeTab != 1 && activeTab != 5 && activeTab != 8) {
                String menuTitle = "";
                if (activeTab == 0) menuTitle = "COMMAND";
                else if (activeTab == 2) menuTitle = "DUNGEON";
                else if (activeTab == 3) menuTitle = "SLAYER";
                else if (activeTab == 4) menuTitle = "MISC SETTING";
                else if (activeTab == 6) menuTitle = "MINING";
                else if (activeTab == 7) menuTitle = "VISUAL";
                else if (activeTab == 9) menuTitle = "KUUDRA";

                g.text(font, "§l" + menuTitle, cx, cy, colAccent);
                g.fill(cx, cy + 13, cx + cw, cy + 14, 0x22FFFFFF);
                cy += 25;
            }

            cy += contentSlideY;

        hoveredTooltipTitle = null;
        hoveredTooltipDesc = null;

        if (activeTab == 0) {
            int clipTop = py + 40;
            int clipBottom = py + WIN_H - 10;
            int clipHeight = clipBottom - clipTop;

            int totalContentH = 0;
            int hH = 22;
            totalContentH += hH + 4;
            if (chatChannelsOpen) {
                totalContentH += 3 * (ROW_H + 4);
            }
            totalContentH += hH + 4;
            if (funCommandsOpen) {
                int funBtnH = 16;
                totalContentH += ((14 + 1) / 2) * (funBtnH + 3) + 4;
            }
            totalContentH += hH + 4;
            if (utilityCommandsOpen) {
                int utilBtnH = 16;
                totalContentH += ((UTILITY_COMMAND_COUNT + 1) / 2) * (utilBtnH + 3) + 4;
            }

            int maxScroll = Math.max(0, totalContentH - clipHeight);
            if (commandsScrollY > maxScroll) commandsScrollY = maxScroll;
            if (commandsScrollY < 0) commandsScrollY = 0;

            g.enableScissor(cx, clipTop, cx + cw, clipBottom);

            cy -= commandsScrollY;

            int chanHeaderY = cy;
            boolean chanHeaderHover = (mx >= cx && mx < cx + cw && my >= Math.max(chanHeaderY, clipTop) && my < Math.min(chanHeaderY + hH, clipBottom));
            RenderUtils.fillRoundedRect(g, cx, chanHeaderY, cw, hH, 4, chatChannelsOpen ? colHover : (chanHeaderHover ? 0x44444455 : 0x2A2A2E55));
            RenderUtils.drawGradientOutline(g, cx, chanHeaderY, cw, hH, 4, chatChannelsOpen ? colAccent : 0x55888888, 0x22444444);
            g.text(font, (chatChannelsOpen ? "▼ " : "▶ ") + "Chat Channels", cx + 8, chanHeaderY + 7, COL_TEXT);
            cy += hH + 4;

            if (chatChannelsOpen) {
                cy = renderToggle(g, font, cx + 10, cy, cw - 10, "All Chat /ac", ModConfig.INSTANCE.enableAc, mx, my, "All Chat /ac", "Allows commands to be triggered in public/all chat.");
                cy = renderToggle(g, font, cx + 10, cy, cw - 10, "Guild Chat /gc", ModConfig.INSTANCE.enableGc, mx, my, "Guild Chat /gc", "Allows commands to be triggered in guild chat.");
                cy = renderToggle(g, font, cx + 10, cy, cw - 10, "Party Chat /pc", ModConfig.INSTANCE.enablePc, mx, my, "Party Chat /pc", "Allows commands to be triggered in party chat.");
            }

            int funHeaderY = cy;
            boolean funHeaderHover = (mx >= cx && mx < cx + cw && my >= Math.max(funHeaderY, clipTop) && my < Math.min(funHeaderY + hH, clipBottom));
            RenderUtils.fillRoundedRect(g, cx, funHeaderY, cw, hH, 4, funCommandsOpen ? colHover : (funHeaderHover ? 0x44444455 : 0x2A2A2E55));
            RenderUtils.drawGradientOutline(g, cx, funHeaderY, cw, hH, 4, funCommandsOpen ? colAccent : 0x55888888, 0x22444444);
            g.text(font, (funCommandsOpen ? "▼ " : "▶ ") + "Fun Commands", cx + 8, funHeaderY + 7, COL_TEXT);
            cy += hH + 4;

            if (funCommandsOpen) {
                String[] funLabels = {
                    "!meow", "!wanted", "!kiss", "!feed", "!poke",
                    "!pat", "!hug", "!sus", "!rizz", "!jerry", "!iq",
                    "!sleep", "!yuri", "!soraka"
                };
                boolean[] funStates = {
                    ModConfig.INSTANCE.enableMeow,
                    ModConfig.INSTANCE.enableWanted, ModConfig.INSTANCE.enableKiss,
                    ModConfig.INSTANCE.enableFeed, ModConfig.INSTANCE.enablePoke,
                    ModConfig.INSTANCE.enablePat, ModConfig.INSTANCE.enableHug,
                    ModConfig.INSTANCE.enableSus, ModConfig.INSTANCE.enableRizz,
                    ModConfig.INSTANCE.enableJerry, ModConfig.INSTANCE.enableIq,
                    ModConfig.INSTANCE.enableSleep, ModConfig.INSTANCE.enableYuri,
                    ModConfig.INSTANCE.enableSoraka
                };
                String[] funDescs = {
                    "§fSend: §e!meow [player]\n§7say: <player> is X% cat... nyaa :3",
                    "§fSend: §e!wanted [player]\n§7say: WANTED: <player> for ninjaing Necron's Handle (Bounty: 1 coin and a stick).",
                    "§fSend: §e!kiss [player]\n§7say: <you> gave <player> a little kiss <3",
                    "§fSend: §e!feed [player]\n§7say: <you> fed <player> a cookie. Eat and be quiet.",
                    "§fSend: §e!poke [player]\n§7say: <you> poked <player>! Hey, wake up!",
                    "§fSend: §e!pat [player]\n§7say: <you> gently patted <player>'s head. Good boy/girl.",
                    "§fSend: §e!hug [player]\n§7say: <you> gave <player> a big warm hug!",
                    "§fSend: §e!sus [player]\n§7say: <player> is X% sus (vote them out right now)",
                    "§fSend: §e!rizz [player]\n§7say: <player> has X% rizz (W rizz)",
                    "§fSend: §e!jerry\n§7say: [Jerry] Jerry has taken full control.",
                    "§fSend: §e!iq [player]\n§7say: <player>'s IQ: X (can't find the W key / galaxy brain)",
                    "§fSend: §e!sleep\n§7say: <you>: 'Wake up, my bed exploded.'",
                    "§fSend: §e!yuri [player1] [player2]\n§7say: <p1> & <p2>: X% yuri!",
                    "§fSend: §e!soraka\n§7say: [Soraka] Yes, that was a banana. Nobody expects the banana."
                };

                int btnW = (cw - 6) / 2;
                int btnH = 16;
                for (int i = 0; i < funLabels.length; i++) {
                    int col = i % 2;
                    int row = i / 2;
                    int tx = cx + col * (btnW + 6);
                    int ty = cy + row * (btnH + 3);

                    boolean hover = (mx >= tx && mx < tx + btnW && my >= Math.max(ty, clipTop) && my < Math.min(ty + btnH, clipBottom));
                    int bgColor = hover ? 0x64222532 : 0x44181A24;
                    int borderColor = hover ? 0x4CFFFFFF : 0x30FFFFFF;

                    RenderUtils.fillRoundedRect(g, tx, ty, btnW, btnH, 5, bgColor);
                    RenderUtils.drawGradientOutline(g, tx, ty, btnW, btnH, 5, borderColor, 0x12FFFFFF);

                    RenderUtils.drawCompactPillSwitch(g, tx + btnW - 22, ty + 3, 18, 10, funStates[i], hover, colAccent);

                    g.text(font, funLabels[i], tx + 5, ty + 4, funStates[i] ? COL_TEXT : COL_TEXT_DIM);

                    if (hover) {
                        hoveredTooltipTitle = funLabels[i];
                        hoveredTooltipDesc = funDescs[i];
                    }
                }
                cy += ((funLabels.length + 1) / 2) * (btnH + 3) + 4;
            }

            int utilHeaderY = cy;
            boolean utilHeaderHover = (mx >= cx && mx < cx + cw && my >= Math.max(utilHeaderY, clipTop) && my < Math.min(utilHeaderY + hH, clipBottom));
            RenderUtils.fillRoundedRect(g, cx, utilHeaderY, cw, hH, 4, utilityCommandsOpen ? colHover : (utilHeaderHover ? 0x44444455 : 0x2A2A2E55));
            RenderUtils.drawGradientOutline(g, cx, utilHeaderY, cw, hH, 4, utilityCommandsOpen ? colAccent : 0x55888888, 0x22444444);
            g.text(font, (utilityCommandsOpen ? "▼ " : "▶ ") + "Utility Commands", cx + 8, utilHeaderY + 7, COL_TEXT);
            cy += hH + 4;

            if (utilityCommandsOpen) {
                String[] utilLabels = {
                    "!song", "!calcata", "!calca50", "!calm1-7",
                    "!warp", "!coords", "!allinvite", "!kick",
                    "!pt", "!reinvite", "!ping", "!tps",
                    "!fps", "!dt", "!invite", "!f1-7/m1-7/t1-5",
                    "!time", "!demote", "!promote", "!ko"
                };
                boolean[] utilStates = {
                    ModConfig.INSTANCE.enableSong, ModConfig.INSTANCE.enableCalcata, ModConfig.INSTANCE.enableCalca50, ModConfig.INSTANCE.enableCalm,
                    ModConfig.INSTANCE.enableUtilWarp, ModConfig.INSTANCE.enableUtilCoords, ModConfig.INSTANCE.enableUtilAllinvite, ModConfig.INSTANCE.enableUtilKick,
                    ModConfig.INSTANCE.enableUtilPt, ModConfig.INSTANCE.enableUtilReinvite, ModConfig.INSTANCE.enableUtilPing, ModConfig.INSTANCE.enableUtilTps,
                    ModConfig.INSTANCE.enableUtilFps, ModConfig.INSTANCE.enableUtilDt, ModConfig.INSTANCE.enableUtilInvite, ModConfig.INSTANCE.enableUtilQueue,
                    ModConfig.INSTANCE.enableUtilTime, ModConfig.INSTANCE.enableUtilDemote, ModConfig.INSTANCE.enableUtilPromote, ModConfig.INSTANCE.enableUtilKickOffline
                };
                String[] utilDescs = {
                    "§fSend: §e!song\n§7say: <title> - <artist>",
                    "§fSend: §e!calcata <level> [floor] [player]\n§7say: <player> needs <X> <Floor> runs to reach Cata <Target>",
                    "§fSend: §e!calca50 [player]\n§7say: <player> needs <X> M7 runs to reach Class Avg 50 (Arch, Bers, Heal, Mage, Tank)",
                    "§fSend: §e!calm<1-7> [player] [normal|master]\n§7say: <player> needs <X> M<1-7> runs to finish boss collection",
                    "§fParty: §e!warp / !w\n§7Runs /p warp",
                    "§fSend: §e!coords / !co\n§7Replies with your current x, y, z",
                    "§fParty: §e!allinvite / !allinv / !ai\n§7Runs /p settings allinvite",
                    "§fParty: §e!kick / !k <player>\n§7Runs /p kick <player>",
                    "§fParty: §e!pt [player] / !ptme\n§7Runs /p transfer <player>",
                    "§fParty: §e!reinvite / !reinv [player]\n§7Kicks & re-invites after 3s (or leaves & auto-accepts if self)",
                    "§fSend: §e!ping\n§7Replies with your latency in ms",
                    "§fSend: §e!tps\n§7Replies with estimated server TPS",
                    "§fSend: §e!fps\n§7Replies with your current FPS",
                    "§fParty: §e!dt [reason]\n§7Reminds party about downtime when run ends",
                    "§fParty: §e!invite <player> / !inv\n§7Runs /p invite <player>",
                    "§fParty: §e!f1-7 / !m1-7 / !t1-5\n§7Runs /joininstance for that floor or Kuudra tier",
                    "§fSend: §e!time\n§7Replies with your local clock time",
                    "§fParty: §e!demote / !d [player]\n§7Runs /p demote <player>",
                    "§fParty: §e!promote / !p [player]\n§7Runs /p promote <player>",
                    "§fParty: §e!ko / !kickoffline\n§7Runs /p kickoffline"
                };

                int btnW = (cw - 6) / 2;
                int btnH = 16;
                for (int i = 0; i < utilLabels.length; i++) {
                    int col = i % 2;
                    int row = i / 2;
                    int tx = cx + col * (btnW + 6);
                    int ty = cy + row * (btnH + 3);

                    boolean hover = (mx >= tx && mx < tx + btnW && my >= Math.max(ty, clipTop) && my < Math.min(ty + btnH, clipBottom));
                    int bgColor = hover ? 0x64222532 : 0x44181A24;
                    int borderColor = hover ? 0x4CFFFFFF : 0x30FFFFFF;

                    RenderUtils.fillRoundedRect(g, tx, ty, btnW, btnH, 5, bgColor);
                    RenderUtils.drawGradientOutline(g, tx, ty, btnW, btnH, 5, borderColor, 0x12FFFFFF);

                    RenderUtils.drawCompactPillSwitch(g, tx + btnW - 22, ty + 3, 18, 10, utilStates[i], hover, colAccent);

                    boolean iHover = false;
                    if (utilLabels[i].equals("!song")) {
                        int iSize = 12;
                        int iBtnX = tx + btnW - 22 - 16;
                        int iBtnY = ty + (btnH - iSize) / 2;
                        iHover = (mx >= iBtnX && mx < iBtnX + iSize && my >= Math.max(ty, clipTop) && my < Math.min(ty + btnH, clipBottom));

                        RenderUtils.fillRoundedRect(g, iBtnX, iBtnY, iSize, iSize, 6, iHover ? 0x33FFFFFF : 0x14FFFFFF);
                        RenderUtils.drawGradientOutline(g, iBtnX, iBtnY, iSize, iSize, 6, iHover ? colAccent : 0x55AAAAAA, iHover ? colAccentDim : 0x22666666);

                        int icx = iBtnX + 6;
                        int icy = iBtnY + 6;
                        int iCol = iHover ? colAccent : 0xFFEEEEEE;
                        g.fill(icx, icy - 3, icx + 1, icy - 2, iCol);
                        g.fill(icx, icy - 1, icx + 1, icy + 3, iCol);
                        g.fill(icx - 1, icy - 1, icx, icy, iCol);
                        g.fill(icx - 1, icy + 2, icx + 2, icy + 3, iCol);

                        if (iHover) {
                            hoveredTooltipTitle = "Song Settings";
                            hoveredTooltipDesc = "Choose music provider";
                        }
                    }

                    g.text(font, utilLabels[i], tx + 5, ty + 4, utilStates[i] ? COL_TEXT : COL_TEXT_DIM);

                    if (hover && !iHover) {
                        hoveredTooltipTitle = utilLabels[i];
                        hoveredTooltipDesc = utilDescs[i];
                    }
                }
                cy += ((utilLabels.length + 1) / 2) * (btnH + 3) + 4;
            }

            g.disableScissor();

            if (maxScroll > 0) {
                int scrollTrackX = cx + cw + 3;
                int scrollTrackY = clipTop;
                int scrollTrackH = clipHeight;
                int barH = Math.max(16, (int)((float)clipHeight / (float)totalContentH * clipHeight));
                int barY = scrollTrackY + (int)((float)commandsScrollY / (float)maxScroll * (scrollTrackH - barH));

                RenderUtils.fillRoundedRect(g, scrollTrackX, scrollTrackY, 3, scrollTrackH, 1, 0x22FFFFFF);
                RenderUtils.fillRoundedRect(g, scrollTrackX, barY, 3, barH, 1, colAccentDim);
            }
        } else if (activeTab == 1) {

            cw = 320;
            cx = (this.width - cw) / 2;
            cy = this.height / 2 - 80 + contentSlideY;

            g.pose().pushMatrix();
            float scale = 2.0f;
            g.pose().scale(scale, scale);

            net.minecraft.network.chat.Style baseSt2 = getPseudoBaseStyle();
            int pWidth = getPseudoWidth(font, customPseudo);
            int pX = (int)((cx + (cw - pWidth * scale) / 2) / scale);
            int pY = (int)(cy / scale);
            int currentX = pX;
            if (isPreviewBadgeActive()) {
                net.minecraft.network.chat.Component bComp = com.wish.client.color.NameColorManager.createBadgeComponent();
                g.text(font, bComp, currentX, pY, 0xFFFFFFFF);
                currentX += font.width(bComp) + font.width(" ");
            }

            if (ModConfig.INSTANCE.enableNameColor && ModConfig.INSTANCE.pseudoAnimation >= 1) {
                int len = customPseudo.length();
                long nowMs = System.currentTimeMillis();
                String code = com.wish.client.color.NameColorManager.getCurrentColorCode();
                double speed = ModConfig.INSTANCE.pseudoAnimationSpeed;
                for (int i = 0; i < len; i++) {
                    char c = customPseudo.charAt(i);
                    int rgb = com.wish.client.color.NameColorManager.computeAnimationRgb(
                            code, i, len, speed, nowMs,
                            ModConfig.INSTANCE.customHexColor, ModConfig.INSTANCE.customHexColor2
                    );
                    if (rgb < 0) {
                        rgb = parseHex(ModConfig.INSTANCE.customHexColor, 0xFFFFFFFF) & 0x00FFFFFF;
                    }
                    int colorMix = 0xFF000000 | (rgb & 0x00FFFFFF);
                    String strChar = String.valueOf(c);
                    net.minecraft.network.chat.Component chComp = net.minecraft.network.chat.Component.literal(strChar).withStyle(baseSt2.withColor(net.minecraft.network.chat.TextColor.fromRgb(rgb & 0x00FFFFFF)));
                    g.text(font, chComp, currentX, pY, colorMix);
                    currentX += font.width(chComp);
                }
            } else {
                int pseudoColor2 = parseHex(ModConfig.INSTANCE.customHexColor, 0xFFFFFFFF);
                net.minecraft.network.chat.Component fullComp = net.minecraft.network.chat.Component.literal(customPseudo).withStyle(baseSt2.withColor(net.minecraft.network.chat.TextColor.fromRgb(pseudoColor2 & 0x00FFFFFF)));
                g.text(font, fullComp, currentX, pY, pseudoColor2);
            }
            g.pose().popMatrix();
            cy += 36;

            int btnH = 24;
            int totalBtnW = 3 * 70 + 2 * 10;
            int dockX = cx + cw/2 - totalBtnW/2;
            int dockY = cy;

            String[] dockLabels = {"Font", "Animation", "Colors"};
            for (int i = 0; i < 3; i++) {
                int bx = dockX + i * 80;
                boolean bHover = mx >= bx && mx < bx + 70 && my >= dockY && my < dockY + btnH;
                boolean isCurrentTab = (pseudoSubWindow == i + 1);
                RenderUtils.fillRoundedRect(g, bx, dockY, 70, btnH, 4, 0x00000000);
                RenderUtils.drawGradientOutline(g, bx, dockY, 70, btnH, 4, isCurrentTab ? colAccent : (bHover ? colAccentDim : 0x44666666), 0x22222222);
                g.text(font, dockLabels[i], bx + 35 - font.width(dockLabels[i])/2, dockY + 8, isCurrentTab ? colAccent : COL_TEXT);
            }

            if (pseudoSubWindow > 0) {
                int winW = 310;
                int winH = 200;
                if (pseudoSubWindow == 1) winH = 120;
                if (pseudoSubWindow == 2) {
                    winH = 192;
                    if (ModConfig.INSTANCE.pseudoAnimation != 0 && ModConfig.INSTANCE.pseudoAnimation != 2) winH += 40;
                }
                if (pseudoSubWindow == 3) winH = 200;

                int winX = this.width / 2 - winW / 2;
                int winY = dockY + btnH + 10 + contentSlideY;
                if (winY + winH > this.height - 10) {
                    winY = this.height - winH - 10;
                }

                int availH = this.height - winY - 10;
                boolean needsScroll = winH > availH && availH > 80;
                int renderWinH = needsScroll ? availH : winH;

                RenderUtils.drawLiquidGlassPanel(g, winX, winY, winW, renderWinH, 10, colAccent);

                g.text(font, dockLabels[pseudoSubWindow - 1], winX + 15, winY + 12, 0xFFFFFFFF);

                int swCloseX = winX + winW - 22;
                int swCloseY = winY + 9;
                boolean swCloseHover = mx >= swCloseX && mx < swCloseX + 14 && my >= swCloseY && my < swCloseY + 14;
                RenderUtils.fillRoundedRect(g, swCloseX, swCloseY, 14, 14, 3, swCloseHover ? 0xAAFF3333 : 0x00000000);
                RenderUtils.drawGradientOutline(g, swCloseX, swCloseY, 14, 14, 3, 0x44FFFFFF, 0x11000000);
                for (int i=0; i<6; i++) {
                    g.fill(swCloseX + 4 + i, swCloseY + 4 + i, swCloseX + 5 + i, swCloseY + 5 + i, 0xFFFFFFFF);
                    g.fill(swCloseX + 9 - i, swCloseY + 4 + i, swCloseX + 10 - i, swCloseY + 5 + i, 0xFFFFFFFF);
                }

                int cX = winX + 15;
                int cY = winY + 32;
                int cW = winW - 30;

                int contentClipTop = winY + 28;
                int contentClipBottom = winY + renderWinH - 6;
                int contentClipHeight = contentClipBottom - contentClipTop;
                int subMaxScroll = Math.max(0, winH - 32 - contentClipHeight);
                if (pseudoSubScrollY > subMaxScroll) pseudoSubScrollY = subMaxScroll;
                if (pseudoSubScrollY < 0) pseudoSubScrollY = 0;

                if (needsScroll) {
                    g.enableScissor(winX + 4, contentClipTop, winX + winW - 4, contentClipBottom);
                    cY -= pseudoSubScrollY;
                }

                if (pseudoSubWindow == 1) {
                    String[] fonts = {"Bold", "Italic", "Underline", "Strikethrough"};
                    int[] bitmasks = {1, 2, 4, 8};
                    int colW2 = (cW - 10) / 2;
                    for (int i = 0; i < 4; i++) {
                        int bx = cX + (i % 2) * (colW2 + 10);
                        int by = cY + (i / 2) * 22;
                        boolean hov = mx >= bx && mx < bx + colW2 && my >= by && my < by + 18;
                        boolean isActive = (ModConfig.INSTANCE.pseudoFont & bitmasks[i]) != 0;
                        int borderCol = isActive ? colAccent : (hov ? colAccentDim : 0x44666666);
                        RenderUtils.drawGradientOutline(g, bx, by, colW2, 18, 4, borderCol, borderCol);
                        g.text(font, fonts[i], bx + 8, by + 5, isActive ? colAccent : COL_TEXT);
                    }
                    cY += 2 * 22 + 6;
                    cY = renderInput(g, font, cX, cY, cW, "Name Spoofer", ModConfig.INSTANCE.spoofedName != null ? ModConfig.INSTANCE.spoofedName : "", spoofInputFocused, mx, my);
                } else if (pseudoSubWindow == 2) {
                    String[] anims = {"None", "Chroma", "Gradient", "Wave", "Breathe", "Blink", "Shimmer", "Pulse", "Neon", "Sparkle", "Scanner", "Aurora"};
                    int colW = (cW - 10) / 2;
                    for (int i = 0; i < anims.length; i++) {
                        int bx = cX + (i % 2) * (colW + 10);
                        int by = cY + (i / 2) * 24;
                        boolean hov = mx >= bx && mx < bx + colW && my >= by && my < by + 20;
                        boolean isAnimActive = (ModConfig.INSTANCE.pseudoAnimation == i);
                        int bgCol = isAnimActive ? 0x64222532 : (hov ? 0x541B1D28 : 0x44181A24);
                        int borderCol = isAnimActive ? colAccent : (hov ? 0x4CFFFFFF : 0x2CFFFFFF);
                        RenderUtils.fillRoundedRect(g, bx, by, colW, 20, 6, bgCol);
                        RenderUtils.drawGradientOutline(g, bx, by, colW, 20, 6, borderCol, 0x12FFFFFF);
                        g.text(font, anims[i], bx + 10, by + 6, isAnimActive ? colAccent : COL_TEXT);
                    }
                    cY += ((anims.length + 1) / 2) * 24;
                    if (ModConfig.INSTANCE.pseudoAnimationSpeed == 0.0f) ModConfig.INSTANCE.pseudoAnimationSpeed = 1.0f;
                    if (ModConfig.INSTANCE.pseudoAnimation != 0 && ModConfig.INSTANCE.pseudoAnimation != 2) {
                        cY += 6;
                        renderSlider(g, font, cX, cY, cW, "Speed", ModConfig.INSTANCE.pseudoAnimationSpeed, mx, my, 6, 0.1f, 3.0f);
                    }
                } else if (pseudoSubWindow == 3) {
                    int c1Active = !editingColor2 ? 1 : 0;
                    boolean c1BtnHover = mx >= cX && mx < cX + cW/2 - 5 && my >= cY && my < cY + 26;
                    int col1 = parseHex(ModConfig.INSTANCE.customHexColor, 0xFFFFFFFF);
                    int borderCol1 = c1Active == 1 ? colAccent : (c1BtnHover ? colAccentDim : 0x44666666);
                    RenderUtils.drawGradientOutline(g, cX, cY, cW/2 - 5, 26, 4, borderCol1, borderCol1);
                    RenderUtils.fillRoundedRect(g, cX + 10, cY + 5, 16, 16, 8, col1);
                    g.text(font, "Color 1", cX + 30, cY + 9, c1Active==1 ? colAccent : COL_TEXT);

                    int c2X = cX + cW/2 + 5;
                    int c2Active = editingColor2 ? 1 : 0;
                    boolean c2BtnHover = mx >= c2X && mx < c2X + cW/2 - 5 && my >= cY && my < cY + 26;
                    int col2 = parseHex(ModConfig.INSTANCE.customHexColor2, 0xFFFFFFFF);
                    int borderCol2 = c2Active == 1 ? colAccent : (c2BtnHover ? colAccentDim : 0x44666666);
                    RenderUtils.drawGradientOutline(g, c2X, cY, cW/2 - 5, 26, 4, borderCol2, borderCol2);
                    RenderUtils.fillRoundedRect(g, c2X + 10, cY + 5, 16, 16, 8, col2);
                    g.text(font, "Color 2", c2X + 30, cY + 9, c2Active==1 ? colAccent : COL_TEXT);
                    if (ModConfig.INSTANCE.pseudoAnimation < 2) {
                        RenderUtils.fillRoundedRect(g, c2X, cY, cW/2 - 5, 26, 4, 0x55080810);
                    }

                    cY += 35;
                    String curHex = editingColor2 && ModConfig.INSTANCE.pseudoAnimation >= 2 && ModConfig.INSTANCE.pseudoAnimation != 11 ? ModConfig.INSTANCE.customHexColor2 : ModConfig.INSTANCE.customHexColor;
                    cY = renderColorWheelBlock(g, cX, cY, cW, curHex, false, colAccent, mx, my);
                }

                if (needsScroll) {
                    g.disableScissor();
                    if (subMaxScroll > 0) {
                        int barH = Math.max(14, (int)((float)contentClipHeight / (float)(winH - 32) * contentClipHeight));
                        int barY = contentClipTop + (int)((float)pseudoSubScrollY / (float)subMaxScroll * (contentClipHeight - barH));
                        RenderUtils.fillRoundedRect(g, winX + winW - 5, contentClipTop, 2, contentClipHeight, 1, 0x22FFFFFF);
                        RenderUtils.fillRoundedRect(g, winX + winW - 5, barY, 2, barH, 1, colAccentDim);
                    }
                }
            }
        } else if (activeTab == 5) {
            int clipTop = py + 40;
            int clipBottom = py + WIN_H - 10;
            int clipHeight = clipBottom - clipTop;

            int totalContentH = 0;
            totalContentH += 30 * 4;
            totalContentH += 28;
            totalContentH += 26;

            int maxScroll = Math.max(0, totalContentH - clipHeight);
            if (customPlayerScrollY > maxScroll) customPlayerScrollY = maxScroll;
            if (customPlayerScrollY < 0) customPlayerScrollY = 0;

            g.enableScissor(cx, clipTop, cx + cw, clipBottom);
            cy -= customPlayerScrollY;

            cy = renderSlider(g, font, cx, cy, cw, "Size X", ModConfig.INSTANCE.playerSizeX, mx, my, 0, -1.0f, 3.0f);
            cy = renderSlider(g, font, cx, cy, cw, "Size Y", ModConfig.INSTANCE.playerSizeY, mx, my, 1, -1.0f, 3.0f);
            cy = renderSlider(g, font, cx, cy, cw, "Size Z", ModConfig.INSTANCE.playerSizeZ, mx, my, 2, -1.0f, 3.0f);
            cy = renderSlider(g, font, cx, cy, cw, "Spin Speed", ModConfig.INSTANCE.playerSpinSpeedY, mx, my, 7, -3.0f, 3.0f);

            int bx = cx;
            boolean bHover = (mx >= bx && mx < bx + 100 && my >= cy && my < cy + 22);
            RenderUtils.fillRoundedRect(g, bx, cy, 100, 22, 4, bHover ? colHover : 0x332E2E33);
            RenderUtils.drawGradientOutline(g, bx, cy, 100, 22, 4, bHover ? 0x88AAAAAA : 0x44666666, 0x22222222);
            g.text(font, "Reset", bx + 30, cy + 7, COL_TEXT);
            cy += 26;

            g.disableScissor();

            if (maxScroll > 0) {
                int scrollTrackX = cx + cw + 3;
                int scrollTrackY = clipTop;
                int scrollTrackH = clipHeight;
                int barH = Math.max(16, (int)((float)clipHeight / (float)totalContentH * clipHeight));
                int barY = scrollTrackY + (int)((float)customPlayerScrollY / (float)maxScroll * (scrollTrackH - barH));

                RenderUtils.fillRoundedRect(g, scrollTrackX, scrollTrackY, 3, scrollTrackH, 1, 0x22FFFFFF);
                RenderUtils.fillRoundedRect(g, scrollTrackX, barY, 3, barH, 1, colAccentDim);
            }
        } else if (activeTab == 8) {
            int clipTop = getCosmeticClipTop(py);
            int clipBottom = getCosmeticClipBottom(py, WIN_H);
            cosmeticSection.render(g, font, cx, clipTop, cw, clipBottom, mx, my, colAccent, colAccentDim, colHover);
        } else if (activeTab == 2) {
            int clipTop = py + 40;
            int clipBottom = py + WIN_H - 10;
            int clipHeight = clipBottom - clipTop;
            int hH = 22;

            int totalContentH = (hH + 4) * 2 + getRagnarockSectionHeight(hH) + getAutoRequeueSectionHeight(hH);
            if (dungeonCustomBlocksOpen) totalContentH += (ROW_H + 4) * 2;
            if (lagTimeLostOpen) totalContentH += (ROW_H + 4);
            int maxScroll = Math.max(0, totalContentH - clipHeight);
            if (dungeonScrollY > maxScroll) dungeonScrollY = maxScroll;
            if (dungeonScrollY < 0) dungeonScrollY = 0;

            g.enableScissor(cx - 2, clipTop, cx + cw + 4, clipBottom);
            cy -= dungeonScrollY;

            int h1Y = cy;
            boolean h1Hover = (mx >= cx && mx < cx + cw && my >= Math.max(h1Y, clipTop) && my < Math.min(h1Y + hH, clipBottom));
            RenderUtils.fillRoundedRect(g, cx, h1Y, cw, hH, 4, dungeonCustomBlocksOpen ? colHover : (h1Hover ? 0x44444455 : 0x2A2A2E55));
            RenderUtils.drawGradientOutline(g, cx, h1Y, cw, hH, 4, dungeonCustomBlocksOpen ? colAccent : 0x55888888, 0x22444444);

            g.text(font, (dungeonCustomBlocksOpen ? "▼ " : "▶ ") + "Custom Blocks (F7/M7)", cx + 8, h1Y + 7, COL_TEXT);

            boolean state = GhostBlockManager.isGhostBlocksEnabled;
            boolean dotHover = isHeaderDotClicked(mx, my, cx, h1Y, cw);
            RenderUtils.drawPillSwitch(g, cx, h1Y, cw, hH, state, dotHover, colAccent);

            cy += hH + 4;

            if (dungeonCustomBlocksOpen) {
                cy = renderToggle(g, font, cx + 10, cy, cw - 10, "Platform Block", GhostBlockManager.isPlatformGhostBlocksEnabled, mx, my, "Platform Block", "Toggles all custom blocks except glass pillars.");
                cy = renderToggle(g, font, cx + 10, cy, cw - 10, "Glass Pillar", GhostBlockManager.isGlassGhostBlocksEnabled, mx, my, "Glass Pillar", "Toggles only the glass pillar custom blocks.");
            }

            int h2Y = cy;
            boolean h2Hover = (mx >= cx && mx < cx + cw && my >= Math.max(h2Y, clipTop) && my < Math.min(h2Y + hH, clipBottom));
            RenderUtils.fillRoundedRect(g, cx, h2Y, cw, hH, 4, lagTimeLostOpen ? colHover : (h2Hover ? 0x44444455 : 0x2A2A2E55));
            RenderUtils.drawGradientOutline(g, cx, h2Y, cw, hH, 4, lagTimeLostOpen ? colAccent : 0x55888888, 0x22444444);

            g.text(font, (lagTimeLostOpen ? "▼ " : "▶ ") + "Time Lost to Lag", cx + 8, h2Y + 7, COL_TEXT);

            boolean lagState = ModConfig.INSTANCE.enableLagTimeLost;
            boolean dotHover2 = isHeaderDotClicked(mx, my, cx, h2Y, cw);
            RenderUtils.drawPillSwitch(g, cx, h2Y, cw, hH, lagState, dotHover2, colAccent);

            cy += hH + 4;

            if (lagTimeLostOpen) {
                cy = renderToggle(g, font, cx + 10, cy, cw - 10, "Send in Chat", ModConfig.INSTANCE.sendLagTimeLost, mx, my, null, null);
            }

            cy = renderRagnarockSection(g, font, cx, cy, cw, hH, clipTop, clipBottom, mx, my, colHover, colAccent);
            cy = renderAutoRequeueSection(g, font, cx, cy, cw, hH, clipTop, clipBottom, mx, my, colHover, colAccent);

            g.disableScissor();

            if (maxScroll > 0) {
                int scrollTrackX = cx + cw + 4;
                int scrollTrackY = clipTop;
                int scrollTrackW = 3;
                int scrollTrackH = clipHeight;

                RenderUtils.fillRoundedRect(g, scrollTrackX, scrollTrackY, scrollTrackW, scrollTrackH, 2, 0x22FFFFFF);
                int barH = Math.max(16, (int)((float)clipHeight / (float)totalContentH * scrollTrackH));
                int barY = scrollTrackY + (int)((float)dungeonScrollY / (float)maxScroll * (scrollTrackH - barH));
                RenderUtils.fillRoundedRect(g, scrollTrackX, barY, scrollTrackW, barH, 2, colAccent);
            }

        } else if (activeTab == 3) {
            int clipTop = py + 40;
            int clipBottom = py + WIN_H - 10;
            int clipHeight = clipBottom - clipTop;

            int totalContentH = 0;
            int hH = 22;
            totalContentH += hH + 4 + getRagnarockSectionHeight(hH);
            if (slayerCarryOpen) {
                totalContentH += (ROW_H + 4) * 2 + 44 + (ROW_H + 4);
            }

            int maxScroll = Math.max(0, totalContentH - clipHeight);
            if (slayerScrollY > maxScroll) slayerScrollY = maxScroll;
            if (slayerScrollY < 0) slayerScrollY = 0;

            g.enableScissor(cx - 2, clipTop, cx + cw + 4, clipBottom);
            cy -= slayerScrollY;

            int hY = cy;
            boolean hHover = (mx >= cx && mx < cx + cw && my >= Math.max(hY, clipTop) && my < Math.min(hY + hH, clipBottom));
            RenderUtils.fillRoundedRect(g, cx, hY, cw, hH, 4, slayerCarryOpen ? colHover : (hHover ? 0x44444455 : 0x2A2A2E55));
            RenderUtils.drawGradientOutline(g, cx, hY, cw, hH, 4, slayerCarryOpen ? colAccent : 0x55888888, 0x22444444);
            g.text(font, (slayerCarryOpen ? "▼ " : "▶ ") + "Slayer Carry Tracker", cx + 8, hY + 7, COL_TEXT);

            boolean slayerState = ModConfig.INSTANCE.enableSlayerCarry;
            RenderUtils.drawPillSwitch(g, cx, hY, cw, hH, slayerState, isHeaderDotClicked(mx, my, cx, hY, cw), colAccent);
            cy += hH + 4;

            if (slayerCarryOpen) {
                cy = renderToggle(g, font, cx + 10, cy, cw - 10, "Boss Spawn Notification", ModConfig.INSTANCE.enableBossSpawnHud, mx, my, null, null);
                cy = renderToggle(g, font, cx + 10, cy, cw - 10, "Auto Send Coords", ModConfig.INSTANCE.enableSlayerAutoCoords, mx, my, null, null);

                cy = renderGlowColorRow(
                        g, font, cx + 10, cy, cw - 10, clipTop, clipBottom,
                        "Slayer Glow", ModConfig.INSTANCE.enableSlayerGlow,
                        ModConfig.INSTANCE.slayerGlowColor, 0xFFFFC6F9,
                        COLOR_POPUP_SLAYER, colAccent, mx, my, null, null
                );

                RenderUtils.fillRoundedRect(g, cx + 10, cy, cw - 10, 40, 4, 0x11FFFFFF);
                g.text(font, "§7Commands:", cx + 16, cy + 4, COL_TEXT_DIM);
                g.text(font, "/wish slayer carry <player> <amount>", cx + 24, cy + 16, 0xFFBBBBBB);
                g.text(font, "/wish slayer stopcarry <player>", cx + 24, cy + 26, 0xFFBBBBBB);
                cy += 44;
            }

            cy = renderRagnarockSection(g, font, cx, cy, cw, hH, clipTop, clipBottom, mx, my, colHover, colAccent);

            g.disableScissor();

            if (maxScroll > 0) {
                int scrollTrackX = cx + cw + 4;
                int scrollTrackY = clipTop;
                int scrollTrackW = 3;
                int scrollTrackH = clipHeight;

                RenderUtils.fillRoundedRect(g, scrollTrackX, scrollTrackY, scrollTrackW, scrollTrackH, 2, 0x22FFFFFF);
                int barH = Math.max(16, (int)((float)clipHeight / (float)totalContentH * scrollTrackH));
                int barY = scrollTrackY + (int)((float)slayerScrollY / (float)maxScroll * (scrollTrackH - barH));
                RenderUtils.fillRoundedRect(g, scrollTrackX, barY, scrollTrackW, barH, 2, colAccent);
            }

        } else if (activeTab == 6) {
            int clipTop = py + 40;
            int clipBottom = py + WIN_H - 10;
            int clipHeight = clipBottom - clipTop;

            int hH = 22;
            int totalContentH = getMiningContentHeight(hH);

            int maxScroll = Math.max(0, totalContentH - clipHeight);
            if (miningScrollY > maxScroll) miningScrollY = maxScroll;
            if (miningScrollY < 0) miningScrollY = 0;

            g.enableScissor(cx, clipTop, cx + cw, clipBottom);
            cy -= miningScrollY;

            int hY = cy;
            boolean hHover = (mx >= cx && mx < cx + cw && my >= Math.max(hY, clipTop) && my < Math.min(hY + hH, clipBottom));
            RenderUtils.fillRoundedRect(g, cx, hY, cw, hH, 4, miningAutomatonOpen ? colHover : (hHover ? 0x44444455 : 0x2A2A2E55));
            RenderUtils.drawGradientOutline(g, cx, hY, cw, hH, 4, miningAutomatonOpen ? colAccent : 0x55888888, 0x22444444);
            g.text(font, (miningAutomatonOpen ? "▼ " : "▶ ") + "Automaton", cx + 8, hY + 7, COL_TEXT);

            boolean autoState = ModConfig.INSTANCE.enableMiningAutomaton;
            boolean dotHover = isHeaderDotClicked(mx, my, cx, hY, cw);
            RenderUtils.drawPillSwitch(g, cx, hY, cw, hH, autoState, dotHover, colAccent);
            cy += hH + 4;

            if (miningAutomatonOpen) {
                cy = renderToggle(g, font, cx + 10, cy, cw - 10, "Tracker HUD", ModConfig.INSTANCE.enableAutomatonTracker, mx, my, "Tracker HUD", "Toggle on-screen Automaton Tracker overlay");
                cy = renderToggle(g, font, cx + 10, cy, cw - 10, "City Tracker", ModConfig.INSTANCE.enablePrecursorCityScanner, mx, my, "City Tracker", "Locate and show waypoint to Precursor City");
                cy = renderSlider(g, font, cx + 10, cy, cw - 10, "Pause Timeout", (float) ModConfig.INSTANCE.automatonPauseTimeout, mx, my, 10, 1.0f, 20.0f);

                cy = renderGlowColorRow(
                        g, font, cx + 10, cy, cw - 10, clipTop, clipBottom,
                        "Automaton Glow", ModConfig.INSTANCE.enableAutomatonGlow,
                        ModConfig.INSTANCE.automatonGlowColor, 0xFFFFFFFF,
                        COLOR_POPUP_AUTOMATON, colAccent, mx, my, null, null
                );
            }

            int mhY = cy;
            boolean mhHover = (mx >= cx && mx < cx + cw && my >= Math.max(mhY, clipTop) && my < Math.min(mhY + hH, clipBottom));
            RenderUtils.fillRoundedRect(g, cx, mhY, cw, hH, 4, miningMineshaftOpen ? colHover : (mhHover ? 0x44444455 : 0x2A2A2E55));
            RenderUtils.drawGradientOutline(g, cx, mhY, cw, hH, 4, miningMineshaftOpen ? colAccent : 0x55888888, 0x22444444);
            g.text(font, (miningMineshaftOpen ? "▼ " : "▶ ") + "Mineshaft Portal", cx + 8, mhY + 7, COL_TEXT);

            boolean portalState = ModConfig.INSTANCE.enableMineshaftPortalGlow;
            boolean mDotHover = isHeaderDotClicked(mx, my, cx, mhY, cw);
            RenderUtils.drawPillSwitch(g, cx, mhY, cw, hH, portalState, mDotHover, colAccent);
            cy += hH + 4;

            if (miningMineshaftOpen) {
                cy = renderGlowColorRow(
                        g, font, cx + 10, cy, cw - 10, clipTop, clipBottom,
                        "Portal Glow", ModConfig.INSTANCE.enableMineshaftPortalGlow,
                        ModConfig.INSTANCE.mineshaftPortalGlowColor, 0xFFAA55FF,
                        COLOR_POPUP_MINESHAFT_PORTAL, colAccent, mx, my,
                        "Mineshaft Portal Glow", "Highlights Glacite Mineshaft Portals with a customizable 3D glow frame."
                );
            }

            cy = miningAbilitySection.render(g, font, cx, cy, cw, hH, ROW_H, clipTop, clipBottom, mx, my, colAccent, colHover);

            g.disableScissor();

            if (maxScroll > 0) {
                int scrollTrackX = cx + cw + 3;
                int scrollTrackY = clipTop;
                int scrollTrackH = clipHeight;
                int barH = Math.max(16, (int)((float)clipHeight / (float)totalContentH * clipHeight));
                int barY = scrollTrackY + (int)((float)miningScrollY / (float)maxScroll * (scrollTrackH - barH));

                RenderUtils.fillRoundedRect(g, scrollTrackX, scrollTrackY, 3, scrollTrackH, 1, 0x22FFFFFF);
                RenderUtils.fillRoundedRect(g, scrollTrackX, barY, 3, barH, 1, colAccentDim);
            }

        } else if (activeTab == 7) {
            int clipTop = py + 40;
            int clipBottom = py + WIN_H - 10;
            int clipHeight = clipBottom - clipTop;

            activeDropOptions = new String[0];
            int hH = 22;
            int totalContentH = getVisualContentHeight(hH);

            int maxScroll = Math.max(0, totalContentH - clipHeight);
            if (visualScrollY > maxScroll) visualScrollY = maxScroll;
            if (visualScrollY < 0) visualScrollY = 0;

            g.enableScissor(cx, clipTop, cx + cw, clipBottom);
            cy -= visualScrollY;

            int hY = cy;
            boolean hHover = (mx >= cx && mx < cx + cw && my >= Math.max(hY, clipTop) && my < Math.min(hY + hH, clipBottom));
            RenderUtils.fillRoundedRect(g, cx, hY, cw, hH, 4, lyricsSectionOpen ? colHover : (hHover ? 0x44444455 : 0x2A2A2E55));
            RenderUtils.drawGradientOutline(g, cx, hY, cw, hH, 4, lyricsSectionOpen ? colAccent : 0x55888888, 0x22444444);
            g.text(font, (lyricsSectionOpen ? "▼ " : "▶ ") + "3D Lyrics", cx + 8, hY + 7, COL_TEXT);

            boolean lyricsState = ModConfig.INSTANCE.enableLyrics;
            if (LyricsManager.hasSyncedLyrics()) {
                String badge = "• Synced";
                int badgeW = font.width(badge);
                g.text(font, badge, cx + cw - RenderUtils.PILL_W - 16 - badgeW, hY + 7, 0xFF44EE88);
            }
            boolean dotHover = isHeaderDotClicked(mx, my, cx, hY, cw);
            RenderUtils.drawPillSwitch(g, cx, hY, cw, hH, lyricsState, dotHover, colAccent);
            cy += hH + 4;

            if (lyricsSectionOpen) {
                int cardH = 46;
                int cardY = cy;
                RenderUtils.fillRoundedRect(g, cx + 10, cardY, cw - 10, cardH, 5, 0x33181822);
                RenderUtils.drawGradientOutline(g, cx + 10, cardY, cw - 10, cardH, 5, 0x44665588, 0x11000000);

                String nowTitle = LyricsManager.getCurrentTitle();
                if (nowTitle.isEmpty()) nowTitle = "No song playing";
                String nowArtist = LyricsManager.getCurrentArtist();
                if (nowArtist.isEmpty()) nowArtist = "Open Spotify, YouTube Music or Deezer";

                long pos = LyricsManager.getProgressMs();
                long dur = LyricsManager.getDurationMs();
                long posSec = (pos / 1000) % 60;
                long posMin = (pos / 1000) / 60;
                long durSec = (dur / 1000) % 60;
                long durMin = (dur / 1000) / 60;
                String timeStr = String.format("%d:%02d / %d:%02d", posMin, posSec, durMin, durSec);

                boolean synced = LyricsManager.hasSyncedLyrics();
                boolean fetching = LyricsManager.isFetchingLyrics();
                boolean hasTrack = !nowTitle.equals("No song playing") && !nowTitle.isEmpty();

                String syncText;
                int syncCol;
                if (synced) {
                    int lines = LyricsManager.getLyricsLineCount();
                    syncText = "• Lyrics synced" + (lines > 0 ? " (" + lines + " lines)" : "");
                    syncCol = 0xFF44EE88;
                } else if (fetching) {
                    syncText = "○ Searching lyrics...";
                    syncCol = 0xFFFFAA00;
                } else if (hasTrack) {
                    syncText = "○ No synced lyrics found";
                    syncCol = 0xFFFF6666;
                } else {
                    syncText = "○ Waiting for music player";
                    syncCol = 0xFFAAAAAA;
                }

                int maxTextW = cw - 30;
                String dispTitle = font.plainSubstrByWidth("♪  " + nowTitle, maxTextW);
                String dispArtist = font.plainSubstrByWidth(nowArtist, maxTextW);

                g.text(font, dispTitle, cx + 18, cardY + 5, 0xFFFFFFFF);
                g.text(font, "§7" + dispArtist, cx + 18, cardY + 16, COL_TEXT_DIM);
                g.text(font, syncText + (dur > 0 ? "  §8" + timeStr : ""), cx + 18, cardY + 28, syncCol);

                if (dur > 0) {
                    float prog = Math.max(0f, Math.min(1f, (float) pos / dur));
                    int pBarW = cw - 14;
                    int fillW = (int) (prog * (pBarW - 4));
                    g.fill(cx + 12, cardY + cardH - 2, cx + 12 + (pBarW - 4), cardY + cardH - 1, 0x33FFFFFF);
                    g.fill(cx + 12, cardY + cardH - 2, cx + 12 + fillW, cardY + cardH - 1, colAccent);
                }
                cy += cardH + 6;

                int provY = cy;
                cy = renderVisualDropdownRow(g, font, cx, cy, cw, clipTop, clipBottom, "Music Provider", MUSIC_PROVIDER_OPTIONS, getMusicProviderIndex(), 1, mx, my, colHover, colAccent);
                if ("YTM".equalsIgnoreCase(ModConfig.INSTANCE.musicProvider)) {
                    int pBtnX = cx + cw - VISUAL_DROP_W - 10;
                    int pairBtnW = 60;
                    int pairBtnX = pBtnX - pairBtnW - 6;
                    boolean pairBtnHover = (mx >= pairBtnX && mx < pairBtnX + pairBtnW && my >= provY + 2 && my < provY + ROW_H - 2 && my >= clipTop && my <= clipBottom);
                    int pairBg = pairBtnHover ? 0xDD1DB954 : 0xAA1DB954;
                    RenderUtils.fillRoundedRect(g, pairBtnX, provY + 2, pairBtnW, ROW_H - 4, 3, pairBg);
                    RenderUtils.drawGradientOutline(g, pairBtnX, provY + 2, pairBtnW, ROW_H - 4, 3, pairBtnHover ? 0xFFFFFFFF : 0x88FFFFFF, 0x22000000);
                    String pairLabel = "Pair";
                    g.text(font, pairLabel, pairBtnX + (pairBtnW - font.width(pairLabel)) / 2, provY + 6, 0xFFFFFFFF);
                    if (pairBtnHover) {
                        hoveredTooltipTitle = "Pair YouTube Music API";
                        hoveredTooltipDesc = "Connects to YouTube Music Desktop App via companion API (Port 9863).";
                    }
                }

                int modeIdx = (ModConfig.INSTANCE.lyricsMode == 1) ? 1 : 0;
                cy = renderVisualDropdownRow(g, font, cx, cy, cw, clipTop, clipBottom, "Show", LYRICS_SHOW_OPTIONS, modeIdx, 2, mx, my, colHover, colAccent);

                boolean colorRowHover = (mx >= cx + 10 && mx < cx + cw && my >= Math.max(cy, clipTop) && my < Math.min(cy + ROW_H, clipBottom));
                RenderUtils.fillRoundedRect(g, cx + 10, cy, cw - 10, ROW_H, 4, colorRowHover ? 0x443A3A42 : 0x2A2A2E33);
                RenderUtils.drawGradientOutline(g, cx + 10, cy, cw - 10, ROW_H, 4, openColorPopupTarget == COLOR_POPUP_LYRICS ? colAccent : (colorRowHover ? 0x66888888 : 0x33555555), 0x22222222);
                g.text(font, "Color", cx + 18, cy + 7, COL_TEXT);

                int curColorInt = parseHex(ModConfig.INSTANCE.lyricsColor, 0xFFFFFFFF);
                float safeAlpha = Float.isNaN(ModConfig.INSTANCE.lyricsAlpha) ? 1.0f : Math.max(0.0f, Math.min(1.0f, ModConfig.INSTANCE.lyricsAlpha));
                int lyricsPreviewArgb = (Math.round(safeAlpha * 255.0f) << 24) | (curColorInt & 0x00FFFFFF);
                int rowSwatchX = computeColorSwatchX(cx + 10, cw - 10, false);
                int rowSwatchY = cy + (ROW_H - SWATCH_H) / 2;
                renderColorSwatchButton(g, rowSwatchX, rowSwatchY, lyricsPreviewArgb, openColorPopupTarget == COLOR_POPUP_LYRICS, true, colAccent, mx, my);
                cy += ROW_H + 4;

                int syncOffsetMs = com.wish.client.features.visual.LyricsManager.clampSyncOffsetMs(ModConfig.INSTANCE.lyricsSyncOffsetMs);
                String syncPrefix = syncOffsetMs > 0 ? "+" : "";
                String syncLabel = "Sync Offset: \u00A7e" + syncPrefix + syncOffsetMs + "ms";
                cy = renderSlider(
                        g, font, cx + 10, cy, cw - 10, syncLabel, syncOffsetMs, mx, my, 26,
                        com.wish.client.features.visual.LyricsManager.MIN_SYNC_OFFSET_MS,
                        com.wish.client.features.visual.LyricsManager.MAX_SYNC_OFFSET_MS
                );

                int noteY = cy;
                RenderUtils.fillRoundedRect(g, cx + 10, noteY, cw - 10, 24, 4, 0x22111116);
                RenderUtils.drawGradientOutline(g, cx + 10, noteY, cw - 10, 24, 4, 0x44666666, 0x22222222);
                g.text(font, "§7Supports §fSpotify, YouTube Music §7& §fDeezer", cx + 18, noteY + 8, COL_TEXT_DIM);
                cy += 24 + 6;
            }

            int timeHY = cy;
            boolean timeHHover = (mx >= cx && mx < cx + cw && my >= Math.max(timeHY, clipTop) && my < Math.min(timeHY + hH, clipBottom));
            RenderUtils.fillRoundedRect(g, cx, timeHY, cw, hH, 4, timeChangerSectionOpen ? colHover : (timeHHover ? 0x44444455 : 0x2A2A2E55));
            RenderUtils.drawGradientOutline(g, cx, timeHY, cw, hH, 4, timeChangerSectionOpen ? colAccent : 0x55888888, 0x22444444);
            g.text(font, (timeChangerSectionOpen ? "▼ " : "▶ ") + "Time Changer", cx + 8, timeHY + 7, COL_TEXT);

            boolean timeState = ModConfig.INSTANCE.enableCustomTime;
            boolean timeDotHover = isHeaderDotClicked(mx, my, cx, timeHY, cw);
            RenderUtils.drawPillSwitch(g, cx, timeHY, cw, hH, timeState, timeDotHover, colAccent);
            cy += hH + 4;

            if (timeChangerSectionOpen) {
                String timeFormatted = com.wish.client.features.visual.TimeManager.formatTime(ModConfig.INSTANCE.customTimeTicks);
                String sliderTitle = "Custom Time: §e" + timeFormatted + " §7(" + ModConfig.INSTANCE.customTimeTicks + " ticks)";
                cy = renderSlider(g, font, cx + 10, cy, cw - 10, sliderTitle, ModConfig.INSTANCE.customTimeTicks / 24000.0f, mx, my, 14, 0.0f, 1.0f);

                cy = renderToggle(g, font, cx + 10, cy, cw - 10, "Freeze Time", ModConfig.INSTANCE.customTimeFrozen, mx, my, "Freeze Time", "Locks client time at this exact moment vs letting time advance naturally");
            }

            int weatherHY = cy;
            boolean weatherHHover = (mx >= cx && mx < cx + cw && my >= Math.max(weatherHY, clipTop) && my < Math.min(weatherHY + hH, clipBottom));
            RenderUtils.fillRoundedRect(g, cx, weatherHY, cw, hH, 4, weatherChangerSectionOpen ? colHover : (weatherHHover ? 0x44444455 : 0x2A2A2E55));
            RenderUtils.drawGradientOutline(g, cx, weatherHY, cw, hH, 4, weatherChangerSectionOpen ? colAccent : 0x55888888, 0x22444444);
            g.text(font, (weatherChangerSectionOpen ? "▼ " : "▶ ") + "Weather Changer", cx + 8, weatherHY + 7, COL_TEXT);

            boolean weatherState = ModConfig.INSTANCE.enableCustomWeather;
            boolean weatherDotHover = isHeaderDotClicked(mx, my, cx, weatherHY, cw);
            RenderUtils.drawPillSwitch(g, cx, weatherHY, cw, hH, weatherState, weatherDotHover, colAccent);
            cy += hH + 4;

            if (weatherChangerSectionOpen) {
                int wMode = com.wish.client.features.visual.WeatherManager.getMode();
                cy = renderVisualDropdownRow(g, font, cx, cy, cw, clipTop, clipBottom, "Weather Type", com.wish.client.features.visual.WeatherManager.MODE_NAMES, wMode, 3, mx, my, colHover, colAccent);

                float wCount = com.wish.client.features.visual.WeatherManager.getCount();
                cy = renderPercentSlider(g, font, cx + 10, cy, cw - 10, "Count", wCount, mx, my, 0.1f, 3.0f);

                float wSize = com.wish.client.features.visual.WeatherManager.getSize();
                cy = renderPercentSlider(g, font, cx + 10, cy, cw - 10, "Size", wSize, mx, my, 0.25f, 2.5f);

                boolean windOn = com.wish.client.features.visual.WeatherManager.isWindEnabled();
                String windLabel = windOn ? ("Wind (§e" + com.wish.client.features.visual.WeatherManager.getWindDirectionLabel() + "§r)") : "Wind";
                cy = renderToggle(g, font, cx + 10, cy, cw - 10, windLabel, windOn, mx, my, "Dynamic Wind", "Slants rain & swirls snow with wind that shifts direction smoothly over time.");

                if (windOn) {
                    float windStr = com.wish.client.features.visual.WeatherManager.getWindStrength();
                    cy = renderPercentSlider(g, font, cx + 10, cy, cw - 10, "Wind Force", windStr, mx, my, 0.25f, 2.0f);
                }
                cy = renderToggle(g, font, cx + 10, cy, cw - 10, "Through Walls", com.wish.client.features.visual.WeatherManager.isThroughWalls(), mx, my, "Through Walls", "Lets custom rain and snow fall through roofs, ceilings, and walls.");
            }

            int skyHY = cy;
            boolean skyHHover = (mx >= cx && mx < cx + cw && my >= Math.max(skyHY, clipTop) && my < Math.min(skyHY + hH, clipBottom));
            RenderUtils.fillRoundedRect(g, cx, skyHY, cw, hH, 4, customSkySectionOpen ? colHover : (skyHHover ? 0x44444455 : 0x2A2A2E55));
            RenderUtils.drawGradientOutline(g, cx, skyHY, cw, hH, 4, customSkySectionOpen ? colAccent : 0x55888888, 0x22444444);
            g.text(font, (customSkySectionOpen ? "▼ " : "▶ ") + "Custom Sky", cx + 8, skyHY + 7, COL_TEXT);

            boolean skyState = ModConfig.INSTANCE.enableCustomSky;
            boolean skyDotHover = isHeaderDotClicked(mx, my, cx, skyHY, cw);
            RenderUtils.drawPillSwitch(g, cx, skyHY, cw, hH, skyState, skyDotHover, colAccent);
            cy += hH + 4;

            if (customSkySectionOpen) {
                int skyModeIdx = Math.max(0, Math.min(com.wish.client.features.visual.CustomSkyManager.MODE_NAMES.length - 1, ModConfig.INSTANCE.customSkyMode));
                cy = renderVisualDropdownRow(g, font, cx, cy, cw, clipTop, clipBottom, "Sky Background", com.wish.client.features.visual.CustomSkyManager.MODE_NAMES, skyModeIdx, 4, mx, my, colHover, colAccent);

                cy = renderToggle(g, font, cx + 10, cy, cw - 10, "Show Stars", ModConfig.INSTANCE.customSkyShowStars, mx, my, "Show Stars", "Renders bright stars in the custom sky.");
                cy = renderToggle(g, font, cx + 10, cy, cw - 10, "Show Sun & Moon", ModConfig.INSTANCE.customSkyShowSunMoon, mx, my, "Show Sun & Moon", "Keeps the sun and moon visible in the custom sky.");
                cy = renderToggle(g, font, cx + 10, cy, cw - 10, "Slow Rotation", ModConfig.INSTANCE.customSkyRotate, mx, my, "Slow Rotation", "Gently rotates the custom sky dome over time.");
            }

            int opsHY = cy;
            boolean opsHHover = (mx >= cx && mx < cx + cw && my >= Math.max(opsHY, clipTop) && my < Math.min(opsHY + hH, clipBottom));
            RenderUtils.fillRoundedRect(g, cx, opsHY, cw, hH, 4, otherPlayersSizeSectionOpen ? colHover : (opsHHover ? 0x44444455 : 0x2A2A2E55));
            RenderUtils.drawGradientOutline(g, cx, opsHY, cw, hH, 4, otherPlayersSizeSectionOpen ? colAccent : 0x55888888, 0x22444444);
            g.text(font, (otherPlayersSizeSectionOpen ? "▼ " : "▶ ") + "Smol People", cx + 8, opsHY + 7, COL_TEXT);

            boolean opsState = ModConfig.INSTANCE.enableOtherPlayersSize;
            boolean opsDotHover = isHeaderDotClicked(mx, my, cx, opsHY, cw);
            RenderUtils.drawPillSwitch(g, cx, opsHY, cw, hH, opsState, opsDotHover, colAccent);
            cy += hH + 4;

            if (otherPlayersSizeSectionOpen) {
                cy = renderToggle(g, font, cx + 10, cy, cw - 10, "Include Yourself", ModConfig.INSTANCE.smolPeopleIncludeSelf, mx, my, "Include Yourself", "Also renders your own player with SmolPeople sizing.");
            }

            cy = wordReplacerSection.renderHeader(g, font, cx, cy, cw, hH, mx, my, clipTop, clipBottom, colHover, colAccent, COL_TEXT, COL_OFF);
            if (wordReplacerSection.isOpen()) {
                cy = renderToggle(g, font, cx + 10, cy, cw - 10, "Whole Word", com.wish.client.features.visual.WordReplacerManager.isWholeWord(), mx, my, "Match Whole Word", "Only replaces complete words (e.g. 'cat' will not affect 'catch').");
                cy = renderToggle(g, font, cx + 10, cy, cw - 10, "Case Sensitive", com.wish.client.features.visual.WordReplacerManager.isCaseSensitive(), mx, my, "Case Sensitive", "Requires exact uppercase/lowercase match when replacing words.");
                cy = wordReplacerSection.renderBody(
                        g, font, cx + 10, cy, cw - 10, mx, my, clipTop, clipBottom,
                        colAccent, COL_TEXT, COL_TEXT_DIM, COL_OFF
                );
            }
            if (wordReplacerSection.getHoveredTooltipTitle() != null) {
                hoveredTooltipTitle = wordReplacerSection.getHoveredTooltipTitle();
                hoveredTooltipDesc = wordReplacerSection.getHoveredTooltipDesc();
            }

            cy = viewmodelSection.render(g, font, cx, cy, cw, hH, clipTop, clipBottom, mx, my, colHover, colAccent);
            if (viewmodelSection.getHoveredTitle() != null) {
                hoveredTooltipTitle = viewmodelSection.getHoveredTitle();
                hoveredTooltipDesc = viewmodelSection.getHoveredDesc();
            }

            g.disableScissor();
            renderVisualDropdownPopup(g, font, mx, my, colHover, colAccent);

            if (maxScroll > 0) {
                int scrollTrackX = cx + cw + 3;
                int scrollTrackY = clipTop;
                int scrollTrackH = clipHeight;
                int barH = Math.max(16, (int)((float)clipHeight / (float)totalContentH * clipHeight));
                int barY = scrollTrackY + (int)((float)visualScrollY / (float)maxScroll * (scrollTrackH - barH));

                RenderUtils.fillRoundedRect(g, scrollTrackX, scrollTrackY, 3, scrollTrackH, 1, 0x22FFFFFF);
                RenderUtils.fillRoundedRect(g, scrollTrackX, barY, 3, barH, 1, colAccentDim);
            }

        } else if (activeTab == 9) {
            int clipTop = py + 40;
            int clipBottom = py + WIN_H - 10;
            int clipHeight = clipBottom - clipTop;

            int hH = 22;
            int totalContentH = (hH + 4) * 4 + getKuudraKeySectionHeight(hH) + getKuudraPfSectionHeight(hH) + getKuudraPfHighlightSectionHeight(hH) + getRagnarockSectionHeight(hH) + getAutoRequeueSectionHeight(hH);
            if (kuudraLavaSectionOpen) {
                totalContentH += (ROW_H + 4);
            }
            if (kuudraLagSectionOpen) {
                totalContentH += (ROW_H + 4);
            }
            if (kuudraRadarSectionOpen) {
                totalContentH += (ROW_H + 4) * 3;
            }
            if (kuudraRendSectionOpen) {
                totalContentH += (ROW_H + 4) * 2 + (hH + 4) * 2;
                if (kuudraPullTimerOpen) {
                    totalContentH += (ROW_H + 4) + 30;
                }
                if (kuudraBoneSpotOpen) {
                    totalContentH += (ROW_H + 4) + 30;
                }
            }

            int maxScroll = Math.max(0, totalContentH - clipHeight);
            if (kuudraScrollY > maxScroll) kuudraScrollY = maxScroll;
            if (kuudraScrollY < 0) kuudraScrollY = 0;

            g.enableScissor(cx - 2, clipTop, cx + cw + 4, clipBottom);
            cy -= kuudraScrollY;

            int lavaHY = cy;
            boolean lavaHHover = (mx >= cx && mx < cx + cw && my >= Math.max(lavaHY, clipTop) && my < Math.min(lavaHY + hH, clipBottom));
            RenderUtils.fillRoundedRect(g, cx, lavaHY, cw, hH, 4, kuudraLavaSectionOpen ? colHover : (lavaHHover ? 0x44444455 : 0x2A2A2E55));
            RenderUtils.drawGradientOutline(g, cx, lavaHY, cw, hH, 4, kuudraLavaSectionOpen ? colAccent : 0x55888888, 0x22444444);
            g.text(font, (kuudraLavaSectionOpen ? "▼ " : "▶ ") + "Translucent Lava", cx + 8, lavaHY + 7, COL_TEXT);

            RenderUtils.drawPillSwitch(g, cx, lavaHY, cw, hH, ModConfig.INSTANCE.enableKuudraTranslucentLava, isHeaderDotClicked(mx, my, cx, lavaHY, cw), colAccent);
            cy += hH + 4;

            if (kuudraLavaSectionOpen) {
                boolean colorRowHover = (mx >= cx + 10 && mx < cx + cw && my >= Math.max(cy, clipTop) && my < Math.min(cy + ROW_H, clipBottom));
                RenderUtils.fillRoundedRect(g, cx + 10, cy, cw - 10, ROW_H, 4, colorRowHover ? 0x443A3A42 : 0x2A2A2E33);
                RenderUtils.drawGradientOutline(g, cx + 10, cy, cw - 10, ROW_H, 4, openColorPopupTarget == COLOR_POPUP_KUUDRA_LAVA ? colAccent : (colorRowHover ? 0x66888888 : 0x33555555), 0x22222222);
                g.text(font, "Water Color & Opacity", cx + 18, cy + 7, COL_TEXT);
                if (colorRowHover) {
                    hoveredTooltipTitle = "Water Color & Opacity";
                    hoveredTooltipDesc = "Customize the color and translucency of the water replacing lava.";
                }

                int lavaPreviewArgb = KuudraManager.getTranslucentLavaArgb();
                int rowSwatchX = computeColorSwatchX(cx + 10, cw - 10, false);
                int rowSwatchY = cy + (ROW_H - SWATCH_H) / 2;
                renderColorSwatchButton(g, rowSwatchX, rowSwatchY, lavaPreviewArgb, openColorPopupTarget == COLOR_POPUP_KUUDRA_LAVA, true, colAccent, mx, my);
                cy += ROW_H + 4;
            }

            int lagHY = cy;
            boolean lagHHover = (mx >= cx && mx < cx + cw && my >= Math.max(lagHY, clipTop) && my < Math.min(lagHY + hH, clipBottom));
            RenderUtils.fillRoundedRect(g, cx, lagHY, cw, hH, 4, kuudraLagSectionOpen ? colHover : (lagHHover ? 0x44444455 : 0x2A2A2E55));
            RenderUtils.drawGradientOutline(g, cx, lagHY, cw, hH, 4, kuudraLagSectionOpen ? colAccent : 0x55888888, 0x22444444);
            g.text(font, (kuudraLagSectionOpen ? "▼ " : "▶ ") + "Time Lost to Lag", cx + 8, lagHY + 7, COL_TEXT);
            RenderUtils.drawPillSwitch(g, cx, lagHY, cw, hH, ModConfig.INSTANCE.enableKuudraLagTracker, isHeaderDotClicked(mx, my, cx, lagHY, cw), colAccent);
            cy += hH + 4;

            if (kuudraLagSectionOpen) {
                cy = renderToggle(
                        g, font, cx + 10, cy, cw - 10, "Send in Party Chat", ModConfig.INSTANCE.sendKuudraLagTimeLost, mx, my,
                        "Send in Party Chat", "Posts total time lost to server/TPS lag in /pc when the Kuudra run ends."
                );
            }

            int radarHY = cy;
            boolean radarHHover = (mx >= cx && mx < cx + cw && my >= Math.max(radarHY, clipTop) && my < Math.min(radarHY + hH, clipBottom));
            RenderUtils.fillRoundedRect(g, cx, radarHY, cw, hH, 4, kuudraRadarSectionOpen ? colHover : (radarHHover ? 0x44444455 : 0x2A2A2E55));
            RenderUtils.drawGradientOutline(g, cx, radarHY, cw, hH, 4, kuudraRadarSectionOpen ? colAccent : 0x55888888, 0x22444444);
            g.text(font, (kuudraRadarSectionOpen ? "▼ " : "▶ ") + "Kuudra Map", cx + 8, radarHY + 7, COL_TEXT);
            RenderUtils.drawPillSwitch(g, cx, radarHY, cw, hH, ModConfig.INSTANCE.enableKuudraRadar, isHeaderDotClicked(mx, my, cx, radarHY, cw), colAccent);
            cy += hH + 4;

            if (kuudraRadarSectionOpen) {
                cy = renderToggle(
                        g, font, cx + 10, cy, cw - 10, "Vanilla Head Marker", ModConfig.INSTANCE.kuudraRadarVanillaMarker, mx, my,
                        "Vanilla Head Marker", "Uses a colored directional marker instead of player skin heads."
                );
                cy = renderToggle(
                        g, font, cx + 10, cy, cw - 10, "Animate Player Heads", ModConfig.INSTANCE.kuudraRadarAnimateHeads, mx, my,
                        "Animate Player Heads", "Smoothly interpolates player movement and rotates head icons with facing direction."
                );
                cy = renderToggle(
                        g, font, cx + 10, cy, cw - 10, "Show Player Names", ModConfig.INSTANCE.kuudraRadarShowNames, mx, my,
                        "Show Player Names", "Displays teammate names beneath their head icons on the map."
                );
            }

            int rendHY = cy;
            boolean rendHHover = (mx >= cx && mx < cx + cw && my >= Math.max(rendHY, clipTop) && my < Math.min(rendHY + hH, clipBottom));
            RenderUtils.fillRoundedRect(g, cx, rendHY, cw, hH, 4, kuudraRendSectionOpen ? colHover : (rendHHover ? 0x44444455 : 0x2A2A2E55));
            RenderUtils.drawGradientOutline(g, cx, rendHY, cw, hH, 4, kuudraRendSectionOpen ? colAccent : 0x55888888, 0x22444444);
            g.text(font, (kuudraRendSectionOpen ? "▼ " : "▶ ") + "Rend Kuudra T5", cx + 8, rendHY + 7, COL_TEXT);
            RenderUtils.drawPillSwitch(g, cx, rendHY, cw, hH, ModConfig.INSTANCE.enableRendDebugger, isHeaderDotClicked(mx, my, cx, rendHY, cw), colAccent);
            cy += hH + 4;

            if (kuudraRendSectionOpen) {
                cy = renderToggle(
                        g, font, cx + 10, cy, cw - 10, "Only in Kuudra", ModConfig.INSTANCE.rendOnlyInKuudra, mx, my,
                        "Only in Kuudra", "Only tracks Bonemerang and Pull Timer inside Kuudra. Disable to test anywhere."
                );
                cy = renderToggle(
                        g, font, cx + 10, cy, cw - 10, "Rend P4 HUD & Tips", ModConfig.INSTANCE.enableRendDebugHud, mx, my,
                        "Rend P4 HUD & Tips", "Toggles live Kuudra P4 HUD, setup buffs (Reaper/Rag/SOTB/Tox/Terror/Pet) & improvement tips."
                );

                int ptHY = cy;
                boolean ptHHover = (mx >= cx + 10 && mx < cx + cw && my >= Math.max(ptHY, clipTop) && my < Math.min(ptHY + hH, clipBottom));
                RenderUtils.fillRoundedRect(g, cx + 10, ptHY, cw - 10, hH, 4, kuudraPullTimerOpen ? colHover : (ptHHover ? 0x44444455 : 0x2A2A2E55));
                RenderUtils.drawGradientOutline(g, cx + 10, ptHY, cw - 10, hH, 4, kuudraPullTimerOpen ? colAccent : 0x55888888, 0x22444444);
                g.text(font, (kuudraPullTimerOpen ? "▼ " : "▶ ") + "Pull Timer (0% -> 100%)", cx + 18, ptHY + 7, COL_TEXT);
                RenderUtils.drawPillSwitch(g, cx + 10, ptHY, cw - 10, hH, ModConfig.INSTANCE.rendPullCue, isHeaderDotClicked(mx, my, cx + 10, ptHY, cw - 10), colAccent);
                if (ptHHover) {
                    hoveredTooltipTitle = "Pull Timer (0% -> 100%)";
                    hoveredTooltipDesc = "Fills 0% -> 100% after throwing Bonemerang and displays your custom pull text + ding at 100%.";
                }
                cy += hH + 4;

                if (kuudraPullTimerOpen) {
                    boolean textHover = (mx >= cx + 20 && mx < cx + cw && my >= Math.max(cy, clipTop) && my < Math.min(cy + ROW_H, clipBottom));
                    RenderUtils.fillRoundedRect(g, cx + 20, cy, cw - 20, ROW_H, 4, pullTextInputFocused ? 0x553A3A50 : (textHover ? 0x443A3A42 : 0x2A2A2E33));
                    RenderUtils.drawGradientOutline(g, cx + 20, cy, cw - 20, ROW_H, 4, pullTextInputFocused ? colAccent : (textHover ? 0x66888888 : 0x33555555), 0x22222222);
                    g.text(font, "Pull Text", cx + 28, cy + 7, COL_TEXT);
                    String curPullText = ModConfig.INSTANCE.rendPullCueText != null ? ModConfig.INSTANCE.rendPullCueText : "PULL NOW!";
                    String displayPull = pullTextInputFocused && (System.currentTimeMillis() / 500) % 2 == 0 ? curPullText + "_" : curPullText;
                    int boxW = 130;
                    int boxX = cx + cw - boxW - 8;
                    RenderUtils.fillRoundedRect(g, boxX, cy + 3, boxW, ROW_H - 6, 3, 0x66121218);
                    RenderUtils.drawGradientOutline(g, boxX, cy + 3, boxW, ROW_H - 6, 3, pullTextInputFocused ? colAccent : 0x44777777, 0x22222222);
                    g.text(font, displayPull, boxX + 6, cy + 7, 0xFF55FF55);
                    if (textHover) {
                        hoveredTooltipTitle = "Pull Text";
                        hoveredTooltipDesc = "Click and type the text displayed when the Pull Timer reaches 100%.";
                    }
                    cy += ROW_H + 4;

                    int livePing = com.wish.client.features.ServerPingTracker.getPingMs();
                    String autoPingLabel = livePing >= 0 ? "Auto Ping (Server) (" + livePing + "ms)" : "Auto Ping (Server)";
                    boolean autoPingHover = (mx >= cx + 20 && mx < cx + cw && my >= Math.max(cy, clipTop) && my < Math.min(cy + ROW_H, clipBottom));
                    RenderUtils.fillRoundedRect(g, cx + 20, cy, cw - 20, ROW_H, 4, autoPingHover ? 0x443A3A42 : 0x2A2A2E33);
                    RenderUtils.drawGradientOutline(g, cx + 20, cy, cw - 20, ROW_H, 4, autoPingHover ? 0x66888888 : 0x33555555, 0x22222222);
                    g.text(font, autoPingLabel, cx + 28, cy + 7, COL_TEXT);
                    RenderUtils.drawPillSwitch(g, cx + 20, cy, cw - 20, ROW_H, ModConfig.INSTANCE.rendPullAutoPing, autoPingHover, colAccent);
                    if (autoPingHover) {
                        hoveredTooltipTitle = "Auto Ping (Server)";
                        hoveredTooltipDesc = "Automatically adjusts Pull Timer timing using live server ping from ServerPingTracker.";
                    }
                    cy += ROW_H + 4;

                    if (!ModConfig.INSTANCE.rendPullAutoPing) {
                        cy = renderSlider(g, font, cx + 20, cy, cw - 20, "Ping Delay (ms)", ModConfig.INSTANCE.rendPullPingMs, mx, my, 23, 0.0f, 300.0f);
                    }
                }

                int bsHY = cy;
                boolean bsHHover = (mx >= cx + 10 && mx < cx + cw && my >= Math.max(bsHY, clipTop) && my < Math.min(bsHY + hH, clipBottom));
                RenderUtils.fillRoundedRect(g, cx + 10, bsHY, cw - 10, hH, 4, kuudraBoneSpotOpen ? colHover : (bsHHover ? 0x44444455 : 0x2A2A2E55));
                RenderUtils.drawGradientOutline(g, cx + 10, bsHY, cw - 10, hH, 4, kuudraBoneSpotOpen ? colAccent : 0x55888888, 0x22444444);
                g.text(font, (kuudraBoneSpotOpen ? "▼ " : "▶ ") + "Bonemerang Aim Spot", cx + 18, bsHY + 7, COL_TEXT);
                RenderUtils.drawPillSwitch(g, cx + 10, bsHY, cw - 10, hH, ModConfig.INSTANCE.enableRendBoneAimSpot, isHeaderDotClicked(mx, my, cx + 10, bsHY, cw - 10), colAccent);
                if (bsHHover) {
                    hoveredTooltipTitle = "Bonemerang Aim Spot";
                    hoveredTooltipDesc = "Highlights Kuudra's center aim zone for Bonemerang and turns green when aimed inside.";
                }
                cy += hH + 4;

                if (kuudraBoneSpotOpen) {
                    boolean spotColorHover = (mx >= cx + 20 && mx < cx + cw && my >= Math.max(cy, clipTop) && my < Math.min(cy + ROW_H, clipBottom));
                    RenderUtils.fillRoundedRect(g, cx + 20, cy, cw - 20, ROW_H, 4, spotColorHover ? 0x443A3A42 : 0x2A2A2E33);
                    RenderUtils.drawGradientOutline(g, cx + 20, cy, cw - 20, ROW_H, 4, openColorPopupTarget == COLOR_POPUP_REND_BONE_SPOT ? colAccent : (spotColorHover ? 0x66888888 : 0x33555555), 0x22222222);
                    g.text(font, "Spot Color & Opacity", cx + 28, cy + 7, COL_TEXT);
                    if (spotColorHover) {
                        hoveredTooltipTitle = "Spot Color & Opacity";
                        hoveredTooltipDesc = "Customize the fill/outline color and opacity when not locked on target.";
                    }

                    int spotPreviewArgb = com.wish.client.features.rend.RendBoneAimSpotMath.packArgb(
                            com.wish.client.features.rend.RendBoneAimSpotMath.parseColorRgb(ModConfig.INSTANCE.rendBoneAimSpotColor),
                            ModConfig.INSTANCE.rendBoneAimSpotAlpha
                    );
                    int spotSwatchX = computeColorSwatchX(cx + 20, cw - 20, false);
                    int spotSwatchY = cy + (ROW_H - SWATCH_H) / 2;
                    renderColorSwatchButton(g, spotSwatchX, spotSwatchY, spotPreviewArgb, openColorPopupTarget == COLOR_POPUP_REND_BONE_SPOT, true, colAccent, mx, my);
                    cy += ROW_H + 4;

                    cy = renderSlider(g, font, cx + 20, cy, cw - 20, "Spot Size (blocks)", ModConfig.INSTANCE.rendBoneAimSpotSize, mx, my, 24,
                            com.wish.client.features.rend.RendBoneAimSpotMath.MIN_SIZE,
                            com.wish.client.features.rend.RendBoneAimSpotMath.MAX_SIZE);
                }
            }

            cy = renderKuudraKeySection(g, font, cx, cy, cw, hH, clipTop, clipBottom, mx, my, colHover, colAccent);
            cy = renderKuudraPfSection(g, font, cx, cy, cw, hH, clipTop, clipBottom, mx, my, colHover, colAccent);
            cy = renderKuudraPfHighlightSection(g, font, cx, cy, cw, hH, clipTop, clipBottom, mx, my, colHover, colAccent);
            cy = renderRagnarockSection(g, font, cx, cy, cw, hH, clipTop, clipBottom, mx, my, colHover, colAccent);
            cy = renderAutoRequeueSection(g, font, cx, cy, cw, hH, clipTop, clipBottom, mx, my, colHover, colAccent);

            g.disableScissor();

            renderActiveKuudraKeyDropdown(g, font, mx, my, colAccent);
            renderActiveKuudraPfDropdown(g, font, mx, my, colAccent);
            renderActiveKuudraPfHighlightDropdown(g, font, mx, my, colAccent);

            if (maxScroll > 0) {
                int scrollTrackX = cx + cw + 4;
                int scrollTrackY = clipTop;
                int scrollTrackW = 3;
                int scrollTrackH = clipHeight;

                RenderUtils.fillRoundedRect(g, scrollTrackX, scrollTrackY, scrollTrackW, scrollTrackH, 2, 0x22FFFFFF);
                int barH = Math.max(16, (int)((float)clipHeight / (float)totalContentH * scrollTrackH));
                int barY = scrollTrackY + (int)((float)kuudraScrollY / (float)maxScroll * (scrollTrackH - barH));
                RenderUtils.fillRoundedRect(g, scrollTrackX, barY, scrollTrackW, barH, 2, colAccent);
            }

        } else if (activeTab == 4) {
            int clipTop = py + 40;
            int clipBottom = py + WIN_H - 10;
            int clipHeight = clipBottom - clipTop;

            int totalContentH = ROW_H * 2 + 4 * 2 + 10;

            int maxScroll = Math.max(0, totalContentH - clipHeight);
            if (miscScrollY > maxScroll) miscScrollY = maxScroll;
            if (miscScrollY < 0) miscScrollY = 0;

            g.enableScissor(cx, clipTop, cx + cw, clipBottom);
            cy -= miscScrollY;

            cy = renderToggle(g, font, cx, cy, cw, "Check for Updates", ModConfig.INSTANCE.enableUpdateCheck, mx, my, "Check for Updates", "Shows a framed chat update alert 7s after joining and re-checks every hour when a newer release exists.");

            boolean hoverCosmetic = (mx >= cx && mx < cx + cw && my >= cy && my < cy + ROW_H);
            int cosmeticBg = hoverCosmetic ? 0x4444444C : 0x332E2E33;
            int cosmeticBorder = hoverCosmetic ? 0x88AAAAAA : 0x44666666;

            RenderUtils.fillRoundedRect(g, cx, cy, cw, ROW_H, 4, cosmeticBg);
            RenderUtils.drawGradientOutline(g, cx, cy, cw, ROW_H, 4, cosmeticBorder, 0x22222222);
            g.text(font, "Cosmetics Visibility", cx + 8, cy + 7, COL_TEXT);

            int cosMode = ModConfig.INSTANCE.cosmeticVisibility;
            String cosText = switch (cosMode) {
                case 1 -> "Mine Only";
                case 2 -> "Hide All";
                default -> "Show All";
            };

            int cosW = 94;
            int cosBx = cx + cw - cosW - 8;
            int cosBy = cy + 2;
            int cosBh = ROW_H - 4;
            boolean cosHover = (mx >= cosBx && mx < cosBx + cosW && my >= cosBy && my < cosBy + cosBh);
            RenderUtils.fillRoundedRect(g, cosBx, cosBy, cosW, cosBh, 3, cosHover ? colHover : 0x44000000);
            RenderUtils.drawGradientOutline(g, cosBx, cosBy, cosW, cosBh, 3, (cosHover || cosmeticDropdownOpen) ? colAccent : 0x33FFFFFF, 0x11000000);

            g.text(font, cosText, cosBx + 8, cosBy + 4, COL_TEXT);
            String chevron = cosmeticDropdownOpen ? "▲" : "▼";
            g.text(font, chevron, cosBx + cosW - 14, cosBy + 4, 0xFFAAAAAA);

            int savedCosDropX = cosBx;
            int savedCosDropY = cosBy + cosBh + 2;
            cy += ROW_H + 4;

            g.disableScissor();

            if (cosmeticDropdownOpen) {
                int dropW = 94;
                int dropH = 3 * 18 + 4;
                RenderUtils.fillRoundedRect(g, savedCosDropX, savedCosDropY, dropW, dropH, 4, 0x90161620);
                RenderUtils.drawGradientOutline(g, savedCosDropX, savedCosDropY, dropW, dropH, 4, colAccent, 0x44444444);
                String[] cosLabels = {"Show All", "Mine Only", "Hide All"};
                for (int i = 0; i < 3; i++) {
                    int iy = savedCosDropY + 2 + i * 18;
                    boolean iHover = (mx >= savedCosDropX && mx < savedCosDropX + dropW && my >= iy && my < iy + 18);
                    if (iHover) {
                        RenderUtils.fillRoundedRect(g, savedCosDropX + 2, iy, dropW - 4, 18, (i == 2 ? 3 : 2), 0x33FFFFFF);
                    }
                    boolean isSelected = (cosMode == i);
                    g.text(font, cosLabels[i], savedCosDropX + 12, iy + 5, isSelected ? colAccent : 0xFFFFFFFF);
                    if (isSelected) {
                        g.text(font, "✓", savedCosDropX + dropW - 14, iy + 5, colAccent);
                    }
                }
            }

            if (maxScroll > 0) {
                int scrollTrackX = cx + cw + 3;
                int scrollTrackY = clipTop;
                int scrollTrackH = clipHeight;
                int barH = Math.max(16, (int)((float)clipHeight / (float)totalContentH * clipHeight));
                int barY = scrollTrackY + (int)((float)miscScrollY / (float)maxScroll * (scrollTrackH - barH));

                RenderUtils.fillRoundedRect(g, scrollTrackX, scrollTrackY, 3, scrollTrackH, 1, 0x22FFFFFF);
                RenderUtils.fillRoundedRect(g, scrollTrackX, barY, 3, barH, 1, colAccentDim);
            }
        }
        }

        if (songSettingsOpen) {
            int winW = 220;
            int winH = 120;
            int winX = this.width / 2 - winW / 2;
            int winY = this.height / 2 - winH / 2;

            RenderUtils.fillRoundedRect(g, winX, winY, winW, winH, 4, 0x7814141E);
            RenderUtils.drawGradientOutline(g, winX, winY, winW, winH, 4, colAccent, 0x22222222);

            g.text(font, "Song Settings", winX + 15, winY + 15, 0xFFFFFFFF);

            int swCloseX = winX + winW - 25;
            int swCloseY = winY + 10;
            boolean swCloseHover = mx >= swCloseX && mx < swCloseX + 15 && my >= swCloseY && my < swCloseY + 15;
            RenderUtils.fillRoundedRect(g, swCloseX, swCloseY, 15, 15, 3, swCloseHover ? 0xAAFF3333 : 0x00000000);
            RenderUtils.drawGradientOutline(g, swCloseX, swCloseY, 15, 15, 3, 0x44FFFFFF, 0x11000000);
            for (int i=0; i<7; i++) {
                g.fill(swCloseX + 4 + i, swCloseY + 4 + i, swCloseX + 5 + i, swCloseY + 5 + i, 0xFFFFFFFF);
                g.fill(swCloseX + 10 - i, swCloseY + 4 + i, swCloseX + 11 - i, swCloseY + 5 + i, 0xFFFFFFFF);
            }

            int cX = winX + 15;
            int cY = winY + 40;
            int cW = winW - 30;

            g.text(font, "Music Provider", cX + 8, cY + 7, COL_TEXT);

            int bx = cX + cW - 90;
            int bw = 80;
            boolean bHover = (mx >= bx && mx < bx + bw && my >= cY + 2 && my < cY + ROW_H - 2);
            RenderUtils.fillRoundedRect(g, bx, cY + 2, bw, ROW_H - 4, 3, bHover ? colHover : 0x44000000);
            RenderUtils.drawGradientOutline(g, bx, cY + 2, bw, ROW_H - 4, 3, bHover ? 0x66FFFFFF : 0x33FFFFFF, 0x11000000);
            g.text(font, ModConfig.INSTANCE.musicProvider != null ? ModConfig.INSTANCE.musicProvider : "None", bx + 6, cY + 6, COL_TEXT);

            if ("YTM".equalsIgnoreCase(ModConfig.INSTANCE.musicProvider)) {
                cY += ROW_H + 4;
                int pairX = cX + 8;
                int pairW = bw;
                boolean pairHover = (mx >= pairX && mx < pairX + pairW && my >= cY + 2 && my < cY + ROW_H - 2);
                RenderUtils.fillRoundedRect(g, pairX, cY + 2, pairW, ROW_H - 4, 3, pairHover ? 0xDD1DB954 : 0xAA1DB954);
                RenderUtils.drawGradientOutline(g, pairX, cY + 2, pairW, ROW_H - 4, 3, pairHover ? 0xFFFFFFFF : 0x88FFFFFF, 0x22000000);
                g.text(font, "Pair API", pairX + 15, cY + 6, 0xFFFFFFFF);
                cY -= ROW_H + 4;
            }

            if (providerDropdownOpen) {
                String[] plats = {"None", "YTM", "Spotify", "Deezer"};
                int dropH = plats.length * 18 + 2;
                RenderUtils.fillRoundedRect(g, bx, cY + ROW_H, bw, dropH, 4, 0x90161620);
                RenderUtils.drawGradientOutline(g, bx, cY + ROW_H, bw, dropH, 4, colAccent, 0x44444444);
                for (int i = 0; i < plats.length; i++) {
                    int dy = cY + ROW_H + 1 + i * 18;
                    boolean dHover = (mx >= bx && mx < bx + bw && my >= dy && my < dy + 18);
                    if (dHover) {
                        RenderUtils.fillRoundedRect(g, bx + 2, dy, bw - 4, 18, (i == plats.length - 1 ? 3 : 2), colHover);
                    }
                    g.text(font, plats[i], bx + 8, dy + 5, COL_TEXT);
                }
            }
        }

        renderFloatingColorPopup(g, mx, my, colAccent, colAccentDim);

        if (hoveredTooltipTitle != null && hoveredTooltipDesc != null) {
            renderTooltipCard(g, font, mx, my, hoveredTooltipTitle, hoveredTooltipDesc);
        }
        } finally {
            com.wish.client.features.visual.WordReplacerManager.endGuiBypass();
        }
    }

    private void renderSubMenuChoices(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int mx, int my, int sidebarStartY, int categorySpacing, int colAccent, int colAccentDim, int colHover, float barAnim) {
        if (barAnim <= 0.01f || activeSubMenuCategory == 0) return;

        float textAlpha;
        int curOptX;
        int baseVertXForOpt = computeBaseVertX();
        int pillXForOpt = Math.max(10, Math.min(20, baseVertXForOpt / 8));
        int pillWForOpt = Math.max(76, Math.min(92, baseVertXForOpt - pillXForOpt - 18));
        int optX = pillXForOpt + pillWForOpt + 14;
        if (openCategoryPopup == 0) {
            long elapsed = System.currentTimeMillis() - barAnimStartTime;
            float closeProgress = Math.min(1.0f, elapsed / 70.0f);
            textAlpha = 1.0f - closeProgress;
            if (textAlpha <= 0.02f) {
                return;
            }
            curOptX = optX - (int)(closeProgress * 12);
        } else {
            textAlpha = Math.min(1.0f, barAnim * 1.5f);
            curOptX = optX + (int)((1.0f - textAlpha) * 8);
        }

        int a = Math.max(0, Math.min(255, (int)(255 * textAlpha)));
        if (a < 5) return;
        int colNormal = (a << 24) | 0x00AAAAAA;
        int colHovered = (a << 24) | 0x00FFFFFF;
        int colArrow = (a << 24) | (colAccent & 0x00FFFFFF);

        int baseVertX = computeBaseVertX();
        int maxShift = computeSubMenuShift();
        int vertX = computeVertX(barAnim);

        g.enableScissor(35, 0, vertX, this.height);

        if (activeSubMenuCategory == 1) {
            int catY = sidebarStartY;
            String[] cosLabels = {"Custom Name", "Player Size", "Cosmetics"};
            int[] optYs = {catY - 18, catY, catY + 18};

            for (int k = 0; k < cosLabels.length; k++) {
                int y = optYs[k];
                boolean hov = mx >= curOptX - 8 && mx < curOptX + 110 && my >= y - 6 && my < y + 16;
                g.text(font, cosLabels[k], curOptX, y, hov ? colHovered : colNormal);
                if (hov) {
                    g.text(font, ">", curOptX + font.width(cosLabels[k]) + 5, y, colArrow);
                }
            }

        } else if (activeSubMenuCategory == 2) {
            int catY = sidebarStartY + categorySpacing;
            String[] featLabels = {"Command", "Dungeon", "Slayer", "Mining", "Kuudra", "Visual"};
            int[] optYs = {catY - 45, catY - 27, catY - 9, catY + 9, catY + 27, catY + 45};

            for (int k = 0; k < featLabels.length; k++) {
                int y = optYs[k];
                boolean hov = mx >= curOptX - 8 && mx < curOptX + 110 && my >= y - 6 && my < y + 16;
                g.text(font, featLabels[k], curOptX, y, hov ? colHovered : colNormal);
                if (hov) {
                    g.text(font, ">", curOptX + font.width(featLabels[k]) + 5, y, colArrow);
                }
            }
        }

        g.disableScissor();
    }

    private void renderTooltipCard(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int mx, int my, String title, String desc) {
        int ttW = Math.max(160, font.width(title) + 16);
        var lines = font.split(Component.literal(desc), 220);
        int maxLineW = 0;
        for (var line : lines) {
            maxLineW = Math.max(maxLineW, font.width(line));
        }
        ttW = Math.max(ttW, maxLineW + 16);
        int ttH = 22 + lines.size() * 10;

        int ttX = mx + 12;
        int ttY = my - 10;
        if (ttX + ttW > this.width - 8) ttX = mx - ttW - 8;
        if (ttY + ttH > this.height - 8) ttY = this.height - ttH - 8;
        if (ttY < 8) ttY = 8;

        RenderUtils.fillRoundedRect(g, ttX - 2, ttY - 2, ttW + 4, ttH + 4, 6, 0x33000000);
        RenderUtils.drawGlassPanel(g, ttX, ttY, ttW, ttH, 0x9814141E, getAccentColor());

        g.text(font, "§l" + title, ttX + 8, ttY + 6, COL_TEXT);
        int lineY = ttY + 18;
        for (var line : lines) {
            g.text(font, line, ttX + 8, lineY, 0xFFCCCCCC);
            lineY += 10;
        }
    }

    public static boolean isHeaderDotClicked(double mx, double my, int x, int y, int w) {
        return isToggleBtnClicked(mx, my, x, y, w);
    }

    public static boolean isToggleBtnClicked(double mx, double my, int x, int y, int w) {
        int pillX = x + w - RenderUtils.PILL_W - 8;
        int pillY = y + (ROW_H - RenderUtils.PILL_H) / 2;
        return (mx >= pillX - 4 && mx <= pillX + RenderUtils.PILL_W + 4 && my >= pillY - 5 && my <= pillY + RenderUtils.PILL_H + 5);
    }

    private int renderToggle(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int x, int y, int w, String label, boolean state, int mx, int my, String ttTitle, String ttDesc) {
        boolean barHover = (mx >= x && mx < x + w && my >= y && my < y + ROW_H);
        boolean dotHover = isToggleBtnClicked(mx, my, x, y, w);
        int bgColor = barHover ? 0x64222532 : 0x44181A24;
        int borderColor = barHover ? 0x4CFFFFFF : 0x30FFFFFF;

        RenderUtils.fillRoundedRect(g, x, y, w, ROW_H, 7, bgColor);
        RenderUtils.drawGradientOutline(g, x, y, w, ROW_H, 7, borderColor, 0x12FFFFFF);

        g.text(font, label, x + 8, y + 7, state ? COL_TEXT : 0xFFD0D4E0);

        RenderUtils.drawPillSwitch(g, x, y, w, ROW_H, state, dotHover, getAccentColor());

        if (barHover && ttTitle != null && ttDesc != null) {
            hoveredTooltipTitle = ttTitle;
            hoveredTooltipDesc = ttDesc;
        }

        return y + ROW_H + 4;
    }

    private int renderInput(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int x, int y, int w, String label, String val, boolean focused, int mx, int my) {
        int h = 22;
        boolean hover = (mx >= x && mx < x + w && my >= y && my < y + h);
        int bgColor = focused ? 0x33FFFFFF : (hover ? 0x22FFFFFF : 0x00000000);
        int borderColor = focused ? getAccentColor() : (hover ? 0x88AAAAAA : 0x44666666);

        RenderUtils.fillRoundedRect(g, x, y, w, h, 4, bgColor);
        RenderUtils.drawGradientOutline(g, x, y, w, h, 4, borderColor, 0x22222222);

        String prefix = label + ": ";
        String text = prefix + val;
        int textCol = (label.toLowerCase().contains("spoof") || !val.isEmpty()) ? 0xFFFFFFFF : (focused ? COL_TEXT : COL_TEXT_DIM);
        g.text(font, text, x + 8, y + 7, textCol);
        if (focused && (System.currentTimeMillis() / 400 % 2 == 0)) {
            int clamped = Math.max(0, Math.min(spoofCursor, val.length()));
            int caretX = x + 8 + font.width(prefix + val.substring(0, clamped));
            g.fill(caretX, y + 5, caretX + 1, y + 16, 0xFFFFFFFF);
        }

        return y + h + 4;
    }

    private int renderSlider(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int x, int y, int w, String label, float val, int mx, int my, int id, float min, float max) {
        return renderSliderInternal(g, font, x, y, w, label + String.format(": %.2f", val), val, mx, my, min, max);
    }

    private int renderPercentSlider(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int x, int y, int w, String label, float val, int mx, int my, float min, float max) {
        return renderSliderInternal(g, font, x, y, w, label + ": §e" + Math.round(val * 100.0f) + "%", val, mx, my, min, max);
    }

    private int renderSliderInternal(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int x, int y, int w, String text, float val, int mx, int my, float min, float max) {
        int h = 26;
        boolean hover = (mx >= x && mx < x + w && my >= y && my < y + h);
        int bgColor = hover ? 0x9420222E : 0x7216171F;
        int borderColor = hover ? 0x4CFFFFFF : 0x30FFFFFF;

        RenderUtils.fillRoundedRect(g, x, y, w, h, 7, bgColor);
        RenderUtils.drawGradientOutline(g, x, y, w, h, 7, borderColor, 0x12FFFFFF);

        g.text(font, text, x + 8, y + 4, COL_TEXT);

        int trackX = x + 8;
        int trackY = y + 14;
        int trackW = w - 16;
        int trackH = 9;
        RenderUtils.fillRoundedRect(g, trackX, trackY, trackW, trackH, 4, 0x66222430);

        float pct = (val - min) / (max - min);
        pct = Math.max(0.0f, Math.min(1.0f, pct));
        int fillW = Math.max(10, Math.round(trackW * pct));
        RenderUtils.fillRoundedRect(g, trackX, trackY, fillW, trackH, 4, getAccentColor());
        int barX = Math.max(trackX + 3, trackX + fillW - 5);
        RenderUtils.fillRoundedRect(g, barX, trackY + 2, 2, trackH - 4, 1, 0xFFFFFFFF);

        return y + h + 4;
    }

    private void updateColorFromSliders() {
        int rgb = ColorUtils.hsbToRgb(selectedHue, selectedSat, selectedVal) & 0xFFFFFF;
        String hex = ColorUtils.formatHexRgb(rgb);
        int target = getActiveColorTarget();
        setHexForColorTarget(target, hex);
        if (target == COLOR_POPUP_LYRICS) {
            ModConfig.INSTANCE.lyricsAlpha = selectedAlpha;
        } else if (target == COLOR_POPUP_KUUDRA_LAVA) {
            ModConfig.INSTANCE.kuudraLavaAlpha = KuudraManager.clampLavaAlpha(selectedAlpha);
            KuudraManager.syncFromConfig(false);
        } else if (target == COLOR_POPUP_REND_BONE_SPOT) {
            ModConfig.INSTANCE.rendBoneAimSpotAlpha = com.wish.client.features.rend.RendBoneAimSpotMath.clampAlpha(selectedAlpha);
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        int mx = (int) (Minecraft.getInstance().mouseHandler.xpos() * (double)this.width / (double)Minecraft.getInstance().getWindow().getScreenWidth());
        int my = (int) (Minecraft.getInstance().mouseHandler.ypos() * (double)this.height / (double)Minecraft.getInstance().getWindow().getScreenHeight());
        float barAnim = getBarAnimProgress();
        int vertX = computeVertX(barAnim);
        int cw = computeStandardContentW(vertX);
        int cx = computeStandardContentX(vertX, cw);

        if (activeTab == 1) {
            cw = computePseudoContentW(vertX);
            cx = computePseudoContentX(vertX, cw);
        } else if (activeTab == 5) {
            cw = computeSidePanelW(vertX);
            cx = computeSidePanelX(vertX, cw);
        }

        if (activeTab == 7 && viewmodelSection.handleDrag(mx, cx, cw)) {
            return true;
        }
        if (draggingSlider == 0 || draggingSlider == 1 || draggingSlider == 2) {
            float newPct = (float)(mx - (cx + 8)) / (cw - 16);
            newPct = Math.max(0, Math.min(1, newPct));
            float newVal = -1.0f + newPct * 4.0f;
            if (Math.abs(newVal) < 0.01f) newVal = (newVal < 0) ? -0.01f : 0.01f;
            if (draggingSlider == 0) ModConfig.INSTANCE.playerSizeX = newVal;
            if (draggingSlider == 1) ModConfig.INSTANCE.playerSizeY = newVal;
            if (draggingSlider == 2) ModConfig.INSTANCE.playerSizeZ = newVal;
            ModConfig.INSTANCE.playerSizeEnabled = true;
        } else if (draggingSlider == 7) {
            float newPct = (float)(mx - (cx + 8)) / (cw - 16);
            newPct = Math.max(0, Math.min(1, newPct));
            float newVal = -3.0f + newPct * 6.0f;
            if (Math.abs(newVal) < 0.15f) newVal = 0.0f;
            ModConfig.INSTANCE.playerSpinSpeedY = newVal;
            ModConfig.INSTANCE.enablePlayerSpin = (newVal != 0.0f);
        } else if (draggingSlider == 3 || draggingSlider == 4 || draggingSlider == 5) {
            int dragMode = (draggingSlider == 3)
                    ? ColorWheelPicker.DRAG_WHEEL
                    : ((draggingSlider == 4) ? ColorWheelPicker.DRAG_BRIGHTNESS : ColorWheelPicker.DRAG_ALPHA);
            wheelScratch[0] = selectedHue;
            wheelScratch[1] = selectedSat;
            wheelScratch[2] = selectedVal;
            wheelScratch[3] = selectedAlpha;
            if (ColorWheelPicker.handleDrag(
                    dragMode,
                    activeColorPickerX, activeColorPickerY, activeColorPickerW,
                    mx, my, activeColorPickerAlpha, wheelScratch
            )) {
                selectedHue = wheelScratch[0];
                selectedSat = wheelScratch[1];
                selectedVal = wheelScratch[2];
                selectedAlpha = wheelScratch[3];
                updateColorFromSliders();
            }
        } else if (draggingSlider == 6) {
            int startX = cx;
            int sliderW = cw;
            if (activeTab == 1) {
                int winW = 310;
                int winX = this.width / 2 - winW / 2;
                startX = winX + 15 + 8;
                sliderW = (winW - 30) - 16;
            }
            float newPct = (float)(mx - startX) / sliderW;
            newPct = Math.max(0, Math.min(1, newPct));
            ModConfig.INSTANCE.pseudoAnimationSpeed = 0.1f + newPct * 2.9f;
        } else if (draggingSlider == 10) {
            float newPct = (float)(mx - (cx + 10 + 8)) / (cw - 10 - 16);
            newPct = Math.max(0, Math.min(1, newPct));
            ModConfig.INSTANCE.automatonPauseTimeout = Math.max(1, Math.min(20, Math.round(1.0f + newPct * 19.0f)));
        } else if (draggingSlider == 14) {
            float newPct = (float)(mx - (cx + 10 + 8)) / (cw - 10 - 16);
            newPct = Math.max(0.0f, Math.min(1.0f, newPct));
            int ticks = Math.round(newPct * 24000.0f);
            com.wish.client.features.visual.TimeManager.setCustomTicks(ticks);
        } else if (draggingSlider >= 15 && draggingSlider <= 27) {
            applyVisualSliderValue(draggingSlider, mx, cx, cw);
        }

        return super.mouseDragged(event, dragX, dragY);
    }

    private void applyVisualSliderValue(int sliderId, int mx, int cx, int cw) {
        float pct = (float) (mx - (cx + 10 + 8)) / (cw - 10 - 16);
        pct = Math.max(0.0f, Math.min(1.0f, pct));
        if (sliderId == 15) {
            com.wish.client.features.visual.WeatherManager.setCount(0.1f + pct * 2.9f);
        } else if (sliderId == 16) {
            com.wish.client.features.visual.WeatherManager.setSize(0.25f + pct * 2.25f);
        } else if (sliderId == 18) {
            com.wish.client.features.visual.WeatherManager.setWindStrength(0.25f + pct * 1.75f);
        } else if (sliderId == 19) {
            ModConfig.INSTANCE.catPawTrailScale = 0.5f + pct * 1.5f;
        } else if (sliderId == 20) {
            ModConfig.INSTANCE.catPawTrailDuration = 1.0f + pct * 5.0f;
        } else if (sliderId == 21) {
            ModConfig.INSTANCE.kuudraRadarHeadScale = 0.40f + pct * 1.20f;
        } else if (sliderId == 22) {
            ModConfig.INSTANCE.kuudraRadarNameScale = 0.30f + pct * 0.90f;
        } else if (sliderId == 23) {
            float pingPct = (float) (mx - (cx + 20 + 8)) / (cw - 20 - 16);
            pingPct = Math.max(0.0f, Math.min(1.0f, pingPct));
            ModConfig.INSTANCE.rendPullPingMs = Math.round(pingPct * 60.0f) * 5;
        } else if (sliderId == 24) {
            float sizePct = (float) (mx - (cx + 20 + 8)) / (cw - 20 - 16);
            sizePct = Math.max(0.0f, Math.min(1.0f, sizePct));
            float rawSize = com.wish.client.features.rend.RendBoneAimSpotMath.MIN_SIZE
                    + sizePct * (com.wish.client.features.rend.RendBoneAimSpotMath.MAX_SIZE - com.wish.client.features.rend.RendBoneAimSpotMath.MIN_SIZE);
            ModConfig.INSTANCE.rendBoneAimSpotSize = Math.round(rawSize * 10.0f) / 10.0f;
        } else if (sliderId == 25) {
            float delayPct = (float) (mx - (cx + 10 + 8)) / (cw - 10 - 16);
            delayPct = Math.max(0.0f, Math.min(1.0f, delayPct));
            float rawDelay = com.wish.client.features.AutoRequeueManager.MIN_DELAY_SEC
                    + delayPct * (com.wish.client.features.AutoRequeueManager.MAX_DELAY_SEC - com.wish.client.features.AutoRequeueManager.MIN_DELAY_SEC);
            ModConfig.INSTANCE.autoRequeueDelaySec = Math.round(rawDelay * 2.0f) / 2.0f;
        } else if (sliderId == 26) {
            int min = com.wish.client.features.visual.LyricsManager.MIN_SYNC_OFFSET_MS;
            int max = com.wish.client.features.visual.LyricsManager.MAX_SYNC_OFFSET_MS;
            int step = com.wish.client.features.visual.LyricsManager.SYNC_OFFSET_STEP_MS;
            int rawOffset = Math.round(min + pct * (max - min));
            int snapped = Math.round((float) rawOffset / step) * step;
            ModConfig.INSTANCE.lyricsSyncOffsetMs = com.wish.client.features.visual.LyricsManager.clampSyncOffsetMs(snapped);
        } else if (sliderId == 27) {
            float compsPct = (float) (mx - (cx + 10 + 8)) / (cw - 10 - 16);
            compsPct = Math.max(0.0f, Math.min(1.0f, compsPct));
            int rawComps = Math.round(compsPct * 5000.0f);
            int snappedComps = Math.round(rawComps / 50.0f) * 50;
            ModConfig.INSTANCE.kuudraPfMinCompletions = Math.max(0, Math.min(5000, snappedComps));
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean focused) {
        try {
            return handleMouseClicked(event, focused);
        } finally {
            syncTextInputState();
        }
    }

    private boolean handleMouseClicked(MouseButtonEvent event, boolean focused) {
        int mx = (int) (Minecraft.getInstance().mouseHandler.xpos() * (double)this.width / (double)Minecraft.getInstance().getWindow().getScreenWidth());
        int my = (int) (Minecraft.getInstance().mouseHandler.ypos() * (double)this.height / (double)Minecraft.getInstance().getWindow().getScreenHeight());

        if (songSettingsOpen) {
            int winW = 220;
            int winH = 120;
            int winX = this.width / 2 - winW / 2;
            int winY = this.height / 2 - winH / 2;

            int swCloseX = winX + winW - 25;
            int swCloseY = winY + 10;
            if (mx >= swCloseX && mx < swCloseX + 15 && my >= swCloseY && my < swCloseY + 15) {
                songSettingsOpen = false;
                providerDropdownOpen = false;
                return true;
            }

            int cX = winX + 15;
            int cY = winY + 40;
            int cW = winW - 30;
            int bx = cX + cW - 90;
            int bw = 80;

            if (providerDropdownOpen) {
                if (mx >= bx && mx < bx + bw && my >= cY + ROW_H && my < cY + ROW_H + 72) {
                    String[] plats = {"None", "YTM", "Spotify", "Deezer"};
                    ModConfig.INSTANCE.musicProvider = plats[(int)((my - (cY + ROW_H)) / 18)];
                    ModConfig.INSTANCE.save();
                    providerDropdownOpen = false;
                    return true;
                } else {
                    providerDropdownOpen = false;
                    return true;
                }
            } else if (mx >= bx && mx < bx + bw && my >= cY + 2 && my < cY + ROW_H - 2) {
                providerDropdownOpen = true;
                return true;
            } else if ("YTM".equalsIgnoreCase(ModConfig.INSTANCE.musicProvider)) {
                int pairX = cX + 8;
                int pairW = bw;
                if (mx >= pairX && mx < pairX + pairW && my >= cY + ROW_H + 6 && my < cY + ROW_H + 6 + ROW_H - 4) {
                    com.wish.client.WishClient.requestPairing();
                    return true;
                }
            }

            if (mx >= winX && mx <= winX + winW && my >= winY && my <= winY + winH) {
                return true;
            } else {
                songSettingsOpen = false;
                providerDropdownOpen = false;
            }
        }

        int prevColorPopup = openColorPopupTarget;
        if (openColorPopupTarget != COLOR_POPUP_NONE) {
            computeColorPopupPos(colorPopupPosScratch);
            int popX = colorPopupPosScratch[0];
            int popY = colorPopupPosScratch[1];
            int closeSize = 12;
            int closeX = popX + COLOR_POPUP_W - closeSize - 8;
            int closeY = popY + 7;
            if (mx >= closeX && mx < closeX + closeSize && my >= closeY && my < closeY + closeSize) {
                closeColorPopup(true);
                return true;
            }
            if (mx >= popX && mx < popX + COLOR_POPUP_W && my >= popY && my < popY + COLOR_POPUP_H) {
                boolean supportsAlpha = (openColorPopupTarget == COLOR_POPUP_LYRICS || openColorPopupTarget == COLOR_POPUP_KUUDRA_LAVA || openColorPopupTarget == COLOR_POPUP_REND_BONE_SPOT);
                if (!handleColorWheelClick(popX + 10, popY + 26, COLOR_POPUP_W - 20, mx, my, supportsAlpha)) {
                    hexInputFocused = false;
                }
                return true;
            }
            closeColorPopup(true);
        }

        int lineX = 0;

        int closeBtnSize = 20;
        int closeX = this.width - closeBtnSize - 20;
        int closeY = 20;
        if (mx >= closeX && mx <= closeX + closeBtnSize && my >= closeY && my <= closeY + closeBtnSize) {
            this.onClose();
            return true;
        }

        float currentBarAnim = getBarAnimProgress();
        int clickBaseVertX = computeBaseVertX();
        int clickPillX = Math.max(10, Math.min(20, clickBaseVertX / 8));
        int clickPillW = Math.max(76, Math.min(92, clickBaseVertX - clickPillX - 18));
        if (currentBarAnim > 0.3f && activeSubMenuCategory > 0) {
            String[] menuCategories = {"Cosmetic", "Feature", "Misc Setting"};
            int categorySpacing = 32;
            int sidebarStartY = (this.height - (menuCategories.length * categorySpacing)) / 2;
            int optX = clickPillX + clickPillW + 14;

            if (activeSubMenuCategory == 1) {
                int catY = sidebarStartY;
                int[] cosTabs = {1, 5, 8};
                int[] optYs = {catY - 18, catY, catY + 18};

                for (int k = 0; k < cosTabs.length; k++) {
                    int y = optYs[k];
                    if (mx >= optX - 8 && mx < optX + 110 && my >= y - 6 && my < y + 16) {
                        activeTab = cosTabs[k];
                        tabTransitionStartTime = System.currentTimeMillis();
                        setCategoryPopup(0);
                        hexInputFocused = spoofInputFocused = false;
                        songSettingsOpen = false;
                        wordReplacerSection.clearFocus();
                        cosmeticSection.clearTransientState();
                        providerDropdownOpen = false;
                        cosmeticDropdownOpen = false;
                        activeVisualDropdown = 0;
                        pseudoSubWindow = 0;
                        openColorPopupTarget = COLOR_POPUP_NONE;
                        updateHSBFromConfig();
                        return true;
                    }
                }
            } else if (activeSubMenuCategory == 2) {
                int catY = sidebarStartY + categorySpacing;
                String[] featLabels = {"Command", "Dungeon", "Slayer", "Mining", "Kuudra", "Visual"};
                int[] featTabs = {0, 2, 3, 6, 9, 7};
                int[] optYs = {catY - 45, catY - 27, catY - 9, catY + 9, catY + 27, catY + 45};
                for (int k = 0; k < featLabels.length; k++) {
                    int fTab = featTabs[k];
                    int y = optYs[k];
                    if (mx >= optX - 8 && mx < optX + 110 && my >= y - 6 && my < y + 16) {
                        activeTab = fTab;
                        tabTransitionStartTime = System.currentTimeMillis();
                        setCategoryPopup(0);
                        hexInputFocused = spoofInputFocused = false;
                        songSettingsOpen = false;
                        wordReplacerSection.clearFocus();
                        cosmeticSection.clearTransientState();
                        providerDropdownOpen = false;
                        cosmeticDropdownOpen = false;
                        activeVisualDropdown = 0;
                        pseudoSubWindow = 0;
                        updateHSBFromConfig();
                        return true;
                    }
                }
            }

            int curVertX = computeVertX(currentBarAnim);
            if (mx >= clickBaseVertX && mx < curVertX && my >= 80 && my < this.height - 80) {
                return true;
            }
        }

        String[] menuCategories = {"Cosmetic", "Feature", "Misc Setting"};
        int categorySpacing = 32;
        int sidebarStartY = (this.height - (menuCategories.length * categorySpacing)) / 2;
        int pillX = clickPillX;
        int pillW = clickPillW;

        for (int i = 0; i < menuCategories.length; i++) {
            int catY = sidebarStartY + i * categorySpacing;
            if (mx >= pillX && mx < pillX + pillW && my >= catY - 6 && my < catY + 16) {
                if (i == 0) {
                    setCategoryPopup(1);
                } else if (i == 1) {
                    setCategoryPopup(2);
                } else if (i == 2) {
                    setCategoryPopup(0);
                    if (activeTab != 4) {
                        activeTab = 4;
                        tabTransitionStartTime = System.currentTimeMillis();
                    }
                }
                hexInputFocused = spoofInputFocused = false; wordReplacerSection.clearFocus();
                songSettingsOpen = false;
                providerDropdownOpen = false;
                cosmeticDropdownOpen = false;
                activeVisualDropdown = 0;
                updateHSBFromConfig();
                return true;
            }
        }

        if (openCategoryPopup > 0) {

            setCategoryPopup(0);
            return true;
        }

        float barAnim = getBarAnimProgress();
        int vertX = computeVertX(barAnim);
        int sidePanelW = computeSidePanelW(vertX);
        int sliderBoxX = computeSidePanelX(vertX, sidePanelW);
        int crossX = (activeTab == 5) ? computePlayerPreviewCenterX(vertX, sliderBoxX) : (lineX - 120);

        var player = Minecraft.getInstance().player;
        String baseName = player != null ? player.getName().getString() : "Player";
        if (ModConfig.INSTANCE.spoofedName != null && !ModConfig.INSTANCE.spoofedName.trim().isEmpty()) {
            baseName = ModConfig.INSTANCE.spoofedName.trim();
        }
        String customPseudo = baseName;

        int pseudoW = font.width("§l" + customPseudo);

        float skinScale = 1.0f;
        int baseSize = (activeTab == 5) ? 75 : 45;
        int renderSize = (int)(baseSize * skinScale);
        int absRenderSize = Math.max(1, Math.abs(renderSize));

        int totalHeight = 15 + (int)(absRenderSize * 2.2f);
        int visualCenterY = (activeTab == 5) ? (this.height / 2 + 25) : (this.height / 2 + 45);
        int skinFeetY = visualCenterY + totalHeight / 2;
        int skinHeadY = skinFeetY - (int)(absRenderSize * 2.2f);
        int skinHalfW = Math.max(20, (int)(absRenderSize * 0.7f));

        int hitWRight = (int)(skinHalfW * 0.8f);
        int hitWLeft = (int)(skinHalfW * 1.2f);
        boolean skinHover = mx >= crossX - hitWLeft && mx <= crossX + hitWRight && my >= skinHeadY - 60 && my <= skinFeetY - 50;

        int pseudoY = skinHeadY - 75;
        boolean pseudoHover = mx >= crossX - pseudoW / 2 - 10 && mx <= crossX + pseudoW / 2 + 10 && my >= pseudoY - 5 && my <= pseudoY + 15;

        if (activeTab == 5) {
            pseudoHover = false;
            skinHover = false;
        }

        if (pseudoHover && activeTab != 1) {
            activeTab = 1;
            tabTransitionStartTime = System.currentTimeMillis();
            hexInputFocused = spoofInputFocused = false; wordReplacerSection.clearFocus();
            providerDropdownOpen = false;
            updateHSBFromConfig();
            return true;
        }
        if (skinHover && activeTab != 5) {
            activeTab = 5;
            tabTransitionStartTime = System.currentTimeMillis();
            hexInputFocused = spoofInputFocused = false; wordReplacerSection.clearFocus();
            providerDropdownOpen = false;
            updateHSBFromConfig();
            return true;
        }

        int mainWinH = computeMainWinH();
        int mainWinY = computeMainWinY(mainWinH);
        int py = mainWinY - 5;

        int cw = computeStandardContentW(vertX);
        int cx = computeStandardContentX(vertX, cw);

        int cy = py + 40;
        if (activeTab == 5 || activeTab == 8) {
            cw = computeSidePanelW(vertX);
            cx = computeSidePanelX(vertX, cw);
            cy = Math.max(44, this.height / 2 - 80);
        }
        if (activeTab == -1) return super.mouseClicked(event, focused);
        int WIN_H = mainWinH;

        if (activeTab == 0) {
            int clipTop = py + 40;
            int clipBottom = py + WIN_H - 10;

            if (my < clipTop || my > clipBottom || mx < cx || mx > cx + cw) {
                return false;
            }

            cy -= commandsScrollY;
            int hH = 22;

            if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH) {
                chatChannelsOpen = !chatChannelsOpen;
                return true;
            }
            cy += hH + 4;

            if (chatChannelsOpen) {
                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) { ModConfig.INSTANCE.enableAc = !ModConfig.INSTANCE.enableAc; ModConfig.INSTANCE.save(); return true; } cy += ROW_H + 4;
                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) { ModConfig.INSTANCE.enableGc = !ModConfig.INSTANCE.enableGc; ModConfig.INSTANCE.save(); return true; } cy += ROW_H + 4;
                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) { ModConfig.INSTANCE.enablePc = !ModConfig.INSTANCE.enablePc; ModConfig.INSTANCE.save(); return true; } cy += ROW_H + 4;
            }

            if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH) {
                funCommandsOpen = !funCommandsOpen;
                return true;
            }
            cy += hH + 4;

            if (funCommandsOpen) {
                int btnW = (cw - 6) / 2;
                int btnH = 16;
                for (int i = 0; i < 14; i++) {
                    int col = i % 2;
                    int row = i / 2;
                    int tx = cx + col * (btnW + 6);
                    int ty = cy + row * (btnH + 3);
                    if (mx >= tx && mx < tx + btnW && my >= ty && my < ty + btnH) {
                        switch (i) {
                            case 0 -> ModConfig.INSTANCE.enableMeow = !ModConfig.INSTANCE.enableMeow;
                            case 1 -> ModConfig.INSTANCE.enableWanted = !ModConfig.INSTANCE.enableWanted;
                            case 2 -> ModConfig.INSTANCE.enableKiss = !ModConfig.INSTANCE.enableKiss;
                            case 3 -> ModConfig.INSTANCE.enableFeed = !ModConfig.INSTANCE.enableFeed;
                            case 4 -> ModConfig.INSTANCE.enablePoke = !ModConfig.INSTANCE.enablePoke;
                            case 5 -> ModConfig.INSTANCE.enablePat = !ModConfig.INSTANCE.enablePat;
                            case 6 -> ModConfig.INSTANCE.enableHug = !ModConfig.INSTANCE.enableHug;
                            case 7 -> ModConfig.INSTANCE.enableSus = !ModConfig.INSTANCE.enableSus;
                            case 8 -> ModConfig.INSTANCE.enableRizz = !ModConfig.INSTANCE.enableRizz;
                            case 9 -> ModConfig.INSTANCE.enableJerry = !ModConfig.INSTANCE.enableJerry;
                            case 10 -> ModConfig.INSTANCE.enableIq = !ModConfig.INSTANCE.enableIq;
                            case 11 -> ModConfig.INSTANCE.enableSleep = !ModConfig.INSTANCE.enableSleep;
                            case 12 -> ModConfig.INSTANCE.enableYuri = !ModConfig.INSTANCE.enableYuri;
                            case 13 -> ModConfig.INSTANCE.enableSoraka = !ModConfig.INSTANCE.enableSoraka;
                        }
                        ModConfig.INSTANCE.save();
                        return true;
                    }
                }
                cy += ((14 + 1) / 2) * (btnH + 3) + 4;
            }

            if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH) {
                utilityCommandsOpen = !utilityCommandsOpen;
                return true;
            }
            cy += hH + 4;

            if (utilityCommandsOpen) {
                int btnW = (cw - 6) / 2;
                int btnH = 16;
                for (int i = 0; i < UTILITY_COMMAND_COUNT; i++) {
                    int col = i % 2;
                    int row = i / 2;
                    int tx = cx + col * (btnW + 6);
                    int ty = cy + row * (btnH + 3);
                    int iBtnX = tx + btnW - 22 - 16;

                    if (i == 0 && mx >= iBtnX && mx < iBtnX + 12 && my >= ty && my < ty + btnH) {
                        songSettingsOpen = !songSettingsOpen;
                        return true;
                    } else if (mx >= tx && mx < tx + btnW && my >= ty && my < ty + btnH) {
                        switch (i) {
                            case 0 -> ModConfig.INSTANCE.enableSong = !ModConfig.INSTANCE.enableSong;
                            case 1 -> ModConfig.INSTANCE.enableCalcata = !ModConfig.INSTANCE.enableCalcata;
                            case 2 -> ModConfig.INSTANCE.enableCalca50 = !ModConfig.INSTANCE.enableCalca50;
                            case 3 -> ModConfig.INSTANCE.enableCalm = !ModConfig.INSTANCE.enableCalm;
                            case 4 -> ModConfig.INSTANCE.enableUtilWarp = !ModConfig.INSTANCE.enableUtilWarp;
                            case 5 -> ModConfig.INSTANCE.enableUtilCoords = !ModConfig.INSTANCE.enableUtilCoords;
                            case 6 -> ModConfig.INSTANCE.enableUtilAllinvite = !ModConfig.INSTANCE.enableUtilAllinvite;
                            case 7 -> ModConfig.INSTANCE.enableUtilKick = !ModConfig.INSTANCE.enableUtilKick;
                            case 8 -> ModConfig.INSTANCE.enableUtilPt = !ModConfig.INSTANCE.enableUtilPt;
                            case 9 -> ModConfig.INSTANCE.enableUtilReinvite = !ModConfig.INSTANCE.enableUtilReinvite;
                            case 10 -> ModConfig.INSTANCE.enableUtilPing = !ModConfig.INSTANCE.enableUtilPing;
                            case 11 -> ModConfig.INSTANCE.enableUtilTps = !ModConfig.INSTANCE.enableUtilTps;
                            case 12 -> ModConfig.INSTANCE.enableUtilFps = !ModConfig.INSTANCE.enableUtilFps;
                            case 13 -> ModConfig.INSTANCE.enableUtilDt = !ModConfig.INSTANCE.enableUtilDt;
                            case 14 -> ModConfig.INSTANCE.enableUtilInvite = !ModConfig.INSTANCE.enableUtilInvite;
                            case 15 -> ModConfig.INSTANCE.enableUtilQueue = !ModConfig.INSTANCE.enableUtilQueue;
                            case 16 -> ModConfig.INSTANCE.enableUtilTime = !ModConfig.INSTANCE.enableUtilTime;
                            case 17 -> ModConfig.INSTANCE.enableUtilDemote = !ModConfig.INSTANCE.enableUtilDemote;
                            case 18 -> ModConfig.INSTANCE.enableUtilPromote = !ModConfig.INSTANCE.enableUtilPromote;
                            case 19 -> ModConfig.INSTANCE.enableUtilKickOffline = !ModConfig.INSTANCE.enableUtilKickOffline;
                            default -> {}
                        }
                        ModConfig.INSTANCE.save();
                        return true;
                    }
                }
                cy += ((UTILITY_COMMAND_COUNT + 1) / 2) * (btnH + 3) + 4;
            }
            return false;
        } else if (activeTab == 1) {
            cw = 320;
            cx = (this.width - cw) / 2;
            cy = this.height / 2 - 80;

            cy += 36;

            int btnH = 24;
            int totalBtnW = 3 * 70 + 2 * 10;
            int dockX = cx + cw/2 - totalBtnW/2;
            int dockY = cy;
            for (int i = 0; i < 3; i++) {
                int bx = dockX + i * 80;
                if (mx >= bx && mx < bx + 70 && my >= dockY && my < dockY + btnH) {
                    if (pseudoSubWindow == i + 1) {
                        pseudoSubWindow = 0;
                    } else {
                        pseudoSubWindow = i + 1;
                        if (pseudoSubWindow == 3) {
                            updateHSBFromConfig();
                        }
                    }
                    return true;
                }
            }

            if (pseudoSubWindow > 0) {
                int winW = 310;
                int winH = 200;
                if (pseudoSubWindow == 1) winH = 120;
                if (pseudoSubWindow == 2) {
                    winH = 192;
                    if (ModConfig.INSTANCE.pseudoAnimation != 0 && ModConfig.INSTANCE.pseudoAnimation != 2) winH += 40;
                }
                if (pseudoSubWindow == 3) winH = 200;

                int winX = this.width / 2 - winW / 2;
                int winY = dockY + btnH + 10;
                if (winY + winH > this.height - 10) {
                    winY = this.height - winH - 10;
                }

                int availH = this.height - winY - 10;
                boolean needsScroll = winH > availH && availH > 80;

                int swCloseX = winX + winW - 22;
                int swCloseY = winY + 9;
                if (mx >= swCloseX && mx < swCloseX + 14 && my >= swCloseY && my < swCloseY + 14) {
                    pseudoSubWindow = 0;
                    return true;
                }

                int cX = winX + 15;
                int cY = winY + 32;
                if (needsScroll) {
                    cY -= pseudoSubScrollY;
                }
                int cW = winW - 30;

                if (pseudoSubWindow == 1) {
                    int[] bitmasks = {1, 2, 4, 8};
                    int colW2 = (cW - 10) / 2;
                    for (int i = 0; i < 4; i++) {
                        int bx = cX + (i % 2) * (colW2 + 10);
                        int by = cY + (i / 2) * 22;
                        if (mx >= bx && mx < bx + colW2 && my >= by && my < by + 18) {
                            if ((ModConfig.INSTANCE.pseudoFont & bitmasks[i]) != 0) {
                                ModConfig.INSTANCE.pseudoFont &= ~bitmasks[i];
                            } else {
                                ModConfig.INSTANCE.pseudoFont |= bitmasks[i];
                            }
                            ModConfig.INSTANCE.save();
                            return true;
                        }
                    }
                    cY += 2 * 22 + 6;
                    if (mx >= cX && mx < cX + cW && my >= cY && my < cY + 22) {
                        spoofInputFocused = true;
                        spoofCursor = ModConfig.INSTANCE.spoofedName != null ? ModConfig.INSTANCE.spoofedName.length() : 0;
                        hexInputFocused = false;
                        return true;
                    }
                } else if (pseudoSubWindow == 2) {
                    int colW = (cW - 10) / 2;
                    for (int i = 0; i < 12; i++) {
                        int bx = cX + (i % 2) * (colW + 10);
                        int by = cY + (i / 2) * 24;
                        if (mx >= bx && mx < bx + colW && my >= by && my < by + 20) {
                            ModConfig.INSTANCE.pseudoAnimation = i;
                            ModConfig.INSTANCE.save();
                            return true;
                        }
                    }
                    cY += 6 * 24;
                    if (ModConfig.INSTANCE.pseudoAnimation != 0 && ModConfig.INSTANCE.pseudoAnimation != 2) {
                        cY += 6;
                        if (mx >= cX && mx < cX + cW && my >= cY && my < cY + 26) {
                            draggingSlider = 6;
                            return true;
                        }
                    }
                } else if (pseudoSubWindow == 3) {
                    if (mx >= cX && mx < cX + cW/2 - 5 && my >= cY && my < cY + 26) {
                        editingColor2 = false;
                        updateHSBFromConfig();
                        return true;
                    }
                    int c2X = cX + cW/2 + 5;
                    if (mx >= c2X && mx < c2X + cW/2 - 5 && my >= cY && my < cY + 26) {
                        editingColor2 = true;
                        if (ModConfig.INSTANCE.pseudoAnimation < 2) {
                            ModConfig.INSTANCE.pseudoAnimation = 2;
                            ModConfig.INSTANCE.save();
                        }
                        updateHSBFromConfig();
                        return true;
                    }

                    cY += 35;
                    if (handleColorWheelClick(cX, cY, cW, mx, my, false)) {
                        return true;
                    }
                }

                return true;
            }
        } else if (activeTab == 5) {

            if (mx >= cx && mx < cx + cw && my >= cy && my < cy + 26) { draggingSlider = 0; return true; } cy += 26 + 4;
            if (mx >= cx && mx < cx + cw && my >= cy && my < cy + 26) { draggingSlider = 1; return true; } cy += 26 + 4;
            if (mx >= cx && mx < cx + cw && my >= cy && my < cy + 26) { draggingSlider = 2; return true; } cy += 26 + 4;
            if (mx >= cx && mx < cx + cw && my >= cy && my < cy + 26) { draggingSlider = 7; return true; } cy += 26 + 4;

            if (mx >= cx && mx < cx + 100 && my >= cy && my < cy + 22) {
                ModConfig.INSTANCE.playerSizeX = 1.0f;
                ModConfig.INSTANCE.playerSizeY = 1.0f;
                ModConfig.INSTANCE.playerSizeZ = 1.0f;
                ModConfig.INSTANCE.playerSizeEnabled = false;
                ModConfig.INSTANCE.playerSpinSpeedY = 0.0f;
                ModConfig.INSTANCE.enablePlayerSpin = false;
                ModConfig.INSTANCE.save();
                return true;
            } cy += 26;

        } else if (activeTab == 8) {
            int clipTop = getCosmeticClipTop(py);
            int clipBottom = getCosmeticClipBottom(py, WIN_H);
            if (cosmeticSection.handleClick(cx, clipTop, cw, clipBottom, mx, my)) {
                return true;
            }
        } else if (activeTab == 2) {
            int clipTop = py + 40;
            int clipBottom = py + WIN_H - 10;
            if (my < clipTop || my > clipBottom || mx < cx || mx > cx + cw) {
                return false;
            }
            cy -= dungeonScrollY;
            int hH = 22;

            if (isHeaderDotClicked(mx, my, cx, cy, cw)) {
                GhostBlockManager.isGhostBlocksEnabled = !GhostBlockManager.isGhostBlocksEnabled;
                ModConfig.INSTANCE.enableCustomBlocksF7M7 = GhostBlockManager.isGhostBlocksEnabled;
                ModConfig.INSTANCE.save();
                if (Minecraft.getInstance().levelExtractor != null) Minecraft.getInstance().levelExtractor.allChanged();
                return true;
            } else if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH) {
                dungeonCustomBlocksOpen = !dungeonCustomBlocksOpen;
                return true;
            }
            cy += hH + 4;

            if (dungeonCustomBlocksOpen) {
                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) {
                    GhostBlockManager.isPlatformGhostBlocksEnabled = !GhostBlockManager.isPlatformGhostBlocksEnabled;
                    ModConfig.INSTANCE.enablePlatformBlocksF7M7 = GhostBlockManager.isPlatformGhostBlocksEnabled;
                    ModConfig.INSTANCE.save();
                    if (Minecraft.getInstance().levelExtractor != null) Minecraft.getInstance().levelExtractor.allChanged();
                    return true;
                } cy += ROW_H + 4;

                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) {
                    GhostBlockManager.isGlassGhostBlocksEnabled = !GhostBlockManager.isGlassGhostBlocksEnabled;
                    ModConfig.INSTANCE.enableGlassBlocksF7M7 = GhostBlockManager.isGlassGhostBlocksEnabled;
                    ModConfig.INSTANCE.save();
                    if (Minecraft.getInstance().levelExtractor != null) Minecraft.getInstance().levelExtractor.allChanged();
                    return true;
                } cy += ROW_H + 4;
            }

            if (isHeaderDotClicked(mx, my, cx, cy, cw)) {
                ModConfig.INSTANCE.enableLagTimeLost = !ModConfig.INSTANCE.enableLagTimeLost;
                ModConfig.INSTANCE.save();
                return true;
            } else if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH) {
                lagTimeLostOpen = !lagTimeLostOpen;
                return true;
            }
            cy += hH + 4;

            if (lagTimeLostOpen) {
                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) {
                    ModConfig.INSTANCE.sendLagTimeLost = !ModConfig.INSTANCE.sendLagTimeLost;
                    ModConfig.INSTANCE.save();
                    return true;
                } cy += ROW_H + 4;
            }

            cy = handleRagnarockClick(mx, my, cx, cy, cw, hH);
            if (cy < 0) {
                return true;
            }

            cy = handleAutoRequeueClick(mx, my, cx, cy, cw, hH);
            if (cy < 0) {
                return true;
            }

        } else if (activeTab == 3) {
            int clipTop = py + 40;
            int clipBottom = py + WIN_H - 10;
            if (my < clipTop || my > clipBottom || mx < cx || mx > cx + cw) {
                return false;
            }
            cy -= slayerScrollY;

            int hH = 22;
            if (isHeaderDotClicked(mx, my, cx, cy, cw)) {
                ModConfig.INSTANCE.enableSlayerCarry = !ModConfig.INSTANCE.enableSlayerCarry;
                if (!ModConfig.INSTANCE.enableSlayerCarry) {
                    com.wish.client.features.SlayerCarryManager.reset();
                }
                ModConfig.INSTANCE.save();
                return true;
            } else if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH) {
                slayerCarryOpen = !slayerCarryOpen;
                hexInputFocused = false;
                return true;
            }
            cy += hH + 4;

            if (slayerCarryOpen) {
                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) {
                    ModConfig.INSTANCE.enableBossSpawnHud = !ModConfig.INSTANCE.enableBossSpawnHud;
                    ModConfig.INSTANCE.save();
                    return true;
                }
                cy += ROW_H + 4;
                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) {
                    ModConfig.INSTANCE.enableSlayerAutoCoords = !ModConfig.INSTANCE.enableSlayerAutoCoords;
                    ModConfig.INSTANCE.save();
                    return true;
                }
                cy += ROW_H + 4;

                if (isColorSwatchClicked(mx, my, cx + 10, cy, cw - 10, true)) {
                    openOrToggleColorPopup(prevColorPopup, COLOR_POPUP_SLAYER);
                    return true;
                }
                if (isHeaderDotClicked(mx, my, cx + 10, cy, cw - 10)
                        || (mx >= cx + 10 && mx < cx + cw && my >= cy && my < cy + ROW_H)) {
                    ModConfig.INSTANCE.enableSlayerGlow = !ModConfig.INSTANCE.enableSlayerGlow;
                    ModConfig.INSTANCE.save();
                    return true;
                }
                cy += ROW_H + 4;
                cy += 44;
            }

            cy = handleRagnarockClick(mx, my, cx, cy, cw, hH);
            if (cy < 0) {
                return true;
            }

        } else if (activeTab == 6) {
            int clipTop = py + 40;
            int clipBottom = py + WIN_H - 10;
            if (my < clipTop || my > clipBottom || mx < cx || mx > cx + cw) {
                return false;
            }
            cy -= miningScrollY;

            int hH = 22;
            if (isHeaderDotClicked(mx, my, cx, cy, cw)) {
                ModConfig.INSTANCE.enableMiningAutomaton = !ModConfig.INSTANCE.enableMiningAutomaton;
                ModConfig.INSTANCE.save();
                return true;
            } else if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH) {
                miningAutomatonOpen = !miningAutomatonOpen;
                hexInputFocused = false;
                return true;
            }
            cy += hH + 4;

            if (miningAutomatonOpen) {
                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) {
                    ModConfig.INSTANCE.enableAutomatonTracker = !ModConfig.INSTANCE.enableAutomatonTracker;
                    ModConfig.INSTANCE.save();
                    com.wish.client.features.AutomatonManager.refreshHudState();
                    return true;
                }
                cy += ROW_H + 4;

                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) {
                    ModConfig.INSTANCE.enablePrecursorCityScanner = !ModConfig.INSTANCE.enablePrecursorCityScanner;
                    ModConfig.INSTANCE.save();
                    if (!ModConfig.INSTANCE.enablePrecursorCityScanner) {
                        com.wish.client.features.PrecursorCityLocator.reset();
                    }
                    return true;
                }
                cy += ROW_H + 4;

                if (mx >= cx + 10 && mx < cx + cw && my >= cy && my < cy + 26) {
                    draggingSlider = 10;
                    float newPct = (float)(mx - (cx + 10 + 8)) / (cw - 10 - 16);
                    newPct = Math.max(0, Math.min(1, newPct));
                    ModConfig.INSTANCE.automatonPauseTimeout = Math.max(1, Math.min(20, Math.round(1.0f + newPct * 19.0f)));
                    ModConfig.INSTANCE.save();
                    return true;
                }
                cy += 26 + 4;

                if (isColorSwatchClicked(mx, my, cx + 10, cy, cw - 10, true)) {
                    openOrToggleColorPopup(prevColorPopup, COLOR_POPUP_AUTOMATON);
                    return true;
                }
                if (isHeaderDotClicked(mx, my, cx + 10, cy, cw - 10)
                        || (mx >= cx + 10 && mx < cx + cw && my >= cy && my < cy + ROW_H)) {
                    ModConfig.INSTANCE.enableAutomatonGlow = !ModConfig.INSTANCE.enableAutomatonGlow;
                    ModConfig.INSTANCE.save();
                    return true;
                }
                cy += ROW_H + 4;
            }

            if (isHeaderDotClicked(mx, my, cx, cy, cw)) {
                ModConfig.INSTANCE.enableMineshaftPortalGlow = !ModConfig.INSTANCE.enableMineshaftPortalGlow;
                if (!ModConfig.INSTANCE.enableMineshaftPortalGlow) {
                    com.wish.client.features.MineshaftPortalManager.reset();
                }
                ModConfig.INSTANCE.save();
                return true;
            } else if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH) {
                miningMineshaftOpen = !miningMineshaftOpen;
                hexInputFocused = false;
                return true;
            }
            cy += hH + 4;

            if (miningMineshaftOpen) {
                if (isColorSwatchClicked(mx, my, cx + 10, cy, cw - 10, true)) {
                    openOrToggleColorPopup(prevColorPopup, COLOR_POPUP_MINESHAFT_PORTAL);
                    return true;
                }
                if (isHeaderDotClicked(mx, my, cx + 10, cy, cw - 10)
                        || (mx >= cx + 10 && mx < cx + cw && my >= cy && my < cy + ROW_H)) {
                    ModConfig.INSTANCE.enableMineshaftPortalGlow = !ModConfig.INSTANCE.enableMineshaftPortalGlow;
                    if (!ModConfig.INSTANCE.enableMineshaftPortalGlow) {
                        com.wish.client.features.MineshaftPortalManager.reset();
                    }
                    ModConfig.INSTANCE.save();
                    return true;
                }
                cy += ROW_H + 4;
            }
            if (miningAbilitySection.handleClick(mx, my, cx, cy, cw, hH, ROW_H, this)) {
                hexInputFocused = false;
                return true;
            }
        } else if (activeTab == 7) {
            int clipTop = py + 40;
            int clipBottom = py + WIN_H - 10;
            int hH = 22;

            if (activeVisualDropdown != 0 && activeDropOptions.length > 0) {
                int itemH = getVisualDropdownItemH(activeDropOptions.length);
                int dropH = activeDropOptions.length * itemH + 4;
                int dropY = computeVisualDropdownY(activeDropY, dropH);
                if (mx >= activeDropX && mx < activeDropX + activeDropW && my >= dropY && my < dropY + dropH) {
                    int clickedIdx = (my - (dropY + 2)) / itemH;
                    if (clickedIdx >= 0 && clickedIdx < activeDropOptions.length) {
                        applyVisualDropdownSelection(activeVisualDropdown, clickedIdx);
                    }
                    activeVisualDropdown = 0;
                    return true;
                }
            }

            if (my < clipTop || my > clipBottom || mx < cx || mx > cx + cw) {
                activeVisualDropdown = 0;
                wordReplacerSection.clearFocus();
                return false;
            }

            int prevDrop = activeVisualDropdown;
            activeVisualDropdown = 0;
            wordReplacerSection.clearFocus();

            cy -= visualScrollY;

            if (isHeaderDotClicked(mx, my, cx, cy, cw) && my >= clipTop && my <= clipBottom) {
                ModConfig.INSTANCE.enableLyrics = !ModConfig.INSTANCE.enableLyrics;
                ModConfig.INSTANCE.save();
                return true;
            } else if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH && my >= clipTop && my <= clipBottom) {
                lyricsSectionOpen = !lyricsSectionOpen;
                hexInputFocused = false;
                return true;
            }
            cy += hH + 4;

            if (lyricsSectionOpen) {
                cy += 46 + 6;

                int pBtnW = VISUAL_DROP_W;
                int pBtnX = cx + cw - pBtnW - 10;

                if ("YTM".equalsIgnoreCase(ModConfig.INSTANCE.musicProvider)) {
                    int pairBtnW = 60;
                    int pairBtnX = pBtnX - pairBtnW - 6;
                    if (mx >= pairBtnX && mx < pairBtnX + pairBtnW && my >= cy + 2 && my < cy + ROW_H - 2 && my >= clipTop && my <= clipBottom) {
                        com.wish.client.WishClient.requestPairing();
                        return true;
                    }
                }

                if (mx >= pBtnX && mx < pBtnX + pBtnW && my >= cy + 2 && my < cy + ROW_H - 2 && my >= clipTop && my <= clipBottom) {
                    activeVisualDropdown = (prevDrop == 1) ? 0 : 1;
                    return true;
                }
                cy += ROW_H + 4;

                int mBtnW = VISUAL_DROP_W;
                int mBtnX = cx + cw - mBtnW - 10;
                if (mx >= mBtnX && mx < mBtnX + mBtnW && my >= cy + 2 && my < cy + ROW_H - 2 && my >= clipTop && my <= clipBottom) {
                    activeVisualDropdown = (prevDrop == 2) ? 0 : 2;
                    return true;
                }
                cy += ROW_H + 4;

                if (mx >= cx + 10 && mx < cx + cw && my >= cy && my < cy + ROW_H && my >= clipTop && my <= clipBottom) {
                    openOrToggleColorPopup(prevColorPopup, COLOR_POPUP_LYRICS);
                    return true;
                }
                cy += ROW_H + 4;

                if (mx >= cx + 10 && mx < cx + cw && my >= cy && my < cy + 26 && my >= clipTop && my <= clipBottom) {
                    draggingSlider = 26;
                    applyVisualSliderValue(26, mx, cx, cw);
                    return true;
                }
                cy += 26 + 4;
                cy += 24 + 6;
            }

            if (isHeaderDotClicked(mx, my, cx, cy, cw) && my >= clipTop && my <= clipBottom) {
                ModConfig.INSTANCE.enableCustomTime = !ModConfig.INSTANCE.enableCustomTime;
                com.wish.client.features.visual.TimeManager.invalidateCache();
                ModConfig.INSTANCE.save();
                return true;
            } else if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH && my >= clipTop && my <= clipBottom) {
                timeChangerSectionOpen = !timeChangerSectionOpen;
                return true;
            }
            cy += hH + 4;

            if (timeChangerSectionOpen) {
                if (mx >= cx + 10 && mx < cx + cw && my >= cy && my < cy + 26 && my >= clipTop && my <= clipBottom) {
                    draggingSlider = 14;
                    float newPct = (float)(mx - (cx + 10 + 8)) / (cw - 10 - 16);
                    newPct = Math.max(0, Math.min(1, newPct));
                    int ticks = Math.round(newPct * 24000.0f);
                    com.wish.client.features.visual.TimeManager.setCustomTicks(ticks);
                    return true;
                }
                cy += 26 + 4;

                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10) && my >= clipTop && my <= clipBottom) {
                    com.wish.client.features.visual.TimeManager.setFrozen(!ModConfig.INSTANCE.customTimeFrozen);
                    return true;
                }
                cy += ROW_H + 4;
            }

            if (isHeaderDotClicked(mx, my, cx, cy, cw) && my >= clipTop && my <= clipBottom) {
                com.wish.client.features.visual.WeatherManager.setEnabled(!ModConfig.INSTANCE.enableCustomWeather);
                return true;
            } else if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH && my >= clipTop && my <= clipBottom) {
                weatherChangerSectionOpen = !weatherChangerSectionOpen;
                return true;
            }
            cy += hH + 4;

            if (weatherChangerSectionOpen) {
                int wmBtnW = VISUAL_DROP_W;
                int wmBtnX = cx + cw - wmBtnW - 10;
                if (mx >= wmBtnX && mx < wmBtnX + wmBtnW && my >= cy + 2 && my < cy + ROW_H - 2 && my >= clipTop && my <= clipBottom) {
                    activeVisualDropdown = (prevDrop == 3) ? 0 : 3;
                    return true;
                }
                cy += ROW_H + 4;

                for (int sliderId = 15; sliderId <= 16; sliderId++) {
                    if (mx >= cx + 10 && mx < cx + cw && my >= cy && my < cy + 26 && my >= clipTop && my <= clipBottom) {
                        draggingSlider = sliderId;
                        applyVisualSliderValue(sliderId, mx, cx, cw);
                        return true;
                    }
                    cy += 26 + 4;
                }

                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10) && my >= clipTop && my <= clipBottom) {
                    com.wish.client.features.visual.WeatherManager.setWindEnabled(!com.wish.client.features.visual.WeatherManager.isWindEnabled());
                    return true;
                }
                cy += ROW_H + 4;

                if (com.wish.client.features.visual.WeatherManager.isWindEnabled()) {
                    if (mx >= cx + 10 && mx < cx + cw && my >= cy && my < cy + 26 && my >= clipTop && my <= clipBottom) {
                        draggingSlider = 18;
                        applyVisualSliderValue(18, mx, cx, cw);
                        return true;
                    }
                    cy += 26 + 4;
                }

                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10) && my >= clipTop && my <= clipBottom) {
                    com.wish.client.features.visual.WeatherManager.setThroughWalls(!com.wish.client.features.visual.WeatherManager.isThroughWalls());
                    return true;
                }
                cy += ROW_H + 4;
            }

            if (isHeaderDotClicked(mx, my, cx, cy, cw) && my >= clipTop && my <= clipBottom) {
                ModConfig.INSTANCE.enableCustomSky = !ModConfig.INSTANCE.enableCustomSky;
                ModConfig.INSTANCE.save();
                return true;
            } else if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH && my >= clipTop && my <= clipBottom) {
                customSkySectionOpen = !customSkySectionOpen;
                return true;
            }
            cy += hH + 4;

            if (customSkySectionOpen) {
                int smBtnW = VISUAL_DROP_W;
                int smBtnX = cx + cw - smBtnW - 10;
                if (mx >= smBtnX && mx < smBtnX + smBtnW && my >= cy + 2 && my < cy + ROW_H - 2 && my >= clipTop && my <= clipBottom) {
                    activeVisualDropdown = (prevDrop == 4) ? 0 : 4;
                    return true;
                }
                cy += ROW_H + 4;

                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10) && my >= clipTop && my <= clipBottom) {
                    ModConfig.INSTANCE.customSkyShowStars = !ModConfig.INSTANCE.customSkyShowStars;
                    ModConfig.INSTANCE.save();
                    return true;
                }
                cy += ROW_H + 4;

                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10) && my >= clipTop && my <= clipBottom) {
                    ModConfig.INSTANCE.customSkyShowSunMoon = !ModConfig.INSTANCE.customSkyShowSunMoon;
                    ModConfig.INSTANCE.save();
                    return true;
                }
                cy += ROW_H + 4;

                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10) && my >= clipTop && my <= clipBottom) {
                    ModConfig.INSTANCE.customSkyRotate = !ModConfig.INSTANCE.customSkyRotate;
                    ModConfig.INSTANCE.save();
                    return true;
                }
                cy += ROW_H + 4;
            }

            if (isHeaderDotClicked(mx, my, cx, cy, cw) && my >= clipTop && my <= clipBottom) {
                ModConfig.INSTANCE.enableOtherPlayersSize = !ModConfig.INSTANCE.enableOtherPlayersSize;
                ModConfig.INSTANCE.save();
                return true;
            } else if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH && my >= clipTop && my <= clipBottom) {
                otherPlayersSizeSectionOpen = !otherPlayersSizeSectionOpen;
                return true;
            }
            cy += hH + 4;

            if (otherPlayersSizeSectionOpen) {
                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10) && my >= clipTop && my <= clipBottom) {
                    ModConfig.INSTANCE.smolPeopleIncludeSelf = !ModConfig.INSTANCE.smolPeopleIncludeSelf;
                    ModConfig.INSTANCE.save();
                    return true;
                }
                cy += ROW_H + 4;
            }

            if (wordReplacerSection.handleHeaderClick(mx, my, cx, cy, cw, hH, clipTop, clipBottom)) {
                return true;
            }
            cy += hH + 4;

            if (wordReplacerSection.isOpen()) {
                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10) && my >= clipTop && my <= clipBottom) {
                    com.wish.client.features.visual.WordReplacerManager.setWholeWord(!com.wish.client.features.visual.WordReplacerManager.isWholeWord());
                    return true;
                }
                cy += ROW_H + 4;

                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10) && my >= clipTop && my <= clipBottom) {
                    com.wish.client.features.visual.WordReplacerManager.setCaseSensitive(!com.wish.client.features.visual.WordReplacerManager.isCaseSensitive());
                    return true;
                }
                cy += ROW_H + 4;

                if (wordReplacerSection.handleBodyClick(
                        mx, my, event.button(), cx + 10, cy, cw - 10, clipTop, clipBottom,
                        () -> closeColorPopup(true)
                )) {
                    return true;
                }
                cy += wordReplacerSection.getContentHeight(hH, ROW_H) - (hH + 4) - (ROW_H + 4) * 2;
            }

            if (viewmodelSection.handleClick(mx, my, cx, cy, cw, hH, clipTop, clipBottom)) {
                return true;
            }
        } else if (activeTab == 9) {
            int clipTop = py + 40;
            int clipBottom = py + WIN_H - 10;
            if (my < clipTop || my > clipBottom || mx < cx || mx > cx + cw) {
                activeKuudraKeyDropdown = 0;
                activeKuudraPfDropdown = 0;
                activeKuudraPfHighlightDropdown = 0;
                pfBlockedKwFocused = false;
                pfRequiredKwFocused = false;
                return false;
            }
            if (handleOpenKuudraKeyDropdownPopupClick(mx, my)
                    || handleOpenKuudraPfDropdownPopupClick(mx, my)
                    || handleOpenKuudraPfHighlightDropdownPopupClick(mx, my)) {
                return true;
            }
            cy -= kuudraScrollY;

            int hH = 22;
            if (isHeaderDotClicked(mx, my, cx, cy, cw)) {
                ModConfig.INSTANCE.enableKuudraTranslucentLava = !ModConfig.INSTANCE.enableKuudraTranslucentLava;
                KuudraManager.syncFromConfig(true);
                ModConfig.INSTANCE.save();
                return true;
            } else if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH) {
                kuudraLavaSectionOpen = !kuudraLavaSectionOpen;
                hexInputFocused = false;
                return true;
            }
            cy += hH + 4;

            if (kuudraLavaSectionOpen) {
                if (mx >= cx + 10 && mx < cx + cw && my >= cy && my < cy + ROW_H) {
                    openOrToggleColorPopup(prevColorPopup, COLOR_POPUP_KUUDRA_LAVA);
                    return true;
                }
                cy += ROW_H + 4;
            }

            if (isHeaderDotClicked(mx, my, cx, cy, cw)) {
                ModConfig.INSTANCE.enableKuudraLagTracker = !ModConfig.INSTANCE.enableKuudraLagTracker;
                if (!ModConfig.INSTANCE.enableKuudraLagTracker) {
                    com.wish.client.features.KuudraLagTracker.reset();
                }
                ModConfig.INSTANCE.save();
                return true;
            } else if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH) {
                kuudraLagSectionOpen = !kuudraLagSectionOpen;
                hexInputFocused = false;
                return true;
            }
            cy += hH + 4;

            if (kuudraLagSectionOpen) {
                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) {
                    ModConfig.INSTANCE.sendKuudraLagTimeLost = !ModConfig.INSTANCE.sendKuudraLagTimeLost;
                    ModConfig.INSTANCE.save();
                    return true;
                }
                cy += ROW_H + 4;
            }

            if (isHeaderDotClicked(mx, my, cx, cy, cw)) {
                ModConfig.INSTANCE.enableKuudraRadar = !ModConfig.INSTANCE.enableKuudraRadar;
                if (!ModConfig.INSTANCE.enableKuudraRadar) {
                    com.wish.client.features.KuudraRadarManager.reset();
                }
                ModConfig.INSTANCE.save();
                return true;
            } else if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH) {
                kuudraRadarSectionOpen = !kuudraRadarSectionOpen;
                hexInputFocused = false;
                return true;
            }
            cy += hH + 4;

            if (kuudraRadarSectionOpen) {
                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) {
                    ModConfig.INSTANCE.kuudraRadarVanillaMarker = !ModConfig.INSTANCE.kuudraRadarVanillaMarker;
                    if (ModConfig.INSTANCE.kuudraRadarVanillaMarker) {
                        ModConfig.INSTANCE.kuudraRadarAnimateHeads = false;
                    }
                    ModConfig.INSTANCE.save();
                    return true;
                }
                cy += ROW_H + 4;

                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) {
                    ModConfig.INSTANCE.kuudraRadarAnimateHeads = !ModConfig.INSTANCE.kuudraRadarAnimateHeads;
                    if (ModConfig.INSTANCE.kuudraRadarAnimateHeads) {
                        ModConfig.INSTANCE.kuudraRadarVanillaMarker = false;
                    }
                    ModConfig.INSTANCE.save();
                    return true;
                }
                cy += ROW_H + 4;

                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) {
                    ModConfig.INSTANCE.kuudraRadarShowNames = !ModConfig.INSTANCE.kuudraRadarShowNames;
                    ModConfig.INSTANCE.save();
                    return true;
                }
                cy += ROW_H + 4;
            }

            if (isHeaderDotClicked(mx, my, cx, cy, cw)) {
                ModConfig.INSTANCE.enableRendDebugger = !ModConfig.INSTANCE.enableRendDebugger;
                if (!ModConfig.INSTANCE.enableRendDebugger) {
                    com.wish.client.features.rend.RendDebugger.reset();
                }
                ModConfig.INSTANCE.save();
                return true;
            } else if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH) {
                kuudraRendSectionOpen = !kuudraRendSectionOpen;
                hexInputFocused = false;
                return true;
            }
            cy += hH + 4;

            if (kuudraRendSectionOpen) {
                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) {
                    ModConfig.INSTANCE.rendOnlyInKuudra = !ModConfig.INSTANCE.rendOnlyInKuudra;
                    ModConfig.INSTANCE.save();
                    return true;
                }
                cy += ROW_H + 4;

                if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) {
                    boolean next = !ModConfig.INSTANCE.enableRendDebugHud;
                    ModConfig.INSTANCE.enableRendDebugHud = next;
                    ModConfig.INSTANCE.rendShowSetupBuffs = next;
                    ModConfig.INSTANCE.rendShowImproveTips = next;
                    ModConfig.INSTANCE.save();
                    return true;
                }
                cy += ROW_H + 4;

                if (isHeaderDotClicked(mx, my, cx, cy, cw)) {
                    ModConfig.INSTANCE.rendPullCue = !ModConfig.INSTANCE.rendPullCue;
                    ModConfig.INSTANCE.save();
                    return true;
                } else if (mx >= cx + 10 && mx < cx + cw && my >= cy && my < cy + hH) {
                    kuudraPullTimerOpen = !kuudraPullTimerOpen;
                    pullTextInputFocused = false;
                    return true;
                }
                cy += hH + 4;

                if (kuudraPullTimerOpen) {
                    if (mx >= cx + 20 && mx < cx + cw && my >= cy && my < cy + ROW_H) {
                        pullTextInputFocused = true;
                        spoofInputFocused = false;
                        hexInputFocused = false;
                        return true;
                    }
                    cy += ROW_H + 4;

                    if (mx >= cx + 20 && mx < cx + cw && my >= cy && my < cy + ROW_H) {
                        ModConfig.INSTANCE.rendPullAutoPing = !ModConfig.INSTANCE.rendPullAutoPing;
                        ModConfig.INSTANCE.save();
                        return true;
                    }
                    cy += ROW_H + 4;

                    if (!ModConfig.INSTANCE.rendPullAutoPing) {
                        if (mx >= cx + 20 && mx < cx + cw && my >= cy && my < cy + 26) {
                            draggingSlider = 23;
                            applyVisualSliderValue(23, mx, cx, cw);
                            ModConfig.INSTANCE.save();
                            return true;
                        }
                        cy += 30;
                    }
                }

                if (isHeaderDotClicked(mx, my, cx, cy, cw)) {
                    ModConfig.INSTANCE.enableRendBoneAimSpot = !ModConfig.INSTANCE.enableRendBoneAimSpot;
                    ModConfig.INSTANCE.save();
                    return true;
                } else if (mx >= cx + 10 && mx < cx + cw && my >= cy && my < cy + hH) {
                    kuudraBoneSpotOpen = !kuudraBoneSpotOpen;
                    hexInputFocused = false;
                    return true;
                }
                cy += hH + 4;

                if (kuudraBoneSpotOpen) {
                    int spotSwatchX = computeColorSwatchX(cx + 20, cw - 20, false);
                    int spotSwatchY = cy + (ROW_H - SWATCH_H) / 2;
                    if (mx >= spotSwatchX && mx < spotSwatchX + SWATCH_W && my >= spotSwatchY && my < spotSwatchY + SWATCH_H) {
                        int prevSpotColorPopup = openColorPopupTarget;
                        closeColorPopup(true);
                        openOrToggleColorPopup(prevSpotColorPopup, COLOR_POPUP_REND_BONE_SPOT);
                        return true;
                    }
                    cy += ROW_H + 4;

                    if (mx >= cx + 20 && mx < cx + cw && my >= cy && my < cy + 26) {
                        draggingSlider = 24;
                        applyVisualSliderValue(24, mx, cx, cw);
                        ModConfig.INSTANCE.save();
                        return true;
                    }
                    cy += 30;
                }
            }

            cy = handleKuudraKeyClick(mx, my, cx, cy, cw, hH);
            if (cy < 0) {
                return true;
            }

            cy = handleKuudraPfClick(mx, my, cx, cy, cw, hH);
            if (cy < 0) {
                return true;
            }

            cy = handleKuudraPfHighlightClick(mx, my, cx, cy, cw, hH);
            if (cy < 0) {
                return true;
            }

            cy = handleRagnarockClick(mx, my, cx, cy, cw, hH);
            if (cy < 0) {
                return true;
            }

            cy = handleAutoRequeueClick(mx, my, cx, cy, cw, hH);
            if (cy < 0) {
                return true;
            }
        } else if (activeTab == 4) {
            int clipTop = py + 40;
            int clipBottom = py + WIN_H - 10;

            int cosW = 94;
            int cosBx = cx + cw - cosW - 8;
            int cosRowY = cy - miscScrollY + (ROW_H + 4);
            int cosBy = cosRowY + 2;
            int cosBh = ROW_H - 4;
            int cosDropX = cosBx;
            int cosDropY = cosBy + cosBh + 2;
            int cosDropH = 3 * 18 + 4;

            if (cosmeticDropdownOpen) {
                if (mx >= cosDropX && mx < cosDropX + cosW && my >= cosDropY && my < cosDropY + cosDropH) {
                    int clickedIdx = (my - (cosDropY + 2)) / 18;
                    if (clickedIdx >= 0 && clickedIdx < 3) {
                        ModConfig.INSTANCE.cosmeticVisibility = clickedIdx;
                        ModConfig.INSTANCE.save();
                    }
                    cosmeticDropdownOpen = false;
                    return true;
                } else if (mx >= cosBx && mx < cosBx + cosW && my >= cosBy && my < cosBy + cosBh) {
                    cosmeticDropdownOpen = false;
                    return true;
                } else {
                    cosmeticDropdownOpen = false;
                }
            }

            if (my < clipTop || my > clipBottom || mx < cx || mx > cx + cw) {
                return false;
            }

            cy -= miscScrollY;

            if (isToggleBtnClicked(mx, my, cx, cy, cw)) { ModConfig.INSTANCE.enableUpdateCheck = !ModConfig.INSTANCE.enableUpdateCheck; ModConfig.INSTANCE.save(); return true; } cy += ROW_H + 4;

            if (mx >= cx && mx < cx + cw && my >= cy && my < cy + ROW_H) {
                cosmeticDropdownOpen = !cosmeticDropdownOpen;
                return true;
            }
            cy += ROW_H + 4;
        }

        return super.mouseClicked(event, focused);
    }

    private int getCosmeticClipTop(int py) {
        return Math.max(24, this.height / 2 - 85);
    }

    private int getCosmeticClipBottom(int py, int winH) {
        return Math.max(getCosmeticClipTop(py) + 80, Math.min(this.height - 26, py + winH + 10));
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (viewmodelSection.handleRelease()) {
            return true;
        }
        if (draggingSlider != -1) {
            draggingSlider = -1;
            if (openColorPopupTarget == COLOR_POPUP_KUUDRA_LAVA) {
                KuudraManager.syncFromConfig(true);
            }
            ModConfig.INSTANCE.save();
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
        char chr = (char) event.codepoint();
        if (activeTab == 7 && wordReplacerSection.handleCharTyped(chr)) {
            return true;
        }
        if (pullTextInputFocused && chr >= 32 && chr != 127 && !Character.isISOControl(chr)) {
            if (ModConfig.INSTANCE.rendPullCueText == null) ModConfig.INSTANCE.rendPullCueText = "";
            if (ModConfig.INSTANCE.rendPullCueText.length() < 24) {
                ModConfig.INSTANCE.rendPullCueText = ModConfig.INSTANCE.rendPullCueText + chr;
            }
            ModConfig.INSTANCE.save();
            return true;
        }
        if ((pfBlockedKwFocused || pfRequiredKwFocused) && chr >= 32 && chr != 127 && !Character.isISOControl(chr)) {
            if (pfBlockedKwFocused) {
                if (ModConfig.INSTANCE.kuudraPfBlockedKeywords == null) ModConfig.INSTANCE.kuudraPfBlockedKeywords = "";
                if (ModConfig.INSTANCE.kuudraPfBlockedKeywords.length() < 120) {
                    ModConfig.INSTANCE.kuudraPfBlockedKeywords = ModConfig.INSTANCE.kuudraPfBlockedKeywords + chr;
                }
            } else {
                if (ModConfig.INSTANCE.kuudraPfRequiredKeywords == null) ModConfig.INSTANCE.kuudraPfRequiredKeywords = "";
                if (ModConfig.INSTANCE.kuudraPfRequiredKeywords.length() < 120) {
                    ModConfig.INSTANCE.kuudraPfRequiredKeywords = ModConfig.INSTANCE.kuudraPfRequiredKeywords + chr;
                }
            }
            com.wish.client.features.KuudraPartyHighlightRenderer.clearCache();
            ModConfig.INSTANCE.save();
            return true;
        }
        if (spoofInputFocused && chr >= 32 && chr != 127 && !Character.isISOControl(chr)) {
            if (ModConfig.INSTANCE.spoofedName == null) ModConfig.INSTANCE.spoofedName = "";
            if (ModConfig.INSTANCE.spoofedName.length() < 32) {
                int pos = Math.max(0, Math.min(spoofCursor, ModConfig.INSTANCE.spoofedName.length()));
                ModConfig.INSTANCE.spoofedName = ModConfig.INSTANCE.spoofedName.substring(0, pos) + chr + ModConfig.INSTANCE.spoofedName.substring(pos);
                spoofCursor = pos + 1;
            }
            ModConfig.INSTANCE.save(); return true;
        } else if (hexInputFocused) {
            int colorTarget = getActiveColorTarget();
            String cur = getHexForColorTarget(colorTarget);
            if (cur == null || !cur.startsWith("#")) cur = "#";
            char c = Character.toUpperCase(chr);
            if (c == '#' && !cur.startsWith("#")) cur = "#" + cur;
            else if ((c >= '0' && c <= '9') || (c >= 'A' && c <= 'F')) {
                if (cur.length() < 7) cur = cur + c;
            }
            setHexForColorTarget(colorTarget, cur);
            updateHSBFromConfig();
            if (colorTarget == COLOR_POPUP_KUUDRA_LAVA && cur.length() == 7) {
                KuudraManager.syncFromConfig(true);
            }
            ModConfig.INSTANCE.save();
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        try {
            return handleKeyPressed(event);
        } finally {
            syncTextInputState();
        }
    }

    private boolean handleKeyPressed(net.minecraft.client.input.KeyEvent event) {
        if (activeTab == 7 && viewmodelSection.handleKeyPressed(event.key())) {
            return true;
        }
        if (activeTab == 7 && wordReplacerSection.handleKeyPressed(event, this.minecraft)) {
            return true;
        }
        int key = event.key();
        if (event.isPaste()) {
            String clipboard = this.minecraft.keyboardHandler.getClipboard();
            if (clipboard != null && !clipboard.isEmpty()) {
                clipboard = NEWLINE_PATTERN.matcher(clipboard).replaceAll("");
                if (spoofInputFocused) {
                    if (ModConfig.INSTANCE.spoofedName == null) ModConfig.INSTANCE.spoofedName = "";
                    int rem = 32 - ModConfig.INSTANCE.spoofedName.length();
                    if (rem > 0) {
                        String insert = clipboard.substring(0, Math.min(rem, clipboard.length()));
                        int pos = Math.max(0, Math.min(spoofCursor, ModConfig.INSTANCE.spoofedName.length()));
                        ModConfig.INSTANCE.spoofedName = ModConfig.INSTANCE.spoofedName.substring(0, pos) + insert + ModConfig.INSTANCE.spoofedName.substring(pos);
                        spoofCursor = pos + insert.length();
                    }
                } else if (pfBlockedKwFocused) {
                    if (ModConfig.INSTANCE.kuudraPfBlockedKeywords == null) ModConfig.INSTANCE.kuudraPfBlockedKeywords = "";
                    int rem = 120 - ModConfig.INSTANCE.kuudraPfBlockedKeywords.length();
                    if (rem > 0) {
                        ModConfig.INSTANCE.kuudraPfBlockedKeywords += clipboard.substring(0, Math.min(rem, clipboard.length()));
                        com.wish.client.features.KuudraPartyHighlightRenderer.clearCache();
                    }
                } else if (pfRequiredKwFocused) {
                    if (ModConfig.INSTANCE.kuudraPfRequiredKeywords == null) ModConfig.INSTANCE.kuudraPfRequiredKeywords = "";
                    int rem = 120 - ModConfig.INSTANCE.kuudraPfRequiredKeywords.length();
                    if (rem > 0) {
                        ModConfig.INSTANCE.kuudraPfRequiredKeywords += clipboard.substring(0, Math.min(rem, clipboard.length()));
                        com.wish.client.features.KuudraPartyHighlightRenderer.clearCache();
                    }
                } else if (hexInputFocused) {
                    String clean = clipboard.trim().toUpperCase();
                    if (!clean.startsWith("#")) clean = "#" + clean;
                    clean = NON_HEX_PATTERN.matcher(clean).replaceAll("");
                    if (clean.length() > 7) clean = clean.substring(0, 7);
                    int pasteTarget = getActiveColorTarget();
                    setHexForColorTarget(pasteTarget, clean);
                    updateHSBFromConfig();
                    if (pasteTarget == COLOR_POPUP_KUUDRA_LAVA && clean.length() == 7) {
                        KuudraManager.syncFromConfig(true);
                    }
                }
                ModConfig.INSTANCE.save();
                return true;
            }
        }
        if (spoofInputFocused) {
            String cur = ModConfig.INSTANCE.spoofedName != null ? ModConfig.INSTANCE.spoofedName : "";
            if (key == InputConstants.KEY_LEFT) {
                spoofCursor = Math.max(0, Math.min(spoofCursor, cur.length()) - 1);
                return true;
            }
            if (key == InputConstants.KEY_RIGHT) {
                spoofCursor = Math.min(cur.length(), Math.max(0, spoofCursor) + 1);
                return true;
            }
            if (key == InputConstants.KEY_HOME) {
                spoofCursor = 0;
                return true;
            }
            if (key == InputConstants.KEY_END) {
                spoofCursor = cur.length();
                return true;
            }
            if (key == InputConstants.KEY_DELETE) {
                int pos = Math.max(0, Math.min(spoofCursor, cur.length()));
                if (pos < cur.length()) {
                    ModConfig.INSTANCE.spoofedName = cur.substring(0, pos) + cur.substring(pos + 1);
                    ModConfig.INSTANCE.save();
                }
                return true;
            }
        }
        if (key == InputConstants.KEY_BACKSPACE) {
            if (pullTextInputFocused && ModConfig.INSTANCE.rendPullCueText != null && !ModConfig.INSTANCE.rendPullCueText.isEmpty()) {
                ModConfig.INSTANCE.rendPullCueText = ModConfig.INSTANCE.rendPullCueText.substring(0, ModConfig.INSTANCE.rendPullCueText.length() - 1);
                ModConfig.INSTANCE.save();
                return true;
            }
            if (pfBlockedKwFocused && ModConfig.INSTANCE.kuudraPfBlockedKeywords != null && !ModConfig.INSTANCE.kuudraPfBlockedKeywords.isEmpty()) {
                ModConfig.INSTANCE.kuudraPfBlockedKeywords = ModConfig.INSTANCE.kuudraPfBlockedKeywords.substring(0, ModConfig.INSTANCE.kuudraPfBlockedKeywords.length() - 1);
                com.wish.client.features.KuudraPartyHighlightRenderer.clearCache();
                ModConfig.INSTANCE.save();
                return true;
            }
            if (pfRequiredKwFocused && ModConfig.INSTANCE.kuudraPfRequiredKeywords != null && !ModConfig.INSTANCE.kuudraPfRequiredKeywords.isEmpty()) {
                ModConfig.INSTANCE.kuudraPfRequiredKeywords = ModConfig.INSTANCE.kuudraPfRequiredKeywords.substring(0, ModConfig.INSTANCE.kuudraPfRequiredKeywords.length() - 1);
                com.wish.client.features.KuudraPartyHighlightRenderer.clearCache();
                ModConfig.INSTANCE.save();
                return true;
            }
            if (spoofInputFocused && ModConfig.INSTANCE.spoofedName != null && !ModConfig.INSTANCE.spoofedName.isEmpty()) {
                int pos = Math.max(0, Math.min(spoofCursor, ModConfig.INSTANCE.spoofedName.length()));
                if (pos > 0) {
                    ModConfig.INSTANCE.spoofedName = ModConfig.INSTANCE.spoofedName.substring(0, pos - 1) + ModConfig.INSTANCE.spoofedName.substring(pos);
                    spoofCursor = pos - 1;
                    ModConfig.INSTANCE.save();
                }
                return true;
            } else if (hexInputFocused) {
                int colorTarget = getActiveColorTarget();
                String cur = getHexForColorTarget(colorTarget);
                if (cur != null && cur.length() > 1) {
                    cur = cur.substring(0, cur.length() - 1);
                    setHexForColorTarget(colorTarget, cur);
                    updateHSBFromConfig();
                    ModConfig.INSTANCE.save();
                }
                return true;
            }
        }
        if (key == InputConstants.KEY_ESCAPE) {
            if (songSettingsOpen) {
                songSettingsOpen = false;
                providerDropdownOpen = false;
                return true;
            }
            if (openCategoryPopup > 0) {
                setCategoryPopup(0);
                return true;
            }
            if (openColorPopupTarget != COLOR_POPUP_NONE) {
                closeColorPopup(true);
                return true;
            }
            if (spoofInputFocused || hexInputFocused || pullTextInputFocused || pfBlockedKwFocused || pfRequiredKwFocused || providerDropdownOpen || cosmeticDropdownOpen || activeVisualDropdown != 0 || activeKuudraKeyDropdown != 0 || activeKuudraPfDropdown != 0 || activeKuudraPfHighlightDropdown != 0) {
                spoofInputFocused = hexInputFocused = pullTextInputFocused = pfBlockedKwFocused = pfRequiredKwFocused = false;
                providerDropdownOpen = false;
                cosmeticDropdownOpen = false;
                activeVisualDropdown = 0;
                activeKuudraKeyDropdown = 0;
                activeKuudraPfDropdown = 0;
                activeKuudraPfHighlightDropdown = 0;
                return true;
            }
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            int mainWinH = computeMainWinH();
            int mainWinY = computeMainWinY(mainWinH);
            int py = mainWinY - 5;

            float barAnim = getBarAnimProgress();
            int vertX = computeVertX(barAnim);
            int cw = computeStandardContentW(vertX);
            int cx = computeStandardContentX(vertX, cw);

            int clipTop = py + 40;
            int clipBottom = mainWinY + mainWinH - 10;
            int clipHeight = clipBottom - clipTop;

            double mx = Minecraft.getInstance().mouseHandler.xpos() * (double)this.width / (double)Minecraft.getInstance().getWindow().getScreenWidth();
            double my = Minecraft.getInstance().mouseHandler.ypos() * (double)this.height / (double)Minecraft.getInstance().getWindow().getScreenHeight();

            if (activeTab == 1) {
                if (pseudoSubWindow > 0) {
                    int winW = 310;
                    int winH = 200;
                    if (pseudoSubWindow == 1) winH = 142;
                    else if (pseudoSubWindow == 2) {
                        winH = 192;
                        if (ModConfig.INSTANCE.pseudoAnimation != 0 && ModConfig.INSTANCE.pseudoAnimation != 2) winH += 40;
                    } else if (pseudoSubWindow == 3) winH = 200;

                    int winX = this.width / 2 - winW / 2;
                    int cyTab1 = this.height / 2 - 80;
                    int dockY = cyTab1 + 36;
                    int btnH = 24;
                    int winY = dockY + btnH + 10;
                    if (winY + winH > this.height - 10) {
                        winY = this.height - winH - 10;
                    }

                    int availH = this.height - winY - 10;
                    int renderWinH = winH > availH && availH > 80 ? availH : winH;
                    int contentClipHeight = renderWinH - 34;
                    int subMaxScroll = Math.max(0, winH - 32 - contentClipHeight);

                    if (mx >= winX && mx <= winX + winW && my >= winY && my <= winY + renderWinH) {
                        if (subMaxScroll > 0) {
                            pseudoSubScrollY = Math.max(0, Math.min(subMaxScroll, pseudoSubScrollY - (int)(scrollY * 18)));
                            return true;
                        }
                    }
                }
            } else if (activeTab == 5 || activeTab == 8) {
                cw = 280;
                cx = this.width / 2 + 55;
                if (activeTab == 8) {
                    clipTop = getCosmeticClipTop(py);
                    clipBottom = getCosmeticClipBottom(py, mainWinH);
                    clipHeight = Math.max(1, clipBottom - clipTop);
                }
            }

            if (mx >= cx && mx <= cx + cw + 10 && my >= clipTop && my <= clipBottom) {
                if (activeTab == 0) {
                    int totalContentH = 0;
                    int hH = 22;
                    totalContentH += hH + 4;
                    if (chatChannelsOpen) totalContentH += 3 * (16 + 3) + 4;
                    totalContentH += hH + 4;
                    if (funCommandsOpen) totalContentH += ((14 + 1) / 2) * (16 + 3) + 4;
                    totalContentH += hH + 4;
                    if (utilityCommandsOpen) totalContentH += ((UTILITY_COMMAND_COUNT + 1) / 2) * (16 + 3) + 4;

                    int maxScroll = Math.max(0, totalContentH - clipHeight);
                    commandsScrollY = Math.max(0, Math.min(maxScroll, commandsScrollY - (int)(scrollY * 18)));
                    return true;
                } else if (activeTab == 2) {
                    int hH = 22;
                    int totalContentH = (hH + 4) * 2 + getRagnarockSectionHeight(hH) + getAutoRequeueSectionHeight(hH);
                    if (dungeonCustomBlocksOpen) totalContentH += (ROW_H + 4) * 2;
                    if (lagTimeLostOpen) totalContentH += (ROW_H + 4);
                    int maxScroll = Math.max(0, totalContentH - clipHeight);
                    dungeonScrollY = Math.max(0, Math.min(maxScroll, dungeonScrollY - (int)(scrollY * 18)));
                    return true;
                } else if (activeTab == 5) {
                    int totalContentH = 0;
                    totalContentH += 30 * 4;
                    totalContentH += 26;

                    int maxScroll = Math.max(0, totalContentH - clipHeight);
                    customPlayerScrollY = Math.max(0, Math.min(maxScroll, customPlayerScrollY - (int)(scrollY * 18)));
                    return true;
                } else if (activeTab == 8) {
                    cosmeticSection.scroll(scrollY, clipHeight);
                    return true;
                } else if (activeTab == 4) {
                    int totalContentH = ROW_H * 2 + 4 * 2 + 10;
                    if (cosmeticDropdownOpen) totalContentH += 18 * 3;

                    int maxScroll = Math.max(0, totalContentH - clipHeight);
                    miscScrollY = Math.max(0, Math.min(maxScroll, miscScrollY - (int)(scrollY * 18)));
                    return true;
                } else if (activeTab == 3) {
                    int totalContentH = 22 + 4 + getRagnarockSectionHeight(22);
                    if (slayerCarryOpen) {
                        totalContentH += (ROW_H + 4) * 2 + 44 + (ROW_H + 4);
                    }
                    int maxScroll = Math.max(0, totalContentH - clipHeight);
                    slayerScrollY = Math.max(0, Math.min(maxScroll, slayerScrollY - (int)(scrollY * 18)));
                    openColorPopupTarget = COLOR_POPUP_NONE;
                    return true;
                } else if (activeTab == 6) {
                    int hH = 22;
                    int totalContentH = getMiningContentHeight(hH);
                    int maxScroll = Math.max(0, totalContentH - clipHeight);
                    miningScrollY = Math.max(0, Math.min(maxScroll, miningScrollY - (int)(scrollY * 18)));
                    openColorPopupTarget = COLOR_POPUP_NONE;
                    return true;
                } else if (activeTab == 7) {
                    int hH = 22;
                    int totalContentH = getVisualContentHeight(hH);
                    activeVisualDropdown = 0;
                    closeColorPopup(true);
                    int maxScroll = Math.max(0, totalContentH - clipHeight);
                    visualScrollY = Math.max(0, Math.min(maxScroll, visualScrollY - (int)(scrollY * 18)));
                    return true;
                } else if (activeTab == 9) {
                    int totalContentH = (22 + 4) * 4 + getKuudraKeySectionHeight(22) + getKuudraPfSectionHeight(22) + getKuudraPfHighlightSectionHeight(22) + getRagnarockSectionHeight(22) + getAutoRequeueSectionHeight(22);
                    if (kuudraLavaSectionOpen) {
                        totalContentH += (ROW_H + 4);
                    }
                    if (kuudraLagSectionOpen) {
                        totalContentH += (ROW_H + 4);
                    }
                    if (kuudraRadarSectionOpen) {
                        totalContentH += (ROW_H + 4) * 3;
                    }
                    if (kuudraRendSectionOpen) {
                        totalContentH += (ROW_H + 4) * 2 + (22 + 4) * 2;
                        if (kuudraPullTimerOpen) {
                            totalContentH += (ROW_H + 4) + 30;
                        }
                        if (kuudraBoneSpotOpen) {
                            totalContentH += (ROW_H + 4) + 30;
                        }
                    }
                    int maxScroll = Math.max(0, totalContentH - clipHeight);
                    kuudraScrollY = Math.max(0, Math.min(maxScroll, kuudraScrollY - (int)(scrollY * 18)));
                    openColorPopupTarget = COLOR_POPUP_NONE;
                    activeKuudraKeyDropdown = 0;
                    activeKuudraPfDropdown = 0;
                    activeKuudraPfHighlightDropdown = 0;
                    return true;
                }
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean shouldCloseOnEsc() { return true; }

    private int getAutoRequeueSectionHeight(int hH) {
        return (hH + 4) + (autoRequeueSectionOpen ? 30 + (ROW_H + 4) * 3 : 0);
    }

    private int getKuudraKeySectionHeight(int hH) {
        return (hH + 4) + (kuudraKeySectionOpen ? (ROW_H + 4) * 2 : 0);
    }

    private int renderKuudraKeyDropdownRow(
            GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int rx, int ry, int rw,
            String label, String value, int dropdownId, int mx, int my, int colHover, int colAccent,
            String tipTitle, String tipDesc
    ) {
        boolean isOpen = (activeKuudraKeyDropdown == dropdownId);
        RenderUtils.fillRoundedRect(g, rx, ry, rw, ROW_H, 3, 0x22222855);
        g.text(font, label, rx + 8, ry + (ROW_H - 8) / 2, COL_TEXT);
        int dropW = 136;
        int bx = rx + rw - dropW - 6;
        int by = ry + 2;
        int bh = ROW_H - 4;
        boolean bHover = mx >= bx && mx < bx + dropW && my >= by && my < by + bh;
        RenderUtils.fillRoundedRect(g, bx, by, dropW, bh, 3, bHover ? colHover : 0x44000000);
        RenderUtils.drawGradientOutline(g, bx, by, dropW, bh, 3, (bHover || isOpen) ? colAccent : 0x33FFFFFF, 0x11000000);
        g.text(font, value, bx + 8, by + 4, COL_TEXT);
        g.text(font, isOpen ? "▲" : "▼", bx + dropW - 14, by + 4, 0xFFAAAAAA);
        if (isOpen) {
            kuudraKeyDropX = bx;
            kuudraKeyDropY = by + bh + 2;
            kuudraKeyDropW = dropW;
        }
        boolean rowHover = mx >= rx && mx < rx + rw && my >= ry && my < ry + ROW_H;
        if (rowHover && tipTitle != null && activeKuudraKeyDropdown == 0) {
            hoveredTooltipTitle = tipTitle;
            hoveredTooltipDesc = tipDesc;
        }
        return ry + ROW_H + 4;
    }

    private int renderKuudraKeySection(
            GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int cx, int cy, int cw, int hH,
            int clipTop, int clipBottom, int mx, int my, int colHover, int colAccent
    ) {
        int headerY = cy;
        boolean headerHover = (mx >= cx && mx < cx + cw && my >= Math.max(headerY, clipTop) && my < Math.min(headerY + hH, clipBottom));
        RenderUtils.fillRoundedRect(g, cx, headerY, cw, hH, 4, kuudraKeySectionOpen ? colHover : (headerHover ? 0x44444455 : 0x2A2A2E55));
        RenderUtils.drawGradientOutline(g, cx, headerY, cw, hH, 4, kuudraKeySectionOpen ? colAccent : 0x55888888, 0x22444444);
        g.text(font, (kuudraKeySectionOpen ? "▼ " : "▶ ") + "Kuudra Key Tracker", cx + 8, headerY + 7, COL_TEXT);
        RenderUtils.drawPillSwitch(g, cx, headerY, cw, hH, ModConfig.INSTANCE.enableKuudraKeyTracker, isHeaderDotClicked(mx, my, cx, headerY, cw), colAccent);
        if (headerHover && activeKuudraKeyDropdown == 0) {
            hoveredTooltipTitle = "Kuudra Key Tracker";
            hoveredTooltipDesc = "Shows automatically near Barbarian/Mage Emissary with clickable /bz commands & sign fill.";
        }
        cy += hH + 4;

        if (kuudraKeySectionOpen) {
            var faction = com.wish.client.features.KuudraKeyTracker.Faction.fromKey(ModConfig.INSTANCE.kuudraKeyFaction);
            var tier = com.wish.client.features.KuudraKeyTracker.KuudraTier.fromKey(ModConfig.INSTANCE.kuudraKeyTier);
            String factionLabel = faction == com.wish.client.features.KuudraKeyTracker.Faction.MAGE
                    ? "Mage (Mycelium)"
                    : "Barbarian (Red Sand)";
            cy = renderKuudraKeyDropdownRow(
                    g, font, cx + 10, cy, cw - 10, "Faction", factionLabel, 1, mx, my, colHover, colAccent,
                    "Faction", "Only shows the HUD near the selected emissary (Barbarian or Mage)."
            );
            cy = renderKuudraKeyDropdownRow(
                    g, font, cx + 10, cy, cw - 10, "Key Tier", tier.displayName() + " (" + tier.shortLabel() + ")", 2, mx, my, colHover, colAccent,
                    "Key Tier", "Choose Kuudra tier (auto-detected from scoreboard when in Kuudra)."
            );
        }
        return cy;
    }

    private void renderActiveKuudraKeyDropdown(
            GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int mx, int my, int colAccent
    ) {
        if (!kuudraKeySectionOpen || activeKuudraKeyDropdown == 0) {
            return;
        }
        String[] labels;
        int selectedIdx;
        if (activeKuudraKeyDropdown == 1) {
            labels = new String[]{"Barbarian (Red Sand)", "Mage (Mycelium)"};
            selectedIdx = com.wish.client.features.KuudraKeyTracker.Faction.fromKey(ModConfig.INSTANCE.kuudraKeyFaction)
                    == com.wish.client.features.KuudraKeyTracker.Faction.MAGE ? 1 : 0;
        } else {
            var tiers = com.wish.client.features.KuudraKeyTracker.KuudraTier.values();
            labels = new String[tiers.length];
            for (int i = 0; i < tiers.length; i++) {
                labels[i] = tiers[i].displayName() + " (" + tiers[i].shortLabel() + ")";
            }
            selectedIdx = com.wish.client.features.KuudraKeyTracker.KuudraTier.fromKey(ModConfig.INSTANCE.kuudraKeyTier).ordinal();
        }
        int dropH = labels.length * 18 + 4;
        RenderUtils.fillRoundedRect(g, kuudraKeyDropX, kuudraKeyDropY, kuudraKeyDropW, dropH, 4, 0xEE161620);
        RenderUtils.drawGradientOutline(g, kuudraKeyDropX, kuudraKeyDropY, kuudraKeyDropW, dropH, 4, colAccent, 0x44444444);
        for (int i = 0; i < labels.length; i++) {
            int iy = kuudraKeyDropY + 2 + i * 18;
            boolean iHover = mx >= kuudraKeyDropX && mx < kuudraKeyDropX + kuudraKeyDropW && my >= iy && my < iy + 18;
            if (iHover) {
                RenderUtils.fillRoundedRect(g, kuudraKeyDropX + 2, iy, kuudraKeyDropW - 4, 18, (i == labels.length - 1 ? 3 : 2), 0x33FFFFFF);
            }
            boolean isSelected = (selectedIdx == i);
            g.text(font, labels[i], kuudraKeyDropX + 8, iy + 5, isSelected ? colAccent : 0xFFFFFFFF);
            if (isSelected) {
                g.text(font, "✓", kuudraKeyDropX + kuudraKeyDropW - 14, iy + 5, colAccent);
            }
        }
    }

    private boolean handleOpenKuudraKeyDropdownPopupClick(int mx, int my) {
        if (!kuudraKeySectionOpen || activeKuudraKeyDropdown == 0) {
            return false;
        }
        int count = (activeKuudraKeyDropdown == 1)
                ? 2
                : com.wish.client.features.KuudraKeyTracker.KuudraTier.values().length;
        int dropH = count * 18 + 4;
        if (mx >= kuudraKeyDropX && mx < kuudraKeyDropX + kuudraKeyDropW
                && my >= kuudraKeyDropY && my < kuudraKeyDropY + dropH) {
            int idx = Math.max(0, Math.min(count - 1, (my - (kuudraKeyDropY + 2)) / 18));
            if (activeKuudraKeyDropdown == 1) {
                com.wish.client.features.KuudraKeyTracker.setFaction(
                        idx == 1 ? com.wish.client.features.KuudraKeyTracker.Faction.MAGE
                                 : com.wish.client.features.KuudraKeyTracker.Faction.BARBARIAN
                );
            } else {
                var tiers = com.wish.client.features.KuudraKeyTracker.KuudraTier.values();
                com.wish.client.features.KuudraKeyTracker.setTier(tiers[idx]);
            }
            activeKuudraKeyDropdown = 0;
            return true;
        }
        return false;
    }

    private int handleKuudraKeyClick(int mx, int my, int cx, int cy, int cw, int hH) {
        if (isHeaderDotClicked(mx, my, cx, cy, cw)) {
            ModConfig.INSTANCE.enableKuudraKeyTracker = !ModConfig.INSTANCE.enableKuudraKeyTracker;
            ModConfig.INSTANCE.save();
            activeKuudraKeyDropdown = 0;
            return -1;
        } else if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH) {
            kuudraKeySectionOpen = !kuudraKeySectionOpen;
            activeKuudraKeyDropdown = 0;
            return -1;
        }
        cy += hH + 4;

        if (kuudraKeySectionOpen) {
            int dropW = 136;
            int bx = cx + cw - dropW - 6;
            if (mx >= bx && mx < bx + dropW && my >= cy && my < cy + ROW_H) {
                activeKuudraKeyDropdown = (activeKuudraKeyDropdown == 1 ? 0 : 1);
                return -1;
            }
            cy += ROW_H + 4;

            if (mx >= bx && mx < bx + dropW && my >= cy && my < cy + ROW_H) {
                activeKuudraKeyDropdown = (activeKuudraKeyDropdown == 2 ? 0 : 2);
                return -1;
            }
            cy += ROW_H + 4;
        }
        activeKuudraKeyDropdown = 0;
        return cy;
    }

    private int getKuudraPfSectionHeight(int hH) {
        return (hH + 4) + (kuudraPfSectionOpen ? (ROW_H + 4) * 6 + 30 : 0);
    }

    private int renderKuudraPfDropdownRow(
            GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int rx, int ry, int rw,
            String label, String value, int dropdownId, int mx, int my, int colHover, int colAccent,
            String tipTitle, String tipDesc
    ) {
        boolean isOpen = (activeKuudraPfDropdown == dropdownId);
        RenderUtils.fillRoundedRect(g, rx, ry, rw, ROW_H, 3, 0x22222855);
        g.text(font, label, rx + 8, ry + (ROW_H - 8) / 2, COL_TEXT);
        int dropW = 136;
        int bx = rx + rw - dropW - 6;
        int by = ry + 2;
        int bh = ROW_H - 4;
        boolean bHover = mx >= bx && mx < bx + dropW && my >= by && my < by + bh;
        RenderUtils.fillRoundedRect(g, bx, by, dropW, bh, 3, bHover ? colHover : 0x44000000);
        RenderUtils.drawGradientOutline(g, bx, by, dropW, bh, 3, (bHover || isOpen) ? colAccent : 0x33FFFFFF, 0x11000000);
        g.text(font, value, bx + 8, by + 4, COL_TEXT);
        g.text(font, isOpen ? "▲" : "▼", bx + dropW - 14, by + 4, 0xFFAAAAAA);
        if (isOpen) {
            kuudraPfDropX = bx;
            kuudraPfDropY = by + bh + 2;
            kuudraPfDropW = dropW;
        }
        boolean rowHover = mx >= rx && mx < rx + rw && my >= ry && my < ry + ROW_H;
        if (rowHover && tipTitle != null && activeKuudraPfDropdown == 0) {
            hoveredTooltipTitle = tipTitle;
            hoveredTooltipDesc = tipDesc;
        }
        return ry + ROW_H + 4;
    }

    private int renderKuudraPfSection(
            GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int cx, int cy, int cw, int hH,
            int clipTop, int clipBottom, int mx, int my, int colHover, int colAccent
    ) {
        int headerY = cy;
        boolean headerHover = (mx >= cx && mx < cx + cw && my >= Math.max(headerY, clipTop) && my < Math.min(headerY + hH, clipBottom));
        RenderUtils.fillRoundedRect(g, cx, headerY, cw, hH, 4, kuudraPfSectionOpen ? colHover : (headerHover ? 0x44444455 : 0x2A2A2E55));
        RenderUtils.drawGradientOutline(g, cx, headerY, cw, hH, 4, kuudraPfSectionOpen ? colAccent : 0x55888888, 0x22444444);
        g.text(font, (kuudraPfSectionOpen ? "▼ " : "▶ ") + "Kuudra Party Checker", cx + 8, headerY + 7, COL_TEXT);
        RenderUtils.drawPillSwitch(g, cx, headerY, cw, hH, ModConfig.INSTANCE.enableKuudraPfChecker, isHeaderDotClicked(mx, my, cx, headerY, cw), colAccent);
        if (headerHover && activeKuudraPfDropdown == 0) {
            hoveredTooltipTitle = "Kuudra Party Checker";
            hoveredTooltipDesc = "Checks players joining PF and posts clickable [Kick] / [Inform] buttons (no auto-kick).";
        }
        cy += hH + 4;

        if (kuudraPfSectionOpen) {
            var tier = com.wish.client.features.KuudraKeyTracker.KuudraTier.fromKey(ModConfig.INSTANCE.kuudraPfTier);
            cy = renderKuudraPfDropdownRow(
                    g, font, cx + 10, cy, cw - 10, "Tier", tier.displayName() + " (" + tier.shortLabel() + ")", 1, mx, my, colHover, colAccent,
                    "Tier", "Kuudra tier checked for minimum completions."
            );
            String modeLabel = ModConfig.INSTANCE.kuudraPfRendMode ? "Rend" : "Non-Rend";
            cy = renderKuudraPfDropdownRow(
                    g, font, cx + 10, cy, cw - 10, "Mode", modeLabel, 2, mx, my, colHover, colAccent,
                    "Gear Mode", "Rend checks Term Rend + Bone Rend. Non-Rend checks Term + Wither Blade."
            );
            cy = renderSlider(g, font, cx + 10, cy, cw - 10, "Min Completions", ModConfig.INSTANCE.kuudraPfMinCompletions, mx, my, 27, 0.0f, 5000.0f);
            cy = renderToggle(
                    g, font, cx + 10, cy, cw - 10, "Flag API Off", ModConfig.INSTANCE.kuudraPfFlagApiOff, mx, my,
                    "Flag API Off", "Flags players whose Inventory API is disabled."
            );
            cy = renderToggle(
                    g, font, cx + 10, cy, cw - 10, "PF Tooltip Stats", ModConfig.INSTANCE.enableKuudraPfTooltip, mx, my,
                    "PF Tooltip Stats", "Shows Runs, MP & Rend status on Kuudra Party Finder tooltips (loaded on hover)."
            );
            cy = renderToggle(
                    g, font, cx + 10, cy, cw - 10, "Auto Kick", ModConfig.INSTANCE.kuudraPfAutoKick, mx, my,
                    "Auto Kick", "Automatically kicks PF joiners who fail requirements (never on manual checkKuudra)."
            );
            cy = renderToggle(
                    g, font, cx + 10, cy, cw - 10, "Send Kick Reason (/pc)", ModConfig.INSTANCE.kuudraPfSendKickReason, mx, my,
                    "Send Kick Reason (/pc)", "Sends the English kick reason in party chat before kicking."
            );
        }
        return cy;
    }

    private void renderActiveKuudraPfDropdown(
            GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int mx, int my, int colAccent
    ) {
        if (!kuudraPfSectionOpen || activeKuudraPfDropdown == 0) {
            return;
        }
        String[] labels;
        int selectedIdx;
        if (activeKuudraPfDropdown == 1) {
            var tiers = com.wish.client.features.KuudraKeyTracker.KuudraTier.values();
            labels = new String[tiers.length];
            for (int i = 0; i < tiers.length; i++) {
                labels[i] = tiers[i].displayName() + " (" + tiers[i].shortLabel() + ")";
            }
            selectedIdx = com.wish.client.features.KuudraKeyTracker.KuudraTier.fromKey(ModConfig.INSTANCE.kuudraPfTier).ordinal();
        } else {
            labels = new String[]{"Rend", "Non-Rend"};
            selectedIdx = ModConfig.INSTANCE.kuudraPfRendMode ? 0 : 1;
        }
        int dropH = labels.length * 18 + 4;
        RenderUtils.fillRoundedRect(g, kuudraPfDropX, kuudraPfDropY, kuudraPfDropW, dropH, 4, 0xEE161620);
        RenderUtils.drawGradientOutline(g, kuudraPfDropX, kuudraPfDropY, kuudraPfDropW, dropH, 4, colAccent, 0x44444444);
        for (int i = 0; i < labels.length; i++) {
            int iy = kuudraPfDropY + 2 + i * 18;
            boolean iHover = mx >= kuudraPfDropX && mx < kuudraPfDropX + kuudraPfDropW && my >= iy && my < iy + 18;
            if (iHover) {
                RenderUtils.fillRoundedRect(g, kuudraPfDropX + 2, iy, kuudraPfDropW - 4, 18, (i == labels.length - 1 ? 3 : 2), 0x33FFFFFF);
            }
            boolean isSelected = (selectedIdx == i);
            g.text(font, labels[i], kuudraPfDropX + 8, iy + 5, isSelected ? colAccent : 0xFFFFFFFF);
            if (isSelected) {
                g.text(font, "✓", kuudraPfDropX + kuudraPfDropW - 14, iy + 5, colAccent);
            }
        }
    }

    private boolean handleOpenKuudraPfDropdownPopupClick(int mx, int my) {
        if (!kuudraPfSectionOpen || activeKuudraPfDropdown == 0) {
            return false;
        }
        int count = (activeKuudraPfDropdown == 1)
                ? com.wish.client.features.KuudraKeyTracker.KuudraTier.values().length
                : 2;
        int dropH = count * 18 + 4;
        if (mx >= kuudraPfDropX && mx < kuudraPfDropX + kuudraPfDropW
                && my >= kuudraPfDropY && my < kuudraPfDropY + dropH) {
            int idx = Math.max(0, Math.min(count - 1, (my - (kuudraPfDropY + 2)) / 18));
            if (activeKuudraPfDropdown == 1) {
                var tiers = com.wish.client.features.KuudraKeyTracker.KuudraTier.values();
                ModConfig.INSTANCE.kuudraPfTier = tiers[idx].name();
            } else {
                ModConfig.INSTANCE.kuudraPfRendMode = (idx == 0);
            }
            ModConfig.INSTANCE.save();
            activeKuudraPfDropdown = 0;
            return true;
        }
        return false;
    }

    private int handleKuudraPfClick(int mx, int my, int cx, int cy, int cw, int hH) {
        if (isHeaderDotClicked(mx, my, cx, cy, cw)) {
            ModConfig.INSTANCE.enableKuudraPfChecker = !ModConfig.INSTANCE.enableKuudraPfChecker;
            ModConfig.INSTANCE.save();
            activeKuudraPfDropdown = 0;
            return -1;
        } else if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH) {
            kuudraPfSectionOpen = !kuudraPfSectionOpen;
            activeKuudraPfDropdown = 0;
            return -1;
        }
        cy += hH + 4;

        if (kuudraPfSectionOpen) {
            int dropW = 136;
            int bx = cx + cw - dropW - 6;
            if (mx >= bx && mx < bx + dropW && my >= cy && my < cy + ROW_H) {
                activeKuudraPfDropdown = (activeKuudraPfDropdown == 1 ? 0 : 1);
                activeKuudraKeyDropdown = 0;
                return -1;
            }
            cy += ROW_H + 4;

            if (mx >= bx && mx < bx + dropW && my >= cy && my < cy + ROW_H) {
                activeKuudraPfDropdown = (activeKuudraPfDropdown == 2 ? 0 : 2);
                activeKuudraKeyDropdown = 0;
                return -1;
            }
            cy += ROW_H + 4;

            if (mx >= cx + 10 && mx < cx + cw && my >= cy && my < cy + 26) {
                draggingSlider = 27;
                applyVisualSliderValue(27, mx, cx, cw);
                ModConfig.INSTANCE.save();
                return -1;
            }
            cy += 30;

            if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) {
                ModConfig.INSTANCE.kuudraPfFlagApiOff = !ModConfig.INSTANCE.kuudraPfFlagApiOff;
                ModConfig.INSTANCE.save();
                return -1;
            }
            cy += ROW_H + 4;

            if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) {
                ModConfig.INSTANCE.enableKuudraPfTooltip = !ModConfig.INSTANCE.enableKuudraPfTooltip;
                ModConfig.INSTANCE.save();
                return -1;
            }
            cy += ROW_H + 4;

            if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) {
                ModConfig.INSTANCE.kuudraPfAutoKick = !ModConfig.INSTANCE.kuudraPfAutoKick;
                ModConfig.INSTANCE.save();
                return -1;
            }
            cy += ROW_H + 4;

            if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) {
                ModConfig.INSTANCE.kuudraPfSendKickReason = !ModConfig.INSTANCE.kuudraPfSendKickReason;
                ModConfig.INSTANCE.save();
                return -1;
            }
            cy += ROW_H + 4;
        }
        activeKuudraPfDropdown = 0;
        return cy;
    }

    private int getKuudraPfHighlightSectionHeight(int hH) {
        return (hH + 4) + (kuudraPfHighlightSectionOpen ? (ROW_H + 4) * 6 : 0);
    }

    private int renderKuudraPfHlDropdownRow(
            GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int rx, int ry, int rw,
            String label, String value, int dropdownId, int mx, int my, int colHover, int colAccent,
            String tipTitle, String tipDesc
    ) {
        boolean isOpen = (activeKuudraPfHighlightDropdown == dropdownId);
        RenderUtils.fillRoundedRect(g, rx, ry, rw, ROW_H, 3, 0x22222855);
        g.text(font, label, rx + 8, ry + (ROW_H - 8) / 2, COL_TEXT);
        int dropW = 136;
        int bx = rx + rw - dropW - 6;
        int by = ry + 2;
        int bh = ROW_H - 4;
        boolean bHover = mx >= bx && mx < bx + dropW && my >= by && my < by + bh;
        RenderUtils.fillRoundedRect(g, bx, by, dropW, bh, 3, bHover ? colHover : 0x44000000);
        RenderUtils.drawGradientOutline(g, bx, by, dropW, bh, 3, (bHover || isOpen) ? colAccent : 0x33FFFFFF, 0x11000000);
        g.text(font, value, bx + 8, by + 4, COL_TEXT);
        g.text(font, isOpen ? "▲" : "▼", bx + dropW - 14, by + 4, 0xFFAAAAAA);
        if (isOpen) {
            kuudraPfHlDropX = bx;
            kuudraPfHlDropY = by + bh + 2;
            kuudraPfHlDropW = dropW;
        }
        boolean rowHover = mx >= rx && mx < rx + rw && my >= ry && my < ry + ROW_H;
        if (rowHover && tipTitle != null && activeKuudraPfHighlightDropdown == 0) {
            hoveredTooltipTitle = tipTitle;
            hoveredTooltipDesc = tipDesc;
        }
        return ry + ROW_H + 4;
    }

    private int renderKuudraPfHlTextRow(
            GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int rx, int ry, int rw,
            String label, String value, boolean focused, int clipTop, int clipBottom,
            int mx, int my, int colAccent, String tipTitle, String tipDesc
    ) {
        boolean hover = (mx >= rx && mx < rx + rw && my >= Math.max(ry, clipTop) && my < Math.min(ry + ROW_H, clipBottom));
        RenderUtils.fillRoundedRect(g, rx, ry, rw, ROW_H, 4, focused ? 0x553A3A50 : (hover ? 0x443A3A42 : 0x2A2A2E33));
        RenderUtils.drawGradientOutline(g, rx, ry, rw, ROW_H, 4, focused ? colAccent : (hover ? 0x66888888 : 0x33555555), 0x22222222);
        g.text(font, label, rx + 8, ry + 7, COL_TEXT);
        int boxW = 136;
        int boxX = rx + rw - boxW - 6;
        RenderUtils.fillRoundedRect(g, boxX, ry + 3, boxW, ROW_H - 6, 3, 0x66121218);
        RenderUtils.drawGradientOutline(g, boxX, ry + 3, boxW, ROW_H - 6, 3, focused ? colAccent : 0x44777777, 0x22222222);
        String safeVal = value != null ? value : "";
        String shown = safeVal.isEmpty() && !focused ? "e.g. a, b" : safeVal;
        int maxChars = 20;
        if (shown.length() > maxChars) {
            shown = shown.substring(shown.length() - maxChars);
        }
        if (focused && (System.currentTimeMillis() / 500) % 2 == 0) {
            shown = shown + "_";
        }
        g.text(font, shown, boxX + 5, ry + 7, safeVal.isEmpty() && !focused ? 0xFF777777 : 0xFFFFFFFF);
        if (hover && activeKuudraPfHighlightDropdown == 0) {
            hoveredTooltipTitle = tipTitle;
            hoveredTooltipDesc = tipDesc;
        }
        return ry + ROW_H + 4;
    }

    private static String pfModeFilterLabel(String key) {
        if ("REND".equalsIgnoreCase(key)) {
            return "Rend";
        }
        if ("NON_REND".equalsIgnoreCase(key)) {
            return "Non-Rend";
        }
        return "Any";
    }

    private int renderKuudraPfHighlightSection(
            GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int cx, int cy, int cw, int hH,
            int clipTop, int clipBottom, int mx, int my, int colHover, int colAccent
    ) {
        int headerY = cy;
        boolean headerHover = (mx >= cx && mx < cx + cw && my >= Math.max(headerY, clipTop) && my < Math.min(headerY + hH, clipBottom));
        RenderUtils.fillRoundedRect(g, cx, headerY, cw, hH, 4, kuudraPfHighlightSectionOpen ? colHover : (headerHover ? 0x44444455 : 0x2A2A2E55));
        RenderUtils.drawGradientOutline(g, cx, headerY, cw, hH, 4, kuudraPfHighlightSectionOpen ? colAccent : 0x55888888, 0x22444444);
        g.text(font, (kuudraPfHighlightSectionOpen ? "▼ " : "▶ ") + "Kuudra PF Highlight", cx + 8, headerY + 7, COL_TEXT);
        RenderUtils.drawPillSwitch(g, cx, headerY, cw, hH, ModConfig.INSTANCE.enableKuudraPfHighlight, isHeaderDotClicked(mx, my, cx, headerY, cw), colAccent);
        if (headerHover && activeKuudraPfHighlightDropdown == 0) {
            hoveredTooltipTitle = "Kuudra PF Highlight";
            hoveredTooltipDesc = "Colors Kuudra Party Finder slot backgrounds based on notes, reqs and your stats.";
        }
        cy += hH + 4;

        if (kuudraPfHighlightSectionOpen) {
            int rx = cx + 10;
            int rw = cw - 10;
            cy = renderKuudraPfHlDropdownRow(
                    g, font, rx, cy, rw, "Mode Filter", pfModeFilterLabel(ModConfig.INSTANCE.kuudraPfHighlightMode), 1,
                    mx, my, colHover, colAccent, "Mode Filter", "Filters Rend vs Non-Rend notes."
            );
            cy = renderToggle(
                    g, font, rx, cy, rw, "Red on Carry Notes", ModConfig.INSTANCE.kuudraPfBlockCarry, mx, my,
                    "Red on Carry Notes", "Highlights carry / paid / selling notes as unjoinable."
            );
            cy = renderToggle(
                    g, font, rx, cy, rw, "Warn on VC Notes", ModConfig.INSTANCE.kuudraPfWarnVc, mx, my,
                    "Warn on VC Notes", "Highlights notes asking for VC in the warning color."
            );
            cy = renderToggle(
                    g, font, rx, cy, rw, "Warn on Stun Notes", ModConfig.INSTANCE.kuudraPfWarnStun, mx, my,
                    "Warn on Stun Notes", "Highlights notes asking for Stun when you cannot stun."
            );
            cy = renderKuudraPfHlTextRow(
                    g, font, rx, cy, rw, "Blocked Keywords", ModConfig.INSTANCE.kuudraPfBlockedKeywords, pfBlockedKwFocused,
                    clipTop, clipBottom, mx, my, colAccent, "Blocked Keywords", "Comma-separated note keywords marked red."
            );
            cy = renderKuudraPfHlTextRow(
                    g, font, rx, cy, rw, "Required Keywords", ModConfig.INSTANCE.kuudraPfRequiredKeywords, pfRequiredKwFocused,
                    clipTop, clipBottom, mx, my, colAccent, "Required Keywords", "Comma-separated keywords; note must match at least one."
            );
        }
        return cy;
    }

    private void renderActiveKuudraPfHighlightDropdown(
            GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int mx, int my, int colAccent
    ) {
        if (!kuudraPfHighlightSectionOpen || activeKuudraPfHighlightDropdown == 0) {
            return;
        }
        String[] labels = new String[]{"Any", "Rend", "Non-Rend"};
        String cur = ModConfig.INSTANCE.kuudraPfHighlightMode;
        int selectedIdx = "REND".equalsIgnoreCase(cur) ? 1 : ("NON_REND".equalsIgnoreCase(cur) ? 2 : 0);
        int dropH = labels.length * 18 + 4;
        RenderUtils.fillRoundedRect(g, kuudraPfHlDropX, kuudraPfHlDropY, kuudraPfHlDropW, dropH, 4, 0xEE161620);
        RenderUtils.drawGradientOutline(g, kuudraPfHlDropX, kuudraPfHlDropY, kuudraPfHlDropW, dropH, 4, colAccent, 0x44444444);
        for (int i = 0; i < labels.length; i++) {
            int iy = kuudraPfHlDropY + 2 + i * 18;
            boolean iHover = mx >= kuudraPfHlDropX && mx < kuudraPfHlDropX + kuudraPfHlDropW && my >= iy && my < iy + 18;
            if (iHover) {
                RenderUtils.fillRoundedRect(g, kuudraPfHlDropX + 2, iy, kuudraPfHlDropW - 4, 18, (i == labels.length - 1 ? 3 : 2), 0x33FFFFFF);
            }
            boolean isSelected = (selectedIdx == i);
            g.text(font, labels[i], kuudraPfHlDropX + 8, iy + 5, isSelected ? colAccent : 0xFFFFFFFF);
            if (isSelected) {
                g.text(font, "✓", kuudraPfHlDropX + kuudraPfHlDropW - 14, iy + 5, colAccent);
            }
        }
    }

    private boolean handleOpenKuudraPfHighlightDropdownPopupClick(int mx, int my) {
        if (!kuudraPfHighlightSectionOpen || activeKuudraPfHighlightDropdown == 0) {
            return false;
        }
        int count = 3;
        int dropH = count * 18 + 4;
        if (mx >= kuudraPfHlDropX && mx < kuudraPfHlDropX + kuudraPfHlDropW
                && my >= kuudraPfHlDropY && my < kuudraPfHlDropY + dropH) {
            int idx = Math.max(0, Math.min(count - 1, (my - (kuudraPfHlDropY + 2)) / 18));
            ModConfig.INSTANCE.kuudraPfHighlightMode = switch (idx) {
                case 1 -> "REND";
                case 2 -> "NON_REND";
                default -> "ANY";
            };
            com.wish.client.features.KuudraPartyHighlightRenderer.clearCache();
            ModConfig.INSTANCE.save();
            activeKuudraPfHighlightDropdown = 0;
            return true;
        }
        return false;
    }

    private int handleKuudraPfHighlightClick(int mx, int my, int cx, int cy, int cw, int hH) {
        if (isHeaderDotClicked(mx, my, cx, cy, cw)) {
            ModConfig.INSTANCE.enableKuudraPfHighlight = !ModConfig.INSTANCE.enableKuudraPfHighlight;
            com.wish.client.features.KuudraPartyHighlightRenderer.clearCache();
            ModConfig.INSTANCE.save();
            activeKuudraPfHighlightDropdown = 0;
            return -1;
        } else if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH) {
            kuudraPfHighlightSectionOpen = !kuudraPfHighlightSectionOpen;
            activeKuudraPfHighlightDropdown = 0;
            pfBlockedKwFocused = false;
            pfRequiredKwFocused = false;
            return -1;
        }
        cy += hH + 4;

        if (kuudraPfHighlightSectionOpen) {
            int rx = cx + 10;
            int rw = cw - 10;
            int dropW = 136;
            int bx = rx + rw - dropW - 6;

            if (mx >= bx && mx < bx + dropW && my >= cy && my < cy + ROW_H) {
                activeKuudraPfHighlightDropdown = (activeKuudraPfHighlightDropdown == 1 ? 0 : 1);
                activeKuudraKeyDropdown = 0;
                activeKuudraPfDropdown = 0;
                return -1;
            }
            cy += ROW_H + 4;

            if (isToggleBtnClicked(mx, my, rx, cy, rw)) {
                ModConfig.INSTANCE.kuudraPfBlockCarry = !ModConfig.INSTANCE.kuudraPfBlockCarry;
                com.wish.client.features.KuudraPartyHighlightRenderer.clearCache();
                ModConfig.INSTANCE.save();
                return -1;
            }
            cy += ROW_H + 4;

            if (isToggleBtnClicked(mx, my, rx, cy, rw)) {
                ModConfig.INSTANCE.kuudraPfWarnVc = !ModConfig.INSTANCE.kuudraPfWarnVc;
                com.wish.client.features.KuudraPartyHighlightRenderer.clearCache();
                ModConfig.INSTANCE.save();
                return -1;
            }
            cy += ROW_H + 4;

            if (isToggleBtnClicked(mx, my, rx, cy, rw)) {
                ModConfig.INSTANCE.kuudraPfWarnStun = !ModConfig.INSTANCE.kuudraPfWarnStun;
                com.wish.client.features.KuudraPartyHighlightRenderer.clearCache();
                ModConfig.INSTANCE.save();
                return -1;
            }
            cy += ROW_H + 4;

            if (mx >= rx && mx < rx + rw && my >= cy && my < cy + ROW_H) {
                pfBlockedKwFocused = true;
                pfRequiredKwFocused = false;
                hexInputFocused = false;
                spoofInputFocused = false;
                pullTextInputFocused = false;
                return -1;
            }
            cy += ROW_H + 4;

            if (mx >= rx && mx < rx + rw && my >= cy && my < cy + ROW_H) {
                pfRequiredKwFocused = true;
                pfBlockedKwFocused = false;
                hexInputFocused = false;
                spoofInputFocused = false;
                pullTextInputFocused = false;
                return -1;
            }
            cy += ROW_H + 4;
        }
        activeKuudraPfHighlightDropdown = 0;
        pfBlockedKwFocused = false;
        pfRequiredKwFocused = false;
        return cy;
    }

    private int getRagnarockSectionHeight(int hH) {
        return (hH + 4) + (ragnarockSectionOpen ? (ROW_H + 4) * 2 : 0);
    }

    private int renderRagnarockSection(
            GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int cx, int cy, int cw, int hH,
            int clipTop, int clipBottom, int mx, int my, int colHover, int colAccent
    ) {
        int ragHeaderY = cy;
        boolean ragHeaderHover = (mx >= cx && mx < cx + cw && my >= Math.max(ragHeaderY, clipTop) && my < Math.min(ragHeaderY + hH, clipBottom));
        RenderUtils.fillRoundedRect(g, cx, ragHeaderY, cw, hH, 4, ragnarockSectionOpen ? colHover : (ragHeaderHover ? 0x44444455 : 0x2A2A2E55));
        RenderUtils.drawGradientOutline(g, cx, ragHeaderY, cw, hH, 4, ragnarockSectionOpen ? colAccent : 0x55888888, 0x22444444);
        g.text(font, (ragnarockSectionOpen ? "▼ " : "▶ ") + "Ragnarock Strength Alert", cx + 8, ragHeaderY + 7, COL_TEXT);
        RenderUtils.drawPillSwitch(g, cx, ragHeaderY, cw, hH, ModConfig.INSTANCE.enableRagnarockChat, isHeaderDotClicked(mx, my, cx, ragHeaderY, cw), colAccent);
        if (ragHeaderHover) {
            hoveredTooltipTitle = "Ragnarock Strength Alert";
            hoveredTooltipDesc = "Shows Strength gained from Ragnarock Axe in chat (shared across Kuudra, Dungeon & Slayer).";
        }
        cy += hH + 4;

        if (ragnarockSectionOpen) {
            cy = renderToggle(
                    g, font, cx + 10, cy, cw - 10, "Ragnarock HUD (+Strength)", ModConfig.INSTANCE.enableRagnarockHud, mx, my,
                    "Ragnarock HUD (+Strength)", "Shows +{strength} ❁ on screen for 2s when Ragnarock activates (movable in Edit HUD)."
            );
            cy = renderToggle(
                    g, font, cx + 10, cy, cw - 10, "Send in Party Chat (/pc)", ModConfig.INSTANCE.enableRagnarockPartyChat, mx, my,
                    "Send in Party Chat (/pc)", "Also sends your Ragnarock Strength gain in party chat (/pc)."
            );
        }
        return cy;
    }

    private int handleRagnarockClick(int mx, int my, int cx, int cy, int cw, int hH) {
        if (isHeaderDotClicked(mx, my, cx, cy, cw)) {
            ModConfig.INSTANCE.enableRagnarockChat = !ModConfig.INSTANCE.enableRagnarockChat;
            ModConfig.INSTANCE.save();
            return -1;
        } else if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH) {
            ragnarockSectionOpen = !ragnarockSectionOpen;
            return -1;
        }
        cy += hH + 4;

        if (ragnarockSectionOpen) {
            if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) {
                ModConfig.INSTANCE.enableRagnarockHud = !ModConfig.INSTANCE.enableRagnarockHud;
                ModConfig.INSTANCE.save();
                return -1;
            }
            cy += ROW_H + 4;

            if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) {
                ModConfig.INSTANCE.enableRagnarockPartyChat = !ModConfig.INSTANCE.enableRagnarockPartyChat;
                ModConfig.INSTANCE.save();
                return -1;
            }
            cy += ROW_H + 4;
        }
        return cy;
    }

    private int renderAutoRequeueSection(
            GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int cx, int cy, int cw, int hH,
            int clipTop, int clipBottom, int mx, int my, int colHover, int colAccent
    ) {
        int arHeaderY = cy;
        boolean arHeaderHover = (mx >= cx && mx < cx + cw && my >= Math.max(arHeaderY, clipTop) && my < Math.min(arHeaderY + hH, clipBottom));
        RenderUtils.fillRoundedRect(g, cx, arHeaderY, cw, hH, 4, autoRequeueSectionOpen ? colHover : (arHeaderHover ? 0x44444455 : 0x2A2A2E55));
        RenderUtils.drawGradientOutline(g, cx, arHeaderY, cw, hH, 4, autoRequeueSectionOpen ? colAccent : 0x55888888, 0x22444444);
        g.text(font, (autoRequeueSectionOpen ? "▼ " : "▶ ") + "Auto Requeue", cx + 8, arHeaderY + 7, COL_TEXT);
        RenderUtils.drawPillSwitch(g, cx, arHeaderY, cw, hH, ModConfig.INSTANCE.enableAutoRequeue, isHeaderDotClicked(mx, my, cx, arHeaderY, cw), colAccent);
        if (arHeaderHover) {
            hoveredTooltipTitle = "Auto Requeue";
            hoveredTooltipDesc = "Automatically runs /instancerequeue after Dungeon or Kuudra runs (shared across tabs).";
        }
        cy += hH + 4;

        if (autoRequeueSectionOpen) {
            cy = renderSlider(g, font, cx + 10, cy, cw - 10, "Requeue Delay (s)", ModConfig.INSTANCE.autoRequeueDelaySec, mx, my, 25,
                    com.wish.client.features.AutoRequeueManager.MIN_DELAY_SEC,
                    com.wish.client.features.AutoRequeueManager.MAX_DELAY_SEC);
            cy = renderToggle(
                    g, font, cx + 10, cy, cw - 10, "Cancel on !dt", ModConfig.INSTANCE.enableAutoRequeueCancelOnDt, mx, my,
                    "Cancel on !dt", "Cancels auto requeue if someone types !dt in party chat."
            );
            cy = renderToggle(
                    g, font, cx + 10, cy, cw - 10, "Cancel on Leave / Kick", ModConfig.INSTANCE.enableAutoRequeueCancelOnLeave, mx, my,
                    "Cancel on Leave / Kick", "Cancels auto requeue if a player leaves, disconnects, is kicked, or disbands."
            );
            cy = renderToggle(
                    g, font, cx + 10, cy, cw - 10, "Instance CD HUD (30s)", ModConfig.INSTANCE.enableAutoRequeueHud, mx, my,
                    "Instance CD HUD (30s)", "Shows a 30s countdown HUD for Hypixel's instance requeue cooldown (movable in Edit HUDs)."
            );
        }
        return cy;
    }

    private int handleAutoRequeueClick(int mx, int my, int cx, int cy, int cw, int hH) {
        if (isHeaderDotClicked(mx, my, cx, cy, cw)) {
            ModConfig.INSTANCE.enableAutoRequeue = !ModConfig.INSTANCE.enableAutoRequeue;
            ModConfig.INSTANCE.save();
            return -1;
        } else if (mx >= cx && mx < cx + cw && my >= cy && my < cy + hH) {
            autoRequeueSectionOpen = !autoRequeueSectionOpen;
            return -1;
        }
        cy += hH + 4;

        if (autoRequeueSectionOpen) {
            if (mx >= cx + 10 && mx < cx + cw && my >= cy && my < cy + 26) {
                draggingSlider = 25;
                applyVisualSliderValue(25, mx, cx, cw);
                ModConfig.INSTANCE.save();
                return -1;
            }
            cy += 30;

            if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) {
                ModConfig.INSTANCE.enableAutoRequeueCancelOnDt = !ModConfig.INSTANCE.enableAutoRequeueCancelOnDt;
                ModConfig.INSTANCE.save();
                return -1;
            }
            cy += ROW_H + 4;

            if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) {
                ModConfig.INSTANCE.enableAutoRequeueCancelOnLeave = !ModConfig.INSTANCE.enableAutoRequeueCancelOnLeave;
                ModConfig.INSTANCE.save();
                return -1;
            }
            cy += ROW_H + 4;

            if (isToggleBtnClicked(mx, my, cx + 10, cy, cw - 10)) {
                ModConfig.INSTANCE.enableAutoRequeueHud = !ModConfig.INSTANCE.enableAutoRequeueHud;
                ModConfig.INSTANCE.save();
                return -1;
            }
            cy += ROW_H + 4;
        }
        return cy;
    }

    private void copyConfigToClipboard() {
        try {
            String playerUuid = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.getUUID().toString() : "Unknown";

            com.google.gson.JsonObject playerObj = new com.google.gson.JsonObject();
            playerObj.addProperty("color", com.wish.client.color.NameColorManager.getCurrentColorCode());
            playerObj.addProperty("font", ModConfig.INSTANCE.pseudoFont);
            playerObj.addProperty("animSpeed", ModConfig.INSTANCE.pseudoAnimationSpeed);
            playerObj.addProperty("scaleX", ModConfig.INSTANCE.playerSizeEnabled ? ModConfig.INSTANCE.playerSizeX : 1.0f);
            playerObj.addProperty("scaleY", ModConfig.INSTANCE.playerSizeEnabled ? ModConfig.INSTANCE.playerSizeY : 1.0f);
            playerObj.addProperty("scaleZ", ModConfig.INSTANCE.playerSizeEnabled ? ModConfig.INSTANCE.playerSizeZ : 1.0f);
            playerObj.addProperty("spinSpeedY", ModConfig.INSTANCE.enablePlayerSpin ? ModConfig.INSTANCE.playerSpinSpeedY : 0.0f);
            playerObj.addProperty("wing", ModConfig.INSTANCE.selectedWing);
            playerObj.addProperty("halo", ModConfig.INSTANCE.selectedHalo);
            playerObj.addProperty("particle", ModConfig.INSTANCE.selectedParticle);
            if (ModConfig.INSTANCE.selectedRemoteBack != null && !ModConfig.INSTANCE.selectedRemoteBack.isEmpty()) {
                playerObj.addProperty("remoteBack", ModConfig.INSTANCE.selectedRemoteBack);
            }
            if (ModConfig.INSTANCE.selectedRemoteHat != null && !ModConfig.INSTANCE.selectedRemoteHat.isEmpty()) {
                playerObj.addProperty("remoteHat", ModConfig.INSTANCE.selectedRemoteHat);
            }
            if (ModConfig.INSTANCE.cosmeticCustomColorEnabled) {
                playerObj.addProperty("cosmeticColor", ModConfig.INSTANCE.cosmeticCustomColor);
            }

            com.google.gson.JsonObject root = new com.google.gson.JsonObject();
            root.add(playerUuid, playerObj);

            String content = new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(root);
            Minecraft.getInstance().keyboardHandler.setClipboard(content);
            Minecraft.getInstance().execute(() -> {
                if (Minecraft.getInstance().player != null) {
                    Minecraft.getInstance().player.sendSystemMessage(Component.literal("§aConfiguration exported to clipboard!"));
                }
            });
        } catch (Exception e) {
            LOGGER.error("Failed to copy cosmetics configuration to clipboard", e);
        }
    }

    private net.minecraft.network.chat.Style getPseudoBaseStyle() {
        net.minecraft.network.chat.Style st = net.minecraft.network.chat.Style.EMPTY;
        int f = ModConfig.INSTANCE.pseudoFont;
        if ((f & 1) != 0) st = st.withBold(true);
        if ((f & 2) != 0) st = st.withItalic(true);
        if ((f & 4) != 0) st = st.withUnderlined(true);
        if ((f & 8) != 0) st = st.withStrikethrough(true);
        if ((f & 16) != 0) st = st.withObfuscated(true);
        return st;
    }

    private boolean isPreviewBadgeActive() {
        var player = Minecraft.getInstance().player;
        if (player != null) {
            com.wish.client.color.CustomPlayerManager.CustomPlayerData data = com.wish.client.color.CustomPlayerManager.getPlayer(player.getUUID());
            if (data != null) {
                return data.badge();
            }
        }
        return false;
    }

    private int getBadgeWidth(net.minecraft.client.gui.Font font) {
        if (!isPreviewBadgeActive()) return 0;
        return font.width(com.wish.client.color.NameColorManager.createBadgeComponent()) + font.width(" ");
    }

    private int getPseudoWidth(net.minecraft.client.gui.Font font, String text) {
        return getBadgeWidth(font) + font.width(net.minecraft.network.chat.Component.literal(text).withStyle(getPseudoBaseStyle()));
    }

    private int getMusicProviderIndex() {
        String cur = ModConfig.INSTANCE.musicProvider != null ? ModConfig.INSTANCE.musicProvider : "None";
        for (int i = 0; i < MUSIC_PROVIDER_OPTIONS.length; i++) {
            if (MUSIC_PROVIDER_OPTIONS[i].equalsIgnoreCase(cur)) {
                return i;
            }
        }
        return 0;
    }

    private int renderVisualDropdownRow(
            GuiGraphicsExtractor g, net.minecraft.client.gui.Font font,
            int cx, int cy, int cw, int clipTop, int clipBottom,
            String label, String[] options, int selectedIdx, int dropdownId,
            int mx, int my, int colHover, int colAccent
    ) {
        boolean isOpen = (activeVisualDropdown == dropdownId);
        boolean rowHover = (mx >= cx + 10 && mx < cx + cw && my >= Math.max(cy, clipTop) && my < Math.min(cy + ROW_H, clipBottom));
        RenderUtils.fillRoundedRect(g, cx + 10, cy, cw - 10, ROW_H, 4, rowHover ? 0x33FFFFFF : 0x00000000);
        RenderUtils.drawGradientOutline(g, cx + 10, cy, cw - 10, ROW_H, 4, rowHover ? 0x88AAAAAA : 0x44666666, 0x22222222);
        g.text(font, label, cx + 18, cy + 7, COL_TEXT);

        int btnW = VISUAL_DROP_W;
        int btnX = cx + cw - btnW - 10;
        int btnY = cy + 2;
        int btnH = ROW_H - 4;
        boolean btnHover = (mx >= btnX && mx < btnX + btnW && my >= btnY && my < btnY + btnH && my >= clipTop && my <= clipBottom);
        RenderUtils.fillRoundedRect(g, btnX, btnY, btnW, btnH, 3, (btnHover || isOpen) ? colHover : 0x44222228);
        RenderUtils.drawGradientOutline(g, btnX, btnY, btnW, btnH, 3, (btnHover || isOpen) ? colAccent : 0x44666666, 0x22000000);

        String currentVal = (selectedIdx >= 0 && selectedIdx < options.length) ? options[selectedIdx] : "";
        g.text(font, currentVal, btnX + 8, cy + 6, 0xFFFFFFFF);
        g.text(font, isOpen ? "▲" : "▼", btnX + btnW - 13, cy + 6, 0xFFAAAAAA);

        if (isOpen) {
            activeDropX = btnX;
            activeDropY = cy + ROW_H + 2;
            activeDropW = btnW;
            activeDropOptions = options;
            activeDropSelected = selectedIdx;
        }
        return cy + ROW_H + 4;
    }

    private int getVisualDropdownItemH(int optionCount) {
        return optionCount >= 8 ? 15 : 18;
    }

    private int computeVisualDropdownY(int rawY, int dropH) {
        int y = rawY;
        if (y + dropH > this.height - 6) {
            y = y - (ROW_H + 4) - dropH;
        }
        return Math.max(6, Math.min(y, Math.max(6, this.height - dropH - 6)));
    }

    private void renderVisualDropdownPopup(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int mx, int my, int colHover, int colAccent) {
        if (activeVisualDropdown == 0 || activeDropOptions.length == 0) return;
        int itemH = getVisualDropdownItemH(activeDropOptions.length);
        int dropH = activeDropOptions.length * itemH + 4;
        int dropX = activeDropX;
        int dropY = computeVisualDropdownY(activeDropY, dropH);
        int textOffsetY = (itemH - 8) / 2;
        RenderUtils.fillRoundedRect(g, dropX - 1, dropY - 1, activeDropW + 2, dropH + 2, 4, 0x90161620);
        RenderUtils.drawGradientOutline(g, dropX - 1, dropY - 1, activeDropW + 2, dropH + 2, 4, colAccent, 0x66444444);
        for (int i = 0; i < activeDropOptions.length; i++) {
            int iy = dropY + 2 + i * itemH;
            boolean optHover = (mx >= dropX && mx < dropX + activeDropW && my >= iy && my < iy + itemH);
            boolean optSel = (i == activeDropSelected);
            if (optHover) {
                RenderUtils.fillRoundedRect(g, dropX + 2, iy + 1, activeDropW - 4, itemH - 2, 3, colHover);
            } else if (optSel) {
                RenderUtils.fillRoundedRect(g, dropX + 2, iy + 1, activeDropW - 4, itemH - 2, 3, 0x33FFFFFF);
            }
            String optText = activeDropOptions[i];
            int optCol = (optSel || optHover) ? 0xFFFFFFFF : 0xFFBBBBBB;
            g.text(font, optText, dropX + 8, iy + textOffsetY, optCol);
            if (optSel) {
                g.text(font, "✓", dropX + activeDropW - 14, iy + textOffsetY, colAccent);
            }
        }
        if (mx >= dropX && mx < dropX + activeDropW && my >= dropY && my < dropY + dropH) {
            hoveredTooltipTitle = null;
            hoveredTooltipDesc = null;
        }
    }

    private void applyVisualDropdownSelection(int dropdownId, int idx) {
        if (dropdownId == 1) {
            if (idx >= 0 && idx < MUSIC_PROVIDER_OPTIONS.length) {
                ModConfig.INSTANCE.musicProvider = MUSIC_PROVIDER_OPTIONS[idx];
                ModConfig.INSTANCE.save();
            }
        } else if (dropdownId == 2) {
            ModConfig.INSTANCE.lyricsMode = (idx == 1) ? 1 : 0;
            ModConfig.INSTANCE.save();
        } else if (dropdownId == 3) {
            com.wish.client.features.visual.WeatherManager.setMode(idx);
        } else if (dropdownId == 4) {
            if (idx >= 0 && idx < com.wish.client.features.visual.CustomSkyManager.MODE_NAMES.length) {
                ModConfig.INSTANCE.customSkyMode = idx;
                ModConfig.INSTANCE.save();
            }
        }
    }

    private int getVisualContentHeight(int hH) {
        int totalContentH = hH + 4;
        if (lyricsSectionOpen) {
            totalContentH += (46 + 6);
            totalContentH += (ROW_H + 4);
            totalContentH += (ROW_H + 4);
            totalContentH += ROW_H + 4;
            totalContentH += 26 + 4;
            totalContentH += 24 + 6;
        }
        totalContentH += hH + 4;
        if (timeChangerSectionOpen) {
            totalContentH += 26 + 4;
            totalContentH += (ROW_H + 4);
        }
        totalContentH += hH + 4;
        if (weatherChangerSectionOpen) {
            totalContentH += (ROW_H + 4);
            totalContentH += (26 + 4) * 2;
            totalContentH += (ROW_H + 4);
            if (com.wish.client.features.visual.WeatherManager.isWindEnabled()) {
                totalContentH += 26 + 4;
            }
            totalContentH += (ROW_H + 4);
        }
        totalContentH += hH + 4;
        if (customSkySectionOpen) {
            totalContentH += (ROW_H + 4);
            totalContentH += (ROW_H + 4) * 3;
        }
        totalContentH += hH + 4;
        if (otherPlayersSizeSectionOpen) {
            totalContentH += (ROW_H + 4);
        }
        totalContentH += wordReplacerSection.getContentHeight(hH, ROW_H);
        totalContentH += (hH + 4) + viewmodelSection.computeBodyHeight();
        return totalContentH;
    }

    private int getMiningContentHeight(int hH) {
        int totalContentH = hH + 4;
        if (miningAutomatonOpen) {
            totalContentH += (ROW_H + 4);
            totalContentH += (ROW_H + 4);
            totalContentH += 26 + 4;
            totalContentH += ROW_H + 4;
        }
        totalContentH += hH + 4;
        if (miningMineshaftOpen) {
            totalContentH += (ROW_H + 4);
        }
        totalContentH += miningAbilitySection.getContentHeight(hH, ROW_H);
        return totalContentH;
    }

    private int renderGlowColorRow(
            GuiGraphicsExtractor g,
            net.minecraft.client.gui.Font font,
            int x,
            int y,
            int w,
            int clipTop,
            int clipBottom,
            String label,
            boolean enabled,
            String hexColor,
            int defaultColor,
            int popupTarget,
            int colAccent,
            int mx,
            int my,
            String tooltipTitle,
            String tooltipDesc
    ) {
        boolean hover = (mx >= x && mx < x + w && my >= Math.max(y, clipTop) && my < Math.min(y + ROW_H, clipBottom));
        RenderUtils.fillRoundedRect(g, x, y, w, ROW_H, 4, hover ? 0x443A3A42 : 0x2A2A2E33);
        RenderUtils.drawGradientOutline(g, x, y, w, ROW_H, 4, hover ? 0x66888888 : 0x33555555, 0x22222222);
        g.text(font, label, x + 8, y + 7, enabled ? COL_TEXT : COL_TEXT_DIM);

        int sx = computeColorSwatchX(x, w, true);
        int sy = y + (ROW_H - SWATCH_H) / 2;
        int previewCol = parseHex(hexColor, defaultColor);
        renderColorSwatchButton(g, sx, sy, previewCol, openColorPopupTarget == popupTarget, false, colAccent, mx, my);

        boolean dotHover = isHeaderDotClicked(mx, my, x, y, w);
        RenderUtils.drawPillSwitch(g, x, y, w, ROW_H, enabled, dotHover, colAccent);

        boolean swatchHover = mx >= sx - 1 && mx < sx + SWATCH_W + 1 && my >= sy - 1 && my < sy + SWATCH_H + 1;
        if (hover && !swatchHover && tooltipTitle != null && !tooltipTitle.isEmpty()) {
            hoveredTooltipTitle = tooltipTitle;
            hoveredTooltipDesc = tooltipDesc;
        }
        return y + ROW_H + 4;
    }
}
