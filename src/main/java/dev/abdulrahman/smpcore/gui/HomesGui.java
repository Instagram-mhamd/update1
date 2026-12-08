package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.Map;

public final class HomesGui {

    private final SMPCorePlugin plugin;

    public HomesGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(45, MenuTheme.guiTitle("&aالمنازل (Homes)"), holder);

        inv.setItem(4, new ItemBuilder(Material.ANVIL)
                .name("&a&lحفظ منزل جديد (Set Home)")
                .lore("&7اضغط لإدخال اسم المنزل")
                .glow(true)
                .build());
        holder.getClickHandlers().put(4, e -> plugin.getAnvilPromptManager().openPrompt(
                player,
                "&aاسم المنزل الجديد",
                "home",
                "اكتب اسم المنزل",
                name -> {
                    plugin.getHomeManager().setHome(player, name);
                    open(player, false);
                },
                () -> open(player, false)
        ));

        int slot = 10;
        for (Map.Entry<String, Location> entry : plugin.getHomeManager().getHomes(player.getUniqueId()).entrySet()) {
            while (slot % 9 == 0 || slot % 9 == 8) slot++;
            if (slot >= 35) break;
            String homeName = entry.getKey();
            Location loc = entry.getValue();
            inv.setItem(slot, new ItemBuilder(Material.RED_BED)
                    .name("&b&l" + homeName)
                    .lore(
                            "&7العالم: &f" + (loc.getWorld() != null ? loc.getWorld().getName() : "world"),
                            "&7الإحداثيات: &e" + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ(),
                            "",
                            "&aكليك يسار: &7الانتقال للمنزل",
                            "&cكليك يمين: &7حذف المنزل"
                    )
                    .build());
            holder.getClickHandlers().put(slot, e -> {
                if (e.isRightClick()) {
                    plugin.getHomeManager().deleteHome(player, homeName);
                    open(player, false);
                } else {
                    player.closeInventory();
                    plugin.getHomeManager().teleportHome(player, homeName);
                }
            });
            slot++;
        }

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> open(player, false), recordHistory);
    }
}
