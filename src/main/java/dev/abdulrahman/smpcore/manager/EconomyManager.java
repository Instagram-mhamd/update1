package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;

public final class EconomyManager {

    private final SMPCorePlugin plugin;
    private final Map<UUID, Double> balances = new HashMap<>();
    private File file;
    private FileConfiguration config;

    public EconomyManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        file = new File(plugin.getDataFolder(), "data/economy.yml");
        if (!file.exists()) {
            file.getParentFile().mkdirs();
            try { file.createNewFile(); } catch (IOException ignored) {}
        }
        config = YamlConfiguration.loadConfiguration(file);
        balances.clear();
        ConfigurationSection sec = config.getConfigurationSection("balances");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                try {
                    balances.put(UUID.fromString(key), sec.getDouble(key, 0.0));
                } catch (IllegalArgumentException ignored) {}
            }
        }
    }

    public void save() {
        if (config == null || file == null) return;
        config.set("balances", null);
        for (Map.Entry<UUID, Double> e : balances.entrySet()) {
            config.set("balances." + e.getKey(), e.getValue());
        }
        try { config.save(file); } catch (IOException ignored) {}
    }

    public double getBalance(UUID uuid) {
        return balances.computeIfAbsent(uuid, k -> plugin.getConfig().getDouble("economy.starting-balance", 1000.0));
    }

    public void setBalance(UUID uuid, double amount) {
        balances.put(uuid, Math.max(0.0, amount));
        save();
    }

    public void deposit(UUID uuid, double amount) {
        if (amount <= 0) return;
        setBalance(uuid, getBalance(uuid) + amount);
    }

    public boolean withdraw(UUID uuid, double amount) {
        if (amount < 0) return false;
        double cur = getBalance(uuid);
        if (cur < amount) return false;
        setBalance(uuid, cur - amount);
        return true;
    }

    public OfflinePlayer findPlayerByName(String name) {
        if (name == null || name.isBlank()) return null;
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) return online;
        for (OfflinePlayer op : Bukkit.getOfflinePlayers()) {
            if (op.getName() != null && op.getName().equalsIgnoreCase(name)) return op;
        }
        return null;
    }
}
