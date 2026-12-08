package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.UUID;

public final class TradeGui {

    private final SMPCorePlugin plugin;

    public TradeGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(45, MenuTheme.guiTitle("&dالمقايضة (Trade)"), holder);

        int slot = 10;
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other.equals(player)) continue;
            while (slot % 9 == 0 || slot % 9 == 8) slot++;
            if (slot >= 35) break;
            inv.setItem(slot, new ItemBuilder(Material.PLAYER_HEAD)
                    .skullOwner(other)
                    .name("&b" + other.getName())
                    .lore("&7اضغط لإرسال طلب مقايضة")
                    .build());
            holder.getClickHandlers().put(slot, e -> {
                plugin.getTradeManager().sendRequest(player, other);
                player.closeInventory();
            });
            slot++;
        }

        int incomingCount = plugin.getTradeManager().getIncomingRequests(player.getUniqueId()).size();
        inv.setItem(4, new ItemBuilder(Material.AMETHYST_SHARD)
                .name("&dطلبات المقايضة الواردة: &e" + incomingCount)
                .lore("&7اضغط لقبول أحدث طلب مقايضة")
                .build());
        holder.getClickHandlers().put(4, e -> {
            UUID first = plugin.getTradeManager().getIncomingRequests(player.getUniqueId()).stream().findFirst().orElse(null);
            if (first == null) {
                player.sendActionBar(ColorUtil.component("&7لا توجد طلبات مقايضة حالياً."));
                return;
            }
            plugin.getTradeManager().clearRequest(player.getUniqueId(), first);
            Player sender = Bukkit.getPlayer(first);
            if (sender != null) {
                sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aقبل &b" + player.getName() + " &aطلب المقايضة."));
                player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم قبول طلب المقايضة مع &b" + sender.getName()));
            }
            open(player, false);
        });

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> open(player, false), recordHistory);
    }
}
