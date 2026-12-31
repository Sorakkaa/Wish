package com.wish.client.features;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class CustomRuneParticleManager {

    private static final int BOOTS_IDLE_INTERVAL = 2;
    private static final long WEAPON_COOLDOWN_MS = 200L;
    private static final long BOOTS_SOUND_COOLDOWN_MS = 1200L;
    private static final long BOW_CACHE_TTL_MS = 3500L;
    private static final double ARROW_DISCOVER_DIST_SQ = 196.0;
    private static final int ARROW_HELIX_STEPS = 10;
    private static final int HELMET_INTERVAL = 2;
    private static final float T3_DUST_SCALE = 1.55f;
    private static final float T3_SOUND_SCALE = 0.9f;
    private static final int[] RAINBOW_CYCLE_COLORS = {
            0xFF5555, 0xFFAA00, 0xFFFF55, 0x55FF55, 0x55FFFF, 0x5555FF, 0xFF55FF
    };

    private static final Map<Integer, DustParticleOptions> DUST_CACHE = new ConcurrentHashMap<>();
    private static final Set<Integer> SEEN_ARROW_IDS = Collections.newSetFromMap(
            new LinkedHashMap<Integer, Boolean>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Integer, Boolean> eldest) {
                    return size() > 128;
                }
            }
    );
    private static final Set<Integer> IMPACTED_ARROW_IDS = Collections.newSetFromMap(
            new LinkedHashMap<Integer, Boolean>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Integer, Boolean> eldest) {
                    return size() > 128;
                }
            }
    );

    private static int tickCounter = 0;
    private static boolean wasSwinging = false;
    private static boolean wasUsing = false;
    private static long lastWeaponTriggerMs = 0L;
    private static long lastBootsSoundMs = 0L;
    private static String lastBowRuneId = null;
    private static long lastBowHeldMs = 0L;

    private CustomRuneParticleManager() {}

    public static void onClientTick(Minecraft mc) {
        if (mc == null || mc.player == null || mc.level == null || !CustomModelManager.hasActiveRuneOverrides()) {
            return;
        }
        tickCounter++;
        long now = System.currentTimeMillis();


        ItemStack boots = mc.player.getItemBySlot(EquipmentSlot.FEET);
        if (!boots.isEmpty()) {
            String bootsRuneId = CustomModelManager.resolveRuneIdForStack(boots);
            if (bootsRuneId != null) {
                SkyblockRuneCatalog.RuneEntry entry = SkyblockRuneCatalog.findById(bootsRuneId);
                if (entry != null) {
                    Vec3 delta = mc.player.getDeltaMovement();
                    boolean moving = (delta.x * delta.x + delta.z * delta.z) > 0.0018;
                    if (moving) {
                        spawnBootsMovingT3(mc, entry);
                        if (now - lastBootsSoundMs >= BOOTS_SOUND_COOLDOWN_MS) {
                            lastBootsSoundMs = now;
                            playRuneSound(mc, entry, 0.45f);
                        }
                    } else if (tickCounter % BOOTS_IDLE_INTERVAL == 0) {
                        spawnBootsIdleRingT3(mc, entry);
                    }
                }
            }
        }


        ItemStack chest = mc.player.getItemBySlot(EquipmentSlot.CHEST);
        if (!chest.isEmpty()) {
            String chestRuneId = CustomModelManager.resolveRuneIdForStack(chest);
            if (chestRuneId != null) {
                SkyblockRuneCatalog.RuneEntry entry = SkyblockRuneCatalog.findById(chestRuneId);
                if (entry != null) {
                    spawnChestplateHelixT3(mc, entry);
                }
            }
        }


        ItemStack helmet = mc.player.getItemBySlot(EquipmentSlot.HEAD);
        if (!helmet.isEmpty() && tickCounter % HELMET_INTERVAL == 0) {
            String helmetRuneId = CustomModelManager.resolveRuneIdForStack(helmet);
            if (helmetRuneId != null) {
                SkyblockRuneCatalog.RuneEntry entry = SkyblockRuneCatalog.findById(helmetRuneId);
                if (entry != null) {
                    spawnHelmetAuraT3(mc, entry);
                }
            }
        }


        ItemStack mainHand = mc.player.getMainHandItem();
        boolean isSwinging = mc.player.isSwinging();
        boolean isUsing = mc.options != null && mc.options.keyUse != null && mc.options.keyUse.isDown();
        SkyblockRuneCatalog.RuneEntry activeBowEntry = null;

        if (!mainHand.isEmpty()) {
            String handRuneId = CustomModelManager.resolveRuneIdForStack(mainHand);
            if (handRuneId != null) {
                SkyblockRuneCatalog.RuneEntry entry = SkyblockRuneCatalog.findById(handRuneId);
                if (entry != null) {
                    if (entry.category() == SkyblockRuneCatalog.RuneCategory.BOW
                            || CustomModelManager.resolveItemRuneSlot(mainHand) == CustomModelManager.ItemRuneSlot.BOW) {
                        lastBowRuneId = entry.id();
                        lastBowHeldMs = now;
                        activeBowEntry = entry;
                    }
                    boolean triggerSwing = isSwinging && !wasSwinging;
                    boolean triggerUse = isUsing && !wasUsing;
                    if ((triggerSwing || triggerUse) && now - lastWeaponTriggerMs >= WEAPON_COOLDOWN_MS) {
                        lastWeaponTriggerMs = now;
                        spawnWeaponBurstT3(mc, entry);
                        playRuneSound(mc, entry, T3_SOUND_SCALE);
                    }
                }
            }
        }
        wasSwinging = isSwinging;
        wasUsing = isUsing;


        if (activeBowEntry == null && lastBowRuneId != null && (now - lastBowHeldMs) <= BOW_CACHE_TTL_MS) {
            activeBowEntry = SkyblockRuneCatalog.findById(lastBowRuneId);
        }
        if (activeBowEntry != null) {
            trackBowArrowsT3(mc, activeBowEntry);
        }
    }

    private static void spawnBootsMovingT3(Minecraft mc, SkyblockRuneCatalog.RuneEntry entry) {
        var rng = mc.level.getRandom();
        double px = mc.player.getX();
        double py = mc.player.getY();
        double pz = mc.player.getZ();
        String id = entry.id();

        ParticleOptions primary = resolveParticle(entry);
        ParticleOptions secondary = resolveBootsSecondary(entry);
        boolean isRainbow = "rainbow".equalsIgnoreCase(id) || "nyanza".equalsIgnoreCase(id);

        for (int i = 0; i < 9; i++) {
            double angle = (tickCounter * 0.45) + (i * (Math.PI * 2.0 / 9.0));
            double r = 0.28 + rng.nextDouble() * 0.34;
            double ox = Math.cos(angle) * r;
            double oy = 0.06 + rng.nextDouble() * 0.32;
            double oz = Math.sin(angle) * r;
            ParticleOptions p;
            if (isRainbow) {
                int colorIdx = (tickCounter + i) % RAINBOW_CYCLE_COLORS.length;
                p = getDust(RAINBOW_CYCLE_COLORS[colorIdx]);
            } else {
                p = (i % 3 == 0 && secondary != null) ? secondary : primary;
            }
            mc.level.addAlwaysVisibleParticle(p, px + ox, py + oy, pz + oz, 0.0, 0.035, 0.0);
        }
    }

    private static void spawnBootsIdleRingT3(Minecraft mc, SkyblockRuneCatalog.RuneEntry entry) {
        double px = mc.player.getX();
        double py = mc.player.getY() + 0.12;
        double pz = mc.player.getZ();
        ParticleOptions primary = resolveParticle(entry);
        boolean isRainbow = "rainbow".equalsIgnoreCase(entry.id()) || "nyanza".equalsIgnoreCase(entry.id());

        for (int i = 0; i < 4; i++) {
            double angle = (tickCounter * 0.25) + (i * Math.PI * 0.5);
            double r = 0.48;
            ParticleOptions p = isRainbow
                    ? getDust(RAINBOW_CYCLE_COLORS[(tickCounter / 2 + i) % RAINBOW_CYCLE_COLORS.length])
                    : primary;
            mc.level.addAlwaysVisibleParticle(p, px + Math.cos(angle) * r, py, pz + Math.sin(angle) * r, 0.0, 0.02, 0.0);
        }
    }

    private static ParticleOptions resolveBootsSecondary(SkyblockRuneCatalog.RuneEntry entry) {
        return switch (entry.id()) {
            case "ice_skates" -> getDust(0x55FFFF);
            case "couture" -> ParticleTypes.HEART;
            case "grand_searing" -> ParticleTypes.LARGE_SMOKE;
            case "tidal", "soulless" -> getDust(entry.colorRgb());
            case "enchant" -> ParticleTypes.PORTAL;
            default -> null;
        };
    }

    private static void spawnChestplateHelixT3(Minecraft mc, SkyblockRuneCatalog.RuneEntry entry) {
        double px = mc.player.getX();
        double py = mc.player.getY();
        double pz = mc.player.getZ();
        ParticleOptions options = resolveParticle(entry);
        double baseAngle = tickCounter * 0.35;
        double radius = 0.55;

        for (int i = 0; i < 5; i++) {
            double strandOffset = (i % 2 == 0) ? 0.0 : Math.PI;
            double phase = baseAngle + strandOffset + (i * 0.42);
            double y = py + 0.85 + ((tickCounter * 0.06 + i * 0.14) % 0.70);
            double x = px + Math.cos(phase) * radius;
            double z = pz + Math.sin(phase) * radius;
            mc.level.addAlwaysVisibleParticle(options, x, y, z, 0.0, 0.025, 0.0);
        }
    }

    private static void spawnWeaponBurstT3(Minecraft mc, SkyblockRuneCatalog.RuneEntry entry) {
        var rng = mc.level.getRandom();
        Vec3 look = mc.player.getLookAngle();
        Vec3 eye = mc.player.getEyePosition();
        Vec3 side = new Vec3(-look.z, 0.0, look.x);
        if (side.lengthSqr() > 1e-6) {
            side = side.normalize();
        }
        String id = entry.id();
        ParticleOptions primary = resolveParticle(entry);

        double centerX = eye.x + look.x * 1.65;
        double centerY = eye.y - 0.25 + look.y * 1.65;
        double centerZ = eye.z + look.z * 1.65;


        if ("lightning".equals(id) || "zap".equals(id)) {
            for (int i = 0; i < 32; i++) {
                double yOff = -0.8 + (i / 31.0) * 3.0;
                double ox = (rng.nextDouble() - 0.5) * 0.38;
                double oz = (rng.nextDouble() - 0.5) * 0.38;
                ParticleOptions p = (i % 3 == 0) ? getDust(0xFFFF55) : ParticleTypes.ELECTRIC_SPARK;
                mc.level.addAlwaysVisibleParticle(p, centerX + ox, centerY + yOff, centerZ + oz, ox * 0.12, 0.08, oz * 0.12);
            }
            return;
        }


        boolean isMusic = "music".equals(id) || "meow_music".equals(id) || "bark_music".equals(id);
        boolean isBlood = "blood".equals(id);
        boolean isHearts = "hearts".equals(id) || "lovers".equals(id) || "rose".equals(id);
        boolean isIce = "grand_freezing".equals(id) || "snow".equals(id);
        boolean isFire = "lava".equals(id) || "hot".equals(id);
        boolean isArcane = "occult".equals(id) || "spellbound".equals(id);

        for (int i = 0; i < 16; i++) {
            double angle = (i / 16.0) * Math.PI * 2.0;
            double r = isBlood ? 0.55 : 0.72;
            double rx = Math.cos(angle) * r;
            double rz = Math.sin(angle) * r;
            double ry = isHearts ? (0.1 + rng.nextDouble() * 0.4) : (isArcane ? Math.sin(angle * 2.0) * 0.35 : 0.0);
            ParticleOptions p = isMusic ? ParticleTypes.NOTE
                    : (isBlood ? getDust(0xAA0000)
                    : (isHearts ? ParticleTypes.HEART
                    : (isIce ? ParticleTypes.SNOWFLAKE
                    : (isFire ? ParticleTypes.FLAME : primary))));
            mc.level.addAlwaysVisibleParticle(p, centerX + rx, centerY + ry, centerZ + rz,
                    rx * 0.18, isMusic || isHearts ? 0.18 : 0.05, rz * 0.18);
        }

        for (int i = 0; i < 16; i++) {
            double t = (i / 15.0) - 0.5;
            double dist = 0.95 + rng.nextDouble() * 1.15;
            double x = eye.x + look.x * dist + side.x * t * 1.5;
            double y = eye.y - 0.20 + look.y * dist + (rng.nextDouble() - 0.5) * 0.65;
            double z = eye.z + look.z * dist + side.z * t * 1.5;
            double vx = (rng.nextDouble() - 0.5) * 0.16;
            double vy = (isMusic || isHearts) ? (0.12 + rng.nextDouble() * 0.12) : (0.04 + rng.nextDouble() * 0.10);
            double vz = (rng.nextDouble() - 0.5) * 0.16;
            ParticleOptions p = (isIce && i % 2 == 0) ? getDust(0x55FFFF)
                    : ((isFire && i % 2 == 0) ? ParticleTypes.LAVA
                    : ((isArcane && i % 2 == 0) ? ParticleTypes.ENCHANT : primary));
            mc.level.addAlwaysVisibleParticle(p, x, y, z, vx, vy, vz);
        }
    }

    private static void spawnHelmetAuraT3(Minecraft mc, SkyblockRuneCatalog.RuneEntry entry) {
        var rng = mc.level.getRandom();
        double px = mc.player.getX();
        double py = mc.player.getY();
        double pz = mc.player.getZ();
        if ("rainy_day".equalsIgnoreCase(entry.id())) {
            for (int i = 0; i < 3; i++) {
                double ox = (rng.nextDouble() - 0.5) * 0.65;
                double oz = (rng.nextDouble() - 0.5) * 0.65;
                mc.level.addAlwaysVisibleParticle(ParticleTypes.CLOUD, px + ox, py + 2.45, pz + oz, 0.0, 0.0, 0.0);
            }
            ParticleOptions rainDrop = getDust(0x5555FF);
            for (int i = 0; i < 4; i++) {
                double ox = (rng.nextDouble() - 0.5) * 0.58;
                double oz = (rng.nextDouble() - 0.5) * 0.58;
                double oy = 1.95 + rng.nextDouble() * 0.42;
                mc.level.addAlwaysVisibleParticle(rainDrop, px + ox, py + oy, pz + oz, 0.0, -0.18, 0.0);
            }
            return;
        }
        ParticleOptions p = resolveParticle(entry);
        double baseAngle = tickCounter * 0.30;
        double radius = 0.45;
        for (int i = 0; i < 5; i++) {
            double angle = baseAngle + (i * (Math.PI * 2.0 / 5.0));
            double x = px + Math.cos(angle) * radius;
            double y = py + 2.12 + Math.sin(angle * 2.0 + tickCounter * 0.15) * 0.08;
            double z = pz + Math.sin(angle) * radius;
            mc.level.addAlwaysVisibleParticle(p, x, y, z, 0.0, 0.015, 0.0);
        }
    }

    private static void trackBowArrowsT3(Minecraft mc, SkyblockRuneCatalog.RuneEntry entry) {
        var rng = mc.level.getRandom();
        ParticleOptions primary = resolveParticle(entry);
        boolean isRainbow = "rainbow".equals(entry.particleStyle());
        boolean isFire = "fire_spiral".equals(entry.id()) || "fiery_burst".equals(entry.id())
                || "lava".equals(entry.id()) || "lavatears".equals(entry.id());

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof AbstractArrow arrow) || arrow.isRemoved()) {
                continue;
            }
            int arrowId = arrow.getId();
            Entity owner = arrow.getOwner();
            boolean isMine = owner != null && owner.getId() == mc.player.getId();
            boolean isSeen = SEEN_ARROW_IDS.contains(arrowId);
            if (!isMine && !isSeen && arrow.distanceToSqr(mc.player) > ARROW_DISCOVER_DIST_SQ) {
                continue;
            }

            Vec3 delta = arrow.getDeltaMovement();
            double speedSq = delta.lengthSqr();
            boolean stopped = arrow.onGround() || speedSq < 0.0025;

            if (!isSeen) {
                SEEN_ARROW_IDS.add(arrowId);
                playRuneSound(mc, entry, T3_SOUND_SCALE);
            }

            if (stopped) {
                if (!IMPACTED_ARROW_IDS.contains(arrowId)) {
                    IMPACTED_ARROW_IDS.add(arrowId);
                    spawnArrowImpactBurstT3(mc, arrow, entry, primary, isRainbow, isFire);
                }
                continue;
            }

            double x1 = arrow.getX();
            double y1 = arrow.getY();
            double z1 = arrow.getZ();
            double x0 = arrow.xo;
            double y0 = arrow.yo;
            double z0 = arrow.zo;
            double dx = x1 - x0;
            double dy = y1 - y0;
            double dz = z1 - z0;
            if (dx * dx + dy * dy + dz * dz < 1e-4) {
                x0 = x1 - delta.x;
                y0 = y1 - delta.y;
                z0 = z1 - delta.z;
                dx = x1 - x0;
                dy = y1 - y0;
                dz = z1 - z0;
            }

            Vec3 dir = new Vec3(dx, dy, dz).normalize();
            Vec3 ref = Math.abs(dir.y) > 0.9 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
            Vec3 right = dir.cross(ref).normalize();
            Vec3 up = right.cross(dir).normalize();
            double helixRadius = 0.24;

            for (int step = 0; step < ARROW_HELIX_STEPS; step++) {
                double t = step / (double) ARROW_HELIX_STEPS;
                double bx = x0 + dx * t;
                double by = y0 + dy * t;
                double bz = z0 + dz * t;
                double angle = (tickCounter * 0.9) + (t * Math.PI * 3.0);

                for (int strand = 0; strand < 2; strand++) {
                    double a = angle + (strand * Math.PI);
                    double ca = Math.cos(a) * helixRadius;
                    double sa = Math.sin(a) * helixRadius;
                    double px = bx + right.x * ca + up.x * sa;
                    double py = by + right.y * ca + up.y * sa;
                    double pz = bz + right.z * ca + up.z * sa;

                    ParticleOptions p;
                    if (isRainbow) {
                        p = getDust(RAINBOW_CYCLE_COLORS[(tickCounter + step + strand * 3) % RAINBOW_CYCLE_COLORS.length]);
                    } else if (isFire && strand == 1 && (step & 1) == 0) {
                        p = ParticleTypes.LAVA;
                    } else if (strand == 1) {
                        p = getDust(entry.colorRgb());
                    } else {
                        p = primary;
                    }
                    mc.level.addAlwaysVisibleParticle(p, px, py, pz,
                            (rng.nextDouble() - 0.5) * 0.015,
                            (rng.nextDouble() - 0.5) * 0.015,
                            (rng.nextDouble() - 0.5) * 0.015);
                }
            }
        }
    }

    private static void spawnArrowImpactBurstT3(
            Minecraft mc,
            AbstractArrow arrow,
            SkyblockRuneCatalog.RuneEntry entry,
            ParticleOptions primary,
            boolean isRainbow,
            boolean isFire
    ) {
        var rng = mc.level.getRandom();
        double ax = arrow.getX();
        double ay = arrow.getY() + 0.15;
        double az = arrow.getZ();
        for (int i = 0; i < 28; i++) {
            double angle = (i / 28.0) * Math.PI * 2.0;
            double speed = 0.12 + rng.nextDouble() * 0.22;
            double vx = Math.cos(angle) * speed;
            double vy = 0.05 + rng.nextDouble() * 0.24;
            double vz = Math.sin(angle) * speed;
            ParticleOptions p;
            if (isRainbow) {
                p = getDust(RAINBOW_CYCLE_COLORS[i % RAINBOW_CYCLE_COLORS.length]);
            } else if (isFire && i % 3 == 0) {
                p = ParticleTypes.LAVA;
            } else if (i % 4 == 0) {
                p = getDust(entry.colorRgb());
            } else {
                p = primary;
            }
            mc.level.addAlwaysVisibleParticle(p, ax, ay, az, vx, vy, vz);
        }
    }

    private static void playRuneSound(Minecraft mc, SkyblockRuneCatalog.RuneEntry entry, float volumeScale) {
        String soundStyle = entry.soundStyle();
        if (soundStyle == null || soundStyle.isEmpty() || "none".equals(soundStyle)) {
            return;
        }
        var rng = mc.level.getRandom();
        SoundEvent sound;
        float volume;
        float pitch;
        switch (soundStyle) {
            case "note" -> {
                sound = SoundEvents.NOTE_BLOCK_HARP.value();
                volume = 0.72f * volumeScale;
                pitch = 0.6f + rng.nextFloat() * 1.2f;
            }
            case "cat" -> {
                sound = SoundEvents.CAT_AMBIENT_BABY.value();
                volume = 0.72f * volumeScale;
                pitch = 0.95f + rng.nextFloat() * 0.2f;
            }
            case "wolf" -> {
                sound = SoundEvents.WOLF_AMBIENT_BABY.value();
                volume = 0.72f * volumeScale;
                pitch = 0.95f + rng.nextFloat() * 0.2f;
            }
            case "thunder" -> {
                sound = SoundEvents.LIGHTNING_BOLT_THUNDER;
                volume = 0.28f * volumeScale;
                pitch = 1.6f;
            }
            case "crit" -> {
                sound = SoundEvents.PLAYER_ATTACK_CRIT;
                volume = 0.65f * volumeScale;
                pitch = 0.95f;
            }
            case "xp" -> {
                sound = SoundEvents.EXPERIENCE_ORB_PICKUP;
                volume = 0.45f * volumeScale;
                pitch = 1.45f;
            }
            case "snow" -> {
                sound = SoundEvents.POWDER_SNOW_STEP;
                volume = 0.75f * volumeScale;
                pitch = 1.2f;
            }
            case "fire" -> {
                sound = SoundEvents.FIRECHARGE_USE;
                volume = 0.42f * volumeScale;
                pitch = 1.3f;
            }
            case "ender" -> {
                sound = SoundEvents.ENDERMAN_TELEPORT;
                volume = 0.38f * volumeScale;
                pitch = 1.4f;
            }
            case "soul" -> {
                sound = SoundEvents.SOUL_ESCAPE.value();
                volume = 0.72f * volumeScale;
                pitch = 1.1f;
            }
            case "chime" -> {
                sound = SoundEvents.AMETHYST_BLOCK_CHIME;
                volume = 0.72f * volumeScale;
                pitch = 1.2f;
            }
            case "villager" -> {
                sound = SoundEvents.VILLAGER_AMBIENT;
                volume = 0.62f * volumeScale;
                pitch = 1.1f;
            }
            default -> {
                return;
            }
        }
        mc.level.playLocalSound(mc.player, sound, SoundSource.PLAYERS, volume, pitch);
    }

    private static ParticleOptions resolveParticle(SkyblockRuneCatalog.RuneEntry entry) {
        if ("rainbow".equalsIgnoreCase(entry.particleStyle())
                || "rainbow".equalsIgnoreCase(entry.id())
                || "prismatic".equalsIgnoreCase(entry.id())) {
            int idx = (tickCounter / 2) % RAINBOW_CYCLE_COLORS.length;
            return getDust(RAINBOW_CYCLE_COLORS[idx]);
        }
        return switch (entry.particleStyle()) {
            case "snow" -> ParticleTypes.SNOWFLAKE;
            case "heart" -> ParticleTypes.HEART;
            case "note" -> ParticleTypes.NOTE;
            case "flame" -> ParticleTypes.FLAME;
            case "enchant" -> ParticleTypes.ENCHANT;
            case "portal" -> ParticleTypes.PORTAL;
            case "spark" -> ParticleTypes.ELECTRIC_SPARK;
            case "soul_flame" -> ParticleTypes.SOUL_FIRE_FLAME;
            case "cloud" -> ParticleTypes.CLOUD;
            case "rain" -> getDust(0x5555FF);
            default -> getDust(entry.colorRgb());
        };
    }

    private static DustParticleOptions getDust(int rgb) {
        int masked = rgb & 0xFFFFFF;
        return DUST_CACHE.computeIfAbsent(masked, c -> new DustParticleOptions(c, T3_DUST_SCALE));
    }
}
