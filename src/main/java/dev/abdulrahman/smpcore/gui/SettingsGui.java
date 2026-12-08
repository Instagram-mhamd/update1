package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.manager.SettingsManager;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

public final class SettingsGui {

    private final SMPCorePlugin plugin;

    public SettingsGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(36, MenuTheme.guiTitle("&7الإعدادات الشخصية"), holder);

        SettingsManager.PlayerSettings ps = plugin.getSettingsManager().get(player.getUniqueId());

        inv.setItem(11, toggleItem(Material.ENDER_PEARL, "&bاستقبال طلبات TPA", ps.acceptTpa));
        holder.getClickHandlers().put(11, e -> {
            ps.acceptTpa = !ps.acceptTpa;
            plugin.getSettingsManager().save();
            open(player, false);
        });

        inv.setItem(12, toggleItem(Material.AMETHYST_SHARD, "&dاستقبال طلبات المقايضة", ps.acceptTrade));
        holder.getClickHandlers().put(12, e -> {
            ps.acceptTrade = !ps.acceptTrade;
            plugin.getSettingsManager().save();
            open(player, false);
        });

        inv.setItem(13, toggleItem(Material.PAPER, "&fاستقبال الرسائل الخاصة", ps.acceptPrivateMessages));
        holder.getClickHandlers().put(13, e -> {
            ps.acceptPrivateMessages = !ps.acceptPrivateMessages;
            plugin.getSettingsManager().save();
            open(player, false);
        });

        inv.setItem(14, toggleItem(Material.GOLDEN_CARROT, "&eالرؤية الليلية (Night Vision)", ps.nightVision));
        holder.getClickHandlers().put(14, e -> {
            ps.nightVision = !ps.nightVision;
            plugin.getSettingsManager().applyNightVision(player);
            plugin.getSettingsManager().save();
            open(player, false);
        });

        inv.setItem(15, toggleItem(Material.PAINTING, "&aإظهار السكوربورد الجانبي", ps.showScoreboard));
        holder.getClickHandlers().put(15, e -> {
            ps.showScoreboard = !ps.showScoreboard;
            plugin.getSettingsManager().applyScoreboardState(player);
            plugin.getSettingsManager().save();
            open(player, false);
        });

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> open(player, false), recordHistory);
    }

    private org.bukkit.inventory.ItemStack toggleItem(Material mat, String name, boolean state) {
        return new ItemBuilder(mat)
                .name(name)
                .lore("&7الحالة: " + (state ? "&aمفعل (ON)" : "&cمعطل (OFF)"), "&eاضغط للتبديل")
                .glow(state)
                .build();
    }
}
