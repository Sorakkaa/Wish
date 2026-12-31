package com.wish.client.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.wish.client.WishClient;
import com.wish.client.config.ModConfig;
import com.wish.client.features.CustomModelManager;
import com.wish.client.features.KuudraPartyChecker;
import com.wish.client.features.SlayerCarryManager;
import com.wish.client.gui.EditLagHudScreen;
import com.wish.client.gui.WishConfigScreen;
import com.wish.client.gui.WishModelScreen;
import com.wish.client.update.UpdateManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

public final class WishCommands {

    private WishCommands() {}

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(ClientCommands.literal("wish")
            .executes(context -> {
                Minecraft mc = Minecraft.getInstance();
                mc.execute(() -> mc.gui.setScreen(new WishConfigScreen(mc.gui.screen())));
                return 1;
            })
            .then(ClientCommands.literal("gui")
                .executes(context -> {
                    Minecraft mc = Minecraft.getInstance();
                    mc.execute(() -> mc.gui.setScreen(new EditLagHudScreen(mc.gui.screen())));
                    return 1;
                })
            )
            .then(ClientCommands.literal("customItem")
                .executes(context -> openModelScreen())
            )
            .then(ClientCommands.literal("update")
                .then(ClientCommands.literal("check")
                    .executes(context -> {
                        UpdateManager.checkNowInteractive();
                        return 1;
                    })
                )
                .then(ClientCommands.literal("ignore")
                    .then(ClientCommands.argument("version", StringArgumentType.string())
                        .executes(context -> {
                            String version = StringArgumentType.getString(context, "version");
                            UpdateManager.ignoreVersion(version);
                            return 1;
                        })
                    )
                )
                .then(ClientCommands.literal("clearignore")
                    .executes(context -> {
                        UpdateManager.clearIgnoredVersion();
                        return 1;
                    })
                )
            )
            .then(ClientCommands.literal("partyFind")
                .then(ClientCommands.literal("checkKuudra")
                    .then(ClientCommands.argument("player", StringArgumentType.word()).suggests(playerSuggestor())
                        .executes(context -> {
                            String player = StringArgumentType.getString(context, "player");
                            KuudraPartyChecker.checkPlayerAsync(player);
                            return 1;
                        })
                    )
                )
                .then(ClientCommands.literal("kick")
                    .then(ClientCommands.argument("player", StringArgumentType.word()).suggests(playerSuggestor())
                        .executes(context -> {
                            String player = StringArgumentType.getString(context, "player");
                            KuudraPartyChecker.manualKickWithReason(player);
                            return 1;
                        })
                    )
                )
                .then(ClientCommands.literal("whitelist")
                    .then(ClientCommands.literal("add")
                        .then(ClientCommands.argument("player", StringArgumentType.word()).suggests(playerSuggestor())
                            .executes(context -> {
                                String player = StringArgumentType.getString(context, "player");
                                boolean added = KuudraPartyChecker.addWhitelist(player);
                                WishClient.sendLocalChatMessage(added
                                        ? "\u00A7aAdded \u00A7f" + player + " \u00A7ato Party Finder whitelist."
                                        : "\u00A7eCould not add \u00A7f" + player + " \u00A7e(invalid or already listed).");
                                return 1;
                            })
                        )
                    )
                    .then(ClientCommands.literal("remove")
                        .then(ClientCommands.argument("player", StringArgumentType.word()).suggests(whitelistSuggestor())
                            .executes(context -> {
                                String player = StringArgumentType.getString(context, "player");
                                boolean removed = KuudraPartyChecker.removeWhitelist(player);
                                WishClient.sendLocalChatMessage(removed
                                        ? "\u00A7cRemoved \u00A7f" + player + " \u00A7cfrom Party Finder whitelist."
                                        : "\u00A7ePlayer \u00A7f" + player + " \u00A7eis not on the whitelist.");
                                return 1;
                            })
                        )
                    )
                    .then(ClientCommands.literal("list")
                        .executes(context -> {
                            var list = KuudraPartyChecker.getWhitelist();
                            WishClient.sendLocalChatMessage(list.isEmpty()
                                    ? "\u00A77Party Finder whitelist is empty."
                                    : "\u00A7aParty Finder whitelist: \u00A7f" + String.join(", ", list));
                            return 1;
                        })
                    )
                )
            )
            .then(ClientCommands.literal("slayer")
                .then(ClientCommands.literal("carry")
                    .then(ClientCommands.argument("player", StringArgumentType.string()).suggests(playerSuggestor())
                        .then(ClientCommands.argument("amount", IntegerArgumentType.integer(1))
                            .executes(context -> {
                                if (!ModConfig.INSTANCE.enableSlayerCarry) {
                                    WishClient.sendLocalChatMessage("§c[Wish] Slayer Carry feature is disabled in config!");
                                    return 0;
                                }
                                String player = StringArgumentType.getString(context, "player");
                                int amount = IntegerArgumentType.getInteger(context, "amount");
                                SlayerCarryManager.setTrackedPlayer(player, amount);
                                return 1;
                            })
                        )
                    )
                )
                .then(ClientCommands.literal("stopcarry")
                    .executes(context -> {
                        SlayerCarryManager.stopTracking();
                        return 1;
                    })
                    .then(ClientCommands.argument("player", StringArgumentType.string()).suggests(playerSuggestor())
                        .executes(context -> {
                            String player = StringArgumentType.getString(context, "player");
                            SlayerCarryManager.stopTrackingPlayer(player);
                            return 1;
                        })
                    )
                )
            )
        );
    }

    private static SuggestionProvider<FabricClientCommandSource> playerSuggestor() {
        return (context, builder) -> {
            String remaining = builder.getRemainingLowerCase();
            Minecraft mc = Minecraft.getInstance();
            if (mc.getConnection() != null) {
                for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
                    String name = info.getProfile().name();
                    java.util.UUID id = info.getProfile().id();
                    if (name != null && id != null && id.version() == 4 && name.matches("^[a-zA-Z0-9_]{1,16}$")) {
                        if (remaining.isEmpty() || name.toLowerCase(java.util.Locale.ROOT).startsWith(remaining)) {
                            builder.suggest(name);
                        }
                    }
                }
            }
            return builder.buildFuture();
        };
    }

    private static SuggestionProvider<FabricClientCommandSource> whitelistSuggestor() {
        return (context, builder) -> {
            String remaining = builder.getRemainingLowerCase();
            for (String name : KuudraPartyChecker.getWhitelist()) {
                if (name != null && (remaining.isEmpty() || name.toLowerCase(java.util.Locale.ROOT).startsWith(remaining))) {
                    builder.suggest(name);
                }
            }
            return builder.buildFuture();
        };
    }

    private static int openModelScreen() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.getMainHandItem().isEmpty()) {
            WishClient.sendModelEmptyHandWarning();
            return 0;
        }
        String sbId = CustomModelManager.getSkyblockId(mc.player.getMainHandItem());
        if (sbId == null || sbId.isEmpty()) {
            WishClient.sendModelNoSkyblockIdWarning();
            return 0;
        }
        mc.execute(() -> mc.gui.setScreen(new WishModelScreen(mc.gui.screen())));
        return 1;
    }
}
