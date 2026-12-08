package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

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
            try {
                file.createNewFile();
            } catch (IOException ignored) {
            }
        }
        config = YamlConfiguration.loadConfiguration(file);
        balances.clear();
        ConfigurationSection sec = config.getConfigurationSection("balances");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                try {
                    balances.put(UUID.fromString(key), sec.getDouble(key, getStartingBalance()));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }

    public void save() {
        if (config == null || file == null) return;
        config.set("balances", null);
        for (Map.Entry<UUID, Double> entry : balances.entrySet()) {
            config.set("balances." + entry.getKey(), entry.getValue());
        }
        try {
            config.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save economy.yml: " + e.getMessage());
        }
    }

    public double getStartingBalance() {
        return plugin.getConfig().getDouble("economy.starting-balance", 1000.0);
    }

    public boolean hasAccount(UUID uuid) {
        return balances.containsKey(uuid);
    }

    public void createAccount(UUID uuid) {
        if (!balances.containsKey(uuid)) {
            balances.put(uuid, getStartingBalance());
        }
    }

    public double getBalance(UUID uuid) {
        return balances.computeIfAbsent(uuid, k -> getStartingBalance());
    }

    public boolean has(UUID uuid, double amount) {
        if (amount < 0) return false;
        return getBalance(uuid) >= amount;
    }

    public void setBalance(UUID uuid, double amount) {
        balances.put(uuid, Math.max(0.0, amount));
    }

    public void deposit(UUID uuid, double amount) {
        if (amount <= 0) return;
        setBalance(uuid, getBalance(uuid) + amount);
    }

    public boolean withdraw(UUID uuid, double amount) {
        if (amount < 0) return false;
        double current = getBalance(uuid);
        if (current < amount) return false;
        setBalance(uuid, current - amount);
        return true;
    }

    public OfflinePlayer findPlayerByName(String name) {
        if (name == null || name.isBlank()) return null;
        var online = Bukkit.getPlayerExact(name);
        if (online != null) return online;
        for (OfflinePlayer offline : Bukkit.getOfflinePlayers()) {
            if (offline.getName() != null && offline.getName().equalsIgnoreCase(name)) {
                return offline;
            }
        }
        return Bukkit.getOfflinePlayer(name);
    }
}
