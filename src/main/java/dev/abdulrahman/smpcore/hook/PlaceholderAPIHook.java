package dev.abdulrahman.smpcore.hook;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.manager.RankManager;
import dev.abdulrahman.smpcore.manager.TeamManager;
import dev.abdulrahman.smpcore.util.NumberUtil;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

public final class PlaceholderAPIHook extends PlaceholderExpansion {

    private final SMPCorePlugin plugin;

    public PlaceholderAPIHook(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override public @NotNull String getIdentifier() { return "smp"; }
    @Override public @NotNull String getAuthor() { return "DEV ABDULRAHMAN"; }
    @Override public @NotNull String getVersion() { return "1.0.0"; }
    @Override public boolean persist() { return true; }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null) return "";
        return switch (params.toLowerCase()) {
            case "balance", "money" -> NumberUtil.formatMoney(plugin.getEconomyManager().getBalance(player.getUniqueId()));
            case "rank" -> plugin.getRankManager().getRank(player.getUniqueId()).getId();
            case "rank_prefix" -> plugin.getRankManager().getRank(player.getUniqueId()).getPillPrefix();
            case "team" -> {
                TeamManager.Team t = plugin.getTeamManager().getTeamByPlayer(player.getUniqueId());
                yield t != null ? t.getName() : "None";
            }
            case "homes" -> String.valueOf(plugin.getHomeManager().getHomesCount(player.getUniqueId()));
            case "bounty" -> NumberUtil.formatMoney(plugin.getBountyManager().getBounty(player.getUniqueId()));
            default -> {
                RankManager.Rank r = plugin.getRankManager().getRank(player.getUniqueId());
                yield params.equalsIgnoreCase("homes_limit") ? String.valueOf(r.getHomesLimit()) : null;
            }
        };
    }
}
