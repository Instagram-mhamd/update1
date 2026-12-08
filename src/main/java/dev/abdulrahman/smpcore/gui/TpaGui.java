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

    public void open(Player player, boolean here, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(45, MenuTheme.guiTitle(here ? "&bسحب لاعب (TPAHere)" : "&bالانتقال للاعب (TPA)"), holder);

        inv.setItem(4, new ItemBuilder(Material.COMPARATOR)
                .name(here ? "&eالوضع: سحب اللاعب إليك" : "&aالوضع: الانتقال إلى اللاعب")
                .lore("&7اضغط لتبديل الوضع")
                .build());
        holder.getClickHandlers().put(4, e -> open(player, !here, false));

        int slot = 10;
        for (Player target : Bukkit.getOnlinePlayers()) {
            if (target.equals(player)) continue;
            while (slot % 9 == 0 || slot % 9 == 8) slot++;
            if (slot >= 35) break;
            inv.setItem(slot, new ItemBuilder(Material.PLAYER_HEAD)
                    .skullOwner(target)
                    .name("&b" + target.getName())
                    .lore("&7اضغط لإرسال طلب الانتقال")
                    .build());
            holder.getClickHandlers().put(slot, e -> {
                plugin.getTeleportManager().sendTpa(player, target, here);
                player.closeInventory();
            });
            slot++;
        }

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> open(player, here, false), recordHistory);
    }
}
