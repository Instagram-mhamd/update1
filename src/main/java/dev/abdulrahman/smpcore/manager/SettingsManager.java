package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class SettingsManager {

    public static final class PlayerSettings {
        public boolean acceptTpa = true;
        public boolean acceptTrade = true;
        public boolean acceptPrivateMessages = true;
        public boolean nightVision = false;
        public boolean showScoreboard = true;
    }

    private final SMPCorePlugin plugin;
    private final Map<UUID, PlayerSettings> map = new HashMap<>();
    private File file;
    private FileConfiguration config;

    public SettingsManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        file = new File(plugin.getDataFolder(), "data/settings.yml");
        if (!file.exists()) {
            file.getParentFile().mkdirs();
            try {
                file.createNewFile();
            } catch (IOException ignored) {
            }
        }
        config = YamlConfiguration.loadConfiguration(file);
        map.clear();
        ConfigurationSection sec = config.getConfigurationSection("players");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(key);
                    ConfigurationSection p = sec.getConfigurationSection(key);
                    if (p == null) continue;
                    PlayerSettings ps = new PlayerSettings();
                    ps.acceptTpa = p.getBoolean("tpa", true);
                    ps.acceptTrade = p.getBoolean("trade", true);
                    ps.acceptPrivateMessages = p.getBoolean("msg", true);
                    ps.nightVision = p.getBoolean("night-vision", false);
                    ps.showScoreboard = p.getBoolean("scoreboard", true);
                    map.put(uuid, ps);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }

    public void save() {
        if (config == null || file == null) return;
        config.set("players", null);
        for (Map.Entry<UUID, PlayerSettings> entry : map.entrySet()) {
            String base = "players." + entry.getKey() + ".";
            PlayerSettings ps = entry.getValue();
            config.set(base + "tpa", ps.acceptTpa);
            config.set(base + "trade", ps.acceptTrade);
            config.set(base + "msg", ps.acceptPrivateMessages);
            config.set(base + "night-vision", ps.nightVision);
            config.set(base + "scoreboard", ps.showScoreboard);
        }
        try {
            config.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save settings.yml: " + e.getMessage());
        }
    }

    public PlayerSettings get(UUID uuid) {
        return map.computeIfAbsent(uuid, k -> new PlayerSettings());
    }

    public void applyNightVision(Player player) {
        PlayerSettings ps = get(player.getUniqueId());
        if (ps.nightVision) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, Integer.MAX_VALUE, 0, false, false, false));
        } else {
            player.removePotionEffect(PotionEffectType.NIGHT_VISION);
        }
    }

    public void applyScoreboardState(Player player) {
        PlayerSettings ps = get(player.getUniqueId());
        if (ps.showScoreboard) {
            plugin.getScoreboardManager().updatePlayer(player);
        } else {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
    }
}
