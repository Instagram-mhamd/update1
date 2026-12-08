package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import dev.abdulrahman.smpcore.util.NumberUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

public final class OwnerEconomyGui {

    private final SMPCorePlugin plugin;

    public OwnerEconomyGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player owner, boolean recordHistory) {
        if (!plugin.isOwnerOrOp(owner)) {
            owner.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cهذه القائمة للأونر أو الـ OP فقط."));
            return;
        }
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(45, MenuTheme.guiTitle("&6إدارة الاقتصاد والرتب"), holder);

        inv.setItem(11, new ItemBuilder(Material.EMERALD_BLOCK)
                .name("&a&lإعطاء مال (Give Money)")
                .lore("&7اكتب: اسم_اللاعب المبلغ")
                .build());
        holder.getClickHandlers().put(11, e -> promptMoneyAction(owner, "give"));

        inv.setItem(13, new ItemBuilder(Material.GOLD_BLOCK)
                .name("&e&lتعيين رصيد (Set Balance)")
                .lore("&7اكتب: اسم_اللاعب المبلغ")
                .build());
        holder.getClickHandlers().put(13, e -> promptMoneyAction(owner, "set"));

        inv.setItem(15, new ItemBuilder(Material.REDSTONE_BLOCK)
                .name("&c&lخصم مال (Take Money)")
                .lore("&7اكتب: اسم_اللاعب المبلغ")
                .build());
        holder.getClickHandlers().put(15, e -> promptMoneyAction(owner, "take"));

        inv.setItem(22, new ItemBuilder(Material.NETHER_STAR)
                .name("&b&lتغيير رتبة لاعب (Set Rank)")
                .lore("&7اكتب: اسم_اللاعب اسم_الرتبة")
                .build());
        holder.getClickHandlers().put(22, e -> plugin.getAnvilPromptManager().openPrompt(
                owner,
                "&bتعيين رتبة",
                "",
                "PlayerName VIP/MVP/Admin/Owner",
                raw -> {
                    String[] p = raw.trim().split("\\s+", 2);
                    if (p.length == 2) {
                        OfflinePlayer t = plugin.getEconomyManager().findPlayerByName(p[0]);
                        if (t != null) {
                            plugin.getRankManager().setRank(t.getUniqueId(), p[1]);
                            owner.sendActionBar(ColorUtil.component("&aتم تحديث رتبة &b" + p[0] + " &aإلى &e" + p[1]));
                        }
                    }
                    open(owner, false);
                },
                () -> open(owner, false)
        ));

        int slot = 28;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (slot >= 35) break;
            inv.setItem(slot, new ItemBuilder(Material.PLAYER_HEAD)
                    .skullOwner(p)
                    .name("&b" + p.getName())
                    .lore("&7الرصيد: &a" + NumberUtil.formatMoney(plugin.getEconomyManager().getBalance(p.getUniqueId())))
                    .build());
            slot++;
        }

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, owner, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(owner, inv, () -> open(owner, false), recordHistory);
    }

    private void promptMoneyAction(Player owner, String mode) {
        plugin.getAnvilPromptManager().openPrompt(
                owner,
                "&6" + mode.toUpperCase() + " Money",
                "",
                "PlayerName 50k",
                raw -> {
                    String[] parts = raw.trim().split("\\s+", 2);
                    if (parts.length == 2) {
                        OfflinePlayer target = plugin.getEconomyManager().findPlayerByName(parts[0]);
                        double amt = NumberUtil.parseAmount(parts[1]);
                        if (target != null && !Double.isNaN(amt) && amt >= 0) {
                            switch (mode) {
                                case "give" -> plugin.getEconomyManager().deposit(target.getUniqueId(), amt);
                                case "take" -> plugin.getEconomyManager().withdraw(target.getUniqueId(), amt);
                                case "set" -> plugin.getEconomyManager().setBalance(target.getUniqueId(), amt);
                            }
                            owner.sendActionBar(ColorUtil.component("&aتم تعديل رصيد &b" + parts[0]));
                        }
                    }
                    open(owner, false);
                },
                () -> open(owner, false)
        );
    }
}
