package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.manager.SpawnerManager;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class SpawnerGui {

    private final SMPCorePlugin plugin;

    public SpawnerGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, SpawnerManager.SmartSpawnerData data, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(
                45,
                MenuTheme.guiTitle("&bسبونر " + data.getEntityType().name() + " &7(" + data.getStackSize() + "x)"),
                holder
        );

        // Info icon
        inv.setItem(4, new ItemBuilder(Material.SPAWNER)
                .name("&b&lسبونر ذكي (" + data.getEntityType().name() + ")")
                .lore(
                        "&7العدد المدمج: &e" + data.getStackSize() + "x",
                        "&7الغنائم المتجمعة: &f" + data.getTotalStoredItems(),
                        "&7الخبرة المتجمعة: &a" + data.getStoredXp() + " XP"
                )
                .glow(true)
                .build());

        // Loot preview slots (10..16)
        List<Map.Entry<Material, Integer>> entries = new ArrayList<>(data.getStoredLoot().entrySet());
        for (int i = 0; i < 7; i++) {
            int slot = 10 + i;
            if (i < entries.size()) {
                Map.Entry<Material, Integer> entry = entries.get(i);
                inv.setItem(slot, new ItemBuilder(entry.getKey(), Math.min(64, entry.getValue()))
                        .name("&b" + entry.getKey().name() + " &8(&e" + entry.getValue() + "x&8)")
                        .lore("&7الكمية المخزنة: &f" + entry.getValue())
                        .build());
            } else {
                inv.setItem(slot, new ItemBuilder(Material.LIGHT_BLUE_STAINED_GLASS_PANE)
                        .name("&7خانة غنائم فارغة")
                        .build());
            }
        }

        // Collect XP button
        inv.setItem(20, new ItemBuilder(Material.EXPERIENCE_BOTTLE)
                .name("&a&lجمع الخبرة (Collect XP)")
                .lore("&7الخبرة الحالية: &a" + data.getStoredXp() + " XP", "&eاضغط لجمع كافة نقاط الخبرة")
                .glow(data.getStoredXp() > 0)
                .build());
        holder.getClickHandlers().put(20, e -> {
            plugin.getSpawnerManager().collectXp(player, data);
            open(player, data, false);
        });

        // Collect Loot button
        inv.setItem(22, new ItemBuilder(Material.CHEST)
                .name("&b&lجمع الغنائم (Collect Loot)")
                .lore("&7إجمالي الأغراض: &f" + data.getTotalStoredItems(), "&eاضغط لنقل الغنائم إلى حقيبتك")
                .build());
        holder.getClickHandlers().put(22, e -> {
            plugin.getSpawnerManager().collectLoot(player, data);
            open(player, data, false);
        });

        // Sell All button
        inv.setItem(24, new ItemBuilder(Material.EMERALD_BLOCK)
                .name("&a&lبيع الكل (Sell All)")
                .lore("&7بيع جميع الغنائم المخزنة فوراً", "&7حسب أسعار shops.yml")
                .glow(data.getTotalStoredItems() > 0)
                .build());
        holder.getClickHandlers().put(24, e -> {
            plugin.getSpawnerManager().sellAllLoot(player, data);
            open(player, data, false);
        });

        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), false);
        plugin.getGuiManager().open(player, inv, () -> open(player, data, false), recordHistory);
    }
}
