package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import dev.abdulrahman.smpcore.util.NumberUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.Map;
import java.util.UUID;

public final class BountyGui {

    private final SMPCorePlugin plugin;

    public BountyGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(45, MenuTheme.guiTitle("&cالمكافآت (Bounties)"), holder);

        inv.setItem(4, new ItemBuilder(Material.IRON_SWORD)
                .name("&c&lوضع مكافأة جديدة")
                .lore("&7اكتب: اسم_اللاعب المبلغ")
                .glow(true)
                .build());
        holder.getClickHandlers().put(4, e -> plugin.getAnvilPromptManager().openPrompt(
                player,
                "&cوضع مكافأة",
                "",
                "PlayerName 5k",
                raw -> {
                    String[] p = raw.trim().split("\\s+", 2);
                    if (p.length == 2) {
                        OfflinePlayer t = plugin.getEconomyManager().findPlayerByName(p[0]);
                        double amt = NumberUtil.parseAmount(p[1]);
                        plugin.getBountyManager().placeBounty(player, t, amt);
                    }
                    open(player, false);
                },
                () -> open(player, false)
        ));

        int slot = 10;
        for (Map.Entry<UUID, Double> entry : plugin.getBountyManager().getSortedBounties()) {
            while (slot % 9 == 0 || slot % 9 == 8) slot++;
            if (slot >= 35) break;
            OfflinePlayer op = Bukkit.getOfflinePlayer(entry.getKey());
            String name = op.getName() != null ? op.getName() : "Player";
            inv.setItem(slot, new ItemBuilder(Material.PLAYER_HEAD)
                    .skullOwner(op)
                    .name("&c" + name)
                    .lore("&7المكافأة: &e" + NumberUtil.formatMoney(entry.getValue()), "&7اقتل هذا اللاعب للحصول على الجائزة!")
                    .build());
            slot++;
        }

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> open(player, false), recordHistory);
    }
}
