package com.wish.client.features.cosmetic.remote;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.wish.client.color.CustomPlayerManager;
import com.wish.client.config.ModConfig;
import com.wish.client.features.cosmetic.CosmeticSyncManager;
import com.wish.client.features.cosmetic.PlayerCosmeticsManager;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RemoteCosmeticSystemTest {

    @Test
    void parsesValidRemoteCatalogAndResolvesRelativeUrls() {
        String catalogJson = """
                {
                  "version": 1,
                  "cosmetics": [
                    {
                      "id": "star_crown",
                      "name": "Starlight Crown",
                      "slot": "hat",
                      "anchor": "head",
                      "color": "#FFD147",
                      "modelUrl": "models/star_crown.geo.json",
                      "textureUrl": "textures/star_crown.png",
                      "glowTextureUrl": "textures/star_crown_glow.png",
                      "scale": 1.15,
                      "offset": [0.0, -0.5, 0.0],
                      "animation": { "type": "float", "speed": 1.2, "amplitude": 0.06 }
                    },
                    {
                      "id": "INVALID ID WITH SPACES",
                      "name": "Bad",
                      "slot": "hat",
                      "modelUrl": "models/bad.geo.json",
                      "textureUrl": "textures/bad.png"
                    },
                    {
                      "id": "evil_ssrf",
                      "name": "Evil",
                      "slot": "back",
                      "modelUrl": "http://evil.example.com/a.geo.json",
                      "textureUrl": "https://cdn.example.com/a.png"
                    }
                  ]
                }
                """;

        List<RemoteCosmeticDefinition> defs = RemoteCosmeticDefinition.parseCatalog(
                catalogJson,
                "https://cosmetics.wish.pages.dev/catalog.json",
                false
        );

        assertEquals(1, defs.size());
        RemoteCosmeticDefinition def = defs.get(0);
        assertEquals("star_crown", def.id());
        assertEquals("Starlight Crown", def.name());
        assertEquals(RemoteCosmeticDefinition.Slot.HAT, def.slot());
        assertEquals(RemoteCosmeticDefinition.Anchor.HEAD, def.anchor());
        assertEquals(0xFFD147, def.accentRgb());
        assertEquals("https://cosmetics.wish.pages.dev/models/star_crown.geo.json", def.modelUrl());
        assertEquals("https://cosmetics.wish.pages.dev/textures/star_crown.png", def.textureUrl());
        assertEquals("https://cosmetics.wish.pages.dev/textures/star_crown_glow.png", def.glowTextureUrl());
        assertEquals(1.15f, def.scale(), 1e-4f);
        assertEquals(-0.5f, def.offsetY(), 1e-4f);
        assertEquals(RemoteCosmeticDefinition.AnimationType.FLOAT, def.animation().type());
        assertEquals(1.2f, def.animation().speed(), 1e-4f);
        assertEquals(0.06f, def.animation().amplitude(), 1e-4f);
    }

    @Test
    void localCatalogRejectsPathTraversal() {
        assertNull(RemoteCosmeticDefinition.resolveAssetUrl("../secret.png", null, true));
        assertNull(RemoteCosmeticDefinition.resolveAssetUrl("/etc/passwd", null, true));
        assertEquals("models/crown.geo.json", RemoteCosmeticDefinition.resolveAssetUrl("models/crown.geo.json", null, true));
    }

    @Test
    void parsesModernBedrockGeoModelWithBoxUvAndBoneHierarchy() {
        String geoJson = """
                {
                  "format_version": "1.12.0",
                  "minecraft:geometry": [
                    {
                      "description": {
                        "identifier": "geometry.wish_wings",
                        "texture_width": 64,
                        "texture_height": 64
                      },
                      "bones": [
                        {
                          "name": "left_wing",
                          "parent": "root",
                          "pivot": [2, 10, 2],
                          "rotation": [0, 15, 0],
                          "cubes": [
                            { "origin": [2, 4, 2], "size": [10, 12, 1], "uv": [0, 0] }
                          ]
                        },
                        {
                          "name": "root",
                          "pivot": [0, 10, 2],
                          "cubes": [
                            { "origin": [-1, 8, 2], "size": [2, 4, 1], "uv": [0, 16] }
                          ]
                        },
                        {
                          "name": "right_wing",
                          "parent": "root",
                          "pivot": [-2, 10, 2],
                          "rotation": [0, -15, 0],
                          "cubes": [
                            { "origin": [-12, 4, 2], "size": [10, 12, 1], "uv": [0, 0], "mirror": true }
                          ]
                        }
                      ]
                    }
                  ]
                }
                """;

        BedrockGeoModel model = BedrockGeoModel.parse(geoJson);
        assertEquals(64, model.textureWidth());
        assertEquals(64, model.textureHeight());
        assertEquals(3, model.bones().length);

        assertEquals(18, model.totalQuads());

        assertEquals("root", model.bones()[0].name());
        assertEquals(-1, model.bones()[0].parentIndex());
        assertEquals(0, model.bones()[1].parentIndex());
        assertEquals(0, model.bones()[2].parentIndex());
        assertEquals(BedrockGeoModel.WingSide.LEFT, model.bones()[1].wingSide());
        assertEquals(BedrockGeoModel.WingSide.RIGHT, model.bones()[2].wingSide());
    }

    @Test
    void parsesPerFaceUvBedrockGeoModel() {
        String geoJson = """
                {
                  "format_version": "1.16.0",
                  "minecraft:geometry": [
                    {
                      "description": { "texture_width": 32, "texture_height": 32 },
                      "bones": [
                        {
                          "name": "crown",
                          "pivot": [0, 0, 0],
                          "cubes": [
                            {
                              "origin": [-4, 8, -4],
                              "size": [8, 3, 8],
                              "uv": {
                                "north": { "uv": [0, 0], "uv_size": [8, 3] },
                                "south": { "uv": [0, 3], "uv_size": [8, 3] }
                              }
                            }
                          ]
                        }
                      ]
                    }
                  ]
                }
                """;

        BedrockGeoModel model = BedrockGeoModel.parse(geoJson);

        assertEquals(2, model.totalQuads());
    }

    @Test
    void rejectsMalformedOrEmptyGeoModel() {
        assertThrows(IllegalArgumentException.class, () -> BedrockGeoModel.parse(""));
        assertThrows(IllegalArgumentException.class, () -> BedrockGeoModel.parse("{}"));
        assertThrows(IllegalArgumentException.class, () -> BedrockGeoModel.parse("{\"minecraft:geometry\":[{\"bones\":[]}]}"));
    }

    @Test
    void syncRecordAndLoadoutPropagateRemoteCosmeticIds() {
        ModConfig cfg = new ModConfig();
        cfg.selectedWing = 5;
        cfg.selectedRemoteBack = "angel_wings_v2";
        cfg.selectedHalo = 3;
        cfg.selectedRemoteHat = "star_crown";
        cfg.selectedParticle = 2;

        UUID uuid = UUID.randomUUID();
        CustomPlayerManager.SyncedCosmeticRecord rec = CosmeticSyncManager.buildLocalSyncRecord(uuid, "Sorakkaa", cfg);
        assertEquals(0, rec.wingId());
        assertEquals(0, rec.haloId());
        assertEquals(2, rec.particleId());
        assertEquals("angel_wings_v2", rec.remoteBackId());
        assertEquals("star_crown", rec.remoteHatId());

        String uploadJson = CosmeticSyncManager.buildSyncUploadJson(
                uuid.toString().replace("-", ""),
                "server123",
                rec
        );
        JsonObject parsed = JsonParser.parseString(uploadJson).getAsJsonObject();
        assertEquals("angel_wings_v2", parsed.get("remoteBack").getAsString());
        assertEquals("star_crown", parsed.get("remoteHat").getAsString());

        PlayerCosmeticsManager.CosmeticLoadout localLoadout = PlayerCosmeticsManager.resolveLoadout(true, null, cfg);
        assertEquals("angel_wings_v2", localLoadout.remoteBackId());
        assertEquals("star_crown", localLoadout.remoteHatId());
        assertEquals(0, localLoadout.wingId());
        assertEquals(0, localLoadout.haloId());
        assertFalse(localLoadout.isEmpty());
    }
}
