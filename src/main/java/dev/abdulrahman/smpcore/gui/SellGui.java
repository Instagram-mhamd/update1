package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import dev.abdulrahman.smpcore.util.NumberUtil;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public final class SellGui {

    private final SMPCorePlugin plugin;

    public SellGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(27, MenuTheme.guiTitle("&eالبيع السريع (Sell)"), holder);

        inv.setItem(11, new ItemBuilder(Material.GOLD_INGOT)
                .name("&e&lبيع الغرض الذي بيدك (Sell Hand)")
                .lore("&7يبيع جميع نسخ الغرض الممسوك بيدك")
                .build());
        holder.getClickHandlers().put(11, e -> {
            sellHand(player);
            open(player, false);
        });

        inv.setItem(15, new ItemBuilder(Material.EMERALD_BLOCK)
                .name("&a&lبيع كل ما في الحقيبة (Sell All)")
                .lore("&7يبيع كل الأغراض القابلة للبيع في حقيبتك")
                .glow(true)
                .build());
        holder.getClickHandlers().put(15, e -> {
            sellInventory(player);
            open(player, false);
        });

        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> open(player, false), recordHistory);
    }

    public void sellHand(Player player) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) {
            player.sendActionBar(ColorUtil.component("&cيدك فارغة."));
            return;
        }
        double price = plugin.getShopManager().getSellPrice(hand.getType());
        if (price <= 0) {
            player.sendActionBar(ColorUtil.component("&cهذا الغرض غير قابل للبيع."));
            return;
        }
        double earned = price * hand.getAmount();
        player.getInventory().setItemInMainHand(null);
        plugin.getEconomyManager().deposit(player.getUniqueId(), earned);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.3f);
        player.sendActionBar(ColorUtil.component("&aتم البيع مقابل &e" + NumberUtil.formatMoney(earned)));
    }

    public void sellInventory(Player player) {
        double total = 0.0;
        int count = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (item == null || item.getType().isAir()) continue;
            double price = plugin.getShopManager().getSellPrice(item.getType());
            if (price > 0) {
                total += price * item.getAmount();
                count += item.getAmount();
                player.getInventory().setItem(i, null);
            }
        }
        if (count == 0) {
            player.sendActionBar(ColorUtil.component("&7لا توجد أغراض قابلة للبيع."));
            return;
        }
        plugin.getEconomyManager().deposit(player.getUniqueId(), total);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.3f);
        player.sendActionBar(ColorUtil.component("&aتم بيع &e" + count + " &aغرضاً مقابل &e" + NumberUtil.formatMoney(total)));
    }
}
