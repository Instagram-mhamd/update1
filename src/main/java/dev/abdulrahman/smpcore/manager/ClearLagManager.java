package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ClearLagManager {

    private static final Pattern DURATION_PATTERN = Pattern.compile("^(\\d+)([smh]?)$");

    private final SMPCorePlugin plugin;
    private BukkitTask task;
    private int secondsRemaining;

    public ClearLagManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
        start();
    }

    public boolean isEnabled() {
        return plugin.getConfig().getBoolean("clearlag.enabled", false);
    }

    public int getIntervalSeconds() {
        return Math.max(5, plugin.getConfig().getInt("clearlag.interval-seconds", 300));
    }

    public int getSecondsRemaining() {
        return secondsRemaining;
    }

    public void setEnabledAndSave(boolean enabled) {
        plugin.getConfig().set("clearlag.enabled", enabled);
        plugin.saveConfig();
        restart();
    }

    public int parseDurationSeconds(String raw) {
        if (raw == null) return -1;
        Matcher m = DURATION_PATTERN.matcher(raw.trim().toLowerCase(Locale.ROOT));
        if (!m.matches()) return -1;
        long val = Long.parseLong(m.group(1));
        if (val <= 0) return -1;
        String unit = m.group(2);
        long seconds = switch (unit) {
            case "h" -> val * 3600L;
            case "m" -> val * 60L;
            default -> val;
        };
        if (seconds < 5 || seconds > 86400L * 7L) return -1;
        return (int) seconds;
    }

    public void setCustomIntervalAndRestart(int seconds) {
        plugin.getConfig().set("clearlag.enabled", true);
        plugin.getConfig().set("clearlag.interval-seconds", seconds);
        plugin.saveConfig();
        restart();
    }

    public void restart() {
        shutdown();
        start();
    }

    public void start() {
        if (!isEnabled()) {
            secondsRemaining = getIntervalSeconds();
            return;
        }
        int interval = getIntervalSeconds();
        secondsRemaining = interval;

        task = new BukkitRunnable() {
            @Override
            public void run() {
                if (secondsRemaining <= 0) {
                    clearGroundItems();
                    secondsRemaining = interval;
                    return;
                }
                secondsRemaining--;
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    public int clearGroundItems() {
        int count = 0;
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (entity instanceof Item item && item.customName() == null) {
                    item.remove();
                    count++;
                }
            }
        }
        return count;
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }
}
