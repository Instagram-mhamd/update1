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

import java.util.Map;

public final class SellGui {

    private final SMPCorePlugin plugin;

    public SellGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(54, MenuTheme.guiTitle("&6البيع السريع"), holder);

        holder.setAllowPlayerInventoryClick(true);
        // Slots 0..35 are unlocked so the player can place items to sell
        for (int s = 0; s < 36; s++) {
            holder.getUnlockedSlots().add(s);
        }

        // Row 4 divider
        for (int s = 36; s < 45; s++) {
            inv.setItem(s, MenuTheme.gradientPane(s));
        }

        inv.setItem(40, new ItemBuilder(Material.EMERALD_BLOCK)
                .name("&a&lبيع جميع الأغراض (Sell All)")
                .lore("&7ضع الأغراض في الخانات العلوية", "&7ثم اضغط هنا لبيعها فوراً")
                .glow(true)
                .build());

        holder.getClickHandlers().put(40, e -> {
            double totalEarned = 0.0;
            int soldCount = 0;
            for (int s = 0; s < 36; s++) {
                ItemStack item = inv.getItem(s);
                if (item == null || item.getType().isAir()) continue;
                double val = plugin.getShopManager().getSellValue(item);
                if (val > 0) {
                    totalEarned += val;
                    soldCount += item.getAmount();
                    inv.setItem(s, null);
                }
            }
            if (soldCount == 0) {
                player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cلا توجد أغراض قابلة للبيع في الصندوق!"));
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
                return;
            }
            plugin.getEconomyManager().deposit(player.getUniqueId(), totalEarned);
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.25f);
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم بيع &e" + soldCount + " &aغرضاً مقابل &e" + NumberUtil.formatMoney(totalEarned) + "&a!"));
        });

        // Return any unsold items when closing the GUI
        holder.setCloseHandler(e -> {
            for (int s = 0; s < 36; s++) {
                ItemStack remaining = inv.getItem(s);
                if (remaining == null || remaining.getType().isAir()) continue;
                inv.setItem(s, null);
                Map<Integer, ItemStack> left = player.getInventory().addItem(remaining);
                for (ItemStack drop : left.values()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), drop);
                }
            }
        });

        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> open(player, false), recordHistory);
    }
}
