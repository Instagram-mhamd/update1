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
        SettingsManager.PlayerSettings ps = plugin.getSettingsManager().get(player.getUniqueId());

        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(36, MenuTheme.guiTitle("&bالإعدادات الشخصية"), holder);

        inv.setItem(11, toggleItem(Material.COMPASS, "&bاستقبال طلبات /tpa", ps.acceptTpa,
                "&7تفعيل أو إيقاف استقبال طلبات الانتقال"));
        holder.getClickHandlers().put(11, e -> {
            ps.acceptTpa = !ps.acceptTpa;
            plugin.getSettingsManager().save();
            open(player, false);
        });

        inv.setItem(12, toggleItem(Material.EMERALD, "&aاستقبال طلبات /trade", ps.acceptTrade,
                "&7تفعيل أو إيقاف استقبال طلبات المقايضة"));
        holder.getClickHandlers().put(12, e -> {
            ps.acceptTrade = !ps.acceptTrade;
            plugin.getSettingsManager().save();
            open(player, false);
        });

        inv.setItem(13, toggleItem(Material.PAPER, "&eالرسائل الخاصة (/msg)", ps.acceptPrivateMessages,
                "&7تفعيل أو إيقاف استقبال الرسائل الخاصة"));
        holder.getClickHandlers().put(13, e -> {
            ps.acceptPrivateMessages = !ps.acceptPrivateMessages;
            plugin.getSettingsManager().save();
            open(player, false);
        });

        inv.setItem(14, toggleItem(Material.GOLDEN_CARROT, "&9الرؤية الليلية الدائمة", ps.nightVision,
                "&7تفعيل أو إيقاف تأثير الرؤية الليلية الدائم"));
        holder.getClickHandlers().put(14, e -> {
            ps.nightVision = !ps.nightVision;
            plugin.getSettingsManager().save();
            plugin.getSettingsManager().applyNightVision(player);
            open(player, false);
        });

        inv.setItem(15, toggleItem(Material.OAK_SIGN, "&3إظهار السكوربورد", ps.showScoreboard,
                "&7إظهار أو إخفاء اللوحة الجانبية"));
        holder.getClickHandlers().put(15, e -> {
            ps.showScoreboard = !ps.showScoreboard;
            plugin.getSettingsManager().save();
            plugin.getSettingsManager().applyScoreboardState(player);
            open(player, false);
        });

        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> open(player, false), recordHistory);
    }

    private org.bukkit.inventory.ItemStack toggleItem(Material mat, String title, boolean enabled, String desc) {
        return new ItemBuilder(mat)
                .name(title)
                .lore(
                        desc,
                        "",
                        "&7الحالة: " + (enabled ? "&aمفعل (ON)" : "&cمعطل (OFF)"),
                        "&eاضغط للتبديل"
                )
                .glow(enabled)
                .build();
    }
}
