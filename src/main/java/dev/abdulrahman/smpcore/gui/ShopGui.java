package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.manager.ShopManager;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import dev.abdulrahman.smpcore.util.NumberUtil;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class ShopGui {

    private final SMPCorePlugin plugin;

    public ShopGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void openCategories(Player player, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(36, MenuTheme.guiTitle("&bمتجر السيرفر"), holder);

        for (ShopManager.ShopCategory cat : plugin.getShopManager().getCategories()) {
            int slot = Math.max(0, Math.min(26, cat.getSlot()));
            inv.setItem(slot, new ItemBuilder(cat.getIcon())
                    .name(cat.getName())
                    .lore("&7عدد الأصناف: &e" + cat.getItems().size(), "&aاضغط للتصفح")
                    .build());
            holder.getClickHandlers().put(slot, e -> openCategoryItems(player, cat, true));
        }

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> openCategories(player, false), recordHistory);
    }

    public void openCategoryItems(Player player, ShopManager.ShopCategory cat, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(54, MenuTheme.guiTitle(cat.getName()), holder);

        int slot = 10;
        for (ShopManager.ShopItem item : cat.getItems()) {
            while (slot % 9 == 0 || slot % 9 == 8) slot++;
            if (slot >= 44) break;

            List<String> lore = new ArrayList<>();
            if (item.getBuyPrice() > 0) {
                lore.add("&7سعر الشراء (x1): &a" + NumberUtil.formatMoney(item.getBuyPrice()));
                lore.add("&7سعر الستاك (x64): &a" + NumberUtil.formatMoney(item.getBuyPrice() * 64));
            }
            if (item.getSellPrice() > 0) {
                lore.add("&7سعر البيع: &e" + NumberUtil.formatMoney(item.getSellPrice()));
            }
            lore.add("");
            if (item.getBuyPrice() > 0) {
                lore.add("&bكليك يسار: &fشراء x1");
                lore.add("&bشيفت + يسار: &fشراء x64");
            }
            if (item.getSellPrice() > 0) {
                lore.add("&eكليك يمين: &fبيع x1 من حقيبتك");
            }

            inv.setItem(slot, new ItemBuilder(item.getMaterial())
                    .name(item.getName())
                    .lore(lore)
                    .build());

            holder.getClickHandlers().put(slot, e -> {
                if (e.isRightClick() && item.getSellPrice() > 0) {
                    sellOne(player, item);
                    return;
                }
                if (item.getBuyPrice() <= 0) return;
                int qty = e.isShiftClick() ? 64 : 1;
                double cost = item.getBuyPrice() * qty;
                if (!plugin.getEconomyManager().withdraw(player.getUniqueId(), cost)) {
                    player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.9f, 1.0f);
                    player.sendActionBar(ColorUtil.component("&cرصيدك غير كافٍ!"));
                    return;
                }

                ItemStack reward;
                if (item.getMaterial() == Material.SPAWNER) {
                    EntityType mob = item.getSpawnerType() != null ? item.getSpawnerType() : EntityType.ZOMBIE;
                    reward = plugin.getSpawnerManager().createSpawnerItem(mob, qty);
                } else {
                    reward = new ItemStack(item.getMaterial(), qty);
                }

                var overflow = player.getInventory().addItem(reward);
                for (ItemStack extra : overflow.values()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), extra);
                }
                player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.25f);
                player.sendActionBar(ColorUtil.component("&aتم شراء &e" + qty + "x &aمقابل &e" + NumberUtil.formatMoney(cost)));
            });
            slot++;
        }

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> openCategoryItems(player, cat, false), recordHistory);
    }

    private void sellOne(Player player, ShopManager.ShopItem item) {
        if (!player.getInventory().contains(item.getMaterial(), 1)) {
            player.sendActionBar(ColorUtil.component("&cلا تملك هذا الغرض في حقيبتك."));
            return;
        }
        player.getInventory().removeItem(new ItemStack(item.getMaterial(), 1));
        plugin.getEconomyManager().deposit(player.getUniqueId(), item.getSellPrice());
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.3f);
        player.sendActionBar(ColorUtil.component("&aتم بيع &e1x &aمقابل &e" + NumberUtil.formatMoney(item.getSellPrice())));
    }
}
