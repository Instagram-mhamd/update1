package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.NumberUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;

public final class BountyManager {

    private final SMPCorePlugin plugin;
    private final Map<UUID, Double> bounties = new HashMap<>();
    private File file;
    private FileConfiguration config;

    public BountyManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        file = new File(plugin.getDataFolder(), "data/bounties.yml");
        if (!file.exists()) {
            file.getParentFile().mkdirs();
            try {
                file.createNewFile();
            } catch (IOException ignored) {
            }
        }
        config = YamlConfiguration.loadConfiguration(file);
        bounties.clear();
        ConfigurationSection sec = config.getConfigurationSection("bounties");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                try {
                    double amount = sec.getDouble(key, 0.0);
                    if (amount > 0) {
                        bounties.put(UUID.fromString(key), amount);
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }

    public void save() {
        if (config == null || file == null) return;
        config.set("bounties", null);
        for (Map.Entry<UUID, Double> entry : bounties.entrySet()) {
            if (entry.getValue() > 0) {
                config.set("bounties." + entry.getKey(), entry.getValue());
            }
        }
        try {
            config.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save bounties.yml: " + e.getMessage());
        }
    }

    public double getBounty(UUID target) {
        return bounties.getOrDefault(target, 0.0);
    }

    public List<Map.Entry<UUID, Double>> getSortedBounties() {
        List<Map.Entry<UUID, Double>> list = new ArrayList<>(bounties.entrySet());
        list.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        return list;
    }

    public boolean placeBounty(Player placer, OfflinePlayer target, double amount) {
        double min = plugin.getConfig().getDouble("bounty.min-amount", 100.0);
        if (Double.isNaN(amount) || amount < min) {
            placer.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cأقل مكافأة مسموحة هي &e" + NumberUtil.formatMoney(min)));
            return false;
        }
        if (target == null || (!target.hasPlayedBefore() && !target.isOnline())) {
            placer.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cاللاعب غير موجود."));
            return false;
        }
        if (!plugin.getEconomyManager().withdraw(placer.getUniqueId(), amount)) {
            placer.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cرصيدك غير كافٍ لوضع هذه المكافأة."));
            return false;
        }

        double total = bounties.getOrDefault(target.getUniqueId(), 0.0) + amount;
        bounties.put(target.getUniqueId(), total);
        save();

        String targetName = target.getName() != null ? target.getName() : "Player";
        Bukkit.broadcast(ColorUtil.component(ColorUtil.PREFIX + "&cوضع اللاعب &f" + placer.getName()
                + " &cمكافأة قدرها &e" + NumberUtil.formatMoney(amount)
                + " &cعلى رأس &4" + targetName + " &7(الإجمالي: &e" + NumberUtil.formatMoney(total) + "&7)"));
        placer.playSound(placer.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.0f);
        return true;
    }

    public void claimBounty(Player victim, Player killer) {
        if (killer == null || killer.getUniqueId().equals(victim.getUniqueId())) return;
        Double amount = bounties.remove(victim.getUniqueId());
        if (amount == null || amount <= 0) return;
        save();

        plugin.getEconomyManager().deposit(killer.getUniqueId(), amount);
        killer.playSound(killer.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.1f);
        Bukkit.broadcast(ColorUtil.component(ColorUtil.PREFIX + "&6حصل اللاعب &a" + killer.getName()
                + " &6على مكافأة قتل &c" + victim.getName() + " &6بقيمة &e" + NumberUtil.formatMoney(amount) + "&6!"));
    }
}
