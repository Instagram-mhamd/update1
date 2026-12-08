package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.manager.AuctionManager;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import dev.abdulrahman.smpcore.util.NumberUtil;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public final class AuctionGui {

    private final SMPCorePlugin plugin;

    public AuctionGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, String filter, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(54, MenuTheme.guiTitle("&6دار المزادات (AH)"), holder);

        inv.setItem(3, new ItemBuilder(Material.COMPASS)
                .name("&b&lبحث في المزاد (Search)")
                .lore("&7الفلتر الحالي: &e" + (filter.isEmpty() ? "الكل" : filter))
                .build());
        holder.getClickHandlers().put(3, e -> plugin.getAnvilPromptManager().openPrompt(
                player,
                "&6بحث في المزاد",
                filter,
                "اكتب اسم الغرض أو البائع",
                q -> open(player, q, false),
                () -> open(player, filter, false)
        ));

        inv.setItem(5, new ItemBuilder(Material.GOLD_BLOCK)
                .name("&a&lعرض غرضك باليد للمزاد")
                .lore("&7اضغط لتحديد السعر عبر السندان")
                .glow(true)
                .build());
        holder.getClickHandlers().put(5, e -> plugin.getAnvilPromptManager().openPrompt(
                player,
                "&aسعر العرض في المزاد",
                "1000",
                "مثال: 5k أو 1m",
                raw -> {
                    double price = NumberUtil.parseAmount(raw);
                    plugin.getAuctionManager().listItem(player, player.getInventory().getItemInMainHand(), price);
                    open(player, filter, false);
                },
                () -> open(player, filter, false)
        ));

        List<AuctionManager.AuctionListing> listings = plugin.getAuctionManager().getActiveListings(filter);
        int slot = 10;
        for (AuctionManager.AuctionListing listing : listings) {
            while (slot % 9 == 0 || slot % 9 == 8) slot++;
            if (slot >= 44) break;
            ItemStack display = listing.getItem().clone();
            ItemMeta meta = display.getItemMeta();
            if (meta != null) {
                List<net.kyori.adventure.text.Component> lore = meta.lore() != null ? new ArrayList<>(meta.lore()) : new ArrayList<>();
                lore.add(ColorUtil.component("&7----------------"));
                lore.add(ColorUtil.component("&7البائع: &b" + listing.getSellerName()));
                lore.add(ColorUtil.component("&7السعر: &a" + NumberUtil.formatMoney(listing.getPrice())));
                lore.add(ColorUtil.component(listing.getSeller().equals(player.getUniqueId()) ? "&cاضغط لسحب الغرض" : "&eاضغط للشراء"));
                meta.lore(lore);
                display.setItemMeta(meta);
            }
            inv.setItem(slot, display);
            holder.getClickHandlers().put(slot, e -> {
                plugin.getAuctionManager().buyListing(player, listing.getId());
                open(player, filter, false);
            });
            slot++;
        }

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> open(player, filter, false), recordHistory);
    }
}
