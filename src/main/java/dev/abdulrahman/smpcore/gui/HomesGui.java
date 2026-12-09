package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

public final class HomesGui {

    private static final int SLOTS_PER_PAGE = 7;
    private final SMPCorePlugin plugin;

    public HomesGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, int page, boolean recordHistory) {
        int maxHomes = plugin.getHomeManager().getMaxHomes(player.getUniqueId());
        int totalPages = Math.max(1, (int) Math.ceil(maxHomes / (double) SLOTS_PER_PAGE));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));

        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(
                45,
                MenuTheme.guiTitle("&bالمنازل &7(" + plugin.getHomeManager().getHomesCount(player.getUniqueId()) + "/" + maxHomes + ")"),
                holder
        );

        // Top & side border gradient (avoid touching rows 1 and 2 center slots 10..16 and 19..25)
        for (int s = 0; s < 9; s++) {
            inv.setItem(s, MenuTheme.gradientPane(s));
        }
        inv.setItem(9, MenuTheme.gradientPane(9));
        inv.setItem(17, MenuTheme.gradientPane(17));
        inv.setItem(18, MenuTheme.gradientPane(18));
        inv.setItem(26, MenuTheme.gradientPane(26));
        for (int s = 27; s < 36; s++) {
            inv.setItem(s, MenuTheme.gradientPane(s));
        }

        int startNum = safePage * SLOTS_PER_PAGE + 1;
        for (int i = 0; i < SLOTS_PER_PAGE; i++) {
            int homeNum = startNum + i;
            int bedSlot = 10 + i;
            int dyeSlot = 19 + i;

            if (homeNum > maxHomes) {
                inv.setItem(bedSlot, new ItemBuilder(Material.BARRIER)
                        .name("&cخانة منزل مقفلة #" + homeNum)
                        .lore("&7ارفع رتبتك لفتح المزيد من المنازل")
                        .build());
                inv.setItem(dyeSlot, MenuTheme.gradientPane(dyeSlot));
                continue;
            }

            Location saved = plugin.getHomeManager().getSlotHome(player.getUniqueId(), homeNum);
            if (saved == null) {
                inv.setItem(bedSlot, new ItemBuilder(Material.WHITE_BED)
                        .name("&7منزل غير محفوظ #" + homeNum)
                        .lore("&7اضغط على الصبغة الفضية بالأسفل لحفظ موقعك")
                        .build());

                // GRAY_DYE directly beneath the bed (no black glass!)
                inv.setItem(dyeSlot, new ItemBuilder(Material.GRAY_DYE)
                        .name("&7اضغط هنا لحفظ المنزل الحالي (Set Home)")
                        .lore("&bسيتم حفظ موقعك الحالي في الخانة #" + homeNum)
                        .build());

                holder.getClickHandlers().put(dyeSlot, e -> {
                    plugin.getHomeManager().setSlotHome(player.getUniqueId(), homeNum, player.getLocation());
                    player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.3f);
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم حفظ المنزل #" + homeNum + " في موقعك الحالي!"));
                    open(player, safePage, false);
                });
            } else {
                String worldName = saved.getWorld() != null ? saved.getWorld().getName() : "world";
                inv.setItem(bedSlot, new ItemBuilder(Material.LIME_BED)
                        .name("&a&lمنزل مفعل #" + homeNum)
                        .lore(
                                "&7العالم: &b" + worldName,
                                "&7الإحداثيات: &f" + saved.getBlockX() + ", " + saved.getBlockY() + ", " + saved.getBlockZ(),
                                "",
                                "&eاضغط للانتقال (عد تنازلي 3 ثوانٍ)"
                        )
                        .glow(true)
                        .build());

                holder.getClickHandlers().put(bedSlot, e -> {
                    player.closeInventory();
                    plugin.getHomeManager().startTeleportCountdown(player, saved, "المنزل #" + homeNum);
                });

                // LIME_DYE directly beneath active bed for deletion (opens confirmation GUI)
                inv.setItem(dyeSlot, new ItemBuilder(Material.LIME_DYE)
                        .name("&aمنزل مفعل - اضغط لحذف المنزل (Delete Home)")
                        .lore("&eسيتم فتح شاشة تأكيد قبل حذف المنزل #" + homeNum)
                        .build());

                holder.getClickHandlers().put(dyeSlot, e -> openDeleteConfirm(player, homeNum, safePage, saved, true));
            }
        }

        if (safePage > 0) {
            inv.setItem(36, new ItemBuilder(Material.SPECTRAL_ARROW).name("&bالصفحة السابقة").build());
            holder.getClickHandlers().put(36, e -> open(player, safePage - 1, false));
        }
        if (safePage < totalPages - 1) {
            inv.setItem(44, new ItemBuilder(Material.SPECTRAL_ARROW).name("&bالصفحة التالية").build());
            holder.getClickHandlers().put(44, e -> open(player, safePage + 1, false));
        }

        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> open(player, safePage, false), recordHistory);
    }

    private void openDeleteConfirm(Player player, int homeNum, int returnPage, Location saved, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(
                27,
                MenuTheme.guiTitle("&cتأكيد حذف المنزل #" + homeNum),
                holder
        );

        inv.setItem(11, new ItemBuilder(Material.EMERALD_BLOCK)
                .name("&a&lتأكيد حذف المنزل #" + homeNum)
                .lore("&cتحذير: سيتم حذف هذا المنزل نهائياً!")
                .glow(true)
                .build());
        holder.getClickHandlers().put(11, e -> {
            plugin.getHomeManager().deleteSlotHome(player.getUniqueId(), homeNum);
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 0.8f, 1.1f);
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eتم حذف المنزل #" + homeNum + "."));
            open(player, returnPage, false);
        });

        String worldName = (saved != null && saved.getWorld() != null) ? saved.getWorld().getName() : "world";
        String coords = saved != null
                ? saved.getBlockX() + ", " + saved.getBlockY() + ", " + saved.getBlockZ()
                : "-";
        inv.setItem(13, new ItemBuilder(Material.LIME_BED)
                .name("&e&lالمنزل #" + homeNum)
                .lore("&7العالم: &b" + worldName, "&7الإحداثيات: &f" + coords)
                .build());

        inv.setItem(15, new ItemBuilder(Material.REDSTONE_BLOCK)
                .name("&c&lإلغاء (Cancel)")
                .lore("&7الرجوع بدون حذف المنزل")
                .build());
        holder.getClickHandlers().put(15, e -> open(player, returnPage, false));

        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> openDeleteConfirm(player, homeNum, returnPage, saved, false), recordHistory);
    }
}
