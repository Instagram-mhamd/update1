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
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(54, MenuTheme.guiTitle("&bالقائمة الرئيسية"), holder);

        RankManager.Rank rank = plugin.getRankManager().getRank(player.getUniqueId());
        double bal = plugin.getEconomyManager().getBalance(player.getUniqueId());

        inv.setItem(4, new ItemBuilder(Material.PLAYER_HEAD)
                .skullOwner(player)
                .name("&b&lملف اللاعب: &f" + player.getName())
                .lore(
                        "&7الرتبة: " + rank.getPillPrefix(),
                        "&7الرصيد: &a" + NumberUtil.formatMoney(bal),
                        "&7المنازل: &e" + plugin.getHomeManager().getHomesCount(player.getUniqueId()) + "/" + rank.getHomesLimit()
                )
                .build());

        inv.setItem(19, new ItemBuilder(Material.ENDER_PEARL).name("&a&lالمنازل (Homes)").lore("&7إدارة والانتقال لمنازلك").build());
        holder.getClickHandlers().put(19, e -> new HomesGui(plugin).open(player, true));

        inv.setItem(20, new ItemBuilder(Material.EMERALD).name("&b&lمتجر السيرفر (Shop)").lore("&7شراء الموارد والسبونرات").build());
        holder.getClickHandlers().put(20, e -> new ShopGui(plugin).openCategories(player, true));

        inv.setItem(21, new ItemBuilder(Material.GOLD_INGOT).name("&e&lالبيع السريع (Sell)").lore("&7بيع الأغراض مباشرة").build());
        holder.getClickHandlers().put(21, e -> new SellGui(plugin).open(player, true));

        inv.setItem(22, new ItemBuilder(Material.CHEST).name("&6&lدار المزادات (Auction House)").lore("&7تصفح وشراء معروضات اللاعبين").build());
        holder.getClickHandlers().put(22, e -> new AuctionGui(plugin).open(player, "", true));

        inv.setItem(23, new ItemBuilder(Material.AMETHYST_SHARD).name("&d&lالمقايضة (Trade)").lore("&7مقايضة آمنة مع اللاعبين").build());
        holder.getClickHandlers().put(23, e -> new TradeGui(plugin).open(player, true));

        inv.setItem(24, new ItemBuilder(Material.IRON_SWORD).name("&c&lالمكافآت (Bounties)").lore("&7عرض ووضع مكافآت على اللاعبين").build());
        holder.getClickHandlers().put(24, e -> new BountyGui(plugin).open(player, true));

        inv.setItem(25, new ItemBuilder(Material.SHIELD).name("&3&lالتيمات (Teams)").lore("&7إنشاء وإدارة التيم الخاص بك").build());
        holder.getClickHandlers().put(25, e -> new TeamGui(plugin).open(player, true));

        inv.setItem(29, new ItemBuilder(Material.COMPASS).name("&a&lالنقل العشوائي (RTP)").lore("&7انتقال عشوائي في العوالم").build());
        holder.getClickHandlers().put(29, e -> new RtpGui(plugin).open(player, true));

        inv.setItem(30, new ItemBuilder(Material.ENDER_EYE).name("&b&lطلبات الانتقال (TPA)").lore("&7طلب الانتقال للاعبين").build());
        holder.getClickHandlers().put(30, e -> new TpaGui(plugin).open(player, false, true));

        inv.setItem(32, new ItemBuilder(Material.DIAMOND).name("&9&lالرتب والامتيازات (Ranks)").lore("&7ترقية رتبتك ومميزاتها").build());
        holder.getClickHandlers().put(32, e -> new RanksGui(plugin).open(player, true));

        inv.setItem(33, new ItemBuilder(Material.COMPARATOR).name("&7&lالإعدادات (Settings)").lore("&7تخصيص التفضيلات الشخصية").build());
        holder.getClickHandlers().put(33, e -> new SettingsGui(plugin).open(player, true));

        if (plugin.isAdminOrOwner(player)) {
            inv.setItem(40, new ItemBuilder(Material.REDSTONE_BLOCK)
                    .name("&c&lلوحة الإدارة (AdminCore)")
                    .lore("&7التفتيش، التجميد، الطرد، الحظر، ClearLag")
                    .glow(true)
                    .build());
            holder.getClickHandlers().put(40, e -> new AdminCoreGui(plugin).openMain(player, 0, true));
        }

        if (plugin.isOwnerOrOp(player)) {
            inv.setItem(41, new ItemBuilder(Material.NETHER_STAR)
                    .name("&6&lإدارة الاقتصاد (Owner Economy)")
                    .lore("&7تعديل أرصدة اللاعبين والرتب")
                    .glow(true)
                    .build());
            holder.getClickHandlers().put(41, e -> new OwnerEconomyGui(plugin).open(player, true));
        }

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), false);
        plugin.getGuiManager().open(player, inv, () -> open(player, false), recordHistory);
    }
}
