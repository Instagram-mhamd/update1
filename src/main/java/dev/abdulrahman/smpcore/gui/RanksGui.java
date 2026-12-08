package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.manager.RankManager;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import dev.abdulrahman.smpcore.util.NumberUtil;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.List;

public final class RanksGui {

    private final SMPCorePlugin plugin;

    public RanksGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, boolean recordHistory) {
        RankManager.Rank current = plugin.getRankManager().getRank(player.getUniqueId());
        boolean isOwnerOrOp = plugin.isOwnerOrOp(player);

        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(36, MenuTheme.guiTitle("&9الرتب والمميزات"), holder);

        List<RankManager.Rank> all = new ArrayList<>(plugin.getRankManager().getAllRanks());
        int[] slots = {11, 12, 13, 14, 15};
        for (int i = 0; i < Math.min(all.size(), slots.length); i++) {
            RankManager.Rank rank = all.get(i);
            boolean isCurrent = rank.getId().equalsIgnoreCase(current.getId());
            boolean purchasable = rank.getUpgradeCost() > 0 && rank.getWeight() > current.getWeight();

            List<String> lore = new ArrayList<>();
            lore.add("&7الشكل: " + rank.getPillPrefix());
            lore.add("&7حد المنازل: &b" + rank.getHomesLimit());
            lore.add("&7خانات المقايضة: &e" + rank.getTradeSlots());
            lore.add("");
            if (isCurrent) {
                lore.add("&a✔ رتبتك الحالية");
            } else if (purchasable) {
                lore.add("&7سعر الترقية: &e" + NumberUtil.formatMoney(rank.getUpgradeCost()));
                lore.add("&aاضغط للشراء والترقية!");
            } else if (rank.getUpgradeCost() < 0) {
                lore.add("&cرتبة إدارية خاصة");
            } else {
                lore.add("&7رتبة أدنى من رتبتك الحالية");
            }

            if (isOwnerOrOp) {
                lore.add("");
                lore.add("&d&l[OP / Owner] &bاضغط لمنح هذه الرتبة للاعب بالسندان");
            }

            int slot = slots[i];
            inv.setItem(slot, new ItemBuilder(rank.getMaterial())
                    .name(rank.getPillPrefix() + rank.getDisplayName())
                    .lore(lore)
                    .glow(isCurrent)
                    .build());

            if (isOwnerOrOp) {
                holder.getClickHandlers().put(slot, e -> plugin.getAnvilPromptManager().openPrompt(
                        player,
                        "&9منح رتبة " + rank.getId(),
                        "",
                        "اكتب اسم اللاعب لمنحه رتبة " + rank.getId(),
                        rawName -> {
                            OfflinePlayer target = plugin.getEconomyManager().findPlayerByName(rawName);
                            if (target == null || (!target.hasPlayedBefore() && !target.isOnline())) {
                                player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cلم يتم العثور على اللاعب &f" + rawName));
                                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
                                open(player, false);
                                return;
                            }
                            plugin.getRankManager().setRank(target.getUniqueId(), rank.getId());
                            if (target.isOnline() && target.getPlayer() != null) {
                                Player onlineTarget = target.getPlayer();
                                plugin.getScoreboardManager().updatePlayer(onlineTarget);
                                plugin.getScoreboardManager().updateTablist(onlineTarget);
                                onlineTarget.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم تعيين رتبتك إلى " + rank.getPillPrefix()));
                                onlineTarget.playSound(onlineTarget.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.2f);
                            }
                            String targetName = target.getName() != null ? target.getName() : rawName;
                            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.2f);
                            player.sendActionBar(ColorUtil.component("&a✔ تم منح رتبة " + rank.getPillPrefix() + " &aلـ &b" + targetName));
                            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم تعيين رتبة &b" + targetName + " &aإلى " + rank.getPillPrefix()));
                            open(player, false);
                        },
                        () -> open(player, false)
                ));
            } else if (purchasable) {
                holder.getClickHandlers().put(slot, e -> {
                    if (!plugin.getEconomyManager().withdraw(player.getUniqueId(), rank.getUpgradeCost())) {
                        player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cرصيدك غير كافٍ للترقية!"));
                        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
                        return;
                    }
                    plugin.getRankManager().setRank(player.getUniqueId(), rank.getId());
                    plugin.getScoreboardManager().updatePlayer(player);
                    plugin.getScoreboardManager().updateTablist(player);
                    player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aمبروك! تمت ترقيتك إلى رتبة " + rank.getPillPrefix()));
                    open(player, false);
                });
            }
        }

        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> open(player, false), recordHistory);
    }
}
