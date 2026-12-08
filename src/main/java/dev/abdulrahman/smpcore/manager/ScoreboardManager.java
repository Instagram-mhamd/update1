package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.NumberUtil;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ScoreboardManager {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final SMPCorePlugin plugin;
    private BukkitTask task;

    public ScoreboardManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
        startTask();
    }

    private void startTask() {
        long interval = Math.max(10L, plugin.getConfig().getLong("scoreboard.update-interval-ticks", 20L));
        task = new BukkitRunnable() {
            @Override
            public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    updatePlayer(player);
                    updateTablist(player);
                }
            }
        }.runTaskTimer(plugin, 20L, interval);
    }

    public void shutdown() {
        if (task != null) task.cancel();
    }

    public void updatePlayer(Player player) {
        if (!plugin.getConfig().getBoolean("scoreboard.enabled", true)) return;
        if (!plugin.getSettingsManager().get(player.getUniqueId()).showScoreboard) {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
            return;
        }

        Scoreboard board = player.getScoreboard();
        if (board.equals(Bukkit.getScoreboardManager().getMainScoreboard())) {
            board = Bukkit.getScoreboardManager().getNewScoreboard();
            player.setScoreboard(board);
        }

        Component titleComponent = MM.deserialize("<gradient:#00f5d4:#00bbf9><bold>DEV ABDULRAHMAN</bold></gradient>");
        String cfgTitle = plugin.getConfig().getString("scoreboard.title", ColorUtil.DEV_SIGNATURE);
        if (cfgTitle != null && !cfgTitle.equals(ColorUtil.DEV_SIGNATURE)) {
            titleComponent = cfgTitle.contains("<") ? MM.deserialize(cfgTitle) : ColorUtil.component(cfgTitle);
        }

        Objective obj = board.getObjective("smp_board");
        if (obj == null) {
            obj = board.registerNewObjective("smp_board", Criteria.DUMMY, titleComponent);
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);
        } else {
            obj.displayName(titleComponent);
        }

        obj.numberFormat(NumberFormat.blank());

        RankManager.Rank rank = plugin.getRankManager().getRank(player.getUniqueId());
        String balance = NumberUtil.formatMoney(plugin.getEconomyManager().getBalance(player.getUniqueId()));
        int kills = player.getStatistic(Statistic.PLAYER_KILLS);
        int deaths = player.getStatistic(Statistic.DEATHS);
        int visibleOnline = countVisiblePlayers(player);
        TeamManager.Team team = plugin.getTeamManager().getTeamByPlayer(player.getUniqueId());
        String teamName = team != null ? team.getName() : "None";
        String homes = plugin.getHomeManager().getHomesCount(player.getUniqueId()) + "/" + rank.getHomesLimit();
        boolean isStaff = plugin.isAdminOrOwner(player);

        List<Component> lines = new ArrayList<>();
        lines.add(MM.deserialize("<#3a4b5c><st>                  </st>"));
        lines.add(MM.deserialize("<#72efdd>Player: <white>" + escapeMiniMessage(player.getName())));
        lines.add(MM.deserialize("<#72efdd>Rank: " + formatStyledRankBadge(rank)));
        lines.add(MM.deserialize("<#72efdd>Balance: <#57cc99><bold>" + escapeMiniMessage(balance) + "</bold>"));
        lines.add(MM.deserialize("<#72efdd>K/D: <#ff6b6b>" + kills + " <#6c757d>/ <#adb5bd>" + deaths));
        lines.add(MM.deserialize("<#72efdd>Team: <white>" + escapeMiniMessage(teamName) + " <#6c757d>| <#72efdd>Homes: <white>" + homes));
        lines.add(MM.deserialize("<#72efdd>Online: <white>" + visibleOnline));
        if (isStaff) {
            lines.add(MM.deserialize("<#ffd166>RAM: <white>" + escapeMiniMessage(getRamString())));
        }
        lines.add(MM.deserialize("<#3a4b5c><st>                   </st>"));

        for (String entry : board.getEntries()) {
            board.resetScores(entry);
        }

        int score = lines.size();
        for (int i = 0; i < lines.size(); i++) {
            String teamKey = "line_" + i;
            org.bukkit.scoreboard.Team sbTeam = board.getTeam(teamKey);
            if (sbTeam == null) {
                sbTeam = board.registerNewTeam(teamKey);
            }
            String entry = "\u00A7" + Integer.toHexString(i % 16) + "\u00A7r";
            if (!sbTeam.hasEntry(entry)) {
                sbTeam.addEntry(entry);
            }
            sbTeam.prefix(lines.get(i));
            obj.getScore(entry).setScore(score--);
        }
    }

    public void updateTablist(Player player) {
        if (!plugin.getConfig().getBoolean("tablist.enabled", true)) return;

        RankManager.Rank rank = plugin.getRankManager().getRank(player.getUniqueId());
        TeamManager.Team team = plugin.getTeamManager().getTeamByPlayer(player.getUniqueId());
        String teamName = team != null ? team.getName() : "None";
        int visibleOnline = countVisiblePlayers(player);
        int ping = player.getPing();
        boolean isStaff = plugin.isAdminOrOwner(player);
        String ram = isStaff ? getRamString() : null;

        List<String> headerLines = plugin.getConfig().getStringList("tablist.header");
        List<String> footerLines = plugin.getConfig().getStringList("tablist.footer");

        Component header = buildLines(headerLines, rank, teamName, visibleOnline, ping, ram);
        Component footer = buildLines(footerLines, rank, teamName, visibleOnline, ping, ram);

        player.sendPlayerListHeaderAndFooter(header, footer);
        player.playerListName(ColorUtil.component(rank.getPillPrefix() + rank.getTabColor() + player.getName()));
    }

    private int countVisiblePlayers(Player viewer) {
        int count = 0;
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (viewer.canSee(other)) {
                count++;
            }
        }
        return count;
    }

    private String formatStyledRankBadge(RankManager.Rank rank) {
        String id = rank.getId().toLowerCase(Locale.ROOT);
        return switch (id) {
            case "owner" -> "<gradient:#ff595e:#ffca3a><bold>OWNER</bold></gradient>";
            case "admin" -> "<gradient:#ff4d6d:#c9184a><bold>ADMIN</bold></gradient>";
            case "mvp" -> "<gradient:#4cc9f0:#4361ee><bold>MVP</bold></gradient>";
            case "vip" -> "<gradient:#06d6a0:#00b4d8><bold>VIP</bold></gradient>";
            default -> "<#ced4da><bold>" + escapeMiniMessage(rank.getId().toUpperCase(Locale.ROOT)) + "</bold>";
        };
    }

    private static String escapeMiniMessage(String input) {
        if (input == null) return "";
        return input.replace("<", "").replace(">", "");
    }

    private String getRamString() {
        Runtime rt = Runtime.getRuntime();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
        long maxMb = rt.maxMemory() / (1024L * 1024L);
        return usedMb + "MB / " + maxMb + "MB";
    }

    private Component buildLines(List<String> rawLines, RankManager.Rank rank, String teamName,
                                 int online, int ping, String ram) {
        Component result = Component.empty();
        for (int i = 0; i < rawLines.size(); i++) {
            String raw = rawLines.get(i);
            String line = raw
                    .replace("%online%", String.valueOf(online))
                    .replace("%ping%", String.valueOf(ping))
                    .replace("%rank%", ColorUtil.strip(rank.getDisplayName()))
                    .replace("%team%", teamName);
            if (ram != null) {
                line = line.replace("%ram%", ram);
            } else {
                line = line.replace(" &8| &bRAM: &f%ram%", "").replace("%ram%", "-");
            }
            result = result.append(ColorUtil.component(line));
            if (i < rawLines.size() - 1) {
                result = result.append(Component.newline());
            }
        }
        return result;
    }
}
