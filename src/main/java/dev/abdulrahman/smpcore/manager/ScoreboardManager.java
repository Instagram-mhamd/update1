package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.NumberUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.*;

import java.util.*;

public final class ScoreboardManager {

    private static final String[] ENTRIES = {
            "§0", "§1", "§2", "§3", "§4", "§5", "§6", "§7",
            "§8", "§9", "§a", "§b", "§c", "§d", "§e", "§f"
    };

    private final SMPCorePlugin plugin;
    private final MiniMessage mm = MiniMessage.miniMessage();
    private BukkitTask task;

    public ScoreboardManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
        start();
    }

    private void start() {
        long interval = Math.max(10L, plugin.getConfig().getLong("scoreboard.update-interval-ticks", 20L));
        task = new BukkitRunnable() {
            @Override
            public void run() {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (plugin.getSettingsManager().get(p.getUniqueId()).showScoreboard) {
                        updatePlayer(p);
                    }
                    updateTablist(p);
                }
            }
        }.runTaskTimer(plugin, 20L, interval);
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

        Objective obj = board.getObjective("smpcore");
        Component title = mm.deserialize("<gradient:#00f5d4:#00bbf9><bold>DEV ABDULRAHMAN</bold></gradient>");
        if (obj == null) {
            obj = board.registerNewObjective("smpcore", Criteria.DUMMY, title);
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);
        } else {
            obj.displayName(title);
        }

        RankManager.Rank rank = plugin.getRankManager().getRank(player.getUniqueId());
        double bal = plugin.getEconomyManager().getBalance(player.getUniqueId());
        int kills = player.getStatistic(Statistic.PLAYER_KILLS);
        int deaths = player.getStatistic(Statistic.DEATHS);
        int visibleOnline = 0;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!plugin.getAdminManager().isVanished(p.getUniqueId()) || plugin.isAdminOrOwner(player)) {
                visibleOnline++;
            }
        }

        List<Component> lines = new ArrayList<>();
        lines.add(mm.deserialize("<dark_gray>▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬"));
        lines.add(mm.deserialize("<gray>اللاعب: <aqua><bold>" + player.getName() + "</bold></aqua>"));
        lines.add(mm.deserialize("<gray>الرتبة: " + formatBoldRank(rank.getId())));
        lines.add(mm.deserialize("<gray>الرصيد: <green><bold>" + NumberUtil.formatMoney(bal) + "</bold></green>"));
        lines.add(mm.deserialize("<gray>القتل/الموت: <red>" + kills + "</red><dark_gray>/</dark_gray><white>" + deaths + "</white>"));
        lines.add(mm.deserialize("<gray>المتصلون: <aqua>" + visibleOnline + "</aqua>"));

        if (plugin.isAdminOrOwner(player)) {
            Runtime rt = Runtime.getRuntime();
            long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
            long maxMb = rt.maxMemory() / (1024L * 1024L);
            lines.add(mm.deserialize("<gold>RAM: <yellow>" + usedMb + "MB <dark_gray>/</dark_gray> <white>" + maxMb + "MB"));
        }

        lines.add(mm.deserialize("<dark_gray>▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬ "));
        lines.add(mm.deserialize("<gradient:#38bdf8:#818cf8>" + plugin.getConfig().getString("server-ip", "play.smp.net") + "</gradient>"));

        int maxLines = Math.min(lines.size(), ENTRIES.length);
        for (int i = maxLines; i < ENTRIES.length; i++) {
            board.resetScores(ENTRIES[i]);
        }

        for (int i = 0; i < maxLines; i++) {
            int score = maxLines - i;
            String entry = ENTRIES[i];
            Team team = board.getTeam("line_" + i);
            if (team == null) {
                team = board.registerNewTeam("line_" + i);
                team.addEntry(entry);
            }
            team.prefix(lines.get(i));
            obj.getScore(entry).setScore(score);
        }
    }

    private String formatBoldRank(String rankId) {
        return switch (rankId.toLowerCase(Locale.ROOT)) {
            case "owner" -> "<dark_gray>▌</dark_gray><gradient:#f59e0b:#fde047><bold> OWNER </bold></gradient><dark_gray>▐</dark_gray>";
            case "admin" -> "<dark_gray>▌</dark_gray><gradient:#ef4444:#f97316><bold> ADMIN </bold></gradient><dark_gray>▐</dark_gray>";
            case "mvp" -> "<blue>▌</blue><aqua><bold> MVP </bold></aqua><blue>▐</blue>";
            case "vip" -> "<dark_aqua>▌</dark_aqua><green><bold> VIP </bold></green><dark_aqua>▐</dark_aqua>";
            default -> "<dark_gray>▌</dark_gray><gray><bold> MEMBER </bold></gray><dark_gray>▐</dark_gray>";
        };
    }

    public void updateTablist(Player player) {
        if (!plugin.getConfig().getBoolean("tablist.enabled", true)) return;
        RankManager.Rank rank = plugin.getRankManager().getRank(player.getUniqueId());
        TeamManager.Team team = plugin.getTeamManager().getTeamByPlayer(player.getUniqueId());
        String teamName = team != null ? team.getName() : "None";
        player.sendPlayerListHeaderAndFooter(
                ColorUtil.component("\n&b&lDEV ABDULRAHMAN\n&7Survival SMP\n"),
                ColorUtil.component("\n&bOnline: &f" + Bukkit.getOnlinePlayers().size()
                        + " &8| &bPing: &f" + player.getPing() + "ms\n&bRank: "
                        + rank.getPillPrefix() + " &8| &bTeam: &f" + teamName + "\n")
        );
    }

    public void shutdown() {
        if (task != null) task.cancel();
    }
}
