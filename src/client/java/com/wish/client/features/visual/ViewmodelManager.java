package com.wish.client.features.visual;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.wish.client.config.ModConfig;
import net.minecraft.client.Minecraft;

public final class ViewmodelManager {

    public static final long INSPECT_DURATION_MS = 2_800L;

    private static final float[] INSPECT_SCRATCH = new float[6];
    private static volatile long inspectStartMs = -1L;
    private static int lastInspectedSlot = -1;
    private static boolean inspectKeyWasDown = false;

    private ViewmodelManager() {
    }

    public static void triggerInspect() {
        inspectStartMs = System.currentTimeMillis();
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.player != null) {
            lastInspectedSlot = mc.player.getInventory().getSelectedSlot();
        }
    }

    public static boolean isInspecting(long nowMs) {
        long start = inspectStartMs;
        return start > 0L && (nowMs - start) >= 0L && (nowMs - start) < INSPECT_DURATION_MS;
    }

    public static void cancelInspect() {
        inspectStartMs = -1L;
        lastInspectedSlot = -1;
    }

    public static void reset() {
        inspectStartMs = -1L;
        lastInspectedSlot = -1;
        inspectKeyWasDown = false;
    }

    public static void resetDefaults() {
        ModConfig cfg = ModConfig.INSTANCE;
        cfg.viewmodelNoEquipAnim = false;
        cfg.viewmodelSwingSpeed = 1.0f;
        cfg.viewmodelOffsetX = 0.0f;
        cfg.viewmodelOffsetY = 0.0f;
        cfg.viewmodelOffsetZ = 0.0f;
        cfg.viewmodelScaleX = 1.0f;
        cfg.viewmodelScaleY = 1.0f;
        cfg.viewmodelScaleZ = 1.0f;
        cfg.viewmodelRotX = 0.0f;
        cfg.viewmodelRotY = 0.0f;
        cfg.viewmodelRotZ = 0.0f;
        cfg.save();
    }

    public static void onClientTick(Minecraft mc) {
        if (mc == null || mc.player == null) {
            inspectKeyWasDown = false;
            return;
        }
        if (inspectStartMs > 0L) {
            if (mc.player.getInventory().getSelectedSlot() != lastInspectedSlot
                    || mc.player.isUsingItem()
                    || !isInspecting(System.currentTimeMillis())) {
                cancelInspect();
            }
        }
        int key = ModConfig.INSTANCE.viewmodelInspectKey;
        if (key <= 0 || mc.gui == null || mc.gui.screen() != null) {
            inspectKeyWasDown = false;
            return;
        }
        boolean down = InputConstants.isKeyDown(key);
        if (down && !inspectKeyWasDown) {
            if (!mc.player.getMainHandItem().isEmpty()) {
                triggerInspect();
            }
        }
        inspectKeyWasDown = down;
    }

    public static void computeInspectTransform(float progress, float[] out6) {
        float p = Math.max(0.0f, Math.min(1.0f, progress));
        float tx;
        float ty;
        float tz;
        float rx;
        float ry;
        float rz;

        if (p < 0.15f) {
            float t = easeOutCubic(p / 0.15f);
            tx = lerp(0.0f, -0.26f, t);
            ty = lerp(0.0f, 0.16f, t);
            tz = lerp(0.0f, -0.10f, t);
            rx = lerp(0.0f, -14.0f, t) - (t * 360.0f);
            ry = lerp(0.0f, 28.0f, t);
            rz = lerp(0.0f, 14.0f, t);
        } else if (p < 0.44f) {
            float u = (p - 0.15f) / 0.29f;
            float e = easeInOutCubic(u);
            float breath = (float) Math.sin(u * Math.PI) * 0.018f;
            tx = -0.26f + (float) Math.sin(u * Math.PI) * -0.02f;
            ty = 0.16f + breath;
            tz = -0.10f;
            rx = lerp(-14.0f, -24.0f, e);
            ry = lerp(28.0f, 64.0f, e);
            rz = 14.0f;
        } else if (p < 0.62f) {
            float u = (p - 0.44f) / 0.18f;
            float e = easeInOutCubic(u);
            float arc = (float) Math.sin(u * Math.PI);
            tx = -0.26f;
            ty = 0.16f + arc * 0.03f;
            tz = -0.10f - arc * 0.03f;
            rx = lerp(-24.0f, -22.0f, e);
            ry = lerp(64.0f, 230.0f, e);
            rz = lerp(14.0f, -16.0f, e);
        } else if (p < 0.84f) {
            float u = (p - 0.62f) / 0.22f;
            float e = easeInOutCubic(u);
            float breath = (float) Math.sin(u * Math.PI) * 0.015f;
            tx = -0.26f;
            ty = 0.16f + breath;
            tz = -0.10f;
            rx = lerp(-22.0f, -12.0f, e);
            ry = lerp(230.0f, 202.0f, e);
            rz = lerp(-16.0f, -10.0f, e);
        } else {
            float e = easeInOutCubic((p - 0.84f) / 0.16f);
            tx = lerp(-0.26f, 0.0f, e);
            ty = lerp(0.16f, 0.0f, e);
            tz = lerp(-0.10f, 0.0f, e);
            rx = lerp(-12.0f, 0.0f, e);
            ry = lerp(202.0f, 360.0f, e);
            rz = lerp(-10.0f, 0.0f, e);
        }

        out6[0] = tx;
        out6[1] = ty;
        out6[2] = tz;
        out6[3] = rx;
        out6[4] = ry;
        out6[5] = rz;
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    public static void applyItemTransform(PoseStack poseStack, boolean isRightArm, boolean isMainHand, long nowMs) {
        ModConfig cfg = ModConfig.INSTANCE;
        float sign = isRightArm ? 1.0f : -1.0f;

        if (cfg.enableViewmodel) {
            if (cfg.viewmodelOffsetX != 0.0f || cfg.viewmodelOffsetY != 0.0f || cfg.viewmodelOffsetZ != 0.0f) {
                poseStack.translate(sign * cfg.viewmodelOffsetX, cfg.viewmodelOffsetY, cfg.viewmodelOffsetZ);
            }
            if (cfg.viewmodelRotX != 0.0f) {
                poseStack.rotateDegrees(Axis.XP, cfg.viewmodelRotX);
            }
            if (cfg.viewmodelRotY != 0.0f) {
                poseStack.rotateDegrees(Axis.YP, sign * cfg.viewmodelRotY);
            }
            if (cfg.viewmodelRotZ != 0.0f) {
                poseStack.rotateDegrees(Axis.ZP, sign * cfg.viewmodelRotZ);
            }
            if (cfg.viewmodelScaleX != 1.0f || cfg.viewmodelScaleY != 1.0f || cfg.viewmodelScaleZ != 1.0f) {
                poseStack.scale(cfg.viewmodelScaleX, cfg.viewmodelScaleY, cfg.viewmodelScaleZ);
            }
        }

        if (isMainHand && isInspecting(nowMs)) {
            float progress = (nowMs - inspectStartMs) / (float) INSPECT_DURATION_MS;
            computeInspectTransform(progress, INSPECT_SCRATCH);
            poseStack.translate(sign * INSPECT_SCRATCH[0], INSPECT_SCRATCH[1], INSPECT_SCRATCH[2]);
            poseStack.rotateDegrees(Axis.XP, INSPECT_SCRATCH[3]);
            poseStack.rotateDegrees(Axis.YP, sign * INSPECT_SCRATCH[4]);
            poseStack.rotateDegrees(Axis.ZP, sign * INSPECT_SCRATCH[5]);
        }
    }

    public static int computeModifiedSwingDuration(
            int baseDuration,
            boolean hasHaste,
            int hasteAmp,
            boolean hasFatigue,
            int fatigueAmp,
            boolean noHaste,
            float speedMultiplier
    ) {
        int duration = Math.max(1, baseDuration);
        if (!noHaste) {
            if (hasHaste) {
                duration -= (1 + hasteAmp);
            } else if (hasFatigue) {
                duration += (1 + fatigueAmp) * 2;
            }
        }
        float speed = Math.max(0.05f, Math.min(2.5f, speedMultiplier));
        int scaled = Math.round(Math.max(1, duration) / speed);
        return Math.max(1, Math.min(120, scaled));
    }

    public static String getKeyDisplayName(int keyCode) {
        if (keyCode <= 0) {
            return "Not Set";
        }
        try {
            return InputConstants.Type.KEYBOARD.getOrCreate(keyCode).getDisplayName().getString();
        } catch (Exception ignored) {
            return "Key " + keyCode;
        }
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0f - t;
        return 1.0f - inv * inv * inv;
    }

    private static float easeInOutCubic(float t) {
        return t < 0.5f ? 4.0f * t * t * t : 1.0f - (float) Math.pow(-2.0f * t + 2.0f, 3.0) * 0.5f;
    }
}
