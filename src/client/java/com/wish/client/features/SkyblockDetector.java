package com.wish.client.features;

import net.minecraft.client.Minecraft;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.PlayerScoreEntry;
import com.wish.client.config.ModConfig;

public class SkyblockDetector {

    public static boolean isInSkyblock = false;
    public static boolean isInDungeon = false;
    public static boolean isInF7OrM7 = false;
    public static volatile boolean isInKuudra = false;
    public static boolean isInCrystalHollows = false;
    public static boolean isInCrystalNucleus = false;
    public static boolean isInPrecursorCity = false;
    public static boolean isInPrecursorZone = false;
    public static boolean isInIsland = false;
    private static int tickCounter = 0;

    public static void onClientTick(Minecraft mc) {
        tickCounter++;

        if (tickCounter >= 2) {
            tickCounter = 0;
            updateStatus(mc);
        }
    }

    public static void reset() {
        isInSkyblock = false;
        isInDungeon = false;
        isInF7OrM7 = false;
        isInKuudra = false;
        isInCrystalHollows = false;
        isInCrystalNucleus = false;
        isInPrecursorCity = false;
        isInPrecursorZone = false;
        isInIsland = false;
    }

    private static final java.util.regex.Pattern F7_M7_PATTERN = java.util.regex.Pattern.compile(".*\\b(f7|m7)\\b.*");

    public static String stripColorCodes(String input) {
        if (input == null || input.isEmpty()) return "";
        input = input.replace('\u00A0', ' ');
        if (input.indexOf('§') == -1) return input;
        StringBuilder sb = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c == '§' && i + 1 < input.length()) {
                i++;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static void updateStatus(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            reset();
            return;
        }

        boolean newSkyblock = false;
        boolean newDungeon = false;
        boolean newF7M7 = false;
        boolean newKuudra = false;
        boolean newCrystalHollows = false;
        boolean newCrystalNucleus = false;
        boolean newPrecursorCity = false;
        boolean newPrecursorZone = false;
        boolean newIsland = false;

        if (ModConfig.INSTANCE.alwaysInM7F7) {
            newSkyblock = true;
            newDungeon = true;
            newF7M7 = true;
        } else {
            Scoreboard scoreboard = mc.level.getScoreboard();
            if (scoreboard != null) {
                Objective objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
                if (objective != null) {
                    String title = objective.getDisplayName().getString();
                    String cleanTitle = stripColorCodes(title);
                    if (cleanTitle.contains("SKYBLOCK") || cleanTitle.contains("SKIBLOCK")) {
                        newSkyblock = true;
                        boolean foundDungeonTimer = false;

                        for (PlayerScoreEntry entry : scoreboard.listPlayerScores(objective)) {
                            String owner = entry.owner();
                            String displayText = entry.display() != null ? entry.display().getString() : "";

                            PlayerTeam team = scoreboard.getPlayersTeam(owner);
                            String prefix = team != null ? team.getPlayerPrefix().getString() : "";
                            String suffix = team != null ? team.getPlayerSuffix().getString() : "";

                            String fullLine = prefix + owner + suffix + displayText;
                            String cleanLine = stripColorCodes(fullLine);

                            if (com.wish.client.features.DungeonLagTracker.checkScoreboardLine(cleanLine)) {
                                foundDungeonTimer = true;
                            }

                            String lower = cleanLine.toLowerCase();

                            if (lower.contains("your island") || lower.contains("private island")
                                    || lower.contains("votre île") || lower.contains("votre ile")
                                    || lower.contains("île privée") || lower.contains("ile privee")
                                    || lower.contains("'s island") || lower.contains("’s island")
                                    || ((lower.contains("⏣") || lower.contains("area:") || lower.contains("zone:"))
                                        && (lower.contains("island") || lower.contains("île") || lower.contains("ile")))) {
                                if (!lower.contains("farming island")) {
                                    newIsland = true;
                                }
                            }

                            if (lower.contains("crystal hollows") || lower.contains("precursor")
                                    || lower.contains("goblin holdout") || lower.contains("mithril deposits")
                                    || lower.contains("crystal nucleus") || lower.contains("magma fields")
                                    || lower.contains("mines of divan") || lower.contains("jungle")) {
                                newCrystalHollows = true;
                            }
                            if (lower.contains("crystal nucleus")) {
                                newCrystalNucleus = true;
                                newCrystalHollows = true;
                            }
                            if (lower.contains("precursor")) {
                                newPrecursorZone = true;
                                newCrystalHollows = true;
                            }
                            if (lower.contains("precursor city") || lower.contains("lost precursor city")) {
                                newPrecursorCity = true;
                                newPrecursorZone = true;
                                newCrystalHollows = true;
                            }

                            if (lower.contains("catacombs") ||
                                lower.contains("the catacombs") ||
                                lower.contains("dungeon cleared") ||
                                lower.contains("cleared:") ||
                                lower.contains("crypts:") ||
                                lower.contains("secrets found:") ||
                                lower.contains("alive dragons") ||
                                lower.contains("wither door") ||
                                lower.contains("blood door")) {
                                newDungeon = true;
                            }

                            if (KuudraManager.isKuudraScoreboardLine(lower)) {
                                newKuudra = true;
                                KuudraLagTracker.onScoreboardPhaseLine(lower);
                                KuudraKeyTracker.onScoreboardLine(lower);
                            }

                            if (lower.contains("(f7)") || lower.contains("(m7)") ||
                                lower.contains("floor vii") ||
                                lower.contains("floor 7") ||
                                F7_M7_PATTERN.matcher(lower).matches() ||
                                lower.contains("alive dragons")) {
                                newF7M7 = true;
                            }
                        }

                        com.wish.client.features.DungeonLagTracker.onScoreboardParsed(foundDungeonTimer);

                        if ((!newIsland || !newKuudra) && newSkyblock && mc.player != null && mc.player.connection != null) {
                            try {
                                for (net.minecraft.client.multiplayer.PlayerInfo info : mc.player.connection.getOnlinePlayers()) {
                                    if (info != null && info.getTabListDisplayName() != null) {
                                        String tabText = stripColorCodes(info.getTabListDisplayName().getString()).toLowerCase();
                                        if (!newIsland && (tabText.contains("private island") || tabText.contains("your island")
                                                || tabText.contains("votre île") || tabText.contains("île privée")
                                                || ((tabText.contains("area:") || tabText.contains("zone:")) && tabText.contains("island")))) {
                                            newIsland = true;
                                        }
                                        if (!newKuudra && KuudraManager.isKuudraTabLine(tabText)) {
                                            newKuudra = true;
                                        }
                                        if (newIsland && newKuudra) {
                                            break;
                                        }
                                    }
                                }
                            } catch (Exception ignored) {}
                        }

                        if (newF7M7) {
                            newDungeon = true;
                        }

                        if (!newDungeon) {
                            newF7M7 = false;
                        }
                    }
                }
            }
        }

        if (newCrystalNucleus) {
            newPrecursorCity = false;
            newPrecursorZone = false;
        }

        if (newDungeon || newCrystalHollows || newKuudra) {
            newIsland = false;
        }

        isInSkyblock = newSkyblock;
        isInDungeon = newDungeon;
        isInCrystalHollows = newCrystalHollows;
        isInCrystalNucleus = newCrystalNucleus;
        isInPrecursorCity = newPrecursorCity;
        isInPrecursorZone = newPrecursorZone;
        isInIsland = newIsland;

        if (!newDungeon) {
            com.wish.client.features.DungeonLagTracker.forceEndRun();
        }
        if (!newKuudra) {
            KuudraLagTracker.reset();
            KuudraKeyTracker.onLeaveKuudra();
        }

        boolean needsChunkReload = false;
        if (newF7M7 != isInF7OrM7) {
            isInF7OrM7 = newF7M7;
            needsChunkReload = true;
        }
        if (newKuudra != isInKuudra) {
            isInKuudra = newKuudra;
            if (KuudraManager.shouldReloadOnZoneChange()) {
                needsChunkReload = true;
            }
        }
        if (needsChunkReload && mc.levelExtractor != null) {
            mc.levelExtractor.allChanged();
        }
    }
}
