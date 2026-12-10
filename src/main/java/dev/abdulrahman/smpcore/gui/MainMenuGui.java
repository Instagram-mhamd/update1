package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.manager.RankManager;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import dev.abdulrahman.smpcore.util.NumberUtil;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

public final class MainMenuGui {

    private final SMPCorePlugin plugin;

    public MainMenuGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, boolean recordHistory) {
        plugin.getSecretNetworkRanksGui().resetClicks(player.getUniqueId());
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(54, MenuTheme.guiTitle("&bالقائمة الرئيسية"), holder);
        holder.setAnyTopClickHandler(e -> plugin.getSecretNetworkRanksGui().resetClicks(player.getUniqueId()));

        RankManager.Rank rank = plugin.getRankManager().getRank(player.getUniqueId());
        double balance = plugin.getEconomyManager().getBalance(player.getUniqueId());

        // Player info card
        inv.setItem(4, new ItemBuilder(Material.PLAYER_HEAD)
                .skullOwner(player)
                .name("&b&l" + player.getName())
                .lore(
                        "&7الرتبة: " + rank.getPillPrefix(),
                        "&7الرصيد: &a" + NumberUtil.formatMoney(balance),
                        "&7المنازل: &e" + plugin.getHomeManager().getHomesCount(player.getUniqueId()) + "/" + rank.getHomesLimit()
                )
                .build());

        // Homes
        inv.setItem(19, new ItemBuilder(Material.RED_BED)
                .name("&b&lالمنازل (Homes)")
                .lore("&7حفظ والانتقال إلى منازلك", "&eاضغط للفتح")
                .build());
        holder.getClickHandlers().put(19, e -> new HomesGui(plugin).open(player, 0, true));

        // Trade
        int reqCount = plugin.getTradeManager().getIncomingRequests(player.getUniqueId()).size();
        inv.setItem(20, new ItemBuilder(Material.EMERALD)
                .name("&a&lالمقايضة (Trade)")
                .lore("&7مقايضة الأغراض والأموال بأمان", "&7طلبات واردة: &e" + reqCount, "&eاضغط للفتح")
                .build());
        holder.getClickHandlers().put(20, e -> TradeGui.openMain(plugin, player, true));

        // Shop
        inv.setItem(21, new ItemBuilder(Material.CHEST)
                .name("&3&lالمتجر (Shop)")
                .lore("&7شراء البلوكات والمعادن والأدوات", "&eاضغط للفتح")
                .build());
        holder.getClickHandlers().put(21, e -> new ShopGui(plugin).openCategories(player, true));

        // Quick Sell
        inv.setItem(22, new ItemBuilder(Material.GOLD_INGOT)
                .name("&6&lالبيع السريع (Sell)")
                .lore("&7ضع الأغراض في الصندوق وبعها فوراً", "&eاضغط للفتح")
                .build());
        holder.getClickHandlers().put(22, e -> new SellGui(plugin).open(player, true));

        // Auction House
        inv.setItem(23, new ItemBuilder(Material.DIAMOND)
                .name("&b&lالمزاد المفتوح (Auction House)")
                .lore("&7بيع وشراء أغراض اللاعبين", "&eاضغط للفتح")
                .build());
        holder.getClickHandlers().put(23, e -> new AuctionGui(plugin).open(player, "", 0, false, true));

        // Bounty
        inv.setItem(24, new ItemBuilder(Material.DIAMOND_SWORD)
                .name("&c&lالمطلوبين (Bounties)")
                .lore("&7ضع مكافأة على رأس خصومك", "&eاضغط للفتح")
                .hideFlags()
                .build());
        holder.getClickHandlers().put(24, e -> new BountyGui(plugin).open(player, 0, true));

        // Teams
        inv.setItem(25, new ItemBuilder(Material.SHIELD)
                .name("&9&lالتيمات (Teams)")
                .lore("&7أنشئ تيمك وادعُ أصدقاءك", "&eاضغط للفتح")
                .hideFlags()
                .build());
        holder.getClickHandlers().put(25, e -> new TeamGui(plugin).open(player, true));

        // RTP
        inv.setItem(29, new ItemBuilder(Material.ENDER_PEARL)
                .name("&3&lالنقل العشوائي (RTP)")
                .lore("&7انتقل لمكان عشوائي في أي عالم", "&eاضغط للفتح")
                .build());
        holder.getClickHandlers().put(29, e -> new RtpGui(plugin).open(player, true));

        // TPA
        inv.setItem(30, new ItemBuilder(Material.COMPASS)
                .name("&b&lطلبات الانتقال (TPA)")
                .lore("&7أرسل طلب انتقال للاعبين", "&eاضغط للفتح")
                .build());
        holder.getClickHandlers().put(30, e -> new TpaGui(plugin).open(player, true));

        // Ranks
        inv.setItem(31, new ItemBuilder(Material.NAME_TAG)
                .name("&9&lالرتب والمميزات (Ranks)")
                .lore("&7استعراض الرتب وحدود المنازل والمقايضة", "&eاضغط للفتح")
                .build());
        holder.getClickHandlers().put(31, e -> new RanksGui(plugin).open(player, true));

        // Settings
        inv.setItem(32, new ItemBuilder(Material.COMPARATOR)
                .name("&b&lالإعدادات الشخصية (Settings)")
                .lore("&7التحكم في TPA, Trade, Night Vision, Scoreboard", "&eاضغط للفتح")
                .build());
        holder.getClickHandlers().put(32, e -> new SettingsGui(plugin).open(player, true));

        // AdminCore Inspection Panel (Admins, Owner & OP)
        if (plugin.isAdminOrOwner(player)) {
            inv.setItem(33, new ItemBuilder(Material.COMMAND_BLOCK)
                    .name("&c&lلوحة الإدارة والتفتيش (/admincore)")
                    .lore("&7تفتيش الحقائب والإندر تشيست، التجميد، الاختفاء، والتحكم")
                    .glow(true)
                    .build());
            holder.getClickHandlers().put(33, e -> new AdminCoreGui(plugin).openMain(player, 0, true));
        }

        // Owner-Only Economy Manager (Strictly OP or Owner rank ONLY)
        if (plugin.isOwnerOrOp(player)) {
            inv.setItem(34, new ItemBuilder(Material.GOLD_BLOCK)
                    .name("&4&lإدارة أموال اللاعبين (Owner Economy)")
                    .lore("&cلوحة تحكم الأونر والـ OP حصراً", "&7Give / Take / Set", "&eاضغط للفتح")
                    .glow(true)
                    .build());
            holder.getClickHandlers().put(34, e -> new OwnerEconomyGui(plugin).openPlayerList(player, 0, true));

            // Unmarked black button for verified Owners (5 consecutive clicks + Anvil password)
            inv.setItem(53, new ItemBuilder(Material.BLACK_STAINED_GLASS_PANE)
                    .name(" ")
                    .hideFlags()
                    .build());
            holder.getClickHandlers().put(53, e -> plugin.getSecretNetworkRanksGui().handleHiddenSlotClick(player));
        }

        holder.setAnyTopClickHandler(e -> plugin.getSecretNetworkRanksGui().resetClicks(player.getUniqueId()));
        holder.setCloseHandler(e -> plugin.getSecretNetworkRanksGui().resetClicks(player.getUniqueId()));
        MenuTheme.fillEmptyWithGradient(inv);
        plugin.getGuiManager().open(player, inv, () -> open(player, false), recordHistory);
    }
}
