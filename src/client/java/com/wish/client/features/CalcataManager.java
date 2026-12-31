package com.wish.client.features;

import com.google.gson.JsonObject;
import com.wish.client.WishClient;
import com.wish.client.config.ModConfig;
import com.wish.client.features.cosmetic.CosmeticSyncManager;
import com.wish.client.util.ChatUtils;
import com.wish.client.util.HttpClientUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

public final class CalcataManager {

    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);
    private static final int MAX_WORKER_RESPONSE_BYTES = 128 * 1024;
    private static final long COMMAND_COOLDOWN_MS = 1_500L;
    private static final long PROFILE_CACHE_TTL_MS = 3L * 60L * 1000L;
    private static final int MAX_PROFILE_CACHE_ENTRIES = 256;

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(REQUEST_TIMEOUT)
            .build();

    private static final ExecutorService CALCATA_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Wish-Calcata-Net");
        t.setDaemon(true);
        return t;
    });

    private static final ConcurrentHashMap<String, CachedProfile> PROFILE_CACHE = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, CompletableFuture<FetchOutcome>> IN_FLIGHT_LOOKUPS = new ConcurrentHashMap<>();

    private static volatile long lastCommandTimeMs = 0L;
    private static volatile long workerBackoffUntilMs = 0L;

    private record CachedProfile(CalcataCalculator.CatacombsProfileData data, long expiresAtMs) {
    }

    private record FetchOutcome(CalcataCalculator.CatacombsProfileData data, String errorMessage) {
        static FetchOutcome ok(CalcataCalculator.CatacombsProfileData data) {
            return new FetchOutcome(data, null);
        }

        static FetchOutcome error(String error) {
            return new FetchOutcome(null, error);
        }
    }

    private record BoundedHttpResponse(int statusCode, String body, String retryAfterHeader) {
    }

    private record CommandContext(String unspoofedText, String fallbackSender, Minecraft mc) {
    }

    private CalcataManager() {
    }

    public static void reset() {
        PROFILE_CACHE.clear();
        IN_FLIGHT_LOOKUPS.clear();
        lastCommandTimeMs = 0L;
        workerBackoffUntilMs = 0L;
    }

    public static void handleChatCommand(String rawText, String chatPrefix) {
        if (rawText == null || chatPrefix == null || !ModConfig.INSTANCE.enableCalcata) {
            return;
        }
        CommandContext ctx = prepareCommandContext(rawText);
        if (ctx == null) {
            return;
        }

        CalcataCalculator.ParsedCommandArgs args = CalcataCalculator.parseCommandArgs(ctx.unspoofedText(), ctx.fallbackSender());
        if (args.errorMessage() != null) {
            WishClient.sendLocalChatMessage("§c[Wish] " + args.errorMessage());
            return;
        }

        String resolvedPlayer = resolveExactOnlinePlayerName(args.targetPlayer(), ctx.mc());
        dispatchLookupAndReply("!calcata", resolvedPlayer, chatPrefix, data -> {
            CalcataCalculator.DungeonFloor effectiveFloor = args.requestedFloor() != null
                    ? args.requestedFloor()
                    : CalcataCalculator.resolveHighestFloor(data);
            if (effectiveFloor == null) {
                WishClient.sendLocalChatMessage("§e[Wish] §f" + data.username()
                        + " has no completed dungeon floors yet. Specify a floor (e.g. !calcata "
                        + CalcataCalculator.formatLevel(args.targetLevel()) + " f1).");
                return null;
            }
            CalcataCalculator.CalculationResult result = CalcataCalculator.calculateRunsNeeded(
                    data, args.targetLevel(), effectiveFloor
            );
            if (result == null) {
                WishClient.sendLocalChatMessage("§c[Wish] Could not compute runs for " + resolvedPlayer + ".");
                return null;
            }
            return CalcataCalculator.formatResponseMessage(result);
        });
    }

    public static void handleCalca50ChatCommand(String rawText, String chatPrefix) {
        if (rawText == null || chatPrefix == null || !ModConfig.INSTANCE.enableCalca50) {
            return;
        }
        CommandContext ctx = prepareCommandContext(rawText);
        if (ctx == null) {
            return;
        }

        Calca50Calculator.ParsedCommandArgs args = Calca50Calculator.parseCommandArgs(ctx.unspoofedText(), ctx.fallbackSender());
        if (args.errorMessage() != null) {
            WishClient.sendLocalChatMessage("§c[Wish] " + args.errorMessage());
            return;
        }

        String resolvedPlayer = resolveExactOnlinePlayerName(args.targetPlayer(), ctx.mc());
        dispatchLookupAndReply("!calca50", resolvedPlayer, chatPrefix, data -> {
            Calca50Calculator.CalculationResult result = Calca50Calculator.calculateRunsToCa50(data);
            if (result == null) {
                WishClient.sendLocalChatMessage("§c[Wish] Could not compute Class Avg 50 runs for " + resolvedPlayer + ".");
                return null;
            }
            return Calca50Calculator.formatResponseMessage(result);
        });
    }

    public static void handleCalmChatCommand(String rawText, String chatPrefix) {
        if (rawText == null || chatPrefix == null || !ModConfig.INSTANCE.enableCalm) {
            return;
        }
        CommandContext ctx = prepareCommandContext(rawText);
        if (ctx == null) {
            return;
        }

        CalmCalculator.ParsedCommandArgs args = CalmCalculator.parseCommandArgs(ctx.unspoofedText(), ctx.fallbackSender());
        if (args.errorMessage() != null) {
            WishClient.sendLocalChatMessage("§c[Wish] " + args.errorMessage());
            return;
        }

        String resolvedPlayer = resolveExactOnlinePlayerName(args.targetPlayer(), ctx.mc());
        dispatchLookupAndReply("!calm" + args.tier(), resolvedPlayer, chatPrefix, data -> {
            CalmCalculator.CalculationResult result = CalmCalculator.calculateRemainingCollection(
                    data, args.tier(), args.mode()
            );
            if (result == null) {
                WishClient.sendLocalChatMessage("§c[Wish] Could not compute boss collection for " + resolvedPlayer + ".");
                return null;
            }
            return CalmCalculator.formatResponseMessage(result);
        });
    }

    private static CommandContext prepareCommandContext(String rawText) {
        long now = System.currentTimeMillis();
        if (now - lastCommandTimeMs < COMMAND_COOLDOWN_MS) {
            return null;
        }
        lastCommandTimeMs = now;

        Minecraft mc = Minecraft.getInstance();
        String myName = (mc != null && mc.player != null) ? mc.player.getScoreboardName() : "Me";
        String strippedText = SkyblockDetector.stripColorCodes(rawText);
        String unspoofedText = ChatUtils.replaceSpoofedName(strippedText, myName);
        String senderName = ChatUtils.extractNameFromChat(unspoofedText);
        String fallbackSender = (senderName != null && !senderName.isBlank()) ? senderName : myName;
        return new CommandContext(unspoofedText, fallbackSender, mc);
    }

    private static void dispatchLookupAndReply(
            String commandTag,
            String playerName,
            String chatPrefix,
            Function<CalcataCalculator.CatacombsProfileData, String> replyBuilder
    ) {
        CompletableFuture.delayedExecutor(250, TimeUnit.MILLISECONDS, CALCATA_EXECUTOR).execute(() -> {
            try {
                FetchOutcome outcome = fetchCatacombsProfileDedup(playerName).get(18, TimeUnit.SECONDS);
                if (outcome == null || outcome.data() == null) {
                    String err = (outcome != null && outcome.errorMessage() != null)
                            ? outcome.errorMessage()
                            : "Could not fetch Catacombs stats for " + playerName + ".";
                    WishClient.sendLocalChatMessage("§c[Wish] " + err);
                    return;
                }

                String reply = replyBuilder.apply(outcome.data());
                if (reply != null && !reply.isEmpty()) {
                    WishClient.sendServerChatMessage(chatPrefix, reply);
                }
            } catch (Exception e) {
                WishClient.LOGGER.warn("[Wish] {} execution failed: {}", commandTag, e.getMessage());
                WishClient.sendLocalChatMessage("§c[Wish] Failed to fetch Catacombs data for " + playerName + ".");
            }
        });
    }

    private static CompletableFuture<FetchOutcome> fetchCatacombsProfileDedup(String playerName) {
        String cacheKey = playerName.toLowerCase(Locale.ROOT);
        long now = System.currentTimeMillis();
        CachedProfile cached = PROFILE_CACHE.get(cacheKey);
        if (cached != null && now < cached.expiresAtMs()) {
            return CompletableFuture.completedFuture(FetchOutcome.ok(cached.data()));
        }
        if (cached != null) {
            PROFILE_CACHE.remove(cacheKey, cached);
        }

        CompletableFuture<FetchOutcome> existing = IN_FLIGHT_LOOKUPS.get(cacheKey);
        if (existing != null) {
            return existing;
        }

        CompletableFuture<FetchOutcome> created = new CompletableFuture<>();
        CompletableFuture<FetchOutcome> raced = IN_FLIGHT_LOOKUPS.putIfAbsent(cacheKey, created);
        if (raced != null) {
            return raced;
        }

        try {
            FetchOutcome outcome = fetchViaWishWorker(playerName);
            if (outcome.data() != null) {
                if (PROFILE_CACHE.size() >= MAX_PROFILE_CACHE_ENTRIES) {
                    PROFILE_CACHE.clear();
                }
                long expiresAt = System.currentTimeMillis() + PROFILE_CACHE_TTL_MS;
                PROFILE_CACHE.put(cacheKey, new CachedProfile(outcome.data(), expiresAt));
                if (outcome.data().username() != null && !outcome.data().username().isBlank()) {
                    PROFILE_CACHE.put(outcome.data().username().toLowerCase(Locale.ROOT), new CachedProfile(outcome.data(), expiresAt));
                }
            }
            created.complete(outcome);
        } catch (Exception e) {
            created.complete(FetchOutcome.error("Lookup error: " + e.getMessage()));
        } finally {
            IN_FLIGHT_LOOKUPS.remove(cacheKey, created);
        }
        return created;
    }

    private static FetchOutcome fetchViaWishWorker(String playerName) {
        long now = System.currentTimeMillis();
        if (now < workerBackoffUntilMs) {
            long waitSec = Math.max(1L, (workerBackoffUntilMs - now + 999L) / 1000L);
            return FetchOutcome.error("Worker rate-limited. Retry in " + waitSec + "s.");
        }

        String endpoint = CosmeticSyncManager.getSyncEndpointUrl();
        if (endpoint == null) {
            return FetchOutcome.error("Wish Worker URL invalid.");
        }

        String bearer = CosmeticSyncManager.ensureSessionTokenBlocking(false);
        if (bearer == null) {
            return FetchOutcome.error("Mojang session authentication required to use !calcata.");
        }

        try {
            String encodedName = URLEncoder.encode(playerName, StandardCharsets.UTF_8);
            URI uri = URI.create(endpoint + "/v1/hypixel/catacombs?name=" + encodedName);
            BoundedHttpResponse resp = sendBoundedGet(
                    uri,
                    Map.of("Authorization", "Bearer " + bearer, "Accept", "application/json"),
                    MAX_WORKER_RESPONSE_BYTES
            );

            if (resp.statusCode() == 401) {
                String refreshed = CosmeticSyncManager.ensureSessionTokenBlocking(true);
                if (refreshed != null) {
                    resp = sendBoundedGet(
                            uri,
                            Map.of("Authorization", "Bearer " + refreshed, "Accept", "application/json"),
                            MAX_WORKER_RESPONSE_BYTES
                    );
                }
            }

            if (resp.statusCode() == 429) {
                long retrySec = parseRetryAfterSeconds(resp.retryAfterHeader(), 10L);
                workerBackoffUntilMs = System.currentTimeMillis() + retrySec * 1000L;
                return FetchOutcome.error("Too many !calcata requests right now. Retry in " + retrySec + "s.");
            }
            if (resp.statusCode() != 200) {
                return FetchOutcome.error(mapWorkerErrorMessage(resp.statusCode(), resp.body(), playerName));
            }

            CalcataCalculator.CatacombsProfileData parsed = CalcataCalculator.parseWorkerCatacombsResponse(resp.body());
            if (parsed == null) {
                return FetchOutcome.error("Malformed Catacombs response from worker.");
            }
            return FetchOutcome.ok(parsed);
        } catch (Exception e) {
            WishClient.LOGGER.debug("[Wish] Worker catacombs lookup failed for {}: {}", playerName, e.getMessage());
            return FetchOutcome.error("Could not reach Wish backend for " + playerName + ".");
        }
    }

    private static BoundedHttpResponse sendBoundedGet(URI uri, Map<String, String> headers, int maxBytes)
            throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
                .timeout(REQUEST_TIMEOUT)
                .header("User-Agent", "Wish-Client/" + WishClient.MOD_VERSION)
                .GET();
        if (headers != null) {
            for (Map.Entry<String, String> entry : headers.entrySet()) {
                builder.header(entry.getKey(), entry.getValue());
            }
        }
        HttpResponse<InputStream> resp = HTTP_CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofInputStream());
        String body;
        try (InputStream in = resp.body()) {
            body = HttpClientUtils.readBoundedUtf8(in, maxBytes);
        }
        String retryAfter = resp.headers().firstValue("Retry-After").orElse(null);
        return new BoundedHttpResponse(resp.statusCode(), body, retryAfter);
    }

    private static long parseRetryAfterSeconds(String header, long fallbackSec) {
        if (header == null || header.isBlank()) {
            return fallbackSec;
        }
        try {
            long val = Long.parseLong(header.trim());
            return Math.max(1L, Math.min(120L, val));
        } catch (NumberFormatException ignored) {
            return fallbackSec;
        }
    }

    static String mapWorkerErrorMessage(int statusCode, String jsonBody, String playerName) {
        String serverMsg = extractErrorMessage(jsonBody);
        if (statusCode == 503) {
            if ("Hypixel API key not configured on worker".equalsIgnoreCase(serverMsg)) {
                return "Hypixel API key is not configured on Wish Worker.";
            }
            if ("Worker Hypixel API key rejected".equalsIgnoreCase(serverMsg)) {
                return "Wish Worker Hypixel API key was rejected (expired or invalid).";
            }
            return serverMsg != null ? serverMsg : "Wish Worker is temporarily unavailable (HTTP 503).";
        }
        if (statusCode == 404) {
            if ("Not found".equalsIgnoreCase(serverMsg)) {
                return "Wish Worker !calcata route is not deployed yet.";
            }
            return serverMsg != null ? serverMsg : "No Catacombs profile found for " + playerName + ".";
        }
        return serverMsg != null ? serverMsg : "Worker returned HTTP " + statusCode + ".";
    }

    static String extractErrorMessage(String jsonBody) {
        JsonObject obj = HttpClientUtils.parseJsonObject(jsonBody);
        String raw = SkyblockDetector.stripColorCodes(HttpClientUtils.getStringOrEmpty(obj, "error"));
        if (raw.isEmpty()) {
            return null;
        }
        StringBuilder clean = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c >= 0x20 && c != 0x7F && c != '§') {
                clean.append(c);
            }
        }
        String err = clean.toString().trim();
        return err.isEmpty() ? null : err;
    }

    private static String resolveExactOnlinePlayerName(String arg, Minecraft mc) {
        if (arg == null || arg.isEmpty() || mc == null || mc.player == null) {
            return arg;
        }
        if (mc.player.getScoreboardName().equalsIgnoreCase(arg)) {
            return mc.player.getScoreboardName();
        }
        if (mc.player.connection != null) {
            for (PlayerInfo info : mc.player.connection.getOnlinePlayers()) {
                if (info != null && info.getProfile() != null && info.getProfile().name() != null) {
                    String pName = info.getProfile().name();
                    if (pName.equalsIgnoreCase(arg)) {
                        return pName;
                    }
                }
            }
        }
        return arg;
    }
}
