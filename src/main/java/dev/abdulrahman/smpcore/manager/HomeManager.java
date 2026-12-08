package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.*;

public final class HomeManager {

    private final SMPCorePlugin plugin;
    private final Map<UUID, Map<String, Location>> homes = new HashMap<>();
    private final Map<UUID, BukkitTask> pendingTeleports = new HashMap<>();
    private File file;
    private FileConfiguration config;

    public HomeManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        file = new File(plugin.getDataFolder(), "data/homes.yml");
        if (!file.exists()) {
            file.getParentFile().mkdirs();
            try {
                file.createNewFile();
            } catch (IOException ignored) {
            }
        }
        config = YamlConfiguration.loadConfiguration(file);
        homes.clear();
        ConfigurationSection playersSec = config.getConfigurationSection("homes");
        if (playersSec != null) {
            for (String uuidStr : playersSec.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(uuidStr);
                    ConfigurationSection playerHomes = playersSec.getConfigurationSection(uuidStr);
                    if (playerHomes == null) continue;
                    Map<String, Location> map = new LinkedHashMap<>();
                    for (String homeKey : playerHomes.getKeys(false)) {
                        ConfigurationSection h = playerHomes.getConfigurationSection(homeKey);
                        if (h == null) continue;
                        String worldName = h.getString("world", "world");
                        World world = Bukkit.getWorld(worldName);
                        if (world == null) continue;
                        double x = h.getDouble("x");
                        double y = h.getDouble("y");
                        double z = h.getDouble("z");
                        float yaw = (float) h.getDouble("yaw");
                        float pitch = (float) h.getDouble("pitch");
                        map.put(homeKey.toLowerCase(Locale.ROOT), new Location(world, x, y, z, yaw, pitch));
                    }
                    homes.put(uuid, map);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }

    public void save() {
        if (config == null || file == null) return;
        config.set("homes", null);
        for (Map.Entry<UUID, Map<String, Location>> entry : homes.entrySet()) {
            for (Map.Entry<String, Location> h : entry.getValue().entrySet()) {
                Location loc = h.getValue();
                if (loc.getWorld() == null) continue;
                String base = "homes." + entry.getKey() + "." + h.getKey() + ".";
                config.set(base + "world", loc.getWorld().getName());
                config.set(base + "x", loc.getX());
                config.set(base + "y", loc.getY());
                config.set(base + "z", loc.getZ());
                config.set(base + "yaw", loc.getYaw());
                config.set(base + "pitch", loc.getPitch());
            }
        }
        try {
            config.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save homes.yml: " + e.getMessage());
        }
    }

    public Map<String, Location> getHomes(UUID uuid) {
        return homes.computeIfAbsent(uuid, k -> new LinkedHashMap<>());
    }

    public int getHomesCount(UUID uuid) {
        return getHomes(uuid).size();
    }

    public int getMaxHomes(UUID uuid) {
        return plugin.getRankManager().getRank(uuid).getHomesLimit();
    }

    public Location getSlotHome(UUID uuid, int slotNumberOneBased) {
        return getHomes(uuid).get("home" + slotNumberOneBased);
    }

    public boolean setSlotHome(UUID uuid, int slotNumberOneBased, Location location) {
        if (slotNumberOneBased < 1 || slotNumberOneBased > getMaxHomes(uuid)) {
            return false;
        }
        getHomes(uuid).put("home" + slotNumberOneBased, location.clone());
        save();
        return true;
    }

    public boolean deleteSlotHome(UUID uuid, int slotNumberOneBased) {
        Location removed = getHomes(uuid).remove("home" + slotNumberOneBased);
        if (removed != null) {
            save();
            return true;
        }
        return false;
    }

    public boolean setNamedHome(Player player, String name) {
        String key = name.toLowerCase(Locale.ROOT);
        Map<String, Location> map = getHomes(player.getUniqueId());
        int limit = getMaxHomes(player.getUniqueId());
        if (!map.containsKey(key) && map.size() >= limit) {
            return false;
        }
        map.put(key, player.getLocation().clone());
        save();
        return true;
    }

    public Location getNamedHome(UUID uuid, String name) {
        return getHomes(uuid).get(name.toLowerCase(Locale.ROOT));
    }

    public boolean deleteNamedHome(UUID uuid, String name) {
        Location removed = getHomes(uuid).remove(name.toLowerCase(Locale.ROOT));
        if (removed != null) {
            save();
            return true;
        }
        return false;
    }

    public void cancelPendingTeleport(UUID uuid) {
        BukkitTask task = pendingTeleports.remove(uuid);
        if (task != null) {
            task.cancel();
        }
    }

    public void startTeleportCountdown(Player player, Location target, String homeLabel) {
        UUID uuid = player.getUniqueId();
        cancelPendingTeleport(uuid);
        int delay = Math.max(1, plugin.getConfig().getInt("homes.teleport-delay-seconds", 3));
        Location startLoc = player.getLocation().clone();

        BukkitTask task = new BukkitRunnable() {
            int remainingTicks = delay * 20;
            int lastDisplayedSecond = -1;

            @Override
            public void run() {
                if (!player.isOnline()) {
                    pendingTeleports.remove(uuid);
                    cancel();
                    return;
                }

                Location current = player.getLocation();
                if (!Objects.equals(current.getWorld(), startLoc.getWorld())
                        || current.distanceSquared(startLoc) > 0.25) {
                    pendingTeleports.remove(uuid);
                    cancel();
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cتم إلغاء الانتقال إلى المنزل لأنك تحركت!"));
                    player.showTitle(Title.title(
                            ColorUtil.component("&c&lتم إلغاء الانتقال"),
                            ColorUtil.component("&7تحركت أثناء العد التنازلي"),
                            Title.Times.times(Duration.ZERO, Duration.ofSeconds(1), Duration.ofMillis(300))
                    ));
                    player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
                    return;
                }

                if (remainingTicks <= 0) {
                    pendingTeleports.remove(uuid);
                    cancel();
                    player.teleport(target);
                    player.playSound(target, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم نقلك بنجاح إلى &b" + homeLabel + "&a!"));
                    player.showTitle(Title.title(
                            ColorUtil.component("&a&lتم الانتقال!"),
                            ColorUtil.component("&b" + homeLabel),
                            Title.Times.times(Duration.ZERO, Duration.ofSeconds(1), Duration.ofMillis(300))
                    ));
                    return;
                }

                int sec = (int) Math.ceil(remainingTicks / 20.0);
                if (sec != lastDisplayedSecond) {
                    lastDisplayedSecond = sec;
                    player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.1f);
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&bجارٍ النقل إلى &f" + homeLabel + " &bخلال &e" + sec + " &bثوانٍ... لا تتحرك!"));
                    player.showTitle(Title.title(
                            ColorUtil.component("&b&l" + sec),
                            ColorUtil.component("&7جارٍ الانتقال إلى المنزل - لا تتحرك"),
                            Title.Times.times(Duration.ZERO, Duration.ofMillis(1100), Duration.ZERO)
                    ));
                }

                remainingTicks -= 4;
            }
        }.runTaskTimer(plugin, 0L, 4L);

        pendingTeleports.put(uuid, task);
    }
}
