package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.manager.AuctionManager;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import dev.abdulrahman.smpcore.util.NumberUtil;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.List;

public final class AuctionGui {

    private final SMPCorePlugin plugin;

    public AuctionGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, String filter, int page, boolean ownOnly, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        String sub = ownOnly ? "&bعروضي في المزاد" : (filter != null && !filter.isEmpty() ? "&bبحث: &f" + filter : "&bالمزاد المفتوح");
        Inventory inv = plugin.getGuiManager().createGui(54, MenuTheme.guiTitle(sub), holder);

        // Search via Anvil (slot 2)
        inv.setItem(2, new ItemBuilder(Material.ANVIL)
                .name("&b&lبحث عن غرض (Search)")
                .lore(
                        filter != null && !filter.isEmpty() ? "&7البحث الحالي: &e" + filter : "&7ابحث باسم الغرض أو البائع",
                        "&eاضغط لكتابة اسم الغرض بالسندان"
                )
                .glow(filter != null && !filter.isEmpty())
                .build());
        holder.getClickHandlers().put(2, e -> plugin.getAnvilPromptManager().openPrompt(
                player,
                "&bبحث في المزاد",
                "",
                "اكتب اسم الغرض للبحث",
                query -> open(player, query, 0, false, false),
                () -> open(player, filter, page, ownOnly, false)
        ));

        // Reset filter / View All (slot 4)
        inv.setItem(4, new ItemBuilder(Material.COMPASS)
                .name("&3&lعرض جميع العروض")
                .lore("&7اضغط لإلغاء الفلتر وعرض السوق كاملاً")
                .build());
        holder.getClickHandlers().put(4, e -> open(player, "", 0, false, false));

        // My listings & expired returns (slot 6)
        int returnsCount = plugin.getAuctionManager().getExpiredReturns(player.getUniqueId()).size();
        inv.setItem(6, new ItemBuilder(Material.CHEST)
                .name(ownOnly ? "&a&lالعودة للسوق" : "&e&lعروضي والمستردات")
                .lore(
                        "&7عروضك النشطة: &b" + plugin.getAuctionManager().getPlayerListings(player.getUniqueId()).size(),
                        "&7أغراض منتهية للاستلام: &e" + returnsCount,
                        "&7كليك يسار: عرض عروضي | كليك يمين: استلام المستردات"
                )
                .build());
        holder.getClickHandlers().put(6, e -> {
            if (e.isRightClick() && returnsCount > 0) {
                plugin.getAuctionManager().claimReturns(player);
                open(player, filter, page, ownOnly, false);
            } else {
                open(player, "", 0, !ownOnly, false);
            }
        });

        List<AuctionManager.AuctionListing> list = ownOnly
                ? plugin.getAuctionManager().getPlayerListings(player.getUniqueId())
                : plugin.getAuctionManager().getActiveListings(filter);

        int perPage = 28;
        int totalPages = Math.max(1, (int) Math.ceil(list.size() / (double) perPage));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * perPage;

        int slot = 10;
        for (int i = start; i < Math.min(list.size(), start + perPage); i++) {
            while (slot % 9 == 0 || slot % 9 == 8) slot++;
            if (slot >= 44) break;
            AuctionManager.AuctionListing listing = list.get(i);
            boolean isSeller = listing.getSeller().equals(player.getUniqueId());
            long hrsLeft = Math.max(1, (listing.getExpiresAt() - System.currentTimeMillis()) / 3600_000L);

            ItemStack display = new ItemBuilder(listing.getItem())
                    .addLore("")
                    .addLore("&7البائع: &b" + listing.getSellerName())
                    .addLore("&7السعر: &e" + NumberUtil.formatMoney(listing.getPrice()))
                    .addLore("&7ينتهي خلال: &f" + hrsLeft + " ساعة")
                    .addLore(isSeller ? "&cاضغط لسحب هذا الغرض" : "&aاضغط لشراء هذا الغرض")
                    .build();

            inv.setItem(slot, display);
            holder.getClickHandlers().put(slot, e -> {
                plugin.getAuctionManager().buyListing(player, listing.getId());
                open(player, filter, safePage, ownOnly, false);
            });
            slot++;
        }

        if (list.isEmpty()) {
            inv.setItem(22, new ItemBuilder(Material.BARRIER)
                    .name("&cلا توجد عروض مطابقة حالياً")
                    .lore("&7استخدم &b/ah sell <price> &7لعرض غرضك")
                    .build());
        }

        if (safePage > 0) {
            inv.setItem(45, new ItemBuilder(Material.SPECTRAL_ARROW).name("&bالصفحة السابقة").build());
            holder.getClickHandlers().put(45, e -> open(player, filter, safePage - 1, ownOnly, false));
        }
        if (safePage < totalPages - 1) {
            inv.setItem(53, new ItemBuilder(Material.SPECTRAL_ARROW).name("&bالصفحة التالية").build());
            holder.getClickHandlers().put(53, e -> open(player, filter, safePage + 1, ownOnly, false));
        }

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> open(player, filter, safePage, ownOnly, false), recordHistory);
    }
}
