package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;

public final class HomeManager {

    private final SMPCorePlugin plugin;
    private final Map<UUID, Map<String, Location>> homes = new HashMap<>();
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
            try { file.createNewFile(); } catch (IOException ignored) {}
        }
        config = YamlConfiguration.loadConfiguration(file);
        homes.clear();
        ConfigurationSection sec = config.getConfigurationSection("homes");
        if (sec != null) {
            for (String uuidStr : sec.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(uuidStr);
                    ConfigurationSection hSec = sec.getConfigurationSection(uuidStr);
                    if (hSec == null) continue;
                    Map<String, Location> map = new LinkedHashMap<>();
                    for (String name : hSec.getKeys(false)) {
                        ConfigurationSection l = hSec.getConfigurationSection(name);
                        if (l == null) continue;
                        World w = Bukkit.getWorld(l.getString("world", "world"));
                        if (w == null) continue;
                        map.put(name.toLowerCase(Locale.ROOT), new Location(
                                w, l.getDouble("x"), l.getDouble("y"), l.getDouble("z"),
                                (float) l.getDouble("yaw"), (float) l.getDouble("pitch")
                        ));
                    }
                    homes.put(uuid, map);
                } catch (IllegalArgumentException ignored) {}
            }
        }
    }

    public void save() {
        if (config == null || file == null) return;
        config.set("homes", null);
        for (Map.Entry<UUID, Map<String, Location>> e : homes.entrySet()) {
            for (Map.Entry<String, Location> h : e.getValue().entrySet()) {
                Location loc = h.getValue();
                if (loc.getWorld() == null) continue;
                String base = "homes." + e.getKey() + "." + h.getKey() + ".";
                config.set(base + "world", loc.getWorld().getName());
                config.set(base + "x", loc.getX());
                config.set(base + "y", loc.getY());
                config.set(base + "z", loc.getZ());
                config.set(base + "yaw", loc.getYaw());
                config.set(base + "pitch", loc.getPitch());
            }
        }
        try { config.save(file); } catch (IOException ignored) {}
    }

    public Map<String, Location> getHomes(UUID uuid) {
        return homes.getOrDefault(uuid, Collections.emptyMap());
    }

    public int getHomesCount(UUID uuid) {
        return getHomes(uuid).size();
    }

    public boolean setHome(Player player, String rawName) {
        String name = rawName == null ? "" : rawName.trim().toLowerCase(Locale.ROOT);
        if (name.isEmpty()) return false;
        Map<String, Location> map = homes.computeIfAbsent(player.getUniqueId(), k -> new LinkedHashMap<>());
        int limit = plugin.getRankManager().getRank(player.getUniqueId()).getHomesLimit();
        if (!map.containsKey(name) && map.size() >= limit) {
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cوصلت للحد الأقصى للمنازل (&e" + limit + "&c)."));
            return false;
        }
        map.put(name, player.getLocation().clone());
        save();
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.2f);
        player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم حفظ المنزل &b" + name + "&a."));
        return true;
    }

    public void teleportHome(Player player, String rawName) {
        String name = rawName == null ? "" : rawName.trim().toLowerCase(Locale.ROOT);
        Location loc = getHomes(player.getUniqueId()).get(name);
        if (loc == null) {
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cالمنزل غير موجود."));
            return;
        }
        player.teleport(loc);
        player.playSound(loc, Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 1.1f);
        player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم نقلك إلى المنزل &b" + name + "&a."));
    }

    public void deleteHome(Player player, String rawName) {
        String name = rawName == null ? "" : rawName.trim().toLowerCase(Locale.ROOT);
        Map<String, Location> map = homes.get(player.getUniqueId());
        if (map != null && map.remove(name) != null) {
            save();
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eتم حذف المنزل &f" + name + "&e."));
        } else {
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cالمنزل غير موجود."));
        }
    }
}
