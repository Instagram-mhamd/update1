package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

public final class RtpGui {

    private final SMPCorePlugin plugin;

    public RtpGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(36, MenuTheme.guiTitle("&3النقل العشوائي"), holder);

        ConfigurationSection worldsSec = plugin.getConfig().getConfigurationSection("rtp.worlds");
        int[] slots = {11, 13, 15};
        int idx = 0;

        if (worldsSec != null) {
            for (String key : worldsSec.getKeys(false)) {
                if (idx >= slots.length) break;
                ConfigurationSection w = worldsSec.getConfigurationSection(key);
                if (w == null) continue;
                String worldName = w.getString("world-name", "world");
                String display = w.getString("display-name", "&b" + worldName);
                Material mat = Material.matchMaterial(w.getString("material", "GRASS_BLOCK"));
                if (mat == null) mat = Material.GRASS_BLOCK;

                int slot = slots[idx++];
                inv.setItem(slot, new ItemBuilder(mat)
                        .name(display)
                        .lore("&7اضغط للانتقال العشوائي", "&eعد تنازلي 5 ثوانٍ بدون حركة")
                        .build());
                holder.getClickHandlers().put(slot, e -> {
                    player.closeInventory();
                    World targetWorld = Bukkit.getWorld(worldName);
                    plugin.getTeleportManager().startRtp(player, targetWorld, display);
                });
            }
        }

        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> open(player, false), recordHistory);
    }
}
