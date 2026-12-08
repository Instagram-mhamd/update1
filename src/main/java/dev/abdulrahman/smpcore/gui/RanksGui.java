package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.manager.RankManager;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import dev.abdulrahman.smpcore.util.NumberUtil;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

public final class RanksGui {

    private final SMPCorePlugin plugin;

    public RanksGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(36, MenuTheme.guiTitle("&9الرتب والامتيازات"), holder);

        RankManager.Rank current = plugin.getRankManager().getRank(player.getUniqueId());
        int slot = 11;
        for (RankManager.Rank rank : plugin.getRankManager().getAllRanks()) {
            if (slot >= 16) break;
            boolean isCurrent = rank.getId().equalsIgnoreCase(current.getId());
            boolean purchasable = rank.getUpgradeCost() > 0 && rank.getWeight() > current.getWeight();

            inv.setItem(slot, new ItemBuilder(rank.getMaterial())
                    .name(rank.getPillPrefix())
                    .lore(
                            "&7حد المنازل: &e" + rank.getHomesLimit(),
                            "&7خانات المقايضة: &e" + rank.getTradeSlots(),
                            rank.getUpgradeCost() > 0 ? "&7التكلفة: &a" + NumberUtil.formatMoney(rank.getUpgradeCost()) : "&7رتبة إدارية/افتراضية",
                            "",
                            isCurrent ? "&a✔ رتبتك الحالية" : (purchasable ? "&eاضغط للترقية" : "&7غير متاحة للشراء")
                    )
                    .glow(isCurrent)
                    .build());

            if (purchasable) {
                holder.getClickHandlers().put(slot, e -> {
                    if (!plugin.getEconomyManager().withdraw(player.getUniqueId(), rank.getUpgradeCost())) {
                        player.sendActionBar(ColorUtil.component("&cرصيدك غير كافٍ!"));
                        return;
                    }
                    plugin.getRankManager().setRank(player.getUniqueId(), rank.getId());
                    player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, 1.1f);
                    player.sendActionBar(ColorUtil.component("&aتمت ترقيتك إلى &b" + rank.getId()));
                    open(player, false);
                });
            }
            slot++;
        }

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> open(player, false), recordHistory);
    }
}
