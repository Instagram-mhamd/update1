package dev.abdulrahman.smpcore.hook;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.manager.TeamManager;
import dev.abdulrahman.smpcore.util.NumberUtil;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class PlaceholderAPIHook extends PlaceholderExpansion {

    private final SMPCorePlugin plugin;

    public PlaceholderAPIHook(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "smp";
    }

    @Override
    public @NotNull String getAuthor() {
        return "DEV ABDULRAHMAN";
    }

    @Override
    public @NotNull String getVersion() {
        return "1.0.0";
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null) return "";
        return switch (params.toLowerCase()) {
            case "balance" -> NumberUtil.formatCompact(plugin.getEconomyManager().getBalance(player.getUniqueId()));
            case "balance_formatted" -> NumberUtil.formatMoney(plugin.getEconomyManager().getBalance(player.getUniqueId()));
            case "balance_raw" -> String.valueOf((long) plugin.getEconomyManager().getBalance(player.getUniqueId()));
            case "rank" -> plugin.getRankManager().getRank(player.getUniqueId()).getDisplayName();
            case "rank_pill" -> plugin.getRankManager().getRank(player.getUniqueId()).getPillPrefix();
            case "homes" -> String.valueOf(plugin.getHomeManager().getHomesCount(player.getUniqueId()));
            case "homes_max" -> String.valueOf(plugin.getRankManager().getRank(player.getUniqueId()).getHomesLimit());
            case "bounty" -> NumberUtil.formatCompact(plugin.getBountyManager().getBounty(player.getUniqueId()));
            case "team" -> {
                TeamManager.Team team = plugin.getTeamManager().getTeamByPlayer(player.getUniqueId());
                yield team != null ? team.getName() : "None";
            }
            default -> null;
        };
    }
}
