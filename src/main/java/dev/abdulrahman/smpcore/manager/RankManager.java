package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.*;

public final class RankManager {

    public static final class Rank {
        private final String id;
        private final int weight;
        private final String displayName;
        private final String pillPrefix;
        private final int homesLimit;
        private final int tradeSlots;
        private final double upgradeCost;
        private final Material material;

        public Rank(String id, int weight, String displayName, String pillPrefix, int homesLimit, int tradeSlots, double upgradeCost, Material material) {
            this.id = id;
            this.weight = weight;
            this.displayName = displayName;
            this.pillPrefix = pillPrefix;
            this.homesLimit = homesLimit;
            this.tradeSlots = tradeSlots;
            this.upgradeCost = upgradeCost;
            this.material = material;
        }

        public String getId() { return id; }
        public int getWeight() { return weight; }
        public String getDisplayName() { return displayName; }
        public String getPillPrefix() { return pillPrefix; }
        public int getHomesLimit() { return homesLimit; }
        public int getTradeSlots() { return tradeSlots; }
        public double getUpgradeCost() { return upgradeCost; }
        public Material getMaterial() { return material; }
    }

    private final SMPCorePlugin plugin;
    private final Map<String, Rank> ranks = new LinkedHashMap<>();
    private final Map<UUID, String> playerRanks = new HashMap<>();
    private String defaultRankId = "Member";
    private File dataFile;
    private FileConfiguration dataConfig;

    public RankManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        File cfgFile = new File(plugin.getDataFolder(), "ranks.yml");
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(cfgFile);
        ranks.clear();
        defaultRankId = cfg.getString("default-rank", "Member");
        ConfigurationSection sec = cfg.getConfigurationSection("ranks");
        if (sec != null) {
            for (String id : sec.getKeys(false)) {
                ConfigurationSection r = sec.getConfigurationSection(id);
                if (r == null) continue;
                Material mat = Material.matchMaterial(r.getString("material", "IRON_INGOT"));
                if (mat == null) mat = Material.IRON_INGOT;
                ranks.put(id.toLowerCase(Locale.ROOT), new Rank(
                        id,
                        r.getInt("weight", 1),
                        r.getString("display-name", id),
                        r.getString("pill-prefix", "&7" + id + " "),
                        r.getInt("homes-limit", 2),
                        r.getInt("trade-slots", 3),
                        r.getDouble("upgrade-cost", -1.0),
                        mat
                ));
            }
        }
        if (ranks.isEmpty()) {
            ranks.put("member", new Rank("Member", 1, "&7Member", "&7▌&8&l MEMBER &7▐ ", 2, 3, 0.0, Material.IRON_INGOT));
        }

        dataFile = new File(plugin.getDataFolder(), "data/ranks.yml");
        if (!dataFile.exists()) {
            dataFile.getParentFile().mkdirs();
            try { dataFile.createNewFile(); } catch (IOException ignored) {}
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
        playerRanks.clear();
        ConfigurationSection pSec = dataConfig.getConfigurationSection("players");
        if (pSec != null) {
            for (String uuidStr : pSec.getKeys(false)) {
                try {
                    playerRanks.put(UUID.fromString(uuidStr), pSec.getString(uuidStr, defaultRankId));
                } catch (IllegalArgumentException ignored) {}
            }
        }
    }

    public void save() {
        if (dataConfig == null || dataFile == null) return;
        dataConfig.set("players", null);
        for (Map.Entry<UUID, String> e : playerRanks.entrySet()) {
            dataConfig.set("players." + e.getKey(), e.getValue());
        }
        try { dataConfig.save(dataFile); } catch (IOException ignored) {}
    }

    public Rank getRank(UUID uuid) {
        String id = playerRanks.getOrDefault(uuid, defaultRankId);
        Rank found = ranks.get(id.toLowerCase(Locale.ROOT));
        if (found != null) return found;
        return ranks.values().iterator().next();
    }

    public Rank getRankByName(String name) {
        if (name == null) return null;
        return ranks.get(name.toLowerCase(Locale.ROOT));
    }

    public Collection<Rank> getAllRanks() {
        return ranks.values();
    }

    public void setRank(UUID uuid, String rankId) {
        Rank r = getRankByName(rankId);
        if (r != null) {
            playerRanks.put(uuid, r.getId());
            save();
        }
    }
}
