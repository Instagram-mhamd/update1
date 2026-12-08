package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.manager.SpawnerManager;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

public final class SpawnerGui {

    private final SMPCorePlugin plugin;

    public SpawnerGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void openOverview(Player player, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(27, MenuTheme.guiTitle("&bالسبونرات الذكية"), holder);

        inv.setItem(11, new ItemBuilder(Material.SPAWNER)
                .name("&b&lوضع كامل الستاك فوراً (Left-Click)")
                .lore(
                        "&7أمسك ستاك سبونرات بيدك واضغط &eكليك يسار &7على أي بلوك",
                        "&7سيتم وضع كامل الستاك دفعة واحدة مع الهولوجرام!"
                )
                .glow(true)
                .build());

        inv.setItem(15, new ItemBuilder(Material.CHEST)
                .name("&a&lفتح متجر السبونرات")
                .lore("&7اضغط للانتقال إلى المتجر لشراء السبونرات")
                .build());
        holder.getClickHandlers().put(15, e -> new ShopGui(plugin).openCategories(player, true));

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> openOverview(player, false), recordHistory);
    }

    public void open(Player player, SpawnerManager.SmartSpawnerData data, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        String mobName = plugin.getSpawnerManager().formatMobName(data.getEntityType());
        Inventory inv = plugin.getGuiManager().createGui(36, MenuTheme.guiTitle("&b" + data.getStackSize() + "x " + mobName + " Spawner"), holder);

        inv.setItem(4, new ItemBuilder(Material.SPAWNER)
                .name("&b&l" + data.getStackSize() + "x " + mobName + " Spawner")
                .lore(
                        "&7الخبرة المتجمعة: &a" + data.getStoredXp() + " XP",
                        "&7الغنائم المتجمعة: &f" + data.getTotalStoredItems() + " غرض"
                )
                .build());

        inv.setItem(11, new ItemBuilder(Material.EXPERIENCE_BOTTLE)
                .name("&a&lجمع الخبرة (Collect XP)")
                .lore("&7المتاح: &e" + data.getStoredXp() + " XP")
                .build());
        holder.getClickHandlers().put(11, e -> {
            plugin.getSpawnerManager().collectXp(player, data);
            open(player, data, false);
        });

        inv.setItem(13, new ItemBuilder(Material.CHEST)
                .name("&b&lجمع الغنائم (Collect Loot)")
                .lore("&7المتاح: &f" + data.getTotalStoredItems() + " غرض")
                .build());
        holder.getClickHandlers().put(13, e -> {
            plugin.getSpawnerManager().collectLoot(player, data);
            open(player, data, false);
        });

        inv.setItem(15, new ItemBuilder(Material.GOLD_INGOT)
                .name("&e&lبيع جميع الغنائم (Sell All Loot)")
                .lore("&7بيع تلقائي وإيداع المال في رصيدك")
                .glow(true)
                .build());
        holder.getClickHandlers().put(15, e -> {
            plugin.getSpawnerManager().sellAllLoot(player, data);
            open(player, data, false);
        });

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), false);
        plugin.getGuiManager().open(player, inv, () -> open(player, data, false), recordHistory);
    }
}
