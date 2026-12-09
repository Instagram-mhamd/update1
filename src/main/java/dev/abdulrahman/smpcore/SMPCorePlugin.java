package dev.abdulrahman.smpcore;

import dev.abdulrahman.smpcore.command.CoreCommands;
import dev.abdulrahman.smpcore.feature.SellFixTool;
import dev.abdulrahman.smpcore.gui.AnvilPromptManager;
import dev.abdulrahman.smpcore.gui.GuiManager;
import dev.abdulrahman.smpcore.gui.SecretNetworkRanksGui;
import dev.abdulrahman.smpcore.hook.PlaceholderAPIHook;
import dev.abdulrahman.smpcore.hook.VaultEconomyHook;
import dev.abdulrahman.smpcore.listener.PlayerCoreListener;
import dev.abdulrahman.smpcore.manager.*;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class SMPCorePlugin extends JavaPlugin {

    private RankManager rankManager;
    private EconomyManager economyManager;
    private SettingsManager settingsManager;
    private HomeManager homeManager;
    private TradeManager tradeManager;
    private BountyManager bountyManager;
    private ShopManager shopManager;
    private AuctionManager auctionManager;
    private TeamManager teamManager;
    private SpawnerManager spawnerManager;
    private TeleportManager teleportManager;
    private ScoreboardManager scoreboardManager;
    private ClearLagManager clearLagManager;
    private AdminManager adminManager;
    private ProxyRankMessenger proxyRankMessenger;

    private GuiManager guiManager;
    private AnvilPromptManager anvilPromptManager;
    private SecretNetworkRanksGui secretNetworkRanksGui;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        saveResourceIfMissing("ranks.yml");
        saveResourceIfMissing("shops.yml");

        this.rankManager = new RankManager(this);
        this.economyManager = new EconomyManager(this);
        this.settingsManager = new SettingsManager(this);
        this.homeManager = new HomeManager(this);
        this.tradeManager = new TradeManager(this);
        this.bountyManager = new BountyManager(this);
        this.shopManager = new ShopManager(this);
        this.auctionManager = new AuctionManager(this);
        this.teamManager = new TeamManager(this);
        this.spawnerManager = new SpawnerManager(this);
        this.teleportManager = new TeleportManager(this);
        this.scoreboardManager = new ScoreboardManager(this);
        this.clearLagManager = new ClearLagManager(this);
        this.adminManager = new AdminManager(this);
        this.proxyRankMessenger = new ProxyRankMessenger(this);
        this.proxyRankMessenger.register();

        this.guiManager = new GuiManager(this);
        this.anvilPromptManager = new AnvilPromptManager(this);
        this.secretNetworkRanksGui = new SecretNetworkRanksGui(this);

        var pm = Bukkit.getPluginManager();
        pm.registerEvents(guiManager, this);
        pm.registerEvents(anvilPromptManager, this);
        pm.registerEvents(new PlayerCoreListener(this), this);

        SellFixTool sellFixTool = new SellFixTool(this);
        pm.registerEvents(sellFixTool, this);
        var sellFixCmd = getCommand("sellfix");
        if (sellFixCmd != null) {
            sellFixCmd.setExecutor(sellFixTool);
            sellFixCmd.setTabCompleter(sellFixTool);
        }

        new CoreCommands(this).registerAll();

        new VaultEconomyHook(this).register();
        if (pm.getPlugin("PlaceholderAPI") != null) {
            new PlaceholderAPIHook(this).register();
            getLogger().info("Registered PlaceholderAPI expansion (%smp_*%).");
        }

        getLogger().info("DEV ABDULRAHMAN SMP Core enabled successfully.");
    }

    @Override
    public void onDisable() {
        if (tradeManager != null) tradeManager.shutdownAll();
        if (spawnerManager != null) spawnerManager.shutdown();
        if (scoreboardManager != null) scoreboardManager.shutdown();
        if (clearLagManager != null) clearLagManager.shutdown();
        if (proxyRankMessenger != null) proxyRankMessenger.unregister();

        if (economyManager != null) economyManager.save();
        if (rankManager != null) rankManager.save();
        if (settingsManager != null) settingsManager.save();
        if (homeManager != null) homeManager.save();
        if (bountyManager != null) bountyManager.save();
        if (auctionManager != null) auctionManager.save();
        if (teamManager != null) teamManager.save();
    }

    public void reloadCoreConfigs() {
        reloadConfig();
        rankManager.load();
        shopManager.load();
        clearLagManager.restart();
        for (Player online : Bukkit.getOnlinePlayers()) {
            scoreboardManager.updatePlayer(online);
            scoreboardManager.updateTablist(online);
        }
    }

    public boolean isOwnerOrOp(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            return true;
        }
        if (player.isOp()) {
            return true;
        }
        String rankId = rankManager.getRank(player.getUniqueId()).getId();
        return rankId.equalsIgnoreCase("Owner");
    }

    public boolean isAdminOrOwner(Player player) {
        if (isOwnerOrOp(player)) {
            return true;
        }
        if (player.hasPermission("ultimatesmp.admin.core")) {
            return true;
        }
        String rankId = rankManager.getRank(player.getUniqueId()).getId();
        return rankId.equalsIgnoreCase("Admin") || rankId.equalsIgnoreCase("Owner");
    }

    /**
     * Strict staff hierarchy: 3 = Owner / OP, 2 = Admin, 1 = Normal Player.
     */
    public int getHierarchyLevel(Player player) {
        if (player == null) return 1;
        if (isOwnerOrOp(player)) return 3;
        if (isAdminOrOwner(player)) return 2;
        return 1;
    }

    public int getHierarchyLevel(OfflinePlayer player) {
        if (player == null) return 1;
        if (player.isOnline() && player.getPlayer() != null) {
            return getHierarchyLevel(player.getPlayer());
        }
        if (player.isOp()) return 3;
        String rankId = rankManager.getRank(player.getUniqueId()).getId();
        if (rankId.equalsIgnoreCase("Owner")) return 3;
        if (rankId.equalsIgnoreCase("Admin")) return 2;
        return 1;
    }

    private void saveResourceIfMissing(String name) {
        if (!new java.io.File(getDataFolder(), name).exists()) {
            saveResource(name, false);
        }
    }

    public RankManager getRankManager() { return rankManager; }
    public EconomyManager getEconomyManager() { return economyManager; }
    public SettingsManager getSettingsManager() { return settingsManager; }
    public HomeManager getHomeManager() { return homeManager; }
    public TradeManager getTradeManager() { return tradeManager; }
    public BountyManager getBountyManager() { return bountyManager; }
    public ShopManager getShopManager() { return shopManager; }
    public AuctionManager getAuctionManager() { return auctionManager; }
    public TeamManager getTeamManager() { return teamManager; }
    public SpawnerManager getSpawnerManager() { return spawnerManager; }
    public TeleportManager getTeleportManager() { return teleportManager; }
    public ScoreboardManager getScoreboardManager() { return scoreboardManager; }
    public ClearLagManager getClearLagManager() { return clearLagManager; }
    public AdminManager getAdminManager() { return adminManager; }
    public ProxyRankMessenger getProxyRankMessenger() { return proxyRankMessenger; }
    public GuiManager getGuiManager() { return guiManager; }
    public AnvilPromptManager getAnvilPromptManager() { return anvilPromptManager; }
    public SecretNetworkRanksGui getSecretNetworkRanksGui() { return secretNetworkRanksGui; }
}
