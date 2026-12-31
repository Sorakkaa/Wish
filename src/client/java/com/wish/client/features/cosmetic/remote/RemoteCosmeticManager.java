package com.wish.client.features.cosmetic.remote;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.wish.client.WishClient;
import com.wish.client.config.ModConfig;
import com.wish.client.util.WishPaths;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public final class RemoteCosmeticManager {
    public static final String DEFAULT_CATALOG_URL = "https://raw.githubusercontent.com/Sorakkaa/Wish/main/cosmetics/catalog.json";
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);
    private static final int MAX_CATALOG_BYTES = 512 * 1024;
    private static final int MAX_MODEL_BYTES = 512 * 1024;
    private static final int MAX_TEXTURE_BYTES = 1024 * 1024;
    private static final int MAX_TEXTURE_DIM = 1024;
    private static final String USER_AGENT = "Wish-RemoteCosmetics/1.0";

    private static final ExecutorService IO_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Wish-RemoteCosmetics-IO");
        t.setDaemon(true);
        return t;
    });

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(REQUEST_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private static final AtomicBoolean catalogLoading = new AtomicBoolean(false);
    private static final AtomicInteger textureVersionCounter = new AtomicInteger(1);

    private static volatile Map<String, RemoteCosmeticDefinition> catalogById = Map.of();
    private static volatile List<RemoteCosmeticDefinition> backCosmetics = List.of();
    private static volatile List<RemoteCosmeticDefinition> hatCosmetics = List.of();
    private static volatile String statusText = "Catalog idle";

    private static final ConcurrentHashMap<String, LoadedRemoteCosmetic> loadedAssets = new ConcurrentHashMap<>();
    private static final Set<String> loadingIds = ConcurrentHashMap.newKeySet();
    private static final Set<String> failedIds = ConcurrentHashMap.newKeySet();

    public record LoadedRemoteCosmetic(
            RemoteCosmeticDefinition definition,
            BedrockGeoModel model,
            RenderType solidRenderType,
            RenderType glowRenderType
    ) {}

    private RemoteCosmeticManager() {}

    public static void init() {
        reloadCatalogAsync();
    }

    public static Path getCacheDir() {
        return WishPaths.getConfigDir().resolve("cosmetics_cache").normalize();
    }

    public static Path getLocalCosmeticsDir() {
        return WishPaths.getConfigDir().resolve("local_cosmetics").normalize();
    }

    public static String getStatusText() {
        return statusText;
    }

    public static List<RemoteCosmeticDefinition> getBackCosmetics() {
        return backCosmetics;
    }

    public static List<RemoteCosmeticDefinition> getHatCosmetics() {
        return hatCosmetics;
    }

    public static RemoteCosmeticDefinition getDefinition(String id) {
        if (id == null || id.isEmpty()) return null;
        return catalogById.get(id);
    }

    public static LoadedRemoteCosmetic getOrRequestLoaded(String id) {
        if (id == null || id.isEmpty()) return null;
        LoadedRemoteCosmetic loaded = loadedAssets.get(id);
        if (loaded != null) {
            return loaded;
        }
        RemoteCosmeticDefinition def = catalogById.get(id);
        if (def == null || failedIds.contains(id)) {
            return null;
        }
        if (loadingIds.add(id)) {
            IO_EXECUTOR.submit(() -> loadAssetBackground(def));
        }
        return null;
    }

    public static void reloadCatalogAsync() {
        if (!catalogLoading.compareAndSet(false, true)) {
            return;
        }
        statusText = "Loading catalog...";
        IO_EXECUTOR.submit(() -> {
            try {
                reloadCatalogBlocking();
            } catch (Exception e) {
                WishClient.LOGGER.warn("[Wish] Remote cosmetic catalog reload failed: {}", e.getMessage());
                statusText = "Catalog load failed";
            } finally {
                catalogLoading.set(false);
            }
        });
    }

    private static void reloadCatalogBlocking() {
        Map<String, RemoteCosmeticDefinition> merged = new LinkedHashMap<>();
        int localCount = 0;
        int remoteCount = 0;
        boolean usedOfflineCache = false;

        Path localCatalogPath = getLocalCosmeticsDir().resolve("catalog.json");
        if (Files.isRegularFile(localCatalogPath)) {
            try {
                byte[] bytes = readFileBounded(localCatalogPath, MAX_CATALOG_BYTES);
                List<RemoteCosmeticDefinition> localDefs = RemoteCosmeticDefinition.parseCatalog(
                        new String(bytes, StandardCharsets.UTF_8),
                        null,
                        true
                );
                for (RemoteCosmeticDefinition def : localDefs) {
                    merged.put(def.id(), def);
                    localCount++;
                }
            } catch (Exception e) {
                WishClient.LOGGER.warn("[Wish] Failed to read local cosmetics catalog: {}", e.getMessage());
            }
        }

        String configuredUrl = RemoteCosmeticDefinition.validateCatalogUrl(ModConfig.INSTANCE.cosmeticCatalogUrl);
        String catalogUrl = configuredUrl != null ? configuredUrl : RemoteCosmeticDefinition.validateCatalogUrl(DEFAULT_CATALOG_URL);
        if (catalogUrl != null) {
            Path cachedCatalogPath = getCacheDir().resolve("catalog.json");
            String remoteJson = null;
            try {
                byte[] fetched = downloadBounded(catalogUrl, MAX_CATALOG_BYTES);
                remoteJson = new String(fetched, StandardCharsets.UTF_8);
                WishPaths.writeBytesAtomically(cachedCatalogPath, fetched);
            } catch (Exception e) {
                WishClient.LOGGER.warn("[Wish] Remote cosmetic catalog fetch failed ({}), trying cache", e.getMessage());
                if (Files.isRegularFile(cachedCatalogPath)) {
                    try {
                        remoteJson = new String(readFileBounded(cachedCatalogPath, MAX_CATALOG_BYTES), StandardCharsets.UTF_8);
                        usedOfflineCache = true;
                    } catch (Exception ignored) {

                    }
                }
            }

            if (remoteJson != null) {
                List<RemoteCosmeticDefinition> remoteDefs = RemoteCosmeticDefinition.parseCatalog(
                        remoteJson,
                        catalogUrl,
                        false
                );
                for (RemoteCosmeticDefinition def : remoteDefs) {
                    if (merged.putIfAbsent(def.id(), def) == null) {
                        remoteCount++;
                    }
                }
            }
        }

        List<RemoteCosmeticDefinition> backs = new ArrayList<>();
        List<RemoteCosmeticDefinition> hats = new ArrayList<>();
        for (RemoteCosmeticDefinition def : merged.values()) {
            if (def.slot() == RemoteCosmeticDefinition.Slot.BACK) {
                backs.add(def);
            } else if (def.slot() == RemoteCosmeticDefinition.Slot.HAT) {
                hats.add(def);
            }
        }

        for (Map.Entry<String, LoadedRemoteCosmetic> entry : loadedAssets.entrySet()) {
            RemoteCosmeticDefinition updated = merged.get(entry.getKey());
            if (updated == null || !updated.equals(entry.getValue().definition())) {
                loadedAssets.remove(entry.getKey());
            }
        }
        failedIds.clear();

        catalogById = Collections.unmodifiableMap(merged);
        backCosmetics = Collections.unmodifiableList(backs);
        hatCosmetics = Collections.unmodifiableList(hats);

        int total = merged.size();
        if (total == 0) {
            statusText = catalogUrl == null ? "No catalog URL" : "Catalog empty";
        } else if (usedOfflineCache) {
            statusText = "Cached (" + total + ")";
        } else if (localCount > 0 && remoteCount == 0) {
            statusText = "Local (" + localCount + ")";
        } else {
            statusText = "Loaded (" + total + ")";
        }
    }

    private static void loadAssetBackground(RemoteCosmeticDefinition def) {
        NativeImage solidImage = null;
        NativeImage glowImage = null;
        try {
            byte[] modelBytes = loadAssetBytes(def.modelUrl(), def.modelSha256(), def.localSource(), "models", ".geo.json", MAX_MODEL_BYTES);
            BedrockGeoModel model = BedrockGeoModel.parse(new String(modelBytes, StandardCharsets.UTF_8));

            byte[] texBytes = loadAssetBytes(def.textureUrl(), def.textureSha256(), def.localSource(), "textures", ".png", MAX_TEXTURE_BYTES);
            solidImage = decodeValidatedPng(texBytes);

            if (def.glowTextureUrl() != null) {
                byte[] glowBytes = loadAssetBytes(def.glowTextureUrl(), def.glowTextureSha256(), def.localSource(), "textures", ".png", MAX_TEXTURE_BYTES);
                glowImage = decodeValidatedPng(glowBytes);
            }

            final NativeImage finalSolid = solidImage;
            final NativeImage finalGlow = glowImage;
            solidImage = null;
            glowImage = null;

            Minecraft mc = Minecraft.getInstance();
            if (mc == null) {
                finalSolid.close();
                if (finalGlow != null) finalGlow.close();
                failedIds.add(def.id());
                return;
            }

            mc.execute(() -> registerGpuAssetOnMainThread(def, model, finalSolid, finalGlow));
        } catch (Exception e) {
            WishClient.LOGGER.warn("[Wish] Failed to load remote cosmetic '{}': {}", def.id(), e.getMessage());
            failedIds.add(def.id());
        } finally {
            if (solidImage != null) solidImage.close();
            if (glowImage != null) glowImage.close();
            loadingIds.remove(def.id());
        }
    }

    private static void registerGpuAssetOnMainThread(
            RemoteCosmeticDefinition def,
            BedrockGeoModel model,
            NativeImage solidImage,
            NativeImage glowImage
    ) {
        NativeImage solidToClose = solidImage;
        NativeImage glowToClose = glowImage;
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null) return;

            int ver = textureVersionCounter.getAndIncrement();
            Identifier solidId = Identifier.fromNamespaceAndPath("wish", "remote_cosmetic_" + def.id() + "_" + ver);
            RemoteCosmeticTexture solidTex = new RemoteCosmeticTexture("Wish Remote Cosmetic " + def.id(), solidToClose);
            solidToClose = null;
            mc.getTextureManager().register(solidId, solidTex);
            RenderType solidRt = RenderTypes.entityTranslucent(solidId);

            RenderType glowRt = null;
            if (glowToClose != null) {
                Identifier glowId = Identifier.fromNamespaceAndPath("wish", "remote_cosmetic_" + def.id() + "_glow_" + ver);
                RemoteCosmeticTexture glowTex = new RemoteCosmeticTexture("Wish Remote Cosmetic Glow " + def.id(), glowToClose);
                glowToClose = null;
                mc.getTextureManager().register(glowId, glowTex);
                glowRt = RenderTypes.entityTranslucentEmissive(glowId);
            }

            loadedAssets.put(def.id(), new LoadedRemoteCosmetic(def, model, solidRt, glowRt));
        } catch (Exception e) {
            WishClient.LOGGER.warn("[Wish] Failed to register GPU texture for '{}': {}", def.id(), e.getMessage());
            failedIds.add(def.id());
        } finally {
            if (solidToClose != null) solidToClose.close();
            if (glowToClose != null) glowToClose.close();
        }
    }

    private static NativeImage decodeValidatedPng(byte[] bytes) throws IOException {
        NativeImage img = NativeImage.read(new ByteArrayInputStream(bytes));
        if (img.getWidth() <= 0 || img.getHeight() <= 0 || img.getWidth() > MAX_TEXTURE_DIM || img.getHeight() > MAX_TEXTURE_DIM) {
            img.close();
            throw new IOException("Texture dimensions out of bounds: " + img.getWidth() + "x" + img.getHeight());
        }
        return img;
    }

    static byte[] loadAssetBytes(
            String urlOrPath,
            String expectedSha256,
            boolean localSource,
            String cacheSubDir,
            String ext,
            int maxBytes
    ) throws IOException, InterruptedException {
        if (localSource) {
            Path localPath = WishPaths.resolveContained(getLocalCosmeticsDir(), urlOrPath);
            byte[] bytes = readFileBounded(localPath, maxBytes);
            verifySha256IfPresent(bytes, expectedSha256, urlOrPath);
            return bytes;
        }

        String cacheKey = expectedSha256 != null ? expectedSha256 : sha256Hex(urlOrPath.getBytes(StandardCharsets.UTF_8));
        Path cachePath = WishPaths.resolveContained(getCacheDir().resolve(cacheSubDir), cacheKey + ext);

        if (Files.isRegularFile(cachePath)) {
            try {
                byte[] cached = readFileBounded(cachePath, maxBytes);
                if (expectedSha256 == null || expectedSha256.equals(sha256Hex(cached))) {
                    return cached;
                }
            } catch (IOException ignored) {

            }
        }

        byte[] downloaded = downloadBounded(urlOrPath, maxBytes);
        verifySha256IfPresent(downloaded, expectedSha256, urlOrPath);
        WishPaths.writeBytesAtomically(cachePath, downloaded);
        return downloaded;
    }

    static void verifySha256IfPresent(byte[] data, String expectedSha256, String label) throws IOException {
        if (expectedSha256 == null || expectedSha256.isEmpty()) return;
        String actual = sha256Hex(data);
        if (!expectedSha256.equals(actual)) {
            throw new IOException("SHA-256 mismatch for " + label + " (expected " + expectedSha256 + ", got " + actual + ")");
        }
    }

    public static String sha256Hex(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(data));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private static byte[] readFileBounded(Path path, int maxBytes) throws IOException {
        long size = Files.size(path);
        if (size <= 0 || size > maxBytes) {
            throw new IOException("File size out of bounds (" + size + " bytes): " + path.getFileName());
        }
        return Files.readAllBytes(path);
    }

    private static byte[] downloadBounded(String url, int maxBytes) throws IOException, InterruptedException {
        String validUrl = RemoteCosmeticDefinition.validateCatalogUrl(url);
        if (validUrl == null) {
            throw new IOException("Invalid asset URL: " + url);
        }
        HttpRequest req = HttpRequest.newBuilder(URI.create(validUrl))
                .timeout(REQUEST_TIMEOUT)
                .header("User-Agent", USER_AGENT)
                .GET()
                .build();
        HttpResponse<InputStream> res = HTTP_CLIENT.send(req, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream in = res.body()) {
            if (res.statusCode() != 200) {
                throw new IOException("HTTP " + res.statusCode() + " for " + validUrl);
            }
            byte[] buf = in.readNBytes(maxBytes + 1);
            if (buf.length == 0) {
                throw new IOException("Empty response body for " + validUrl);
            }
            if (buf.length > maxBytes) {
                throw new IOException("Asset exceeds maximum allowed size (" + maxBytes + " bytes): " + validUrl);
            }
            return buf;
        }
    }

    private static final class RemoteCosmeticTexture extends DynamicTexture {
        RemoteCosmeticTexture(String label, NativeImage image) {
            super(() -> label, image);
            this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        }
    }
}
