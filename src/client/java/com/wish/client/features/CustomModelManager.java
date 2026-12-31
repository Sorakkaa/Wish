package com.wish.client.features;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wish.client.config.ModConfig;
import com.wish.client.util.HttpClientUtils;
import com.wish.client.util.WishPaths;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.equipment.Equippable;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public class CustomModelManager {

    private static final Logger LOGGER = LoggerFactory.getLogger("Wish-CustomModels");
    private static final Path CONFIG_DIR = WishPaths.getConfigDir();
    private static final Path CONFIG_PATH = CONFIG_DIR.resolve("models.json");
    private static final Path OLD_CONFIG_PATH = WishPaths.getLegacyConfigFile("wish_models.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final ScheduledExecutorService SAVE_EXECUTOR =
        Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "Wish-Models-Save");
            t.setDaemon(true);
            return t;
        });
    private static final Object SCHEDULE_LOCK = new Object();
    private static final Object IO_LOCK = new Object();
    private static ScheduledFuture<?> pendingSaveTask = null;

    public static volatile boolean bypassReplacement = false;
    private static volatile boolean toolHighlightRefreshPending = false;
    private static volatile boolean hasVisualOverrides = false;
    private static volatile boolean hasNameOverrides = false;
    private static volatile boolean hasDyeOverrides = false;
    private static volatile boolean hasSkinOverrides = false;
    private static volatile boolean hasRuneOverrides = false;
    private static final Map<String, String> overrides = new ConcurrentHashMap<>();
    private static final Map<String, String> overridesLower = new ConcurrentHashMap<>();

    private static final Map<CustomData, SkyblockData> customDataSbCache = Collections.synchronizedMap(
        new LinkedHashMap<CustomData, SkyblockData>(128, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<CustomData, SkyblockData> eldest) {
                return size() > 512;
            }
        }
    );

    private static final Map<ItemStack, SkyblockData> sbDataCache = Collections.synchronizedMap(
        new LinkedHashMap<ItemStack, SkyblockData>(128, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<ItemStack, SkyblockData> eldest) {
                return size() > 512;
            }
        }
    );

    private static final Map<ItemStack, ItemStack> replacementCache = Collections.synchronizedMap(
        new LinkedHashMap<ItemStack, ItemStack>(128, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<ItemStack, ItemStack> eldest) {
                return size() > 512;
            }
        }
    );

    private static final Map<Item, ItemStack> noCustomDataReplacementCache = new ConcurrentHashMap<>();
    private static final Map<Item, Component> noCustomDataNameCache = new ConcurrentHashMap<>();
    private static final Component NO_CUSTOM_NAME_SENTINEL = Component.empty();

    private static final Map<String, Item> modelItemCache = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> glowOverrides = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> glowOverridesLower = new ConcurrentHashMap<>();
    private static final Map<String, String> nameOverrides = new ConcurrentHashMap<>();
    private static final Map<String, String> nameOverridesLower = new ConcurrentHashMap<>();
    private static final Map<String, String> dyeOverrides = new ConcurrentHashMap<>();
    private static final Map<String, String> dyeOverridesLower = new ConcurrentHashMap<>();
    private static final Map<String, String> skinOverrides = new ConcurrentHashMap<>();
    private static final Map<String, String> skinOverridesLower = new ConcurrentHashMap<>();
    private static final Map<String, String> runeOverrides = new ConcurrentHashMap<>();
    private static final Map<String, String> runeOverridesLower = new ConcurrentHashMap<>();
    private static final Map<ItemStack, ItemStack> armorDyeCache = Collections.synchronizedMap(
        new LinkedHashMap<ItemStack, ItemStack>(64, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<ItemStack, ItemStack> eldest) {
                return size() > 256;
            }
        }
    );
    private static final Map<String, Component> compiledNameCache = Collections.synchronizedMap(
        new LinkedHashMap<String, Component>(64, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Component> eldest) {
                return size() > 128;
            }
        }
    );

    public static class SkyblockData {
        public final String id;
        public final String uuid;
        public final String petType;

        public SkyblockData(String id, String uuid) {
            this(id, uuid, "");
        }

        public SkyblockData(String id, String uuid, String petType) {
            this.id = id != null ? id : "";
            this.uuid = uuid != null ? uuid : "";
            this.petType = petType != null ? petType : "";
        }

        public boolean isPet() {
            return "PET".equalsIgnoreCase(id) || !petType.isEmpty();
        }
    }

    public static String parsePetTypeFromPetInfo(String petInfoJson) {
        return SkyblockSkinCatalog.parsePetTypeFromPetInfo(petInfoJson);
    }

    public static String parsePetUuidFromPetInfo(String petInfoJson) {
        return SkyblockSkinCatalog.parsePetUuidFromPetInfo(petInfoJson);
    }

    public static class SkyblockItem {
        public final String id;
        public final String name;
        public final Item baseItem;
        public final String colorPrefix;

        public SkyblockItem(String id, String name, Item baseItem, String colorPrefix) {
            this.id = id;
            this.name = name;
            this.baseItem = baseItem;
            this.colorPrefix = colorPrefix;
        }
    }

    public static final Map<String, SkyblockItem> SKYBLOCK_MAP = new HashMap<>();

    private static void registerSb(String id, String name, Item item, String color) {
        SkyblockItem sb = new SkyblockItem(id, name, item, color);
        SKYBLOCK_MAP.put(id.toUpperCase(Locale.ROOT), sb);
    }

    static {

        registerSb("DARK_CLAYMORE", "Dark Claymore", Items.STONE_SWORD, "§6");
        registerSb("HYPERION", "Hyperion", Items.IRON_SWORD, "§6");
        registerSb("ASTRAEA", "Astraea", Items.IRON_SWORD, "§6");
        registerSb("SCYLLA", "Scylla", Items.IRON_SWORD, "§6");
        registerSb("VALKYRIE", "Valkyrie", Items.IRON_SWORD, "§6");
        registerSb("NECRON_BLADE", "Necron's Blade", Items.IRON_SWORD, "§6");
        registerSb("ASPECT_OF_THE_END", "Aspect of the End", Items.DIAMOND_SWORD, "§9");
        registerSb("ASPECT_OF_THE_VOID", "Aspect of the Void", Items.DIAMOND_SHOVEL, "§5");
        registerSb("SHADOW_FURY", "Shadow Fury", Items.DIAMOND_SWORD, "§6");
        registerSb("LIVID_DAGGER", "Livid Dagger", Items.IRON_SWORD, "§6");
        registerSb("GIANTS_SWORD", "Giant's Sword", Items.IRON_SWORD, "§6");
        registerSb("FLOWER_OF_TRUTH", "Flower of Truth", Items.POPPY, "§6");
        registerSb("YETI_SWORD", "Yeti Sword", Items.IRON_SWORD, "§6");
        registerSb("MIDAS_SWORD", "Midas' Sword", Items.GOLDEN_SWORD, "§6");
        registerSb("ROGUE_SWORD", "Rogue Sword", Items.GOLDEN_SWORD, "§a");
        registerSb("REAPER_SCYTHE", "Reaper Scythe", Items.DIAMOND_HOE, "§6");
        registerSb("WARPED_AOTE", "Warped AOTE", Items.DIAMOND_SWORD, "§5");

        registerSb("TERMINATOR", "Terminator", Items.BOW, "§6");
        registerSb("JUJU_SHORTBOW", "Juju Shortbow", Items.BOW, "§5");
        registerSb("SPIRIT_BOW", "Spirit Bow", Items.BOW, "§6");
        registerSb("RUNAANS_BOW", "Runaan's Bow", Items.BOW, "§6");
        registerSb("MOSQUITO_BOW", "Mosquito Bow", Items.BOW, "§6");
        registerSb("MAGMA_BOW", "Magma Bow", Items.BOW, "§a");
        registerSb("EXPLOSIVE_BOW", "Explosive Bow", Items.BOW, "§5");
        registerSb("BONEMERANG", "Bonemerang", Items.BONE, "§9");

        registerSb("BONZO_STAFF", "Bonzo's Staff", Items.BLAZE_ROD, "§9");
        registerSb("SPIRIT_SCEPTRE", "Spirit Sceptre", Items.ALLIUM, "§6");
        registerSb("MIDAS_STAFF", "Midas Staff", Items.GOLDEN_SHOVEL, "§6");
        registerSb("GYROKINETIC_WAND", "Gyrokinetic Wand", Items.STICK, "§5");
        registerSb("ICE_SPRAY_WAND", "Ice Spray Wand", Items.STICK, "§6");
        registerSb("BAT_WAND", "Bat Wand", Items.STICK, "§9");
        registerSb("FIRE_FREEZE_STAFF", "Fire Freeze Staff", Items.BLAZE_ROD, "§5");
        registerSb("WAND_OF_ATONEMENT", "Wand of Atonement", Items.STICK, "§6");
        registerSb("AURORA_STAFF", "Aurora Staff", Items.BLAZE_ROD, "§5");

        registerSb("DIVAN_DRILL", "Divan's Drill", Items.PRISMARINE_SHARD, "§6");
        registerSb("GEMSTONE_GAUNTLET", "Gemstone Gauntlet", Items.GOLDEN_SHOVEL, "§6");
        registerSb("DRILL_TITANIUM", "Titanium Drill", Items.PRISMARINE_SHARD, "§5");
        registerSb("TREECAPITATOR", "Treecapitator", Items.GOLDEN_AXE, "§5");
        registerSb("CHOPPER_AXE", "Chopper Axe", Items.GOLDEN_AXE, "§6");
        registerSb("PUMPKIN_DICER", "Pumpkin Dicer", Items.IRON_AXE, "§9");
        registerSb("MELON_DICER", "Melon Dicer", Items.IRON_AXE, "§9");
        registerSb("COCO_CHOPPER", "Coco Chopper", Items.IRON_AXE, "§9");
        registerSb("CACTUS_KNIFE", "Cactus Knife", Items.IRON_SWORD, "§9");
        registerSb("SUGAR_CANE_HOE", "Sugar Cane Hoe", Items.DIAMOND_HOE, "§9");
        registerSb("POTATO_HOE", "Potato Hoe", Items.DIAMOND_HOE, "§9");
        registerSb("CARROT_HOE", "Carrot Hoe", Items.DIAMOND_HOE, "§9");
        registerSb("NETHER_WART_HOE", "Nether Wart Hoe", Items.DIAMOND_HOE, "§9");
        registerSb("MUSHROOM_COW_AXE", "Mushroom Cow Axe", Items.IRON_AXE, "§9");
        registerSb("ROD_OF_THE_SEA", "Rod of the Sea", Items.FISHING_ROD, "§6");
        registerSb("SHREDDER", "Shredder", Items.FISHING_ROD, "§6");

        registerSb("SUPER_BOOM_TNT", "Superboom TNT", Items.TNT, "§9");
        registerSb("SPIRIT_LEAP", "Spirit Leap", Items.ENDER_PEARL, "§9");
        registerSb("WARDEN_HELMET", "Warden Helmet", Items.PLAYER_HEAD, "§6");
        registerSb("CONJURING", "The Conjuring", Items.BOW, "§9");

        loadJson();
    }

    private static void refreshOverrideFlags() {
        hasVisualOverrides = !overrides.isEmpty() || !glowOverrides.isEmpty() || !dyeOverrides.isEmpty() || !skinOverrides.isEmpty();
        hasNameOverrides = !nameOverrides.isEmpty();
        hasDyeOverrides = !dyeOverrides.isEmpty();
        hasSkinOverrides = !skinOverrides.isEmpty();
        hasRuneOverrides = !runeOverrides.isEmpty();
    }

    public static boolean hasActiveVisualOverrides() {
        return !bypassReplacement && hasVisualOverrides && ModConfig.INSTANCE.enableCustomItemModels;
    }

    public static boolean hasActiveNameOverrides() {
        return !bypassReplacement && hasNameOverrides && ModConfig.INSTANCE.enableCustomItemModels;
    }

    public static boolean hasActiveDyeOverrides() {
        return !bypassReplacement && hasDyeOverrides && ModConfig.INSTANCE.enableCustomItemModels;
    }

    public static boolean hasActiveSkinOverrides() {
        return !bypassReplacement && hasSkinOverrides && ModConfig.INSTANCE.enableCustomItemModels;
    }

    public static boolean hasActiveRuneOverrides() {
        return !bypassReplacement && hasRuneOverrides && ModConfig.INSTANCE.enableCustomItemModels;
    }

    public static boolean hasActiveTooltipOverrides() {
        return !bypassReplacement && (hasDyeOverrides || hasSkinOverrides || hasRuneOverrides) && ModConfig.INSTANCE.enableCustomItemModels;
    }

    public enum ItemSkinSlot {
        PET,
        HELMET,
        DEPLOYABLE,
        BACKPACK,
        NONE
    }

    public enum ItemRuneSlot {
        BOOTS,
        CHESTPLATE,
        HELMET,
        BOW,
        WEAPON,
        NONE
    }

    public static ItemSkinSlot resolveItemSkinSlot(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return ItemSkinSlot.NONE;
        }
        if (isPetItem(stack)) {
            return ItemSkinSlot.PET;
        }
        SkyblockData sbData = extractSkyblockData(stack);
        String idUpper = sbData != null ? sbData.id.toUpperCase(Locale.ROOT) : "";
        String nameUpper = getOriginalHoverName(stack).getString().toUpperCase(Locale.ROOT);
        if (idUpper.contains("POWER_ORB") || idUpper.contains("FLUX") || idUpper.contains("FLARE") || idUpper.contains("DEPLOYABLE")
                || nameUpper.contains("POWER ORB") || nameUpper.contains("FLARE") || nameUpper.contains("DEPLOYABLE")) {
            return ItemSkinSlot.DEPLOYABLE;
        }
        if (idUpper.contains("BACKPACK") || nameUpper.contains("BACKPACK")) {
            return ItemSkinSlot.BACKPACK;
        }
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        if (equippable != null && equippable.slot() == EquipmentSlot.HEAD) {
            return ItemSkinSlot.HELMET;
        }
        if (stack.is(Items.PLAYER_HEAD)) {
            return ItemSkinSlot.HELMET;
        }
        return ItemSkinSlot.NONE;
    }

    public static ItemRuneSlot resolveItemRuneSlot(ItemStack stack) {
        if (stack == null || stack.isEmpty() || isPetItem(stack)) {
            return ItemRuneSlot.NONE;
        }
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        if (equippable != null && equippable.slot().isArmor()) {
            return switch (equippable.slot()) {
                case FEET -> ItemRuneSlot.BOOTS;
                case CHEST -> ItemRuneSlot.CHESTPLATE;
                case HEAD -> ItemRuneSlot.HELMET;
                default -> ItemRuneSlot.NONE;
            };
        }
        if (stack.is(Items.PLAYER_HEAD) && resolveItemSkinSlot(stack) == ItemSkinSlot.HELMET) {
            return ItemRuneSlot.HELMET;
        }
        SkyblockData sbData = extractSkyblockData(stack);
        String idUpper = sbData != null ? sbData.id.toUpperCase(Locale.ROOT) : "";
        String nameUpper = getOriginalHoverName(stack).getString().toUpperCase(Locale.ROOT);
        if (stack.is(Items.BOW) || stack.is(Items.CROSSBOW)
                || idUpper.contains("BOW") || nameUpper.contains("BOW") || nameUpper.contains("SHORTBOW")) {
            return ItemRuneSlot.BOW;
        }
        Item item = stack.getItem();
        if (item == Items.WOODEN_SWORD || item == Items.STONE_SWORD || item == Items.IRON_SWORD
                || item == Items.GOLDEN_SWORD || item == Items.DIAMOND_SWORD || item == Items.NETHERITE_SWORD
                || item == Items.WOODEN_AXE || item == Items.STONE_AXE || item == Items.IRON_AXE
                || item == Items.GOLDEN_AXE || item == Items.DIAMOND_AXE || item == Items.NETHERITE_AXE
                || item == Items.WOODEN_SHOVEL || item == Items.STONE_SHOVEL || item == Items.IRON_SHOVEL
                || item == Items.GOLDEN_SHOVEL || item == Items.DIAMOND_SHOVEL || item == Items.NETHERITE_SHOVEL
                || item == Items.WOODEN_HOE || item == Items.STONE_HOE || item == Items.IRON_HOE
                || item == Items.GOLDEN_HOE || item == Items.DIAMOND_HOE || item == Items.NETHERITE_HOE
                || item == Items.FISHING_ROD || item == Items.STICK || item == Items.BLAZE_ROD
                || item == Items.PRISMARINE_SHARD || item == Items.BONE || item == Items.MACE || item == Items.TRIDENT
                || idUpper.contains("SWORD") || idUpper.contains("GAUNTLET") || idUpper.contains("WAND")
                || idUpper.contains("STAFF") || idUpper.contains("SCYTHE") || idUpper.contains("CLAYMORE")
                || idUpper.contains("DAGGER") || idUpper.contains("BLADE") || idUpper.contains("HYPERION")
                || idUpper.contains("VALKYRIE") || idUpper.contains("ASTRAEA") || idUpper.contains("SCYLLA")
                || idUpper.contains("TERMINATOR") || idUpper.contains("ASPECT_OF_THE")) {
            return ItemRuneSlot.WEAPON;
        }
        return ItemRuneSlot.NONE;
    }

    public static boolean isArmorItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable != null && equippable.slot().isArmor() && equippable.assetId().isPresent();
    }

    public static Item getLeatherArmorForSlot(EquipmentSlot slot) {
        if (slot == null) {
            return null;
        }
        return switch (slot) {
            case HEAD -> Items.LEATHER_HELMET;
            case CHEST -> Items.LEATHER_CHESTPLATE;
            case LEGS -> Items.LEATHER_LEGGINGS;
            case FEET -> Items.LEATHER_BOOTS;
            default -> null;
        };
    }

    public static boolean isLeatherArmorItem(Item item) {
        return item == Items.LEATHER_HELMET
                || item == Items.LEATHER_CHESTPLATE
                || item == Items.LEATHER_LEGGINGS
                || item == Items.LEATHER_BOOTS;
    }

    public static synchronized void loadJson() {
        overrides.clear();
        overridesLower.clear();
        glowOverrides.clear();
        glowOverridesLower.clear();
        nameOverrides.clear();
        nameOverridesLower.clear();
        dyeOverrides.clear();
        dyeOverridesLower.clear();
        skinOverrides.clear();
        skinOverridesLower.clear();
        runeOverrides.clear();
        runeOverridesLower.clear();
        clearCaches();
        try {
            Files.createDirectories(CONFIG_DIR);
            Path toRead = null;
            if (Files.exists(CONFIG_PATH)) {
                toRead = CONFIG_PATH;
            } else if (Files.exists(OLD_CONFIG_PATH)) {
                toRead = OLD_CONFIG_PATH;
            }

            if (toRead != null) {
                String content = Files.readString(toRead, StandardCharsets.UTF_8);
                JsonObject obj = HttpClientUtils.parseJsonObject(content);
                if (obj == null) {
                    LOGGER.warn("Custom item models file {} is not a valid JSON object", toRead);
                    return;
                }
                JsonObject modelsObj = HttpClientUtils.getObjectOrNull(obj, "models");
                if (modelsObj != null) {
                    for (String key : modelsObj.keySet()) {
                        JsonElement val = modelsObj.get(key);
                        if (val != null && val.isJsonPrimitive()) {
                            putCaseInsensitive(overrides, overridesLower, key, val.getAsString());
                        }
                    }
                }
                JsonObject glowObj = HttpClientUtils.getObjectOrNull(obj, "glow");
                if (glowObj != null) {
                    for (String key : glowObj.keySet()) {
                        JsonElement val = glowObj.get(key);
                        if (val != null && val.isJsonPrimitive()) {
                            putCaseInsensitive(glowOverrides, glowOverridesLower, key, val.getAsBoolean());
                        }
                    }
                }
                JsonObject namesObj = HttpClientUtils.getObjectOrNull(obj, "names");
                if (namesObj != null) {
                    for (String key : namesObj.keySet()) {
                        JsonElement val = namesObj.get(key);
                        if (val != null && val.isJsonPrimitive()) {
                            String sanitized = ItemNameFormatter.sanitizeInput(val.getAsString());
                            if (!sanitized.isEmpty()) {
                                putCaseInsensitive(nameOverrides, nameOverridesLower, key, sanitized);
                            }
                        }
                    }
                }
                JsonObject dyesObj = HttpClientUtils.getObjectOrNull(obj, "dyes");
                if (dyesObj != null) {
                    for (String key : dyesObj.keySet()) {
                        JsonElement val = dyesObj.get(key);
                        if (val != null && val.isJsonPrimitive()) {
                            String dyeId = val.getAsString().trim();
                            if (ArmorDyeCatalog.findById(dyeId) != null) {
                                putCaseInsensitive(dyeOverrides, dyeOverridesLower, key, dyeId);
                            }
                        }
                    }
                }
                JsonObject skinsObj = HttpClientUtils.getObjectOrNull(obj, "skins");
                if (skinsObj != null) {
                    for (String key : skinsObj.keySet()) {
                        JsonElement val = skinsObj.get(key);
                        if (val != null && val.isJsonPrimitive()) {
                            String skinId = val.getAsString().trim();
                            if (SkyblockSkinCatalog.findById(skinId) != null) {
                                putCaseInsensitive(skinOverrides, skinOverridesLower, key, skinId);
                            }
                        }
                    }
                }
                JsonObject runesObj = HttpClientUtils.getObjectOrNull(obj, "runes");
                if (runesObj != null) {
                    for (String key : runesObj.keySet()) {
                        JsonElement val = runesObj.get(key);
                        if (val != null && val.isJsonPrimitive()) {
                            String runeId = val.getAsString().trim();
                            if (SkyblockRuneCatalog.findById(runeId) != null) {
                                putCaseInsensitive(runeOverrides, runeOverridesLower, key, runeId);
                            }
                        }
                    }
                }
                if (modelsObj == null) {
                    for (String key : obj.keySet()) {
                        JsonElement val = obj.get(key);
                        if (val != null && val.isJsonPrimitive() && !key.equals("description")) {
                            putCaseInsensitive(overrides, overridesLower, key, val.getAsString());
                        }
                    }
                }

                if (toRead.equals(OLD_CONFIG_PATH)) {
                    saveJson();
                }
            } else {
                if (!ModConfig.INSTANCE.itemModelOverrides.isEmpty()) {
                    for (Map.Entry<String, String> e : ModConfig.INSTANCE.itemModelOverrides.entrySet()) {
                        putCaseInsensitive(overrides, overridesLower, e.getKey(), e.getValue());
                    }
                    saveJson();
                }
            }
        } catch (Exception e) {
            LOGGER.error("Failed to load custom item models", e);
        } finally {
            refreshOverrideFlags();
        }
    }

    private static JsonObject buildJsonSnapshot() {
        JsonObject root = new JsonObject();
        root.addProperty("description", "Wish Mod - Custom Item Models Configuration");
        JsonObject modelsObj = new JsonObject();
        for (Map.Entry<String, String> entry : overrides.entrySet()) {
            modelsObj.addProperty(entry.getKey(), entry.getValue());
        }
        root.add("models", modelsObj);

        JsonObject glowObj = new JsonObject();
        for (Map.Entry<String, Boolean> entry : glowOverrides.entrySet()) {
            glowObj.addProperty(entry.getKey(), entry.getValue());
        }
        root.add("glow", glowObj);

        JsonObject namesObj = new JsonObject();
        for (Map.Entry<String, String> entry : nameOverrides.entrySet()) {
            namesObj.addProperty(entry.getKey(), entry.getValue());
        }
        root.add("names", namesObj);

        JsonObject dyesObj = new JsonObject();
        for (Map.Entry<String, String> entry : dyeOverrides.entrySet()) {
            dyesObj.addProperty(entry.getKey(), entry.getValue());
        }
        root.add("dyes", dyesObj);

        JsonObject skinsObj = new JsonObject();
        for (Map.Entry<String, String> entry : skinOverrides.entrySet()) {
            skinsObj.addProperty(entry.getKey(), entry.getValue());
        }
        root.add("skins", skinsObj);

        JsonObject runesObj = new JsonObject();
        for (Map.Entry<String, String> entry : runeOverrides.entrySet()) {
            runesObj.addProperty(entry.getKey(), entry.getValue());
        }
        root.add("runes", runesObj);
        return root;
    }

    public static void saveJson() {
        final String jsonSnapshot;
        synchronized (CustomModelManager.class) {
            jsonSnapshot = GSON.toJson(buildJsonSnapshot());
        }
        synchronized (SCHEDULE_LOCK) {
            if (pendingSaveTask != null && !pendingSaveTask.isDone()) {
                pendingSaveTask.cancel(false);
            }
        }
        synchronized (IO_LOCK) {
            try {
                WishPaths.writeStringAtomically(CONFIG_PATH, jsonSnapshot);
            } catch (Exception e) {
                LOGGER.error("Failed to save custom item models", e);
            }
        }
    }

    public static void saveJsonAsync() {
        synchronized (SCHEDULE_LOCK) {
            if (pendingSaveTask != null && !pendingSaveTask.isDone()) {
                pendingSaveTask.cancel(false);
            }
            pendingSaveTask = SAVE_EXECUTOR.schedule(() -> {
                final String jsonSnapshot;
                synchronized (CustomModelManager.class) {
                    jsonSnapshot = GSON.toJson(buildJsonSnapshot());
                }
                synchronized (IO_LOCK) {
                    try {
                        WishPaths.writeStringAtomically(CONFIG_PATH, jsonSnapshot);
                    } catch (Exception e) {
                        LOGGER.error("Failed to save custom item models asynchronously", e);
                    }
                }
            }, 350, TimeUnit.MILLISECONDS);
        }
    }

    public static SkyblockData extractSkyblockData(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;

        SkyblockData cached;
        synchronized (sbDataCache) {
            cached = sbDataCache.get(stack);
        }
        if (cached != null) return cached;

        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null || customData.isEmpty()) {
            SkyblockData empty = new SkyblockData("", "");
            synchronized (sbDataCache) {
                sbDataCache.put(stack, empty);
            }
            return empty;
        }

        SkyblockData cachedByData;
        synchronized (customDataSbCache) {
            cachedByData = customDataSbCache.get(customData);
        }
        if (cachedByData != null) {
            synchronized (sbDataCache) {
                sbDataCache.put(stack, cachedByData);
            }
            return cachedByData;
        }

        try {
            CompoundTag tag = customData.copyTag();
            String id = null;
            String uuid = null;
            String petInfo = null;

            if (tag.contains("ExtraAttributes")) {
                CompoundTag ea = tag.getCompoundOrEmpty("ExtraAttributes");
                id = ea.getStringOr("id", null);
                uuid = ea.getStringOr("uuid", null);
                petInfo = ea.getStringOr("petInfo", null);
            }

            if (id == null || id.isEmpty()) {
                id = tag.getStringOr("id", null);
            }
            if (uuid == null || uuid.isEmpty()) {
                uuid = tag.getStringOr("uuid", null);
            }
            if (petInfo == null || petInfo.isEmpty()) {
                petInfo = tag.getStringOr("petInfo", null);
            }

            if (id == null || id.isEmpty() || uuid == null || uuid.isEmpty() || petInfo == null || petInfo.isEmpty()) {
                for (String key : tag.keySet()) {
                    var sub = tag.get(key);
                    if (sub instanceof CompoundTag subComp) {
                        if (id == null || id.isEmpty()) {
                            id = subComp.getStringOr("id", null);
                        }
                        if (uuid == null || uuid.isEmpty()) {
                            uuid = subComp.getStringOr("uuid", null);
                        }
                        if (petInfo == null || petInfo.isEmpty()) {
                            petInfo = subComp.getStringOr("petInfo", null);
                        }
                    }
                }
            }

            String petType = parsePetTypeFromPetInfo(petInfo);
            if ((uuid == null || uuid.isEmpty()) && petInfo != null && !petInfo.isEmpty()) {
                String parsedUuid = parsePetUuidFromPetInfo(petInfo);
                if (!parsedUuid.isEmpty()) {
                    uuid = parsedUuid;
                }
            }

            if ((id != null && !id.isEmpty()) || (uuid != null && !uuid.isEmpty()) || !petType.isEmpty()) {
                SkyblockData result = new SkyblockData(id, uuid, petType);
                synchronized (customDataSbCache) {
                    customDataSbCache.put(customData, result);
                }
                synchronized (sbDataCache) {
                    sbDataCache.put(stack, result);
                }
                return result;
            }
        } catch (Exception ignored) {}

        SkyblockData empty = new SkyblockData("", "");
        synchronized (customDataSbCache) {
            customDataSbCache.put(customData, empty);
        }
        synchronized (sbDataCache) {
            sbDataCache.put(stack, empty);
        }
        return empty;
    }

    public static String getSkyblockId(ItemStack stack) {
        SkyblockData data = extractSkyblockData(stack);
        return (data != null && !data.id.isEmpty()) ? data.id : null;
    }

    public static String getItemTargetKey(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        SkyblockData data = extractSkyblockData(stack);
        if (data != null && !data.uuid.isEmpty()) {
            return data.uuid;
        }
        if (data != null && data.isPet() && !data.petType.isEmpty()) {
            return "PET:" + data.petType;
        }
        if (data != null && !data.id.isEmpty()) {
            return data.id;
        }
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id != null ? id.toString() : "";
    }

    public static boolean isPetItem(ItemStack stack) {
        SkyblockData data = extractSkyblockData(stack);
        return data != null && data.isPet();
    }

    public static String getPetType(ItemStack stack) {
        SkyblockData data = extractSkyblockData(stack);
        return (data != null && !data.petType.isEmpty()) ? data.petType : "";
    }

    public static String getItemDisplayName(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "Air";
        SkyblockData data = extractSkyblockData(stack);
        if (data != null && data.isPet()) {
            return getOriginalHoverName(stack).getString();
        }
        if (data != null && !data.id.isEmpty()) {
            SkyblockItem sb = SKYBLOCK_MAP.get(data.id.toUpperCase(Locale.ROOT));
            if (sb != null) return sb.colorPrefix + sb.name;
            return "§e" + data.id;
        }
        return getOriginalHoverName(stack).getString();
    }

    public static Component getOriginalHoverName(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Component.empty();
        }
        boolean prev = bypassReplacement;
        bypassReplacement = true;
        try {
            return stack.getHoverName();
        } finally {
            bypassReplacement = prev;
        }
    }

    public static void requestToolHighlightRefresh() {
        toolHighlightRefreshPending = true;
    }

    public static boolean consumeToolHighlightRefresh() {
        if (!toolHighlightRefreshPending) {
            return false;
        }
        toolHighlightRefreshPending = false;
        return true;
    }

    public static ItemStack createItemStackForModel(String modelId, ItemStack fallbackStack) {
        if (modelId == null || modelId.isEmpty() || "default".equalsIgnoreCase(modelId)) return null;

        Item cachedItem = modelItemCache.get(modelId);
        if (cachedItem != null) {
            return new ItemStack(cachedItem);
        }

        SkyblockItem sb = SKYBLOCK_MAP.get(modelId.toUpperCase(Locale.ROOT));
        if (sb != null) {
            modelItemCache.put(modelId, sb.baseItem);
            return new ItemStack(sb.baseItem);
        }

        Identifier id = Identifier.tryParse(modelId.contains(":") ? modelId : "minecraft:" + modelId);
        if (id != null) {
            Item item = BuiltInRegistries.ITEM.getValue(id);
            if (item != null && item != Items.AIR) {
                modelItemCache.put(modelId, item);
                return new ItemStack(item);
            }

            try {
                var mc = net.minecraft.client.Minecraft.getInstance();
                if (mc != null && mc.getModelManager() != null) {
                    var model = mc.getModelManager().getItemModel(id);
                    if (model == null || model instanceof net.minecraft.client.renderer.item.MissingItemModel) {
                        return null;
                    }
                }
            } catch (Exception ignored) {}

            Item baseItem = (fallbackStack != null && !fallbackStack.isEmpty()) ? fallbackStack.getItem() : Items.DIAMOND_SWORD;
            ItemStack packStack = new ItemStack(baseItem);
            packStack.set(DataComponents.ITEM_MODEL, id);
            return packStack;
        }
        return null;
    }

    public static ItemStack getReplacement(ItemStack stack) {
        if (!hasActiveVisualOverrides() || stack == null || stack.isEmpty()) {
            return stack;
        }

        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null || customData.isEmpty()) {
            Item item = stack.getItem();
            ItemStack cachedVanilla = noCustomDataReplacementCache.get(item);
            if (cachedVanilla == ItemStack.EMPTY) {
                return stack;
            }
            if (cachedVanilla != null) {
                if (cachedVanilla.getCount() == stack.getCount()) {
                    return cachedVanilla;
                }
                ItemStack resized = cachedVanilla.copy();
                resized.setCount(stack.getCount());
                return resized;
            }
        }

        ItemStack cached;
        synchronized (replacementCache) {
            cached = replacementCache.get(stack);
        }
        if (cached != null) {
            if (cached == stack) {
                return cached;
            }
            if (hasSkinOverrides) {
                String cachedSkinId = resolveSkinIdForStack(stack);
                if (cachedSkinId != null && SkyblockSkinCatalog.isAnimatedSkin(cachedSkinId)) {
                    ResolvableProfile animProfile = SkyblockSkinCatalog.getOrCreateProfile(cachedSkinId, System.currentTimeMillis());
                    if (animProfile != null && cached.get(DataComponents.PROFILE) != animProfile) {
                        cached.set(DataComponents.PROFILE, animProfile);
                    }
                }
            }
            if (hasDyeOverrides && isArmorItem(stack)) {
                String cachedDyeId = resolveDyeIdForStack(stack);
                if (cachedDyeId != null && ArmorDyeCatalog.isAnimatedDye(cachedDyeId)) {
                    updateAnimatedDyeOnStack(cached, cachedDyeId, System.currentTimeMillis());
                }
            }
            if (cached.getCount() == stack.getCount()) {
                return cached;
            }
            ItemStack updated = cached.copy();
            updated.setCount(stack.getCount());
            synchronized (replacementCache) {
                replacementCache.put(stack, updated);
            }
            return updated;
        }

        try {
            String repKey = null;
            String matchedTargetKey = null;
            boolean hasCustomData = customData != null && !customData.isEmpty();
            SkyblockData sbData = hasCustomData ? extractSkyblockData(stack) : null;

            if (sbData != null && !sbData.uuid.isEmpty()) {
                repKey = getOverride(sbData.uuid);
                if (repKey != null) matchedTargetKey = sbData.uuid;
                if (repKey == null) {
                    repKey = getOverride("uuid:" + sbData.uuid);
                    if (repKey != null) matchedTargetKey = "uuid:" + sbData.uuid;
                }
            }

            if (repKey == null && sbData != null && !sbData.id.isEmpty()) {
                repKey = getOverride(sbData.id);
                if (repKey != null) matchedTargetKey = sbData.id;
            }

            Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (repKey == null && itemId != null) {
                repKey = getOverride(itemId.toString());
                if (repKey != null) matchedTargetKey = itemId.toString();
                if (repKey == null) {
                    repKey = getOverride(itemId.getPath());
                    if (repKey != null) matchedTargetKey = itemId.getPath();
                }
            }

            if (matchedTargetKey == null) {
                if (sbData != null && !sbData.uuid.isEmpty()
                        && (getGlowOverride(sbData.uuid) != null || getDyeOverride(sbData.uuid) != null || getSkinOverride(sbData.uuid) != null)) {
                    matchedTargetKey = sbData.uuid;
                } else if (sbData != null && sbData.isPet() && !sbData.petType.isEmpty()) {
                    String petKey = "PET:" + sbData.petType;
                    if (getGlowOverride(petKey) != null || getSkinOverride(petKey) != null) {
                        matchedTargetKey = petKey;
                    }
                }
                if (matchedTargetKey == null && sbData != null && !sbData.id.isEmpty()
                        && (getGlowOverride(sbData.id) != null || getDyeOverride(sbData.id) != null || getSkinOverride(sbData.id) != null)) {
                    matchedTargetKey = sbData.id;
                }
                if (matchedTargetKey == null && itemId != null
                        && (getGlowOverride(itemId.toString()) != null || getGlowOverride(itemId.getPath()) != null
                        || getDyeOverride(itemId.toString()) != null || getDyeOverride(itemId.getPath()) != null
                        || getSkinOverride(itemId.toString()) != null || getSkinOverride(itemId.getPath()) != null)) {
                    matchedTargetKey = itemId.toString();
                }
            }

            String skinId = hasSkinOverrides ? resolveSkinIdForStack(stack) : null;
            String dyeId = (hasDyeOverrides && skinId == null && isArmorItem(stack)) ? resolveDyeIdForStack(stack) : null;
            boolean isModelReplacement = false;
            ItemStack result = null;
            if (skinId != null) {
                result = SkyblockSkinCatalog.createHeadStack(skinId, stack.getCount());
                isModelReplacement = result != null;
            } else if (repKey != null && !repKey.isEmpty() && !"default".equalsIgnoreCase(repKey)) {
                ItemStack rep = createItemStackForModel(repKey, stack);
                if (rep != null && !rep.isEmpty()) {
                    result = new ItemStack(rep.getItem(), stack.getCount());
                    if (rep.has(DataComponents.ITEM_MODEL)) {
                        result.set(DataComponents.ITEM_MODEL, rep.get(DataComponents.ITEM_MODEL));
                    }
                    isModelReplacement = true;
                }
            }

            if (dyeId != null) {
                if (result == null) {
                    result = createDyedArmorCopy(stack, dyeId, System.currentTimeMillis());
                } else if (isLeatherArmorItem(result.getItem())) {
                    updateAnimatedDyeOnStack(result, dyeId, System.currentTimeMillis());
                }
            }

            if (result == null && matchedTargetKey != null && getGlowOverride(matchedTargetKey) != null) {
                result = stack.copy();
            }

            if (result != null) {
                Boolean glow = (matchedTargetKey != null) ? getGlowOverride(matchedTargetKey) : null;
                if (glow != null) {
                    result.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, glow);
                }
                if (!hasCustomData && isModelReplacement && dyeId == null && noCustomDataReplacementCache.size() < 2048) {
                    noCustomDataReplacementCache.putIfAbsent(stack.getItem(), result);
                } else {
                    synchronized (replacementCache) {
                        replacementCache.put(stack, result);
                    }
                }
                return result;
            }
            if (!hasCustomData && noCustomDataReplacementCache.size() < 2048) {
                noCustomDataReplacementCache.putIfAbsent(stack.getItem(), ItemStack.EMPTY);
            } else {
                synchronized (replacementCache) {
                    replacementCache.put(stack, stack);
                }
            }
        } catch (Exception ignored) {}

        return stack;
    }

    public static ItemStack getArmorReplacement(ItemStack stack) {
        if (!hasActiveDyeOverrides() || stack == null || stack.isEmpty() || !isArmorItem(stack)) {
            return stack;
        }
        String dyeId = resolveDyeIdForStack(stack);
        if (dyeId == null) {
            return stack;
        }
        ItemStack cached;
        synchronized (armorDyeCache) {
            cached = armorDyeCache.get(stack);
        }
        long now = System.currentTimeMillis();
        if (cached != null) {
            if (ArmorDyeCatalog.isAnimatedDye(dyeId)) {
                updateAnimatedDyeOnStack(cached, dyeId, now);
            }
            return cached;
        }
        ItemStack dyed = createDyedArmorCopy(stack, dyeId, now);
        synchronized (armorDyeCache) {
            armorDyeCache.put(stack, dyed);
        }
        return dyed;
    }

    public static ItemStack createDyedArmorCopy(ItemStack original, String dyeId, long timeMs) {
        int rgb = ArmorDyeCatalog.resolveCurrentRgb(dyeId, timeMs);
        if (rgb < 0) {
            return original.copy();
        }
        ItemStack result;
        if (isLeatherArmorItem(original.getItem())) {
            result = original.copy();
        } else {
            Equippable eq = original.get(DataComponents.EQUIPPABLE);
            Item leather = eq != null ? getLeatherArmorForSlot(eq.slot()) : null;
            if (leather != null) {
                result = new ItemStack(leather, original.getCount());
                Boolean glint = original.get(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
                if (glint != null) {
                    result.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, glint);
                } else if (original.isEnchanted()) {
                    result.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
                }
            } else {
                result = original.copy();
            }
        }
        result.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb));
        return result;
    }

    private static void updateAnimatedDyeOnStack(ItemStack stack, String dyeId, long timeMs) {
        int rgb = ArmorDyeCatalog.resolveCurrentRgb(dyeId, timeMs);
        if (rgb < 0) {
            return;
        }
        DyedItemColor existing = stack.get(DataComponents.DYED_COLOR);
        if (existing == null || existing.rgb() != rgb) {
            stack.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb));
        }
    }

    public static String resolveDyeIdForStack(ItemStack stack) {
        return resolveStringOverrideForStack(stack, dyeOverrides, dyeOverridesLower);
    }

    public static String resolveSkinIdForStack(ItemStack stack) {
        return resolveStringOverrideForStack(stack, skinOverrides, skinOverridesLower);
    }

    public static String resolveRuneIdForStack(ItemStack stack) {
        return resolveStringOverrideForStack(stack, runeOverrides, runeOverridesLower);
    }

    public static ResolvableProfile resolveWornHeadSkinProfile(ItemStack headStack) {
        if (!hasActiveSkinOverrides() || headStack == null || headStack.isEmpty()) {
            return null;
        }
        String skinId = resolveSkinIdForStack(headStack);
        if (skinId == null || skinId.isEmpty()) {
            return null;
        }
        return SkyblockSkinCatalog.getOrCreateProfile(skinId, System.currentTimeMillis());
    }

    private static String resolveStringOverrideForStack(
            ItemStack stack,
            Map<String, String> exactMap,
            Map<String, String> lowerMap
    ) {
        if (stack == null || stack.isEmpty() || exactMap.isEmpty()) {
            return null;
        }
        SkyblockData sbData = extractSkyblockData(stack);
        if (sbData != null && !sbData.uuid.isEmpty()) {
            String val = getCaseInsensitive(exactMap, lowerMap, sbData.uuid);
            if (val != null) return val;
            val = getCaseInsensitive(exactMap, lowerMap, "uuid:" + sbData.uuid);
            if (val != null) return val;
        }
        if (sbData != null && sbData.isPet() && !sbData.petType.isEmpty()) {
            String val = getCaseInsensitive(exactMap, lowerMap, "PET:" + sbData.petType);
            if (val != null) return val;
        }
        if (sbData != null && !sbData.id.isEmpty()) {
            String val = getCaseInsensitive(exactMap, lowerMap, sbData.id);
            if (val != null) return val;
        }
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id != null) {
            String val = getCaseInsensitive(exactMap, lowerMap, id.toString());
            if (val != null) return val;
            return getCaseInsensitive(exactMap, lowerMap, id.getPath());
        }
        return null;
    }

    private static <T> void putCaseInsensitive(Map<String, T> exactMap, Map<String, T> lowerMap, String key, T val) {
        if (key == null || val == null) return;
        String trimmed = key.trim();
        if (trimmed.isEmpty()) return;
        exactMap.put(trimmed, val);
        lowerMap.put(trimmed.toLowerCase(Locale.ROOT), val);
    }

    private static <T> T getCaseInsensitive(Map<String, T> exactMap, Map<String, T> lowerMap, String key) {
        if (key == null || key.isEmpty()) return null;
        T val = exactMap.get(key);
        if (val != null) return val;
        String trimmed = key.trim();
        if (trimmed.isEmpty()) return null;
        if (trimmed != key) {
            val = exactMap.get(trimmed);
            if (val != null) return val;
        }
        val = lowerMap.get(trimmed);
        if (val != null) return val;
        return lowerMap.get(trimmed.toLowerCase(Locale.ROOT));
    }

    private static void removeCaseInsensitive(Map<String, ?> exactMap, Map<String, ?> lowerMap, String key) {
        if (key == null) return;
        String trimmed = key.trim();
        if (trimmed.isEmpty()) return;
        exactMap.remove(trimmed);
        exactMap.remove(trimmed.toUpperCase(Locale.ROOT));
        exactMap.remove(trimmed.toLowerCase(Locale.ROOT));
        lowerMap.remove(trimmed.toLowerCase(Locale.ROOT));
    }

    private static void clearCaches() {
        synchronized (replacementCache) {
            replacementCache.clear();
        }
        synchronized (armorDyeCache) {
            armorDyeCache.clear();
        }
        synchronized (sbDataCache) {
            sbDataCache.clear();
        }
        synchronized (customDataSbCache) {
            customDataSbCache.clear();
        }
        synchronized (compiledNameCache) {
            compiledNameCache.clear();
        }
        noCustomDataReplacementCache.clear();
        noCustomDataNameCache.clear();
    }

    private static void clearVisualCaches() {
        synchronized (replacementCache) {
            replacementCache.clear();
        }
        synchronized (armorDyeCache) {
            armorDyeCache.clear();
        }
        noCustomDataReplacementCache.clear();
    }

    private static void clearNameCaches() {
        noCustomDataNameCache.clear();
    }

    public static synchronized void setOverride(String targetId, String modelId) {
        if (targetId == null || targetId.isEmpty()) return;
        String trimmedTarget = targetId.trim();

        if (modelId == null || modelId.isEmpty() || "default".equalsIgnoreCase(modelId)) {
            removeCaseInsensitive(overrides, overridesLower, trimmedTarget);
        } else {
            putCaseInsensitive(overrides, overridesLower, trimmedTarget, modelId.trim());
        }
        refreshOverrideFlags();
        clearCaches();
        saveJsonAsync();
    }

    public static String getOverride(String targetId) {
        return getCaseInsensitive(overrides, overridesLower, targetId);
    }

    public static synchronized void removeOverride(String targetId) {
        if (targetId == null) return;
        removeCaseInsensitive(overrides, overridesLower, targetId);
        removeCaseInsensitive(glowOverrides, glowOverridesLower, targetId);
        removeCaseInsensitive(nameOverrides, nameOverridesLower, targetId);
        removeCaseInsensitive(dyeOverrides, dyeOverridesLower, targetId);
        removeCaseInsensitive(skinOverrides, skinOverridesLower, targetId);
        removeCaseInsensitive(runeOverrides, runeOverridesLower, targetId);
        refreshOverrideFlags();
        clearVisualCaches();
        clearNameCaches();
        requestToolHighlightRefresh();
        saveJsonAsync();
    }

    public static String getSkinOverride(String targetKey) {
        return getCaseInsensitive(skinOverrides, skinOverridesLower, targetKey);
    }

    public static synchronized void setSkinOverride(String targetKey, String skinId) {
        if (targetKey == null || targetKey.isEmpty()) return;
        String trimmedKey = targetKey.trim();
        if (skinId == null || skinId.isEmpty() || SkyblockSkinCatalog.findById(skinId) == null) {
            removeCaseInsensitive(skinOverrides, skinOverridesLower, trimmedKey);
        } else {
            putCaseInsensitive(skinOverrides, skinOverridesLower, trimmedKey, skinId.trim());
        }
        refreshOverrideFlags();
        clearVisualCaches();
        saveJsonAsync();
    }

    public static String getRuneOverride(String targetKey) {
        return getCaseInsensitive(runeOverrides, runeOverridesLower, targetKey);
    }

    public static synchronized void setRuneOverride(String targetKey, String runeId) {
        if (targetKey == null || targetKey.isEmpty()) return;
        String trimmedKey = targetKey.trim();
        if (runeId == null || runeId.isEmpty() || SkyblockRuneCatalog.findById(runeId) == null) {
            removeCaseInsensitive(runeOverrides, runeOverridesLower, trimmedKey);
        } else {
            putCaseInsensitive(runeOverrides, runeOverridesLower, trimmedKey, runeId.trim());
        }
        refreshOverrideFlags();
        clearVisualCaches();
        saveJsonAsync();
    }

    public static String getDyeOverride(String targetKey) {
        return getCaseInsensitive(dyeOverrides, dyeOverridesLower, targetKey);
    }

    public static synchronized void setDyeOverride(String targetKey, String dyeId) {
        if (targetKey == null || targetKey.isEmpty()) return;
        String trimmedKey = targetKey.trim();
        if (dyeId == null || dyeId.isEmpty() || ArmorDyeCatalog.findById(dyeId) == null) {
            removeCaseInsensitive(dyeOverrides, dyeOverridesLower, trimmedKey);
        } else {
            putCaseInsensitive(dyeOverrides, dyeOverridesLower, trimmedKey, dyeId.trim());
        }
        refreshOverrideFlags();
        clearVisualCaches();
        saveJsonAsync();
    }

    public static Boolean getGlowOverride(String targetKey) {
        return getCaseInsensitive(glowOverrides, glowOverridesLower, targetKey);
    }

    public static synchronized void setGlowOverride(String targetKey, Boolean glow) {
        if (targetKey == null || targetKey.isEmpty()) return;
        String trimmedKey = targetKey.trim();
        if (glow == null) {
            removeCaseInsensitive(glowOverrides, glowOverridesLower, trimmedKey);
        } else {
            putCaseInsensitive(glowOverrides, glowOverridesLower, trimmedKey, glow);
        }
        refreshOverrideFlags();
        clearCaches();
        saveJsonAsync();
    }

    public static String getNameOverride(String targetKey) {
        return getCaseInsensitive(nameOverrides, nameOverridesLower, targetKey);
    }

    public static synchronized void setNameOverride(String targetKey, String formattedName) {
        if (targetKey == null || targetKey.isEmpty()) return;
        String trimmedKey = targetKey.trim();
        String sanitized = ItemNameFormatter.sanitizeInput(formattedName);
        if (sanitized.isEmpty()) {
            removeCaseInsensitive(nameOverrides, nameOverridesLower, trimmedKey);
        } else {
            putCaseInsensitive(nameOverrides, nameOverridesLower, trimmedKey, sanitized);
        }
        refreshOverrideFlags();
        clearNameCaches();
        requestToolHighlightRefresh();
        saveJsonAsync();
    }

    public static synchronized boolean hasAnyOverride(String targetKey) {
        if (targetKey == null || targetKey.isEmpty()) return false;
        String model = getOverride(targetKey);
        boolean hasModel = model != null && !model.isEmpty() && !"default".equalsIgnoreCase(model);
        boolean hasGlow = getGlowOverride(targetKey) != null;
        String customName = getNameOverride(targetKey);
        boolean hasName = customName != null && !customName.isEmpty();
        String dye = getDyeOverride(targetKey);
        boolean hasDye = dye != null && !dye.isEmpty();
        String skin = getSkinOverride(targetKey);
        boolean hasSkin = skin != null && !skin.isEmpty();
        String rune = getRuneOverride(targetKey);
        boolean hasRune = rune != null && !rune.isEmpty();
        return hasModel || hasGlow || hasName || hasDye || hasSkin || hasRune;
    }

    public static Component getCompiledNameComponent(String rawFormattedName) {
        String sanitized = ItemNameFormatter.sanitizeInput(rawFormattedName);
        if (!ItemNameFormatter.hasVisibleText(sanitized)) {
            return null;
        }
        synchronized (compiledNameCache) {
            Component cached = compiledNameCache.get(sanitized);
            if (cached != null) {
                return cached;
            }
            Component built = ItemNameFormatter.toComponent(sanitized);
            compiledNameCache.put(sanitized, built);
            return built;
        }
    }

    public static Component getCustomNameComponent(ItemStack stack) {
        if (!hasActiveNameOverrides() || stack == null || stack.isEmpty()) {
            return null;
        }
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null || customData.isEmpty()) {
            Item item = stack.getItem();
            Component cached = noCustomDataNameCache.get(item);
            if (cached == NO_CUSTOM_NAME_SENTINEL) {
                return null;
            }
            if (cached != null) {
                return cached;
            }
            String rawName = resolveRawNameForItem(item);
            Component built = (rawName != null && !rawName.isEmpty()) ? getCompiledNameComponent(rawName) : null;
            if (noCustomDataNameCache.size() < 2048) {
                noCustomDataNameCache.putIfAbsent(item, built != null ? built : NO_CUSTOM_NAME_SENTINEL);
            }
            return built;
        }
        String rawName = resolveRawNameForStack(stack);
        if (rawName == null || rawName.isEmpty()) {
            return null;
        }
        return getCompiledNameComponent(rawName);
    }

    private static String resolveRawNameForItem(Item item) {
        Identifier id = BuiltInRegistries.ITEM.getKey(item);
        if (id != null) {
            String val = getCaseInsensitive(nameOverrides, nameOverridesLower, id.toString());
            if (val != null) return val;
            return getCaseInsensitive(nameOverrides, nameOverridesLower, id.getPath());
        }
        return null;
    }

    private static String resolveRawNameForStack(ItemStack stack) {
        SkyblockData sbData = extractSkyblockData(stack);
        if (sbData != null && !sbData.uuid.isEmpty()) {
            String val = getCaseInsensitive(nameOverrides, nameOverridesLower, sbData.uuid);
            if (val != null) return val;
            val = getCaseInsensitive(nameOverrides, nameOverridesLower, "uuid:" + sbData.uuid);
            if (val != null) return val;
        }
        if (sbData != null && !sbData.id.isEmpty()) {
            String val = getCaseInsensitive(nameOverrides, nameOverridesLower, sbData.id);
            if (val != null) return val;
        }
        return resolveRawNameForItem(stack.getItem());
    }
}
