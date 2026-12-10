package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import java.lang.reflect.Method;

import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class RankManager {

    public static final class Rank {
        private final String id;
        private final int weight;
        private final String displayName;
        private final String pillPrefix;
        private final String tabColor;
        private final int homesLimit;
        private final int tradeSlots;
        private final double upgradeCost;
        private final String permission;
        private final Material material;

        public Rank(String id, int weight, String displayName, String pillPrefix, String tabColor,
                    int homesLimit, int tradeSlots, double upgradeCost, String permission, Material material) {
            this.id = id;
            this.weight = weight;
            this.displayName = displayName;
            this.pillPrefix = pillPrefix;
            this.tabColor = tabColor;
            this.homesLimit = homesLimit;
            this.tradeSlots = tradeSlots;
            this.upgradeCost = upgradeCost;
            this.permission = permission;
            this.material = material;
        }

        public String getId() { return id; }
        public int getWeight() { return weight; }
        public String getDisplayName() { return displayName; }
        public String getPillPrefix() { return pillPrefix; }
        public String getTabColor() { return tabColor; }
        public int getHomesLimit() { return homesLimit; }
        public int getTradeSlots() { return tradeSlots; }
        public double getUpgradeCost() { return upgradeCost; }
        public String getPermission() { return permission; }
        public Material getMaterial() { return material; }
    }

    private final SMPCorePlugin plugin;
    private final Map<String, Rank> ranks = new LinkedHashMap<>();
    private final Map<UUID, String> playerRanks = new ConcurrentHashMap<>();
    private String defaultRankId = "Member";
    private long lastResetEpoch = 0L;

    private File ranksFile;
    private FileConfiguration ranksConfig;
    private File dataFile;
    private FileConfiguration dataConfig;

    public RankManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        ranksFile = new File(plugin.getDataFolder(), "ranks.yml");
        if (!ranksFile.exists()) {
            plugin.saveResource("ranks.yml", false);
        }
        ranksConfig = YamlConfiguration.loadConfiguration(ranksFile);
        defaultRankId = ranksConfig.getString("default-rank", "Member");

        ranks.clear();
        ConfigurationSection sec = ranksConfig.getConfigurationSection("ranks");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                ConfigurationSection r = sec.getConfigurationSection(key);
                if (r == null) continue;
                int weight = r.getInt("weight", 1);
                String displayName = r.getString("display-name", "&7" + key);
                String pillPrefix = r.getString("pill-prefix", "&7▌&8&l " + key.toUpperCase(Locale.ROOT) + " &7▐ ");
                String tabColor = r.getString("tab-color", "&7");
                int homesLimit = r.getInt("homes-limit", 2);
                int tradeSlots = Math.max(1, Math.min(12, r.getInt("trade-slots", 3)));
                double upgradeCost = r.getDouble("upgrade-cost", -1.0);
                String permission = r.getString("permission", "");
                Material mat = Material.matchMaterial(r.getString("material", "IRON_INGOT"));
                if (mat == null) mat = Material.IRON_INGOT;

                ranks.put(key.toLowerCase(Locale.ROOT),
                        new Rank(key, weight, displayName, pillPrefix, tabColor, homesLimit, tradeSlots, upgradeCost, permission, mat));
            }
        }

        dataFile = new File(plugin.getDataFolder(), "data/ranks-data.yml");
        if (!dataFile.exists()) {
            dataFile.getParentFile().mkdirs();
            try {
                dataFile.createNewFile();
            } catch (IOException ignored) {
            }
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
        lastResetEpoch = dataConfig.getLong("reset-epoch", 0L);
        playerRanks.clear();
        ConfigurationSection playersSec = dataConfig.getConfigurationSection("players");
        if (playersSec != null) {
            for (String uuidStr : playersSec.getKeys(false)) {
                try {
                    playerRanks.put(UUID.fromString(uuidStr), playersSec.getString(uuidStr, defaultRankId));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }

        if (isMysqlEnabled()) {
            initMysqlAndSyncAllAsync();
        }
    }

    public void save() {
        if (dataConfig == null || dataFile == null) return;
        dataConfig.set("reset-epoch", lastResetEpoch);
        dataConfig.set("players", null);
        for (Map.Entry<UUID, String> entry : playerRanks.entrySet()) {
            dataConfig.set("players." + entry.getKey(), entry.getValue());
        }
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save ranks-data.yml: " + e.getMessage());
        }
    }

    public Rank getRank(UUID uuid) {
        String assigned = playerRanks.get(uuid);
        if (assigned != null) {
            Rank r = ranks.get(assigned.toLowerCase(Locale.ROOT));
            if (r != null) return r;
        }
        // OP never auto-grants a rank; ranks are only assigned explicitly via the hidden 5-click + password panel.
        Rank def = ranks.get(defaultRankId.toLowerCase(Locale.ROOT));
        if (def != null) return def;
        return ranks.values().stream().findFirst()
                .orElse(new Rank("Member", 1, "&7Member", "&7▌&8&l MEMBER &7▐ ", "&7", 2, 3, 0.0, "", Material.IRON_INGOT));
    }

    public Rank getRankByName(String name) {
        if (name == null) return null;
        return ranks.get(name.toLowerCase(Locale.ROOT));
    }

    private UUID resolveLocalUuid(UUID uuid, String playerName) {
        if (playerName != null && !playerName.isBlank()) {
            Player exact = Bukkit.getPlayerExact(playerName);
            if (exact != null) return exact.getUniqueId();
            OfflinePlayer off = plugin.getEconomyManager().findPlayerByName(playerName);
            if (off != null && (off.hasPlayedBefore() || off.isOnline())) {
                return off.getUniqueId();
            }
        }
        if (uuid != null && (uuid.getMostSignificantBits() != 0L || uuid.getLeastSignificantBits() != 0L)) {
            return uuid;
        }
        return null;
    }

    private String resolvePlayerName(UUID uuid, String hint) {
        if (hint != null && !hint.isBlank()) return hint;
        if (uuid == null) return "";
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) return online.getName();
        OfflinePlayer off = Bukkit.getOfflinePlayer(uuid);
        return off.getName() != null ? off.getName() : "";
    }

    private void checkEpoch(long remoteEpoch) {
        if (remoteEpoch > lastResetEpoch) {
            lastResetEpoch = remoteEpoch;
            playerRanks.clear();
            save();
            for (Player online : Bukkit.getOnlinePlayers()) {
                plugin.getScoreboardManager().updatePlayer(online);
                plugin.getScoreboardManager().updateTablist(online);
            }
            mirrorResetAllToNetworkRanks(remoteEpoch);
        }
    }

    public void setRank(UUID uuid, String rankId) {
        Rank r = getRankByName(rankId);
        if (r == null) return;
        String name = resolvePlayerName(uuid, "");
        if (r.getId().equalsIgnoreCase(defaultRankId)) {
            playerRanks.remove(uuid);
        } else {
            playerRanks.put(uuid, r.getId());
        }
        save();
        Player online = Bukkit.getPlayer(uuid);
        if (online != null && online.isOnline()) {
            plugin.getScoreboardManager().updatePlayer(online);
            plugin.getScoreboardManager().updateTablist(online);
        }
        mirrorSetToNetworkRanks(uuid, name, r.getId());
        if (isMysqlEnabled()) {
            pushRankToMysqlAsync(uuid, r.getId());
        }
        if (isProxySyncEnabled() && plugin.getProxyRankMessenger() != null) {
            if (r.getId().equalsIgnoreCase(defaultRankId)) {
                plugin.getProxyRankMessenger().pushReset(uuid, name);
            } else {
                plugin.getProxyRankMessenger().pushRank(uuid, name, r.getId());
            }
        }
    }

    public void resetRank(UUID uuid) {
        if (uuid == null) return;
        String name = resolvePlayerName(uuid, "");
        playerRanks.remove(uuid);
        save();
        Player online = Bukkit.getPlayer(uuid);
        if (online != null && online.isOnline()) {
            plugin.getScoreboardManager().updatePlayer(online);
            plugin.getScoreboardManager().updateTablist(online);
        }
        mirrorSetToNetworkRanks(uuid, name, defaultRankId);
        if (isProxySyncEnabled() && plugin.getProxyRankMessenger() != null) {
            plugin.getProxyRankMessenger().pushReset(uuid, name);
        }
    }

    public void resetAllRanks() {
        lastResetEpoch = Math.max(lastResetEpoch + 1L, System.currentTimeMillis());
        playerRanks.clear();
        save();
        for (Player online : Bukkit.getOnlinePlayers()) {
            plugin.getScoreboardManager().updatePlayer(online);
            plugin.getScoreboardManager().updateTablist(online);
        }
        mirrorResetAllToNetworkRanks(lastResetEpoch);
        if (isProxySyncEnabled() && plugin.getProxyRankMessenger() != null) {
            plugin.getProxyRankMessenger().pushResetAll();
        }
    }

    public void applySyncedRank(UUID uuid, String playerName, String rankId, long epoch) {
        checkEpoch(epoch);
        Rank r = getRankByName(rankId);
        UUID local = resolveLocalUuid(uuid, playerName);
        if (r == null || local == null) return;
        if (r.getId().equalsIgnoreCase(defaultRankId)) {
            applySyncedReset(local, playerName, epoch);
            return;
        }
        String prev = playerRanks.put(local, r.getId());
        if (!r.getId().equalsIgnoreCase(prev)) {
            save();
        }
        mirrorSetToNetworkRanks(local, playerName, r.getId());
        Player online = Bukkit.getPlayer(local);
        if (online != null && online.isOnline()) {
            plugin.getScoreboardManager().updatePlayer(online);
            plugin.getScoreboardManager().updateTablist(online);
        }
    }

    public void applySyncedReset(UUID uuid, String playerName, long epoch) {
        checkEpoch(epoch);
        UUID local = resolveLocalUuid(uuid, playerName);
        if (local == null) return;
        if (playerRanks.remove(local) != null) {
            save();
        }
        mirrorSetToNetworkRanks(local, playerName, defaultRankId);
        Player online = Bukkit.getPlayer(local);
        if (online != null && online.isOnline()) {
            plugin.getScoreboardManager().updatePlayer(online);
            plugin.getScoreboardManager().updateTablist(online);
        }
    }

    public void applySyncedNone(UUID uuid, String playerName, long epoch) {
        checkEpoch(epoch);
        UUID local = resolveLocalUuid(uuid, playerName);
        if (local == null) return;
        if (playerRanks.remove(local) != null) {
            save();
        }
        mirrorSetToNetworkRanks(local, playerName, defaultRankId);
        Player online = Bukkit.getPlayer(local);
        if (online != null && online.isOnline()) {
            plugin.getScoreboardManager().updatePlayer(online);
            plugin.getScoreboardManager().updateTablist(online);
        }
    }

    public void applySyncedResetAll(long epoch) {
        if (epoch > lastResetEpoch) {
            lastResetEpoch = epoch;
        }
        playerRanks.clear();
        save();
        mirrorResetAllToNetworkRanks(lastResetEpoch);
        for (Player online : Bukkit.getOnlinePlayers()) {
            plugin.getScoreboardManager().updatePlayer(online);
            plugin.getScoreboardManager().updateTablist(online);
        }
    }

    public void mirrorFromNetworkRanks(UUID uuid, String playerName, String rankId) {
        UUID local = resolveLocalUuid(uuid, playerName);
        if (local == null) return;
        if (rankId == null || rankId.equalsIgnoreCase(defaultRankId)) {
            if (playerRanks.remove(local) != null) save();
        } else {
            Rank r = getRankByName(rankId);
            if (r != null) {
                playerRanks.put(local, r.getId());
                save();
            }
        }
        Player online = Bukkit.getPlayer(local);
        if (online != null && online.isOnline()) {
            plugin.getScoreboardManager().updatePlayer(online);
            plugin.getScoreboardManager().updateTablist(online);
        }
    }

    public void mirrorResetAllFromNetworkRanks(long epoch) {
        if (epoch > lastResetEpoch) lastResetEpoch = epoch;
        playerRanks.clear();
        save();
        for (Player online : Bukkit.getOnlinePlayers()) {
            plugin.getScoreboardManager().updatePlayer(online);
            plugin.getScoreboardManager().updateTablist(online);
        }
    }

    private void mirrorSetToNetworkRanks(UUID uuid, String name, String rankId) {
        try {
            Plugin nr = Bukkit.getPluginManager().getPlugin("NetworkRanks");
            if (nr == null || !nr.isEnabled()) return;
            Object svc = nr.getClass().getMethod("getRankService").invoke(nr);
            if (svc == null) return;
            Method m = svc.getClass().getMethod("mirrorFromSMPCore", UUID.class, String.class, String.class);
            m.invoke(svc, uuid, name, rankId);
        } catch (Throwable ignored) {
        }
    }

    private void mirrorResetAllToNetworkRanks(long epoch) {
        try {
            Plugin nr = Bukkit.getPluginManager().getPlugin("NetworkRanks");
            if (nr == null || !nr.isEnabled()) return;
            Object svc = nr.getClass().getMethod("getRankService").invoke(nr);
            if (svc == null) return;
            Method m = svc.getClass().getMethod("mirrorResetAllFromSMPCore", long.class);
            m.invoke(svc, epoch);
        } catch (Throwable ignored) {
        }
    }

    public int syncAllToProxy(Player carrier) {
        int count = 0;
        if (!isProxySyncEnabled() || plugin.getProxyRankMessenger() == null) return 0;
        for (Map.Entry<UUID, String> entry : playerRanks.entrySet()) {
            UUID uuid = entry.getKey();
            String rankId = entry.getValue();
            String name = resolvePlayerName(uuid, "");
            plugin.getProxyRankMessenger().pushRank(uuid, name, rankId);
            if (!name.isBlank()) {
                plugin.getProxyRankMessenger().pushRankByName(carrier, name, rankId);
            }
            count++;
        }
        return count;
    }

    public boolean isProxySyncEnabled() {
        return plugin.getConfig().getBoolean("ranks-sync.proxy.enabled", true);
    }

    public Collection<Rank> getAllRanks() {
        List<Rank> sorted = new ArrayList<>(ranks.values());
        sorted.sort(Comparator.comparingInt(Rank::getWeight));
        return sorted;
    }

    public Rank getRequiredRankForTradeSlot(int slotIndexZeroBased) {
        int neededSlots = slotIndexZeroBased + 1;
        return getAllRanks().stream()
                .filter(r -> r.getTradeSlots() >= neededSlots)
                .findFirst()
                .orElse(null);
    }

    public boolean isMysqlEnabled() {
        return plugin.getConfig().getBoolean("ranks-sync.mysql.enabled", false);
    }

    private String getMysqlTable() {
        String raw = plugin.getConfig().getString("ranks-sync.mysql.table", "smp_player_ranks");
        String cleaned = raw.replaceAll("[^a-zA-Z0-9_]", "");
        return cleaned.isEmpty() ? "smp_player_ranks" : cleaned;
    }

    private Connection openMysqlConnection() throws SQLException {
        String host = plugin.getConfig().getString("ranks-sync.mysql.host", "127.0.0.1");
        int port = plugin.getConfig().getInt("ranks-sync.mysql.port", 3306);
        String db = plugin.getConfig().getString("ranks-sync.mysql.database", "smpcore");
        String user = plugin.getConfig().getString("ranks-sync.mysql.username", "root");
        String pass = plugin.getConfig().getString("ranks-sync.mysql.password", "");
        boolean useSsl = plugin.getConfig().getBoolean("ranks-sync.mysql.use-ssl", false);
        String url = "jdbc:mysql://" + host + ":" + port + "/" + db
                + "?useSSL=" + useSsl + "&autoReconnect=true&characterEncoding=utf8";
        return DriverManager.getConnection(url, user, pass);
    }

    private void initMysqlAndSyncAllAsync() {
        String table = getMysqlTable();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try (Connection conn = openMysqlConnection();
                 Statement st = conn.createStatement()) {
                st.executeUpdate("CREATE TABLE IF NOT EXISTS `" + table + "` ("
                        + "`uuid` VARCHAR(36) PRIMARY KEY, "
                        + "`rank_id` VARCHAR(64) NOT NULL, "
                        + "`updated_at` BIGINT NOT NULL"
                        + ")");
                try (ResultSet rs = st.executeQuery("SELECT `uuid`, `rank_id` FROM `" + table + "`")) {
                    while (rs.next()) {
                        try {
                            UUID uuid = UUID.fromString(rs.getString("uuid"));
                            String rankId = rs.getString("rank_id");
                            if (rankId != null && getRankByName(rankId) != null) {
                                playerRanks.put(uuid, rankId);
                            }
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                }
                Bukkit.getScheduler().runTask(plugin, () -> {
                    for (Player online : Bukkit.getOnlinePlayers()) {
                        plugin.getScoreboardManager().updatePlayer(online);
                        plugin.getScoreboardManager().updateTablist(online);
                    }
                });
            } catch (Throwable ex) {
                plugin.getLogger().warning("MySQL Rank Sync error (falling back to local ranks-data.yml): " + ex.getMessage());
            }
        });
    }

    private void pushRankToMysqlAsync(UUID uuid, String rankId) {
        String table = getMysqlTable();
        long now = System.currentTimeMillis();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            String sql = "INSERT INTO `" + table + "` (`uuid`, `rank_id`, `updated_at`) VALUES (?, ?, ?) "
                    + "ON DUPLICATE KEY UPDATE `rank_id` = VALUES(`rank_id`), `updated_at` = VALUES(`updated_at`)";
            try (Connection conn = openMysqlConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, uuid.toString());
                ps.setString(2, rankId);
                ps.setLong(3, now);
                ps.executeUpdate();
            } catch (Throwable ex) {
                plugin.getLogger().warning("Failed to push rank sync to MySQL: " + ex.getMessage());
            }
        });
    }

    public void syncPlayerFromDatabaseAsync(Player player) {
        if (!isMysqlEnabled() || player == null) return;
        UUID uuid = player.getUniqueId();
        String table = getMysqlTable();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            String sql = "SELECT `rank_id` FROM `" + table + "` WHERE `uuid` = ? LIMIT 1";
            try (Connection conn = openMysqlConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, uuid.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String remoteRank = rs.getString("rank_id");
                        Rank parsed = getRankByName(remoteRank);
                        if (parsed != null) {
                            playerRanks.put(uuid, parsed.getId());
                            Bukkit.getScheduler().runTask(plugin, () -> {
                                if (player.isOnline()) {
                                    plugin.getScoreboardManager().updatePlayer(player);
                                    plugin.getScoreboardManager().updateTablist(player);
                                }
                            });
                        }
                    }
                }
            } catch (Throwable ex) {
                plugin.getLogger().warning("Failed to fetch player rank from MySQL: " + ex.getMessage());
            }
        });
    }
}
