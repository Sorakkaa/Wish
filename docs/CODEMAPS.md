# Wish Mod — Architecture & Codemap

> Cartographie générée depuis le code source du dépôt.
> - **Mod** : `wish` v1.1.7 (`com.wish`)
> - **Stack** : Minecraft `26.3` · Fabric Loader `0.20.1` · Fabric API `0.169.0+26.3` · Fabric Loom `1.17-SNAPSHOT` · Java `25`
> - **Point d'entrée client** : `com.wish.client.WishClient` (`environment: client`, `splitEnvironmentSourceSets()`)

---

## 1. Packages Java (`src/client/java/com/wish/client/`)

| Package | Rôle | Classes principales |
| --- | --- | --- |
| `com.wish.client` | Point d'entrée Fabric client, lifecycle, hooks tick/render/disconnect | `WishClient` |
| `config` | Persistance JSON de la configuration client | `ModConfig` |
| `command` | Commandes client `/wish` | `WishCommands` |
| `color` | Coloration de pseudos/composants, cache, profils custom | `ColorUtils`, `NameColorManager`, `CustomPlayerManager`, `ComponentColorizeCache`, `ComponentTargetIndex`, `ComponentTextMatcher` |
| `features` | Fonctionnalités SkyBlock & QoL (HUD, Automaton, Slayer, Mining, Dungeons, calculateurs) | `SkyblockDetector`, `HudStateContainer`, `AutomatonManager`, `AutomatonHudOverlay`, `PrecursorCityLocator`, `DungeonLagTracker`, `SlayerCarryManager`, `SlayerOwnBossTracker`, `MiningAbilityManager`, `MiningAbilityTracker`, `MineshaftPortalManager`, `GhostBlockManager`, `CustomModelManager`, `ItemNameFormatter`, `FunChatCommands`, `JerryModeManager`, `SorakaModeManager`, `CalcataManager`, `CalcataCalculator`, `Calca50Calculator`, `CalmCalculator` |
| `features.cosmetic` | Cosmétiques 3D (ailes, halos, emblèmes) et sync pair/serveur | `PlayerCosmeticsManager`, `PlayerCosmeticsLayer`, `CosmeticSyncManager`, `CosmeticLocalPeerSync`, `CosmeticWingRenderer`, `CosmeticHaloRenderer`, `CosmeticHaloParticleRenderer`, `CosmeticGeometryHelper`, `CosmeticAtlasMath`, `CosmeticWingAtlasMath`, `CosmeticSpiderEmblemMath` |
| `features.visual` | Effets visuels, météo/ciel/heure custom, paroles synchronisées, remplacement de mots | `CustomSkyManager`, `TimeManager`, `WeatherManager`, `WeatherSimulationEngine`, `WeatherSimulationMath`, `WeatherMeshRenderer`, `WeatherWorldCache`, `UpwardLightningTrailRenderer`, `CatPawTrailManager`, `CatPawTrailMath`, `LyricsManager`, `LyricsRenderer`, `LyricsVisualMath`, `WordReplacerManager`, `WordReplacerTextEngine`, `RealPlayerFilter` |
| `gui` | Écrans de config, éditeur HUD, sélecteur modèles/couleurs, helpers rendu | `WishConfigScreen`, `WishModelScreen`, `WishModelCatalog`, `WishModelNameTab`, `EditLagHudScreen`, `ColorWheelPicker`, `CosmeticSectionController`, `MiningAbilitySectionController`, `WordReplacerSectionController`, `GuiAnchor`, `RenderUtils` |
| `music` | Détection lecteur musical local et intégration chat | `MusicManager` |
| `update` | Vérification de mises à jour GitHub Releases | `UpdateManager` |
| `util` | Utilitaires partagés, HTTP, chemins, interfaces Mixin | `ChatUtils`, `HttpClientUtils`, `WishPaths`, `ISizeableState`, `IWeatherRenderState` |

---

## 2. Mixins (`src/main/resources/wish.mixins.json`)

Tous les 33 mixins présents dans `src/client/java/com/wish/client/mixin/` sont déclarés dans `"client"` (aucun orphelin).

| Mixin | Cible | Notes |
| --- | --- | --- |
| `AbstractContainerScreenMixin` | `AbstractContainerScreen`, `ChatScreen` | Écrans inventaire/chat |
| `AtmosphericFogEnvironmentMixin` | `AtmosphericFogEnvironment` | Brouillard / ciel custom |
| `AttributeTrackSamplerMixin` | `AttributeTrackSampler` | `priority = 2000` |
| `AvatarRenderStateMixin` | `AvatarRenderState` | État rendu avatar / cosmétiques |
| `ChatComponentMixin` | `ChatComponent` | `priority = 2000` — chat / coloration / word replacer |
| `ClientClockManagerMixin` | `ClientClockManager.ClientClockInstance` | Temps custom (`TimeManager`) |
| `ClientLevelAccessor` | `ClientLevel` | Accessor |
| `ClientLevelWeatherMixin` | `ClientLevel` | Météo custom |
| `EntityMixin` | `Entity` | Hook entité |
| `EntityRenderDispatcherMixin` | `EntityRenderDispatcher` | Rendu entités |
| `EntityRendererMixin` | `EntityRenderer` | `priority = 2000` |
| `FontMixin` | `Font` | `priority = 2000` — texte / remplacement / couleur |
| `GuiGraphicsExtractorMixin` | `GuiGraphicsExtractor` | `priority = 2000` |
| `GuiMessageLineMixin` | `GuiMessage.Line` | `priority = 2000` |
| `GuiMixin` | `Hud` | HUD / overlays |
| `GuiTextRenderStateMixin` | `GuiTextRenderState` | `priority = 2000` |
| `HumanoidModelMixin` | `HumanoidModel` | Modèles / cosmétiques joueur |
| `ItemModelResolverMixin` | `ItemModelResolver` | Modèles d'items custom (`CustomModelManager`) |
| `ItemStackMixin` | `ItemStack` | Formatage noms d'items |
| `LevelWeatherMixin` | `Level` | Météo custom |
| `LivingEntityRendererAccessor` | `LivingEntityRenderer` | Accessor |
| `ModelManagerAccessor` | `ModelManager` | Accessor |
| `MultiPlayerGameModeMixin` | `MultiPlayerGameMode` | Interactions client / ghost blocks |
| `MutableComponentMixin` | `MutableComponent` | `priority = 2000` |
| `PlayerInfoMixin` | `PlayerInfo` | `priority = 2000` |
| `PlayerRendererMixin` | `AvatarRenderer` | Couche `PlayerCosmeticsLayer` |
| `PlayerTabOverlayMixin` | `PlayerTabOverlay` | `priority = 2000` — Tab list |
| `RenderSectionRegionMixin` | `RenderSectionRegion` | Ghost blocks / rendu chunks vanilla |
| `ScreenMixin` | `Screen` | Écrans |
| `SkyRendererMixin` | `SkyRenderer` | `priority = 500` — `CustomSkyManager` |
| `SodiumLevelSliceMixin` | `net.caffeinemc.mods.sodium.client.world.LevelSlice` | Optionnel (`remap = false`) — compatibilité Sodium |
| `WeatherEffectRendererMixin` | `WeatherEffectRenderer` | Rendu météo custom |
| `WeatherRenderStateMixin` | `WeatherRenderState` | État rendu météo (`IWeatherRenderState`) |

---

## 3. Commandes client (`WishCommands`)

- `/wish` · `/wish gui` — ouvre `WishConfigScreen`
- `/wish model` — ouvre `WishModelScreen`
- `/wish update check|ignore|clearignore` — gestion des mises à jour
- `/wish slayer carry|stopcarry` — suivi Slayer Carry

---

## 4. Backend Cloudflare Worker (`backend/cosmetics-worker/`)

- **Worker** : `wish-cosmetics-worker` (`worker.js`, D1 binding `COSMETICS_DB`)
- **Cron** : `0 4 * * *` (nettoyage des enregistrements expirés)
- **Tables D1 (`schema.sql`)** : `challenges`, `players`, `hypixel_catacombs_cache`
- **Routes HTTP** :
  - `GET /health` — statut du service
  - `POST /v1/cosmetics/challenge` — challenge auth (15 req/min)
  - `POST /v1/auth/session` — session signée (15 req/min)
  - `POST /v1/cosmetics/sync` — publication des cosmétiques joueur (30 req/min)
  - `POST /v1/cosmetics/query` — requête batch jusqu'à 64 UUIDs (60 req/min)
  - `GET /v1/hypixel/catacombs` — proxy/cache Catacombs Hypixel (20 req/min)

---

## 5. Tests unitaires (`src/test/java`)

Configuré avec **JUnit 5** (`./gradlew test`), **27 suites** couvrant :
- `color` : `ColorUtilsTest`, `ComponentTargetIndexTest`, `ComponentTextMatcherTest`, `CustomPlayerManagerTest`, `NameColorManagerTest`
- `features` : `Calca50CalculatorTest`, `CalcataCalculatorTest`, `CalcataManagerTest`, `CalmCalculatorTest`, `ItemNameFormatterTest`, `MineshaftPortalManagerTest`, `MiningAbilityTrackerTest`, `SkyblockAndFormattingTest`, `SlayerOwnBossTrackerTest`
- `features.cosmetic` : `CosmeticLocalPeerSyncTest`, `CosmeticPreviewRendererTest`, `CosmeticSyncManagerTest`, `PlayerCosmeticsManagerTest`
- `features.visual` : `CatPawTrailMathTest`, `LyricsParserTest`, `LyricsVisualMathTest`, `RealPlayerFilterTest`, `WeatherSimulationMathTest`, `WordReplacerManagerTest`
- `gui` / `update` / `util` : `GuiAnchorTest`, `UpdateManagerTest`, `HttpClientUtilsTest`, `WishPathsTest`
