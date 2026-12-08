package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

public final class RtpGui {

    private final SMPCorePlugin plugin;

    public RtpGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(27, MenuTheme.guiTitle("&aالنقل العشوائي (RTP)"), holder);

        inv.setItem(11, new ItemBuilder(Material.GRASS_BLOCK)
                .name("&aالعالم العادي (Overworld)")
                .lore("&7اضغط للانتقال العشوائي")
                .build());
        holder.getClickHandlers().put(11, e -> {
            player.closeInventory();
            plugin.getTeleportManager().randomTeleport(player, plugin.getConfig().getString("rtp.worlds.overworld.world-name", "world"));
        });

        inv.setItem(13, new ItemBuilder(Material.NETHERRACK)
                .name("&cالنذر (Nether)")
                .lore("&7اضغط للانتقال العشوائي")
                .build());
        holder.getClickHandlers().put(13, e -> {
            player.closeInventory();
            plugin.getTeleportManager().randomTeleport(player, plugin.getConfig().getString("rtp.worlds.nether.world-name", "world_nether"));
        });

        inv.setItem(15, new ItemBuilder(Material.END_STONE)
                .name("&dالإند (The End)")
                .lore("&7اضغط للانتقال العشوائي")
                .build());
        holder.getClickHandlers().put(15, e -> {
            player.closeInventory();
            plugin.getTeleportManager().randomTeleport(player, plugin.getConfig().getString("rtp.worlds.end.world-name", "world_the_end"));
        });

        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> open(player, false), recordHistory);
    }
}
