package com.wish.client.features;

import com.wish.client.config.ModConfig;
import com.wish.client.features.visual.RealPlayerFilter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Giant;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Tracks real players, Kuudra, and supply/fuel crates inside Kuudra's Hollow
 * with previous/current tick positions for full frame-rate interpolation.
 */
public final class KuudraRadarManager {

    public static final double ARENA_CENTER_X = -101.0;
    public static final double ARENA_CENTER_Z = -105.0;
    public static final double ARENA_HALF_EXTENT = 60.0;

    public static final int MAP_TEX_SIZE = 120;
    public static final Identifier MAP_TEXTURE_ID = Identifier.fromNamespaceAndPath("wish", "textures/gui/kuudra_map.png");
    public static final Identifier CHEST_ICON_ID = Identifier.fromNamespaceAndPath("wish", "textures/gui/kuudra_crate_chest.png");
    public static final Identifier MAGMA_ICON_ID = Identifier.fromNamespaceAndPath("wish", "textures/gui/kuudra_magma_cube.png");

    public static final int KIND_TEAMMATE = 1;
    public static final int KIND_KUUDRA = 2;
    public static final int KIND_CRATE = 3;

    private static final int KUUDRA_MIN_SLIME_SIZE = 12;
    private static final double CRATE_MAX_Y = 67.0;
    private static final double GIANT_HAND_OFFSET = 3.7;

    public record RadarPoint(
            UUID id,
            float prevNormX,
            float prevNormZ,
            float normX,
            float normZ,
            float prevYawDeg,
            float yawDeg,
            String label,
            Identifier skinTexture,
            int kind
    ) {
        public float interpX(float pt) {
            return Mth.lerp(pt, prevNormX, normX);
        }

        public float interpZ(float pt) {
            return Mth.lerp(pt, prevNormZ, normZ);
        }

        public float interpYaw(float pt) {
            return Mth.rotLerp(pt, prevYawDeg, yawDeg);
        }
    }

    public record RadarSnapshot(
            boolean visible,
            float prevPlayerNormX,
            float prevPlayerNormZ,
            float playerNormX,
            float playerNormZ,
            float prevPlayerYawDeg,
            float playerYawDeg,
            String playerName,
            Identifier playerSkinTexture,
            List<RadarPoint> points
    ) {
        public static final RadarSnapshot EMPTY = new RadarSnapshot(
                false, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f, "", null, List.of()
        );
    }

    private static volatile RadarSnapshot snapshot = RadarSnapshot.EMPTY;

    private KuudraRadarManager() {
    }

    public static RadarSnapshot getSnapshot() {
        return snapshot;
    }

    public static void reset() {
        snapshot = RadarSnapshot.EMPTY;
    }

    public static void onClientTick(Minecraft mc) {
        if (!ModConfig.INSTANCE.enableKuudraRadar || !SkyblockDetector.isInKuudra || mc == null || mc.level == null || mc.player == null) {
            snapshot = RadarSnapshot.EMPTY;
            return;
        }

        float prevPlayerNormX = worldToNorm(mc.player.xo, ARENA_CENTER_X, ARENA_HALF_EXTENT);
        float prevPlayerNormZ = worldToNorm(mc.player.zo, ARENA_CENTER_Z, ARENA_HALF_EXTENT);
        float playerNormX = worldToNorm(mc.player.getX(), ARENA_CENTER_X, ARENA_HALF_EXTENT);
        float playerNormZ = worldToNorm(mc.player.getZ(), ARENA_CENTER_Z, ARENA_HALF_EXTENT);
        float prevPlayerYaw = mc.player.yRotO;
        float playerYaw = mc.player.getYRot();
        Identifier selfSkin = resolvePlayerSkin(mc, mc.player.getUUID());
        String selfName = abbreviateName(mc.player.getScoreboardName());

        List<RadarPoint> points = new ArrayList<>(16);
        boolean foundKuudra = false;

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity == null || entity == mc.player || !entity.isAlive()) {
                continue;
            }
            if (entity instanceof Player otherPlayer) {
                if (!RealPlayerFilter.isRealPlayer(otherPlayer, false)) {
                    continue;
                }
                String shortLabel = abbreviateName(otherPlayer.getScoreboardName());
                Identifier skin = resolvePlayerSkin(mc, otherPlayer.getUUID());
                points.add(new RadarPoint(
                        otherPlayer.getUUID(),
                        worldToNorm(otherPlayer.xo, ARENA_CENTER_X, ARENA_HALF_EXTENT),
                        worldToNorm(otherPlayer.zo, ARENA_CENTER_Z, ARENA_HALF_EXTENT),
                        worldToNorm(otherPlayer.getX(), ARENA_CENTER_X, ARENA_HALF_EXTENT),
                        worldToNorm(otherPlayer.getZ(), ARENA_CENTER_Z, ARENA_HALF_EXTENT),
                        otherPlayer.yRotO,
                        otherPlayer.getYRot(),
                        shortLabel,
                        skin,
                        KIND_TEAMMATE
                ));
                continue;
            }

            if (entity instanceof MagmaCube cube && cube.getSize() >= KUUDRA_MIN_SLIME_SIZE) {
                if (!foundKuudra) {
                    foundKuudra = true;
                    points.add(new RadarPoint(
                            cube.getUUID(),
                            worldToNorm(cube.xo, ARENA_CENTER_X, ARENA_HALF_EXTENT),
                            worldToNorm(cube.zo, ARENA_CENTER_Z, ARENA_HALF_EXTENT),
                            worldToNorm(cube.getX(), ARENA_CENTER_X, ARENA_HALF_EXTENT),
                            worldToNorm(cube.getZ(), ARENA_CENTER_Z, ARENA_HALF_EXTENT),
                            0.0f,
                            0.0f,
                            "",
                            null,
                            KIND_KUUDRA
                    ));
                }
                continue;
            }

            if (entity instanceof Giant giant && giant.getY() < CRATE_MAX_Y) {
                double yawRad = Math.toRadians(giant.getYRot() + 130.0);
                double crateX = giant.getX() + GIANT_HAND_OFFSET * Math.cos(yawRad);
                double crateZ = giant.getZ() + GIANT_HAND_OFFSET * Math.sin(yawRad);
                float cx = worldToNorm(crateX, ARENA_CENTER_X, ARENA_HALF_EXTENT);
                float cz = worldToNorm(crateZ, ARENA_CENTER_Z, ARENA_HALF_EXTENT);
                points.add(new RadarPoint(giant.getUUID(), cx, cz, cx, cz, 0.0f, 0.0f, "", null, KIND_CRATE));
            }
        }

        snapshot = new RadarSnapshot(
                true,
                prevPlayerNormX,
                prevPlayerNormZ,
                playerNormX,
                playerNormZ,
                prevPlayerYaw,
                playerYaw,
                selfName,
                selfSkin,
                Collections.unmodifiableList(points)
        );
    }

    private static Identifier resolvePlayerSkin(Minecraft mc, UUID uuid) {
        if (mc == null || mc.player == null || mc.player.connection == null || uuid == null) {
            return null;
        }
        PlayerInfo info = mc.player.connection.getPlayerInfo(uuid);
        if (info == null || info.getSkin() == null || info.getSkin().body() == null) {
            return null;
        }
        return info.getSkin().body().texturePath();
    }

    public static float worldToNorm(double coord, double center, double halfExtent) {
        if (halfExtent <= 0.0) {
            return 0.0f;
        }
        double norm = (coord - center) / halfExtent;
        if (norm < -1.0) return -1.0f;
        if (norm > 1.0) return 1.0f;
        return (float) norm;
    }

    public static String abbreviateName(String name) {
        if (name == null || name.isEmpty()) {
            return "";
        }
        return name.length() <= 8 ? name : name.substring(0, 8);
    }
}
