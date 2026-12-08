package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.function.Consumer;

public final class MenuTheme {

    private static final Material[] GRADIENT_PANES = new Material[]{
            Material.CYAN_STAINED_GLASS_PANE,
            Material.LIGHT_BLUE_STAINED_GLASS_PANE,
            Material.BLUE_STAINED_GLASS_PANE,
            Material.PURPLE_STAINED_GLASS_PANE
    };

    private MenuTheme() {
    }

    public static String guiTitle(String subtitle) {
        if (subtitle == null || subtitle.isBlank()) {
            return ColorUtil.DEV_SIGNATURE;
        }
        return ColorUtil.DEV_SIGNATURE + " &8| " + subtitle;
    }

    public static ItemStack gradientPane(int slot) {
        int col = slot % 9;
        int row = slot / 9;
        int idx;
        if (col == 0 || col == 8) {
            idx = (row % 2 == 0) ? 2 : 3; // Blue & Indigo/Purple edges
        } else if (col == 1 || col == 7) {
            idx = 2; // Blue
        } else if (col == 2 || col == 6) {
            idx = 1; // Light Blue
        } else {
            idx = 0; // Cyan center
        }
        return new ItemBuilder(GRADIENT_PANES[idx]).name(" ").build();
    }

    public static void fillBorders(Inventory inv) {
        int size = inv.getSize();
        int rows = size / 9;
        for (int i = 0; i < size; i++) {
            int row = i / 9;
            int col = i % 9;
            if (row == 0 || row == rows - 1 || col == 0 || col == 8) {
                if (inv.getItem(i) == null || inv.getItem(i).getType().isAir()) {
                    inv.setItem(i, gradientPane(i));
                }
            }
        }
    }

    public static void fillEmptyWithGradient(Inventory inv) {
        int size = inv.getSize();
        for (int i = 0; i < size; i++) {
            if (inv.getItem(i) == null || inv.getItem(i).getType().isAir()) {
                inv.setItem(i, gradientPane(i));
            }
        }
    }

    public static void addNavigationBar(Inventory inv,
                                        Player player,
                                        GuiManager guiManager,
                                        Map<Integer, Consumer<InventoryClickEvent>> handlers,
                                        boolean includeBack) {
        int size = inv.getSize();
        int bottomStart = size - 9;
        for (int s = bottomStart; s < size; s++) {
            if (inv.getItem(s) == null || inv.getItem(s).getType().isAir()) {
                inv.setItem(s, gradientPane(s));
            }
        }

        if (includeBack) {
            int backSlot = size - 6;
            ItemStack backItem = new ItemBuilder(Material.ARROW)
                    .name("&b&lالرجوع للصفحة السابقة")
                    .lore("&7اضغط للعودة إلى القائمة السابقة")
                    .build();
            inv.setItem(backSlot, backItem);
            handlers.put(backSlot, event -> guiManager.goBack(player));
        }

        int menuSlot = size - 5;
        ItemStack menuItem = new ItemBuilder(Material.NETHER_STAR)
                .name("&3&lالقائمة الرئيسية /menu")
                .lore("&7اضغط للعودة إلى القائمة الرئيسية")
                .glow(true)
                .build();
        inv.setItem(menuSlot, menuItem);
        handlers.put(menuSlot, event -> {
            guiManager.clearHistory(player.getUniqueId());
            guiManager.openMainMenu(player);
        });
    }
}
