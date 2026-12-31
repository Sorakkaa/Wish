package com.wish.client.features;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.wish.client.WishClient;
import com.wish.client.config.ModConfig;
import com.wish.client.features.cosmetic.CosmeticSyncManager;
import com.wish.client.util.ChatUtils;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;


public final class KuudraPartyChecker {

    private record CacheEntry<T>(T value, long expireAtMs) {
        boolean isValid(long now) {
            return now < expireAtMs;
        }
    }

    private static final long PROFILE_CACHE_TTL_MS = 60 * 60 * 1000L;
    private static final long NOT_FOUND_TTL_MS = 3 * 60 * 1000L;
    private static final long FAIL_REASON_TTL_MS = 5 * 60 * 1000L;
    private static final long BATCH_COALESCE_DELAY_MS = 120L;
    private static final long DISK_SAVE_DEBOUNCE_MS = 30_000L;
    private static final int MAX_BATCH_SIZE = 4;
    private static final int MAX_DISK_CACHE_ENTRIES = 500;
    private static final Duration HTTP_TIMEOUT = Duration.ofSeconds(8);

    private static final int COLOR_PINK = 0xFFC6F9;
    private static final int COLOR_AQUA = 0x8BE9FD;
    private static final int COLOR_RED = 0xFF6B6B;
    private static final int COLOR_GRAY = 0xAAAAAA;

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(HTTP_TIMEOUT)
            .build();

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Wish-KuudraPfChecker");
        t.setDaemon(true);
        return t;
    });

    private static final ScheduledExecutorService SCHEDULER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "Wish-KuudraPfScheduler");
        t.setDaemon(true);
        return t;
    });

    private static final Map<String, CacheEntry<JsonObject>> PLAYER_DATA_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Long> NOT_FOUND_UNTIL = new ConcurrentHashMap<>();
    private static final Map<String, CacheEntry<List<String>>> LAST_FAIL_REASONS = new ConcurrentHashMap<>();
    private static final Set<String> IN_FLIGHT = ConcurrentHashMap.newKeySet();
    private static final ConcurrentLinkedQueue<String> PENDING_BATCH_QUEUE = new ConcurrentLinkedQueue<>();
    private static final Set<String> PENDING_BATCH_KEYS = ConcurrentHashMap.newKeySet();
    private static final java.util.concurrent.atomic.AtomicLong CACHE_VERSION = new java.util.concurrent.atomic.AtomicLong(0L);
    private static final AtomicBoolean DISK_CACHE_LOADED = new AtomicBoolean(false);
    private static final AtomicBoolean FLUSH_SCHEDULED = new AtomicBoolean(false);
    private static final AtomicBoolean SAVE_SCHEDULED = new AtomicBoolean(false);
    private static volatile boolean cacheDirty = false;
    private static volatile long backoffUntilMs = 0L;

    private KuudraPartyChecker() {}

    public static long getCacheVersion() {
        return CACHE_VERSION.get();
    }

    private static void ensureDiskCacheLoaded() {
        if (DISK_CACHE_LOADED.compareAndSet(false, true)) {
            EXECUTOR.submit(KuudraPartyChecker::loadDiskCache);
        }
    }

    private static Path resolveCacheFilePath() {
        try {
            return FabricLoader.getInstance().getConfigDir().resolve("wish").resolve("kuudra_pf_cache.json");
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void loadDiskCache() {
        Path file = resolveCacheFilePath();
        if (file == null || !Files.isRegularFile(file)) {
            return;
        }
        try {
            String raw = Files.readString(file, StandardCharsets.UTF_8);
            JsonElement rootEl = JsonParser.parseString(raw);
            if (!rootEl.isJsonObject()) {
                return;
            }
            JsonObject root = rootEl.getAsJsonObject();
            if (!root.has("entries") || !root.get("entries").isJsonObject()) {
                return;
            }
            long now = System.currentTimeMillis();
            int loaded = 0;
            JsonObject entries = root.getAsJsonObject("entries");
            for (Map.Entry<String, JsonElement> entry : entries.entrySet()) {
                if (loaded >= MAX_DISK_CACHE_ENTRIES) {
                    break;
                }
                if (entry.getValue() == null || !entry.getValue().isJsonObject()) {
                    continue;
                }
                JsonObject obj = entry.getValue().getAsJsonObject();
                if (!obj.has("expireAt") || !obj.has("data") || !obj.get("data").isJsonObject()) {
                    continue;
                }
                long expireAt = obj.get("expireAt").getAsLong();
                if (expireAt <= now) {
                    continue;
                }
                String key = entry.getKey().toLowerCase(Locale.ROOT);
                PLAYER_DATA_CACHE.putIfAbsent(key, new CacheEntry<>(obj.getAsJsonObject("data"), expireAt));
                loaded++;
            }
            if (loaded > 0) {
                CACHE_VERSION.incrementAndGet();
            }
        } catch (Exception e) {
            WishClient.LOGGER.debug("Failed to load Kuudra PF disk cache: {}", e.getMessage());
        }
    }

    private static void markCacheDirty() {
        cacheDirty = true;
        if (SAVE_SCHEDULED.compareAndSet(false, true)) {
            SCHEDULER.schedule(() -> {
                SAVE_SCHEDULED.set(false);
                if (cacheDirty) {
                    EXECUTOR.submit(KuudraPartyChecker::saveDiskCache);
                }
            }, DISK_SAVE_DEBOUNCE_MS, TimeUnit.MILLISECONDS);
        }
    }

    private static void saveDiskCache() {
        if (!cacheDirty) {
            return;
        }
        cacheDirty = false;
        Path file = resolveCacheFilePath();
        if (file == null) {
            return;
        }
        try {
            long now = System.currentTimeMillis();
            List<Map.Entry<String, CacheEntry<JsonObject>>> valid = new ArrayList<>();
            for (Map.Entry<String, CacheEntry<JsonObject>> entry : PLAYER_DATA_CACHE.entrySet()) {
                if (entry.getValue() != null && entry.getValue().isValid(now)) {
                    valid.add(entry);
                }
            }
            valid.sort((a, b) -> Long.compare(b.getValue().expireAtMs(), a.getValue().expireAtMs()));
            JsonObject entries = new JsonObject();
            int limit = Math.min(valid.size(), MAX_DISK_CACHE_ENTRIES);
            for (int i = 0; i < limit; i++) {
                var e = valid.get(i);
                JsonObject item = new JsonObject();
                item.addProperty("expireAt", e.getValue().expireAtMs());
                item.add("data", e.getValue().value());
                entries.add(e.getKey(), item);
            }
            JsonObject root = new JsonObject();
            root.addProperty("savedAt", now);
            root.add("entries", entries);
            Files.createDirectories(file.getParent());
            Files.writeString(file, root.toString(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            WishClient.LOGGER.debug("Failed to save Kuudra PF disk cache: {}", e.getMessage());
        }
    }

    public static boolean isRateLimitedNow() {
        return System.currentTimeMillis() < backoffUntilMs;
    }

    public static KuudraPartyAnalyzer.KuudraPartyProfile getCachedProfile(
            String playerName, KuudraKeyTracker.KuudraTier tier
    ) {
        ensureDiskCacheLoaded();
        if (playerName == null || playerName.isEmpty()) {
            return null;
        }
        String key = playerName.toLowerCase(Locale.ROOT);
        CacheEntry<JsonObject> entry = PLAYER_DATA_CACHE.get(key);
        if (entry == null || !entry.isValid(System.currentTimeMillis())) {
            return null;
        }
        return KuudraPartyAnalyzer.parseWorkerKuudraDataObject(playerName, entry.value(), tier);
    }

    public static void enqueueBatchNames(List<String> rawNames) {
        ensureDiskCacheLoaded();
        if (rawNames == null || rawNames.isEmpty() || isRateLimitedNow()) {
            return;
        }
        long now = System.currentTimeMillis();
        boolean added = false;
        for (int i = 0; i < rawNames.size(); i++) {
            String name = rawNames.get(i);
            if (!KuudraPartyAnalyzer.isValidPlayerName(name)) {
                continue;
            }
            String key = name.toLowerCase(Locale.ROOT);
            CacheEntry<JsonObject> cached = PLAYER_DATA_CACHE.get(key);
            if (cached != null && cached.isValid(now)) {
                continue;
            }
            Long notFoundUntil = NOT_FOUND_UNTIL.get(key);
            if (notFoundUntil != null && now < notFoundUntil) {
                continue;
            }
            if (IN_FLIGHT.contains(key)) {
                continue;
            }
            if (PENDING_BATCH_KEYS.add(key)) {
                PENDING_BATCH_QUEUE.add(name);
                added = true;
            }
        }
        if (!added) {
            return;
        }
        if (PENDING_BATCH_KEYS.size() >= MAX_BATCH_SIZE) {
            EXECUTOR.submit(KuudraPartyChecker::flushPendingBatches);
        } else if (FLUSH_SCHEDULED.compareAndSet(false, true)) {
            SCHEDULER.schedule(() -> {
                FLUSH_SCHEDULED.set(false);
                EXECUTOR.submit(KuudraPartyChecker::flushPendingBatches);
            }, BATCH_COALESCE_DELAY_MS, TimeUnit.MILLISECONDS);
        }
    }

    private static void flushPendingBatches() {
        while (!isRateLimitedNow()) {
            List<String> batch = new ArrayList<>(MAX_BATCH_SIZE);
            long now = System.currentTimeMillis();
            while (batch.size() < MAX_BATCH_SIZE) {
                String name = PENDING_BATCH_QUEUE.poll();
                if (name == null) {
                    break;
                }
                String key = name.toLowerCase(Locale.ROOT);
                PENDING_BATCH_KEYS.remove(key);
                CacheEntry<JsonObject> cached = PLAYER_DATA_CACHE.get(key);
                if (cached != null && cached.isValid(now)) {
                    continue;
                }
                Long notFoundUntil = NOT_FOUND_UNTIL.get(key);
                if (notFoundUntil != null && now < notFoundUntil) {
                    continue;
                }
                if (IN_FLIGHT.add(key)) {
                    batch.add(name);
                }
            }
            if (batch.isEmpty()) {
                return;
            }
            runBatch(batch);
        }
    }

    public static void requestBatchAsync(List<String> rawNames) {
        enqueueBatchNames(rawNames);
    }

    private static void runBatch(List<String> names) {
        try {
            if (isRateLimitedNow()) {
                return;
            }
            String endpoint = CosmeticSyncManager.getSyncEndpointUrl();
            if (endpoint == null) {
                return;
            }
            String bearer = CosmeticSyncManager.ensureSessionTokenBlocking(false);
            if (bearer == null) {
                return;
            }
            String joined = String.join(",", names);
            String encoded = URLEncoder.encode(joined, StandardCharsets.UTF_8);
            URI uri = URI.create(endpoint + "/v1/hypixel/kuudra/batch?names=" + encoded);
            HttpResponse<String> resp = sendGet(uri, bearer);

            if (resp.statusCode() == 401) {
                String refreshed = CosmeticSyncManager.ensureSessionTokenBlocking(true);
                if (refreshed != null) {
                    resp = sendGet(uri, refreshed);
                }
            }

            if (resp.statusCode() == 429) {
                long retrySec = parseRetryAfter(resp.headers().firstValue("Retry-After").orElse("10"));
                backoffUntilMs = System.currentTimeMillis() + retrySec * 1000L;
                return;
            }
            if (resp.statusCode() != 200) {
                return;
            }

            JsonElement rootEl = JsonParser.parseString(resp.body());
            if (!rootEl.isJsonObject()) {
                return;
            }
            JsonObject root = rootEl.getAsJsonObject();
            if (root.has("rateLimited") && root.get("rateLimited").getAsBoolean()) {
                long retrySec = root.has("retryAfter") ? parseRetryAfter(root.get("retryAfter").getAsString()) : 10L;
                backoffUntilMs = System.currentTimeMillis() + retrySec * 1000L;
            }
            if (!root.has("results") || !root.get("results").isJsonObject()) {
                return;
            }
            long now = System.currentTimeMillis();
            long expireAt = now + PROFILE_CACHE_TTL_MS;
            boolean batchRateLimited = root.has("rateLimited") && root.get("rateLimited").getAsBoolean();
            JsonObject results = root.getAsJsonObject("results");
            boolean updatedAny = false;
            for (int i = 0; i < names.size(); i++) {
                String reqKey = names.get(i).toLowerCase(Locale.ROOT);
                JsonElement el = results.get(reqKey);
                if (el != null && el.isJsonObject()) {
                    PLAYER_DATA_CACHE.put(reqKey, new CacheEntry<>(el.getAsJsonObject(), expireAt));
                    NOT_FOUND_UNTIL.remove(reqKey);
                    updatedAny = true;
                } else if (!batchRateLimited) {
                    NOT_FOUND_UNTIL.put(reqKey, now + NOT_FOUND_TTL_MS);
                }
            }
            if (updatedAny) {
                CACHE_VERSION.incrementAndGet();
                markCacheDirty();
            }
        } catch (Exception e) {
            WishClient.LOGGER.debug("Kuudra PF batch lookup failed: {}", e.getMessage());
        } finally {
            for (int i = 0; i < names.size(); i++) {
                IN_FLIGHT.remove(names.get(i).toLowerCase(Locale.ROOT));
            }
        }
    }

    public static void onChatMessage(String rawText) {
        if (!ModConfig.INSTANCE.enableKuudraPfChecker || rawText == null || rawText.isEmpty()) {
            return;
        }
        String clean = SkyblockDetector.stripColorCodes(rawText).trim();
        if (clean.isEmpty() || clean.contains("[Wish]")) {
            return;
        }
        String joiningPlayer = KuudraPartyAnalyzer.parseJoinPlayerName(clean);
        if (joiningPlayer.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.player != null && joiningPlayer.equalsIgnoreCase(mc.player.getName().getString())) {
            return;
        }
        checkPlayerAsync(joiningPlayer, true);
    }

    public static void checkPlayerAsync(String rawPlayerName) {
        checkPlayerAsync(rawPlayerName, false);
    }

    public static void checkPlayerAsync(String rawPlayerName, boolean autoKickAllowed) {
        if (rawPlayerName == null) {
            return;
        }
        String playerName = rawPlayerName.trim();
        if (!KuudraPartyAnalyzer.isValidPlayerName(playerName)) {
            WishClient.sendLocalChatMessage("\u00A7cInvalid player name.");
            return;
        }
        EXECUTOR.submit(() -> runCheck(playerName, autoKickAllowed));
    }

    private static void runCheck(String playerName, boolean autoKickAllowed) {
        try {
            ModConfig cfg = ModConfig.INSTANCE;
            KuudraKeyTracker.KuudraTier tier = KuudraKeyTracker.KuudraTier.fromKey(cfg.kuudraPfTier);
            JsonObject data = fetchOrCacheWorkerData(playerName);
            if (data == null) {
                return;
            }
            KuudraPartyAnalyzer.KuudraPartyProfile profile = KuudraPartyAnalyzer.parseWorkerKuudraDataObject(playerName, data, tier);
            if (profile == null) {
                WishClient.sendLocalChatMessage("\u00A7dKuudra PF \u00A78\u00BB \u00A7cMalformed response for \u00A7f" + playerName);
                return;
            }
            boolean whitelisted = isWhitelisted(playerName);
            KuudraPartyAnalyzer.CheckResult result = KuudraPartyAnalyzer.evaluate(
                    profile, tier, cfg.kuudraPfMinCompletions, cfg.kuudraPfFlagApiOff, cfg.kuudraPfRendMode, whitelisted
            );
            String failKey = result.profile().playerName().toLowerCase(Locale.ROOT);
            if (result.failReasons().isEmpty()) {
                LAST_FAIL_REASONS.remove(failKey);
            } else {
                LAST_FAIL_REASONS.put(
                        failKey,
                        new CacheEntry<>(List.copyOf(result.failReasons()), System.currentTimeMillis() + FAIL_REASON_TTL_MS)
                );
            }
            Minecraft mc = Minecraft.getInstance();
            String selfName = (mc != null && mc.player != null) ? mc.player.getName().getString() : "";
            boolean isLeader = PartyRosterTracker.isSelfPartyLeader(selfName);
            boolean willAutoKick = autoKickAllowed && isLeader && cfg.kuudraPfAutoKick && !result.whitelisted() && !result.failReasons().isEmpty();
            sendResultChat(result, tier, cfg.kuudraPfMinCompletions, cfg.kuudraPfRendMode, willAutoKick);
            if (willAutoKick) {
                executeAutoKick(result.profile().playerName(), result.failReasons(), cfg.kuudraPfSendKickReason);
            }
        } catch (Exception e) {
            WishClient.LOGGER.warn("Kuudra PF check failed for {}: {}", playerName, e.getMessage());
            WishClient.sendLocalChatMessage("\u00A7dKuudra PF \u00A78\u00BB \u00A7cFailed to check \u00A7f" + playerName);
        }
    }

    public static void manualKickWithReason(String rawName) {
        if (rawName == null) {
            return;
        }
        String safeName = ChatUtils.sanitizeForServerChat(rawName.trim());
        if (!KuudraPartyAnalyzer.isValidPlayerName(safeName)) {
            WishClient.sendLocalChatMessage("\u00A7cInvalid player name.");
            return;
        }
        CacheEntry<List<String>> cached = LAST_FAIL_REASONS.get(safeName.toLowerCase(Locale.ROOT));
        List<String> reasons = (cached != null && cached.isValid(System.currentTimeMillis()))
                ? cached.value()
                : List.of();
        executeAutoKick(safeName, reasons, ModConfig.INSTANCE.kuudraPfSendKickReason);
    }

    private static void executeAutoKick(String rawName, List<String> failReasons, boolean sendKickReason) {
        String safeName = ChatUtils.sanitizeForServerChat(rawName);
        if (!KuudraPartyAnalyzer.isValidPlayerName(safeName)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) {
            return;
        }
        String rawPartyMsg = "";
        if (sendKickReason) {
            rawPartyMsg = (failReasons != null && !failReasons.isEmpty())
                    ? KuudraPartyAnalyzer.formatInformPartyMessage(safeName, failReasons)
                    : "Kicked " + safeName;
        }
        String safeReason = rawPartyMsg.isEmpty() ? "" : ChatUtils.sanitizeForServerChat(rawPartyMsg);
        if (!safeReason.isEmpty()) {
            mc.execute(() -> {
                if (mc.player != null && mc.player.connection != null) {
                    mc.player.connection.sendCommand("pc " + safeReason);
                }
            });
            CompletableFuture.delayedExecutor(350, TimeUnit.MILLISECONDS, mc).execute(() -> {
                if (mc.player != null && mc.player.connection != null) {
                    mc.player.connection.sendCommand("party kick " + safeName);
                }
            });
        } else {
            mc.execute(() -> {
                if (mc.player != null && mc.player.connection != null) {
                    mc.player.connection.sendCommand("party kick " + safeName);
                }
            });
        }
    }

    private static JsonObject fetchOrCacheWorkerData(String playerName) {
        String key = playerName.toLowerCase(Locale.ROOT);
        long now = System.currentTimeMillis();
        CacheEntry<JsonObject> cached = PLAYER_DATA_CACHE.get(key);
        if (cached != null && cached.isValid(now)) {
            return cached.value();
        }
        if (isRateLimitedNow()) {
            WishClient.sendLocalChatMessage("\u00A7dKuudra PF \u00A78\u00BB \u00A7eRate limited. Please wait a few seconds.");
            return null;
        }

        String endpoint = CosmeticSyncManager.getSyncEndpointUrl();
        if (endpoint == null) {
            WishClient.sendLocalChatMessage("\u00A7dKuudra PF \u00A78\u00BB \u00A7cWish Worker URL invalid.");
            return null;
        }
        String bearer = CosmeticSyncManager.ensureSessionTokenBlocking(false);
        if (bearer == null) {
            WishClient.sendLocalChatMessage("\u00A7dKuudra PF \u00A78\u00BB \u00A7cMojang session authentication required.");
            return null;
        }

        try {
            String encodedName = URLEncoder.encode(playerName, StandardCharsets.UTF_8);
            URI uri = URI.create(endpoint + "/v1/hypixel/kuudra?name=" + encodedName);
            HttpResponse<String> resp = sendGet(uri, bearer);

            if (resp.statusCode() == 401) {
                String refreshed = CosmeticSyncManager.ensureSessionTokenBlocking(true);
                if (refreshed != null) {
                    resp = sendGet(uri, refreshed);
                }
            }

            int code = resp.statusCode();
            if (code == 429) {
                long retrySec = parseRetryAfter(resp.headers().firstValue("Retry-After").orElse("10"));
                backoffUntilMs = System.currentTimeMillis() + retrySec * 1000L;
                WishClient.sendLocalChatMessage("\u00A7dKuudra PF \u00A78\u00BB \u00A7eRate limited. Retry in " + retrySec + "s.");
                return null;
            }
            if (code == 404) {
                WishClient.sendLocalChatMessage("\u00A7dKuudra PF \u00A78\u00BB \u00A7cNo SkyBlock Kuudra data found for \u00A7f" + playerName);
                return null;
            }
            if (code != 200) {
                WishClient.sendLocalChatMessage("\u00A7dKuudra PF \u00A78\u00BB \u00A7cWorker error (HTTP " + code + ").");
                return null;
            }

            JsonElement rootEl = JsonParser.parseString(resp.body());
            if (!rootEl.isJsonObject()) {
                return null;
            }
            JsonObject root = rootEl.getAsJsonObject();
            if (!root.has("data") || !root.get("data").isJsonObject()) {
                return null;
            }
            JsonObject data = root.getAsJsonObject("data");
            PLAYER_DATA_CACHE.put(key, new CacheEntry<>(data, now + PROFILE_CACHE_TTL_MS));
            NOT_FOUND_UNTIL.remove(key);
            CACHE_VERSION.incrementAndGet();
            markCacheDirty();
            return data;
        } catch (Exception e) {
            WishClient.LOGGER.warn("Worker Kuudra request failed: {}", e.getMessage());
            WishClient.sendLocalChatMessage("\u00A7dKuudra PF \u00A78\u00BB \u00A7cWorker timeout.");
            return null;
        }
    }

    private static long parseRetryAfter(String raw) {
        try {
            return Math.max(3L, Math.min(120L, Long.parseLong(raw.trim())));
        } catch (Exception ignored) {
            return 10L;
        }
    }

    private static HttpResponse<String> sendGet(URI uri, String bearer) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(uri)
                .timeout(HTTP_TIMEOUT)
                .header("Authorization", "Bearer " + bearer)
                .header("Accept", "application/json")
                .GET()
                .build();
        return HTTP_CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private static void sendResultChat(
            KuudraPartyAnalyzer.CheckResult result,
            KuudraKeyTracker.KuudraTier tier,
            int minCompletions,
            boolean rendMode,
            boolean willAutoKick
    ) {
        var p = result.profile();
        String safeName = ChatUtils.sanitizeForServerChat(p.playerName());
        boolean compsOk = minCompletions <= 0 || p.tierCompletions() >= minCompletions;
        String compsColor = compsOk ? "\u00A7a" : "\u00A7c";
        String formattedComps = String.format(Locale.US, "%,d", p.tierCompletions());
        String minSuffix = minCompletions > 0
                ? "\u00A78/\u00A77" + String.format(Locale.US, "%,d", minCompletions)
                : "";
        String formattedMp = String.format(Locale.US, "%,d", p.magicalPower());
        String apiBadge = p.inventoryApiOn() ? "\u00A7aON" : "\u00A7cOFF";
        String gearSummary = KuudraPartyAnalyzer.formatGearSummary(p, rendMode);

        Component divider = Component.literal("\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500")
                .withStyle(Style.EMPTY.withColor(COLOR_PINK));
        Component bullet = Component.literal(" \u25B8 ").withStyle(Style.EMPTY.withColor(COLOR_PINK));

        MutableComponent kickBtn = Component.literal("[Kick]")
                .withStyle(Style.EMPTY
                        .withColor(COLOR_RED)
                        .withBold(true)
                        .withClickEvent(new ClickEvent.RunCommand("/wish partyFind kick " + safeName))
                        .withHoverEvent(new HoverEvent.ShowText(
                                Component.literal("Click to kick " + safeName + " (announces in /pc)")
                                        .withStyle(Style.EMPTY.withColor(COLOR_GRAY)))));

        MutableComponent msg = Component.empty()
                .append(divider)
                .append(Component.literal("\n"))
                .append(Component.literal("[Wish] ").withStyle(Style.EMPTY.withColor(COLOR_PINK).withBold(true)))
                .append(Component.literal("\u00A7fKuudra PF \u00A78\u00BB "))
                .append(Component.literal(safeName).withStyle(Style.EMPTY.withColor(COLOR_AQUA).withBold(true)))
                .append(Component.literal("\n")).append(bullet)
                .append(Component.literal("\u00A77" + tier.shortLabel() + ": " + compsColor + formattedComps + minSuffix
                        + "  \u00A78\u2022  \u00A77MP: \u00A7e" + formattedMp
                        + "  \u00A78\u2022  \u00A77API: " + apiBadge))
                .append(Component.literal("\n")).append(bullet)
                .append(Component.literal("\u00A77" + (rendMode ? "" : "Gear: ") + gearSummary))
                .append(Component.literal("\n")).append(bullet);

        if (result.whitelisted()) {
            msg.append(Component.literal("\u00A7a\u2714 \u00A7lKEEP \u00A78(\u00A77Whitelisted\u00A78)   "));
        } else if (result.failReasons().isEmpty()) {
            msg.append(Component.literal("\u00A7a\u2714 \u00A7lKEEP \u00A78(\u00A77OK\u00A78)   "));
        } else if (willAutoKick) {
            msg.append(Component.literal("\u00A7c\u2716 \u00A7lKICKING   "));
        } else {
            msg.append(Component.literal("\u00A7c\u2716 \u00A7lWOULD KICK   "));
        }
        msg.append(kickBtn);

        if (!result.failReasons().isEmpty()) {
            msg.append(Component.literal("\n   \u00A77Missing: \u00A7f" + String.join(", ", result.failReasons())));
        }

        msg.append(Component.literal("\n")).append(divider);
        WishClient.sendLocalChatMessage(msg);
    }

    public static void onDisconnect() {
        LAST_FAIL_REASONS.clear();
        IN_FLIGHT.clear();
        PENDING_BATCH_QUEUE.clear();
        PENDING_BATCH_KEYS.clear();
        backoffUntilMs = 0L;
        if (cacheDirty) {
            EXECUTOR.submit(KuudraPartyChecker::saveDiskCache);
        }
    }

    public static void clearCache() {
        PLAYER_DATA_CACHE.clear();
        NOT_FOUND_UNTIL.clear();
        LAST_FAIL_REASONS.clear();
        IN_FLIGHT.clear();
        PENDING_BATCH_QUEUE.clear();
        PENDING_BATCH_KEYS.clear();
        CACHE_VERSION.incrementAndGet();
        backoffUntilMs = 0L;
    }

    public static boolean isWhitelisted(String playerName) {
        if (playerName == null || playerName.isEmpty() || ModConfig.INSTANCE.kuudraPfWhitelist == null) {
            return false;
        }
        String target = playerName.trim();
        for (String entry : ModConfig.INSTANCE.kuudraPfWhitelist) {
            if (entry != null && entry.equalsIgnoreCase(target)) {
                return true;
            }
        }
        return false;
    }

    public static boolean addWhitelist(String playerName) {
        if (!KuudraPartyAnalyzer.isValidPlayerName(playerName)) {
            return false;
        }
        String clean = playerName.trim();
        if (isWhitelisted(clean)) {
            return false;
        }
        ModConfig.INSTANCE.kuudraPfWhitelist.add(clean);
        ModConfig.INSTANCE.save();
        return true;
    }

    public static boolean removeWhitelist(String playerName) {
        if (playerName == null || ModConfig.INSTANCE.kuudraPfWhitelist == null) {
            return false;
        }
        String clean = playerName.trim();
        boolean removed = ModConfig.INSTANCE.kuudraPfWhitelist.removeIf(s -> s != null && s.equalsIgnoreCase(clean));
        if (removed) {
            ModConfig.INSTANCE.save();
        }
        return removed;
    }

    public static List<String> getWhitelist() {
        if (ModConfig.INSTANCE.kuudraPfWhitelist == null) {
            return List.of();
        }
        return Collections.unmodifiableList(ModConfig.INSTANCE.kuudraPfWhitelist);
    }
}
