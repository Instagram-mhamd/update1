package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.function.Consumer;

public final class MenuTheme {

    private MenuTheme() {}

    public static Component guiTitle(String title) {
        return ColorUtil.component("&0&lDEV ABDULRAHMAN &8| " + title);
    }

    public static ItemStack gradientPane(int slot) {
        int col = slot % 9;
        int row = slot / 9;
        Material mat;
        if (col == 0 || col == 8) {
            mat = (row % 2 == 0) ? Material.BLUE_STAINED_GLASS_PANE : Material.PURPLE_STAINED_GLASS_PANE;
        } else if (col == 1 || col == 7) {
            mat = Material.BLUE_STAINED_GLASS_PANE;
        } else if (col == 2 || col == 6) {
            mat = Material.LIGHT_BLUE_STAINED_GLASS_PANE;
        } else {
            mat = Material.CYAN_STAINED_GLASS_PANE;
        }
        return new ItemBuilder(mat).name(" ").build();
    }

    public static void fillBorders(Inventory inv) {
        int size = inv.getSize();
        int rows = size / 9;
        for (int i = 0; i < size; i++) {
            int r = i / 9;
            int c = i % 9;
            if (r == 0 || r == rows - 1 || c == 0 || c == 8) {
                if (isEmpty(inv.getItem(i))) {
                    inv.setItem(i, gradientPane(i));
                }
            }
        }
    }

    public static void fillEmptyWithGradient(Inventory inv) {
        for (int i = 0; i < inv.getSize(); i++) {
            if (isEmpty(inv.getItem(i))) {
                inv.setItem(i, gradientPane(i));
            }
        }
    }

    public static void addNavigationBar(
            Inventory inv,
            Player player,
            GuiManager guiManager,
            Map<Integer, Consumer<InventoryClickEvent>> handlers,
            boolean showBack
    ) {
        int size = inv.getSize();
        if (size < 27) return;
        int backSlot = size - 6;
        int homeSlot = size - 5;
        int closeSlot = size - 4;

        if (showBack) {
            inv.setItem(backSlot, new ItemBuilder(Material.ARROW)
                    .name("&e&lرجوع (Back)")
                    .lore("&7العودة إلى القائمة السابقة")
                    .build());
            handlers.put(backSlot, e -> guiManager.goBack(player));
        }

        inv.setItem(homeSlot, new ItemBuilder(Material.NETHER_STAR)
                .name("&b&lالقائمة الرئيسية (Main Menu)")
                .lore("&7العودة للقائمة الرئيسية")
                .build());
        handlers.put(homeSlot, e -> guiManager.openMainMenu(player));

        inv.setItem(closeSlot, new ItemBuilder(Material.BARRIER)
                .name("&c&lإغلاق (Close)")
                .lore("&7إغلاق النافذة")
                .build());
        handlers.put(closeSlot, e -> player.closeInventory());
    }

    private static boolean isEmpty(ItemStack item) {
        return item == null || item.getType().isAir();
    }
}
