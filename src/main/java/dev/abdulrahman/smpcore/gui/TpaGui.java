package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

public final class TpaGui {

    private final SMPCorePlugin plugin;

    public TpaGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(54, MenuTheme.guiTitle("&bطلبات الانتقال (TPA)"), holder);

        // Quick Accept / Deny buttons at top
        inv.setItem(3, new ItemBuilder(Material.LIME_WOOL)
                .name("&a&lقبول آخر طلب انتقال (/tpaccept)")
                .lore("&7اضغط لقبول الطلب الوارد")
                .build());
        holder.getClickHandlers().put(3, e -> {
            player.closeInventory();
            plugin.getTeleportManager().acceptTpa(player);
        });

        inv.setItem(5, new ItemBuilder(Material.RED_WOOL)
                .name("&c&lرفض آخر طلب انتقال (/tpdeny)")
                .lore("&7اضغط لرفض الطلب الوارد")
                .build());
        holder.getClickHandlers().put(5, e -> {
            player.closeInventory();
            plugin.getTeleportManager().denyTpa(player);
        });

        int slot = 10;
        for (Player target : Bukkit.getOnlinePlayers()) {
            if (target.getUniqueId().equals(player.getUniqueId())) continue;
            while (slot % 9 == 0 || slot % 9 == 8) slot++;
            if (slot >= 44) break;

            inv.setItem(slot, new ItemBuilder(Material.PLAYER_HEAD)
                    .skullOwner(target)
                    .name("&b" + target.getName())
                    .lore(
                            "&aكليك يسار: طلب الانتقال إليه (/tpa)",
                            "&eكليك يمين: دعوته للانتقال إليك (/tpahere)"
                    )
                    .build());
            holder.getClickHandlers().put(slot, e -> {
                plugin.getTeleportManager().sendTpa(player, target, e.isRightClick());
                player.closeInventory();
            });
            slot++;
        }

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> open(player, false), recordHistory);
    }
}
