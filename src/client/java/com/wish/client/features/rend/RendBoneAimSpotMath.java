package com.wish.client.features.rend;

import com.wish.client.color.ColorUtils;

/**
 * Pure math and color helpers for the dynamic Kuudra P4 Bonemerang aim spot.
 * Decoupled from Minecraft client singletons for direct JUnit testing.
 */
public final class RendBoneAimSpotMath {

    public static final String DEFAULT_COLOR_HEX = "#FF3B7F";
    public static final int DEFAULT_COLOR_RGB = 0xFF3B7F;
    public static final int LOCKED_ON_RGB = 0x2BFF6E;
    public static final float DEFAULT_ALPHA = 0.38f;
    public static final float MIN_ALPHA = 0.10f;
    public static final float MAX_ALPHA = 0.85f;
    public static final float DEFAULT_SIZE = 2.5f;
    public static final float MIN_SIZE = 0.5f;
    public static final float MAX_SIZE = 6.0f;
    public static final double MAX_AIM_RAY_DIST = 64.0;

    private RendBoneAimSpotMath() {
    }

    public static int parseColorRgb(String hex) {
        if (hex == null || !hex.startsWith("#") || hex.length() != 7) {
            return DEFAULT_COLOR_RGB;
        }
        int rgb = ColorUtils.parseHexRgb(hex, -1);
        return rgb >= 0 ? (rgb & 0xFFFFFF) : DEFAULT_COLOR_RGB;
    }

    public static String sanitizeColorHex(String hex) {
        return ColorUtils.formatHexRgb(parseColorRgb(hex));
    }

    public static float clampAlpha(float alpha) {
        if (Float.isNaN(alpha) || Float.isInfinite(alpha)) {
            return DEFAULT_ALPHA;
        }
        return Math.max(MIN_ALPHA, Math.min(MAX_ALPHA, alpha));
    }

    public static float clampSize(float size) {
        if (Float.isNaN(size) || Float.isInfinite(size)) {
            return DEFAULT_SIZE;
        }
        return Math.max(MIN_SIZE, Math.min(MAX_SIZE, size));
    }

    public static float computeOutlineAlpha(float fillAlpha) {
        return Math.min(1.0f, clampAlpha(fillAlpha) + 0.55f);
    }

    public static int packArgb(int rgb, float alpha) {
        float clamped = (Float.isNaN(alpha) || Float.isInfinite(alpha))
                ? DEFAULT_ALPHA
                : Math.max(0.0f, Math.min(1.0f, alpha));
        int a = Math.round(clamped * 255.0f) & 0xFF;
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    public static int resolveActiveRgb(boolean aimedAtBox, String customColorHex) {
        return aimedAtBox ? LOCKED_ON_RGB : parseColorRgb(customColorHex);
    }

    /**
     * Computes half-extent of the target cube, capped inside Kuudra's hitbox when dimensions are positive.
     */
    public static double computeHalfExtent(float sizeBlocks, double kuudraBoxWidth, double kuudraBoxHeight) {
        double half = clampSize(sizeBlocks) * 0.5;
        double minDim = Math.min(kuudraBoxWidth, kuudraBoxHeight);
        if (minDim > 0.0 && Double.isFinite(minDim)) {
            double maxHalf = minDim * 0.48;
            if (half > maxHalf) {
                return maxHalf;
            }
        }
        return half;
    }

    /**
     * Zero-allocation ray-AABB slab test against the cube centered at {@code (centerX, centerY, centerZ)}
     * with half-extent {@code halfExtent} for {@code t in [0.0, maxDistance]}.
     */
    public static boolean isAimingAtBox(
            double eyeX, double eyeY, double eyeZ,
            double lookX, double lookY, double lookZ,
            double centerX, double centerY, double centerZ,
            double halfExtent,
            double maxDistance
    ) {
        if (halfExtent <= 0.0 || maxDistance <= 0.0) {
            return false;
        }
        double lenSq = lookX * lookX + lookY * lookY + lookZ * lookZ;
        if (lenSq < 1e-12 || !Double.isFinite(lenSq)) {
            return false;
        }
        double invLen = 1.0 / Math.sqrt(lenSq);
        double dx = lookX * invLen;
        double dy = lookY * invLen;
        double dz = lookZ * invLen;

        double minX = centerX - halfExtent;
        double maxX = centerX + halfExtent;
        double minY = centerY - halfExtent;
        double maxY = centerY + halfExtent;
        double minZ = centerZ - halfExtent;
        double maxZ = centerZ + halfExtent;

        double tMin = 0.0;
        double tMax = maxDistance;

        // X slab
        if (Math.abs(dx) < 1e-9) {
            if (eyeX < minX || eyeX > maxX) {
                return false;
            }
        } else {
            double invD = 1.0 / dx;
            double t1 = (minX - eyeX) * invD;
            double t2 = (maxX - eyeX) * invD;
            if (t1 > t2) {
                double tmp = t1;
                t1 = t2;
                t2 = tmp;
            }
            if (t1 > tMin) {
                tMin = t1;
            }
            if (t2 < tMax) {
                tMax = t2;
            }
            if (tMin > tMax) {
                return false;
            }
        }

        // Y slab
        if (Math.abs(dy) < 1e-9) {
            if (eyeY < minY || eyeY > maxY) {
                return false;
            }
        } else {
            double invD = 1.0 / dy;
            double t1 = (minY - eyeY) * invD;
            double t2 = (maxY - eyeY) * invD;
            if (t1 > t2) {
                double tmp = t1;
                t1 = t2;
                t2 = tmp;
            }
            if (t1 > tMin) {
                tMin = t1;
            }
            if (t2 < tMax) {
                tMax = t2;
            }
            if (tMin > tMax) {
                return false;
            }
        }

        // Z slab
        if (Math.abs(dz) < 1e-9) {
            return eyeZ >= minZ && eyeZ <= maxZ;
        }
        double invD = 1.0 / dz;
        double t1 = (minZ - eyeZ) * invD;
        double t2 = (maxZ - eyeZ) * invD;
        if (t1 > t2) {
            double tmp = t1;
            t1 = t2;
            t2 = tmp;
        }
        if (t1 > tMin) {
            tMin = t1;
        }
        if (t2 < tMax) {
            tMax = t2;
        }
        return tMin <= tMax;
    }
}
