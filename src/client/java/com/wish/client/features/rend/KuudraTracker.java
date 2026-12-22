package com.wish.client.features.rend;

import com.wish.client.features.KuudraRadarManager;
import com.wish.client.features.SkyblockDetector;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Tracks the Kuudra P4 boss ({@link MagmaCube} with size >= 20), computes 3D positioning
 * metrics relative to Kuudra's bounding box, and detects nearby damage holograms.
 */
public final class KuudraTracker {

    public static final int KUUDRA_P4_MIN_SLIME_SIZE = 20;
    public static final double PULL_SURFACE_WARN_DIST = 9.0;
    public static final double PULL_SURFACE_FAIL_DIST = 13.5;
    public static final double PULL_CENTER_FAIL_DIST = 24.0;
    public static final double LOOK_ANGLE_WARN_DEG = 32.0;
    public static final double ROOF_DELTA_Y_THRESHOLD = 8.0;
    public static final double LAVA_DELTA_Y_THRESHOLD = -8.0;
    public static final double CAM_DIR_THRESHOLD_DEG = 10.0;

    private static final double HOLOGRAM_SEARCH_RADIUS_SQ = 32.0 * 32.0;
    private static final double PERSONAL_HOLOGRAM_RADIUS_SQ = 40.0 * 40.0;
    private static final Pattern DAMAGE_HOLOGRAM_PATTERN = Pattern.compile("^[✧✯]?[0-9,]+(?:\\.[0-9]+)?[kKmMbB]?[✧✯!]?$");

    public record KuudraState(
            boolean present,
            int entityId,
            int slimeSize,
            float health,
            float maxHealth,
            double centerX,
            double centerY,
            double centerZ,
            double minX,
            double minY,
            double minZ,
            double maxX,
            double maxY,
            double maxZ,
            String spawnDirection
    ) {
        public static final KuudraState ABSENT = new KuudraState(
                false, -1, 0, 0f, 0f,
                0, 0, 0,
                0, 0, 0, 0, 0, 0,
                ""
        );

        public float hpPercent() {
            if (maxHealth <= 0f) {
                return 0f;
            }
            return Math.max(0f, Math.min(100f, (health / maxHealth) * 100f));
        }
    }

    public record PositionMetrics(
            boolean valid,
            double distanceToCenter,
            double distanceToSurface,
            double deltaY,
            double lookAngleDeg,
            boolean aboveRoof,
            boolean tooLowInLava,
            boolean offCenterAngle,
            double pitchDeltaDeg,
            double yawDeltaDeg
    ) {
        public static final PositionMetrics INVALID = new PositionMetrics(
                false, -1.0, -1.0, 0.0, -1.0, false, false, false, 0.0, 0.0
        );

        public boolean isOutOfPullRange() {
            return valid && (distanceToSurface > PULL_SURFACE_FAIL_DIST || distanceToCenter > PULL_CENTER_FAIL_DIST);
        }

        public boolean isBorderlinePullRange() {
            return valid && !isOutOfPullRange() && distanceToSurface > PULL_SURFACE_WARN_DIST;
        }

        public String formatCameraDirectionHint() {
            StringBuilder sb = new StringBuilder();
            if (Math.abs(pitchDeltaDeg) >= CAM_DIR_THRESHOLD_DEG) {
                if (pitchDeltaDeg > 0.0) {
                    sb.append("UP (+").append(Math.round(pitchDeltaDeg)).append("\u00B0)");
                } else {
                    sb.append("DOWN (-").append(Math.round(Math.abs(pitchDeltaDeg))).append("\u00B0)");
                }
            }
            if (Math.abs(yawDeltaDeg) >= CAM_DIR_THRESHOLD_DEG) {
                if (!sb.isEmpty()) {
                    sb.append(" & ");
                }
                if (yawDeltaDeg > 0.0) {
                    sb.append("RIGHT (").append(Math.round(yawDeltaDeg)).append("\u00B0)");
                } else {
                    sb.append("LEFT (").append(Math.round(Math.abs(yawDeltaDeg))).append("\u00B0)");
                }
            }
            return sb.isEmpty() ? "" : "Cam " + sb;
        }

        public String formatShortCameraArrow() {
            StringBuilder sb = new StringBuilder();
            if (Math.abs(pitchDeltaDeg) >= CAM_DIR_THRESHOLD_DEG) {
                sb.append(pitchDeltaDeg > 0.0 ? "UP" : "DOWN");
            }
            if (Math.abs(yawDeltaDeg) >= CAM_DIR_THRESHOLD_DEG) {
                if (!sb.isEmpty()) {
                    sb.append("/");
                }
                sb.append(yawDeltaDeg > 0.0 ? "RIGHT" : "LEFT");
            }
            return sb.toString();
        }
    }

    private volatile KuudraState state = KuudraState.ABSENT;
    private volatile String lastAnnouncedDirection = "";

    public KuudraState getState() {
        return state;
    }

    public void reset() {
        state = KuudraState.ABSENT;
        lastAnnouncedDirection = "";
    }

    public void setAnnouncedDirection(String direction) {
        if (direction != null && !direction.isEmpty()) {
            this.lastAnnouncedDirection = direction;
        }
    }

    public KuudraState tick(Minecraft mc) {
        if (mc == null || mc.level == null || !SkyblockDetector.isInKuudra) {
            state = KuudraState.ABSENT;
            return state;
        }

        MagmaCube bestCube = null;
        int bestSize = KUUDRA_P4_MIN_SLIME_SIZE - 1;

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof MagmaCube cube && cube.isAlive()) {
                int size = cube.getSize();
                if (size > bestSize) {
                    bestSize = size;
                    bestCube = cube;
                }
            }
        }

        if (bestCube == null) {
            state = KuudraState.ABSENT;
            return state;
        }

        AABB box = bestCube.getBoundingBox();
        Vec3 center = box.getCenter();
        String dir = !lastAnnouncedDirection.isEmpty()
                ? lastAnnouncedDirection
                : inferSpawnDirection(center.x, center.z);

        state = new KuudraState(
                true,
                bestCube.getId(),
                bestSize,
                bestCube.getHealth(),
                bestCube.getMaxHealth(),
                center.x, center.y, center.z,
                box.minX, box.minY, box.minZ,
                box.maxX, box.maxY, box.maxZ,
                dir
        );
        return state;
    }

    public PositionMetrics measurePlayer(Minecraft mc) {
        KuudraState current = state;
        if (!current.present() || mc == null || mc.player == null) {
            return PositionMetrics.INVALID;
        }
        Vec3 eyePos = mc.player.getEyePosition();
        Vec3 look = mc.player.getLookAngle();
        return computePositionMetrics(
                mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                eyePos.x, eyePos.y, eyePos.z,
                look.x, look.y, look.z,
                current
        );
    }

    /**
     * Scans nearby armor stands for SkyBlock damage numbers near Kuudra.
     * Should only be called during an active recording session.
     */
    public String findRecentDamageHologram(Minecraft mc) {
        KuudraState current = state;
        if (!current.present() || mc == null || mc.level == null) {
            return "";
        }
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof ArmorStand stand) || !stand.hasCustomName() || stand.getCustomName() == null) {
                continue;
            }
            double dx = stand.getX() - current.centerX();
            double dy = stand.getY() - current.centerY();
            double dz = stand.getZ() - current.centerZ();
            if (dx * dx + dy * dy + dz * dz > HOLOGRAM_SEARCH_RADIUS_SQ) {
                continue;
            }
            String clean = SkyblockDetector.stripColorCodes(stand.getCustomName().getString()).trim();
            if (isDamageHologramText(clean)) {
                return clean;
            }
        }
        return "";
    }

    public void snapshotPrePullHologramIds(Minecraft mc, Set<Integer> outIds) {
        outIds.clear();
        if (mc == null || mc.level == null) {
            return;
        }
        KuudraState current = state;
        double refX;
        double refY;
        double refZ;
        if (current.present()) {
            refX = current.centerX();
            refY = current.centerY();
            refZ = current.centerZ();
        } else if (mc.player != null) {
            refX = mc.player.getX();
            refY = mc.player.getY();
            refZ = mc.player.getZ();
        } else {
            return;
        }
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof ArmorStand stand) || !stand.hasCustomName() || stand.getCustomName() == null) {
                continue;
            }
            double dx = stand.getX() - refX;
            double dy = stand.getY() - refY;
            double dz = stand.getZ() - refZ;
            if (dx * dx + dy * dy + dz * dz > PERSONAL_HOLOGRAM_RADIUS_SQ) {
                continue;
            }
            String clean = SkyblockDetector.stripColorCodes(stand.getCustomName().getString()).trim();
            if (isDamageHologramText(clean)) {
                outIds.add(stand.getId());
            }
        }
    }

    public long findMaxNewDamageHologram(Minecraft mc, Set<Integer> ignoredIds) {
        if (mc == null || mc.level == null) {
            return -1L;
        }
        KuudraState current = state;
        double refX;
        double refY;
        double refZ;
        if (current.present()) {
            refX = current.centerX();
            refY = current.centerY();
            refZ = current.centerZ();
        } else if (mc.player != null) {
            refX = mc.player.getX();
            refY = mc.player.getY();
            refZ = mc.player.getZ();
        } else {
            return -1L;
        }
        long maxDamage = -1L;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof ArmorStand stand) || !stand.hasCustomName() || stand.getCustomName() == null) {
                continue;
            }
            if (ignoredIds != null && ignoredIds.contains(stand.getId())) {
                continue;
            }
            double dx = stand.getX() - refX;
            double dy = stand.getY() - refY;
            double dz = stand.getZ() - refZ;
            if (dx * dx + dy * dy + dz * dz > PERSONAL_HOLOGRAM_RADIUS_SQ) {
                continue;
            }
            String clean = SkyblockDetector.stripColorCodes(stand.getCustomName().getString()).trim();
            long value = parseDamageHologramValue(clean);
            if (value > maxDamage) {
                maxDamage = value;
            }
        }
        return maxDamage;
    }

    public static boolean isDamageHologramText(String clean) {
        if (clean == null || clean.length() < 3 || clean.length() > 20) {
            return false;
        }
        return DAMAGE_HOLOGRAM_PATTERN.matcher(clean).matches();
    }

    public static long parseDamageHologramValue(String clean) {
        if (!isDamageHologramText(clean)) {
            return -1L;
        }
        StringBuilder cleaned = new StringBuilder(clean.length());
        for (int i = 0; i < clean.length(); i++) {
            char c = clean.charAt(i);
            if ((c >= '0' && c <= '9') || c == '.' || c == 'k' || c == 'K' || c == 'm' || c == 'M' || c == 'b' || c == 'B') {
                cleaned.append(c);
            }
        }
        if (cleaned.isEmpty()) {
            return -1L;
        }
        double mult = 1.0;
        char last = cleaned.charAt(cleaned.length() - 1);
        if (last == 'k' || last == 'K') {
            mult = 1_000.0;
            cleaned.setLength(cleaned.length() - 1);
        } else if (last == 'm' || last == 'M') {
            mult = 1_000_000.0;
            cleaned.setLength(cleaned.length() - 1);
        } else if (last == 'b' || last == 'B') {
            mult = 1_000_000_000.0;
            cleaned.setLength(cleaned.length() - 1);
        }
        if (cleaned.isEmpty()) {
            return -1L;
        }
        try {
            double val = Double.parseDouble(cleaned.toString());
            long result = Math.round(val * mult);
            return result > 0L ? result : -1L;
        } catch (NumberFormatException ignored) {
            return -1L;
        }
    }

    public static String formatCompactDamage(long damage) {
        if (damage >= 1_000_000_000L) {
            return String.format(Locale.ROOT, "%.2fB", damage / 1_000_000_000.0);
        }
        if (damage >= 1_000_000L) {
            return String.format(Locale.ROOT, "%.1fM", damage / 1_000_000.0);
        }
        if (damage >= 1_000L) {
            return String.format(Locale.ROOT, "%.1fk", damage / 1_000.0);
        }
        return Long.toString(damage);
    }

    public static PositionMetrics computePositionMetrics(
            double playerX, double playerY, double playerZ,
            double eyeX, double eyeY, double eyeZ,
            double lookX, double lookY, double lookZ,
            KuudraState kuudra
    ) {
        if (kuudra == null || !kuudra.present()) {
            return PositionMetrics.INVALID;
        }
        double distCenter = computeDistanceToCenter(
                playerX, playerY, playerZ,
                kuudra.centerX(), kuudra.centerY(), kuudra.centerZ()
        );
        double distSurface = computeDistanceToBoxSurface(
                playerX, playerY, playerZ,
                kuudra.minX(), kuudra.minY(), kuudra.minZ(),
                kuudra.maxX(), kuudra.maxY(), kuudra.maxZ()
        );
        double deltaY = playerY - kuudra.centerY();
        double toTargetX = kuudra.centerX() - eyeX;
        double toTargetY = kuudra.centerY() - eyeY;
        double toTargetZ = kuudra.centerZ() - eyeZ;
        double angleDeg = computeLookAngleDeg(
                lookX, lookY, lookZ,
                toTargetX, toTargetY, toTargetZ
        );
        double pitchDeltaDeg = computePitchDeltaDeg(
                lookX, lookY, lookZ,
                toTargetX, toTargetY, toTargetZ
        );
        double yawDeltaDeg = computeYawDeltaDeg(
                lookX, lookZ,
                toTargetX, toTargetZ
        );
        boolean aboveRoof = playerY > kuudra.maxY() + 2.0 || deltaY > ROOF_DELTA_Y_THRESHOLD;
        boolean tooLowInLava = playerY < kuudra.minY() + 1.5 || deltaY < LAVA_DELTA_Y_THRESHOLD;
        boolean offCenter = angleDeg > LOOK_ANGLE_WARN_DEG;

        return new PositionMetrics(
                true,
                distCenter,
                distSurface,
                deltaY,
                angleDeg,
                aboveRoof,
                tooLowInLava,
                offCenter,
                pitchDeltaDeg,
                yawDeltaDeg
        );
    }

    public static double computePitchDeltaDeg(
            double lookX, double lookY, double lookZ,
            double toTargetX, double toTargetY, double toTargetZ
    ) {
        double lookElev = Math.toDegrees(Math.atan2(lookY, Math.hypot(lookX, lookZ)));
        double targetElev = Math.toDegrees(Math.atan2(toTargetY, Math.hypot(toTargetX, toTargetZ)));
        return targetElev - lookElev;
    }

    public static double computeYawDeltaDeg(
            double lookX, double lookZ,
            double toTargetX, double toTargetZ
    ) {
        if (Math.hypot(lookX, lookZ) < 1e-6 || Math.hypot(toTargetX, toTargetZ) < 1e-6) {
            return 0.0;
        }
        double dot = lookX * toTargetX + lookZ * toTargetZ;
        double crossRight = (-lookZ) * toTargetX + lookX * toTargetZ;
        return Math.toDegrees(Math.atan2(crossRight, dot));
    }

    public static double computeDistanceToCenter(
            double px, double py, double pz,
            double cx, double cy, double cz
    ) {
        double dx = px - cx;
        double dy = py - cy;
        double dz = pz - cz;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public static double computeDistanceToBoxSurface(
            double px, double py, double pz,
            double minX, double minY, double minZ,
            double maxX, double maxY, double maxZ
    ) {
        double clampedX = Math.max(minX, Math.min(px, maxX));
        double clampedY = Math.max(minY, Math.min(py, maxY));
        double clampedZ = Math.max(minZ, Math.min(pz, maxZ));
        double dx = px - clampedX;
        double dy = py - clampedY;
        double dz = pz - clampedZ;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /**
     * Checks whether the 3D segment from {@code (x0, y0, z0)} to {@code (x1, y1, z1)} intersects
     * Kuudra's current bounding box expanded by {@code margin}. Zero-allocation.
     */
    public boolean boneSegmentHitsKuudra(
            double x0, double y0, double z0,
            double x1, double y1, double z1,
            double margin
    ) {
        KuudraState current = state;
        if (!current.present()) {
            return false;
        }
        return segmentIntersectsBox(
                x0, y0, z0, x1, y1, z1,
                current.minX(), current.minY(), current.minZ(),
                current.maxX(), current.maxY(), current.maxZ(),
                margin
        );
    }

    /**
     * Zero-allocation 3-axis slab test for segment vs. expanded axis-aligned bounding box.
     */
    public static boolean segmentIntersectsBox(
            double x0, double y0, double z0,
            double x1, double y1, double z1,
            double minX, double minY, double minZ,
            double maxX, double maxY, double maxZ,
            double margin
    ) {
        double bMinX = minX - margin;
        double bMinY = minY - margin;
        double bMinZ = minZ - margin;
        double bMaxX = maxX + margin;
        double bMaxY = maxY + margin;
        double bMaxZ = maxZ + margin;

        double tMin = 0.0;
        double tMax = 1.0;

        // X slab
        double dx = x1 - x0;
        if (Math.abs(dx) < 1e-9) {
            if (x0 < bMinX || x0 > bMaxX) {
                return false;
            }
        } else {
            double invD = 1.0 / dx;
            double t1 = (bMinX - x0) * invD;
            double t2 = (bMaxX - x0) * invD;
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
        double dy = y1 - y0;
        if (Math.abs(dy) < 1e-9) {
            if (y0 < bMinY || y0 > bMaxY) {
                return false;
            }
        } else {
            double invD = 1.0 / dy;
            double t1 = (bMinY - y0) * invD;
            double t2 = (bMaxY - y0) * invD;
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
        double dz = z1 - z0;
        if (Math.abs(dz) < 1e-9) {
            return z0 >= bMinZ && z0 <= bMaxZ;
        }
        double invD = 1.0 / dz;
        double t1 = (bMinZ - z0) * invD;
        double t2 = (bMaxZ - z0) * invD;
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

    public static double computeLookAngleDeg(
            double lookX, double lookY, double lookZ,
            double toTargetX, double toTargetY, double toTargetZ
    ) {
        double lookLen = Math.sqrt(lookX * lookX + lookY * lookY + lookZ * lookZ);
        double targetLen = Math.sqrt(toTargetX * toTargetX + toTargetY * toTargetY + toTargetZ * toTargetZ);
        if (lookLen < 1e-6 || targetLen < 1e-6) {
            return 0.0;
        }
        double dot = (lookX * toTargetX + lookY * toTargetY + lookZ * toTargetZ) / (lookLen * targetLen);
        double clamped = Math.max(-1.0, Math.min(1.0, dot));
        return Math.toDegrees(Math.acos(clamped));
    }

    public static String inferSpawnDirection(double kuudraX, double kuudraZ) {
        double dx = kuudraX - KuudraRadarManager.ARENA_CENTER_X;
        double dz = kuudraZ - KuudraRadarManager.ARENA_CENTER_Z;
        if (Math.abs(dx) < 5.0 && Math.abs(dz) < 5.0) {
            return "";
        }
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx < 0 ? "RIGHT" : "LEFT";
        }
        return dz < 0 ? "FRONT" : "BACK";
    }
}
