package com.wish.client.features;

import com.wish.client.color.ColorUtils;
import com.wish.client.config.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * Manages client-side visual features for Hypixel SkyBlock Kuudra, including
 * replacing lava with translucent water tinted to a customizable color and opacity.
 */
public final class KuudraManager {

    public static final String DEFAULT_LAVA_COLOR = "#3FA9F5";
    public static final int DEFAULT_LAVA_RGB = 0x3FA9F5;
    public static final float DEFAULT_LAVA_ALPHA = 0.75f;
    public static final float MIN_LAVA_ALPHA = 0.15f;
    public static final float MAX_LAVA_ALPHA = 1.0f;

    private static volatile boolean translucentLavaEnabled = false;
    private static volatile int cachedLavaRgb = DEFAULT_LAVA_RGB;
    private static volatile int cachedLavaArgb = packArgb(DEFAULT_LAVA_RGB, DEFAULT_LAVA_ALPHA);
    private static volatile Vector3fc cachedFogColor = toFogVector(DEFAULT_LAVA_RGB);

    private static volatile BlockState[] waterStatesByLevel;
    private static volatile FluidState[] waterFluidsNormal;
    private static volatile FluidState[] waterFluidsFalling;
    private static volatile FluidState waterSourceFluid;

    private KuudraManager() {
    }

    public static void init() {
        syncFromConfig(false);
    }

    public static void syncFromConfig(boolean reloadChunks) {
        ModConfig cfg = ModConfig.INSTANCE;
        translucentLavaEnabled = cfg.enableKuudraTranslucentLava;

        int rgb = parseLavaRgb(cfg.kuudraLavaColor);
        float alpha = clampLavaAlpha(cfg.kuudraLavaAlpha);
        cachedLavaRgb = rgb;
        cachedLavaArgb = packArgb(rgb, alpha);
        cachedFogColor = toFogVector(rgb);

        if (reloadChunks) {
            requestChunkReload();
        }
    }

    public static boolean isTranslucentLavaActive() {
        return translucentLavaEnabled && SkyblockDetector.isInKuudra;
    }

    public static boolean shouldReloadOnZoneChange() {
        return translucentLavaEnabled;
    }

    public static boolean isLavaState(BlockState state) {
        return state != null && state.getBlock() == Blocks.LAVA;
    }

    public static BlockState resolveVisualBlockState(BlockState originalState) {
        if (!isTranslucentLavaActive() || originalState == null || originalState.getBlock() != Blocks.LAVA) {
            return null;
        }
        ensureFluidTables();
        int level = originalState.getValue(LiquidBlock.LEVEL);
        if (level < 0 || level >= waterStatesByLevel.length) {
            return waterStatesByLevel[0];
        }
        return waterStatesByLevel[level];
    }

    public static FluidState resolveVisualFluidState(FluidState originalFluid) {
        if (!isTranslucentLavaActive() || originalFluid == null || originalFluid.isEmpty()) {
            return null;
        }
        Fluid type = originalFluid.getType();
        if (type != Fluids.LAVA && type != Fluids.FLOWING_LAVA) {
            return null;
        }
        ensureFluidTables();
        if (originalFluid.isSource()) {
            return waterSourceFluid;
        }
        int amount = Math.max(1, Math.min(8, originalFluid.getAmount()));
        boolean falling = originalFluid.hasProperty(FlowingFluid.FALLING) && originalFluid.getValue(FlowingFluid.FALLING);
        return falling ? waterFluidsFalling[amount] : waterFluidsNormal[amount];
    }

    public static int getTranslucentLavaArgb() {
        return cachedLavaArgb;
    }

    public static int getTranslucentLavaRgb() {
        return cachedLavaRgb;
    }

    public static Vector3fc getTranslucentLavaFogColor() {
        return cachedFogColor;
    }

    public static void requestChunkReload() {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.levelExtractor != null) {
            mc.execute(() -> {
                if (mc.levelExtractor != null) {
                    mc.levelExtractor.allChanged();
                }
            });
        }
    }

    public static boolean isKuudraScoreboardLine(String lowerCleanLine) {
        if (lowerCleanLine == null || lowerCleanLine.isEmpty()) {
            return false;
        }
        return lowerCleanLine.contains("kuudra's hollow")
                || lowerCleanLine.contains("kuudra’s hollow")
                || (lowerCleanLine.contains("kuudra") && lowerCleanLine.contains("hollow"))
                || lowerCleanLine.contains("protect elle")
                || lowerCleanLine.contains("retrieve supplies")
                || lowerCleanLine.contains("build ballista")
                || lowerCleanLine.contains("fuel ballista")
                || lowerCleanLine.contains("stun kuudra")
                || lowerCleanLine.contains("dps kuudra")
                || lowerCleanLine.contains("defeat kuudra");
    }

    public static boolean isKuudraTabLine(String lowerCleanLine) {
        if (lowerCleanLine == null || lowerCleanLine.isEmpty()) {
            return false;
        }
        return lowerCleanLine.contains("kuudra's hollow")
                || lowerCleanLine.contains("kuudra’s hollow")
                || (lowerCleanLine.contains("kuudra") && lowerCleanLine.contains("hollow"))
                || ((lowerCleanLine.contains("area:") || lowerCleanLine.contains("zone:")) && lowerCleanLine.contains("kuudra"));
    }

    public static int parseLavaRgb(String hex) {
        if (hex == null || !hex.startsWith("#") || hex.length() != 7) {
            return DEFAULT_LAVA_RGB;
        }
        int rgb = ColorUtils.parseHexRgb(hex, -1);
        return rgb >= 0 ? (rgb & 0xFFFFFF) : DEFAULT_LAVA_RGB;
    }

    public static String sanitizeLavaColorHex(String hex) {
        return ColorUtils.formatHexRgb(parseLavaRgb(hex));
    }

    public static float clampLavaAlpha(float alpha) {
        if (Float.isNaN(alpha) || Float.isInfinite(alpha)) {
            return DEFAULT_LAVA_ALPHA;
        }
        return Math.max(MIN_LAVA_ALPHA, Math.min(MAX_LAVA_ALPHA, alpha));
    }

    public static int packArgb(int rgb, float alpha) {
        int a = Math.round(clampLavaAlpha(alpha) * 255.0f) & 0xFF;
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    private static Vector3fc toFogVector(int rgb) {
        float r = ((rgb >> 16) & 0xFF) / 255.0f;
        float g = ((rgb >> 8) & 0xFF) / 255.0f;
        float b = (rgb & 0xFF) / 255.0f;
        return new Vector3f(r, g, b);
    }

    private static void ensureFluidTables() {
        if (waterStatesByLevel != null) {
            return;
        }
        BlockState[] states = new BlockState[16];
        BlockState baseWater = Blocks.WATER.defaultBlockState();
        for (int i = 0; i < states.length; i++) {
            states[i] = baseWater.setValue(LiquidBlock.LEVEL, i);
        }
        FluidState[] normal = new FluidState[9];
        FluidState[] falling = new FluidState[9];
        for (int amount = 1; amount <= 8; amount++) {
            normal[amount] = Fluids.FLOWING_WATER.getFlowing(amount, false);
            falling[amount] = Fluids.FLOWING_WATER.getFlowing(amount, true);
        }
        waterSourceFluid = Fluids.WATER.getSource(false);
        waterFluidsNormal = normal;
        waterFluidsFalling = falling;
        waterStatesByLevel = states;
    }
}
