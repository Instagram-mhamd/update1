package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.Collections;
import java.util.Locale;

public final class ClearLagManager {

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

    public void start() {
        shutdown();
        if (!isEnabled()) return;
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

    public void restart() {
        start();
    }

    public void setEnabledAndSave(boolean enabled) {
        plugin.getConfig().set("clearlag.enabled", enabled);
        plugin.getConfig().set("clearlag.warn-at-seconds", Collections.emptyList());
        plugin.saveConfig();
        restart();
    }

    public void setCustomIntervalAndRestart(int seconds) {
        int safe = Math.max(5, seconds);
        plugin.getConfig().set("clearlag.enabled", true);
        plugin.getConfig().set("clearlag.interval-seconds", safe);
        plugin.getConfig().set("clearlag.warn-at-seconds", Collections.emptyList());
        plugin.saveConfig();
        restart();
    }

    /**
     * Parses duration tokens such as "60s", "15m", "1h" into seconds.
     * Returns -1 if invalid or below 5 seconds.
     */
    public static int parseDurationSeconds(String raw) {
        if (raw == null) return -1;
        String clean = raw.trim().toLowerCase(Locale.ROOT);
        if (clean.isEmpty()) return -1;

        long multiplier = 1L;
        if (clean.endsWith("s")) {
            clean = clean.substring(0, clean.length() - 1).trim();
            multiplier = 1L;
        } else if (clean.endsWith("m")) {
            clean = clean.substring(0, clean.length() - 1).trim();
            multiplier = 60L;
        } else if (clean.endsWith("h")) {
            clean = clean.substring(0, clean.length() - 1).trim();
            multiplier = 3600L;
        }

        try {
            long val = Long.parseLong(clean);
            long total = val * multiplier;
            if (total < 5L || total > Integer.MAX_VALUE) {
                return -1;
            }
            return (int) total;
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    public static String formatDuration(int seconds) {
        if (seconds >= 3600 && seconds % 3600 == 0) {
            return (seconds / 3600) + "h";
        }
        if (seconds >= 60 && seconds % 60 == 0) {
            return (seconds / 60) + "m";
        }
        return seconds + "s";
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
