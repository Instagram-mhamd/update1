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

import java.util.Map;

public final class ShopGui {

    private final SMPCorePlugin plugin;

    public ShopGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void openCategories(Player player, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(45, MenuTheme.guiTitle("&3المتجر"), holder);

        for (ShopManager.ShopCategory cat : plugin.getShopManager().getCategories()) {
            int slot = Math.max(0, Math.min(35, cat.getSlot()));
            inv.setItem(slot, new ItemBuilder(cat.getIcon())
                    .name(cat.getName())
                    .lore("&7عدد الأصناف: &b" + cat.getItems().size(), "&eاضغط لفتح القسم")
                    .build());
            holder.getClickHandlers().put(slot, e -> openCategoryItems(player, cat, 0, true));
        }

        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> openCategories(player, false), recordHistory);
    }

    public void openCategoryItems(Player player, ShopManager.ShopCategory category, int page, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(54, MenuTheme.guiTitle(category.getName()), holder);

        var items = category.getItems();
        int perPage = 28;
        int totalPages = Math.max(1, (int) Math.ceil(items.size() / (double) perPage));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * perPage;

        int slot = 10;
        for (int i = start; i < Math.min(items.size(), start + perPage); i++) {
            while (slot % 9 == 0 || slot % 9 == 8) slot++;
            if (slot >= 44) break;
            ShopManager.ShopItem item = items.get(i);

            inv.setItem(slot, new ItemBuilder(item.getMaterial())
                    .name(item.getName())
                    .lore(
                            item.getBuyPrice() > 0 ? "&7سعر الشراء: &a" + NumberUtil.formatMoney(item.getBuyPrice()) : "&cغير متاح للشراء",
                            item.getSellPrice() > 0 ? "&7سعر البيع: &e" + NumberUtil.formatMoney(item.getSellPrice()) : "&7غير قابل للبيع",
                            "",
                            item.getBuyPrice() > 0 ? "&bاضغط لاختيار الكمية والشراء" : ""
                    )
                    .build());
            if (item.getBuyPrice() > 0) {
                holder.getClickHandlers().put(slot, e -> openQuantitySelector(player, item, 1, true));
            }
            slot++;
        }

        if (safePage > 0) {
            inv.setItem(45, new ItemBuilder(Material.SPECTRAL_ARROW).name("&bالصفحة السابقة").build());
            holder.getClickHandlers().put(45, e -> openCategoryItems(player, category, safePage - 1, false));
        }
        if (safePage < totalPages - 1) {
            inv.setItem(53, new ItemBuilder(Material.SPECTRAL_ARROW).name("&bالصفحة التالية").build());
            holder.getClickHandlers().put(53, e -> openCategoryItems(player, category, safePage + 1, false));
        }

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> openCategoryItems(player, category, safePage, false), recordHistory);
    }

    public void openQuantitySelector(Player player, ShopManager.ShopItem item, int quantity, boolean recordHistory) {
        int safeQty = Math.max(1, Math.min(64, quantity));
        double totalCost = item.getBuyPrice() * safeQty;

        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(45, MenuTheme.guiTitle("&3تحديد الكمية"), holder);

        // Preview Item
        inv.setItem(13, new ItemBuilder(item.getMaterial(), safeQty)
                .name(item.getName() + " &8(&e" + safeQty + "x&8)")
                .lore(
                        "&7الكمية: &b" + safeQty,
                        "&7سعر الحبة: &a" + NumberUtil.formatMoney(item.getBuyPrice()),
                        "&7الإجمالي: &e" + NumberUtil.formatMoney(totalCost)
                )
                .build());

        // -10
        inv.setItem(19, new ItemBuilder(Material.RED_STAINED_GLASS_PANE, 10)
                .name("&c&l-10")
                .lore("&7تقليل الكمية بمقدار 10")
                .build());
        holder.getClickHandlers().put(19, e -> openQuantitySelector(player, item, Math.max(1, safeQty - 10), false));

        // -1
        inv.setItem(20, new ItemBuilder(Material.ORANGE_STAINED_GLASS_PANE, 1)
                .name("&c&l-1")
                .lore("&7تقليل الكمية بمقدار 1")
                .build());
        holder.getClickHandlers().put(20, e -> openQuantitySelector(player, item, Math.max(1, safeQty - 1), false));

        // Stack (64)
        inv.setItem(22, new ItemBuilder(Material.CHEST, 64)
                .name("&b&lستاك كامل (64)")
                .lore("&7تعيين الكمية إلى 64")
                .build());
        holder.getClickHandlers().put(22, e -> openQuantitySelector(player, item, 64, false));

        // +1
        inv.setItem(24, new ItemBuilder(Material.LIGHT_BLUE_STAINED_GLASS_PANE, 1)
                .name("&a&l+1")
                .lore("&7زيادة الكمية بمقدار 1")
                .build());
        holder.getClickHandlers().put(24, e -> openQuantitySelector(player, item, Math.min(64, safeQty + 1), false));

        // +10
        inv.setItem(25, new ItemBuilder(Material.CYAN_STAINED_GLASS_PANE, 10)
                .name("&a&l+10")
                .lore("&7زيادة الكمية بمقدار 10")
                .build());
        holder.getClickHandlers().put(25, e -> openQuantitySelector(player, item, Math.min(64, safeQty + 10), false));

        // Confirm Buy (green)
        inv.setItem(31, new ItemBuilder(Material.EMERALD_BLOCK)
                .name("&a&lتأكيد الشراء")
                .lore(
                        "&7الكمية: &b" + safeQty,
                        "&7السعر الإجمالي: &e" + NumberUtil.formatMoney(totalCost),
                        "&aاضغط للشراء الآن"
                )
                .glow(true)
                .build());
        holder.getClickHandlers().put(31, e -> {
            if (!plugin.getEconomyManager().withdraw(player.getUniqueId(), totalCost)) {
                player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cرصيدك غير كافٍ! تحتاج إلى &e" + NumberUtil.formatMoney(totalCost)));
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
                return;
            }

            ItemStack reward;
            if (item.getMaterial() == Material.SPAWNER) {
                EntityType spawnerType = item.getSpawnerType() != null ? item.getSpawnerType() : EntityType.ZOMBIE;
                reward = plugin.getSpawnerManager().createSpawnerItem(spawnerType, 1);
                reward.setAmount(safeQty);
            } else {
                reward = new ItemStack(item.getMaterial(), safeQty);
            }

            Map<Integer, ItemStack> left = player.getInventory().addItem(reward);
            for (ItemStack drop : left.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), drop);
            }
            player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.25f);
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم شراء &e" + safeQty + "x " + item.getName()
                    + " &aمقابل &e" + NumberUtil.formatMoney(totalCost) + "&a!"));
        });

        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> openQuantitySelector(player, item, safeQty, false), recordHistory);
    }
}
