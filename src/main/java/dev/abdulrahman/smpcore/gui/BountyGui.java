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

import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class BountyGui {

    private final SMPCorePlugin plugin;

    public BountyGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, int page, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(54, MenuTheme.guiTitle("&cقائمة المطلوبين"), holder);

        // Place Bounty button -> Anvil #1 (target name) -> Anvil #2 (amount)
        inv.setItem(4, new ItemBuilder(Material.DIAMOND_SWORD)
                .name("&c&lوضع مكافأة على لاعب")
                .lore("&7اضغط لكتابة اسم الهدف ثم قيمة المكافأة بالسندان", "&7يدعم الصيغ: &e10k, 1m, 5b")
                .hideFlags()
                .glow(true)
                .build());
        holder.getClickHandlers().put(4, e -> startPlaceBountyFlow(player));

        List<Map.Entry<UUID, Double>> list = plugin.getBountyManager().getSortedBounties();
        int perPage = 28;
        int totalPages = Math.max(1, (int) Math.ceil(list.size() / (double) perPage));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * perPage;

        int slot = 10;
        for (int i = start; i < Math.min(list.size(), start + perPage); i++) {
            while (slot % 9 == 0 || slot % 9 == 8) slot++;
            if (slot >= 44) break;
            Map.Entry<UUID, Double> entry = list.get(i);
            OfflinePlayer target = Bukkit.getOfflinePlayer(entry.getKey());
            String name = target.getName() != null ? target.getName() : "Player";

            inv.setItem(slot, new ItemBuilder(Material.PLAYER_HEAD)
                    .skullOwner(target)
                    .name("&c&l" + name)
                    .lore(
                            "&7المكافأة: &e" + NumberUtil.formatMoney(entry.getValue()),
                            "&7الحالة: " + (target.isOnline() ? "&aمتصل الآن" : "&7غير متصل")
                    )
                    .build());
            slot++;
        }

        if (list.isEmpty()) {
            inv.setItem(22, new ItemBuilder(Material.BARRIER)
                    .name("&7لا توجد مكافآت مطلوبة حالياً")
                    .lore("&7اضغط على السيف بالأعلى لوضع مكافأة على لاعب")
                    .build());
        }

        if (safePage > 0) {
            inv.setItem(45, new ItemBuilder(Material.SPECTRAL_ARROW).name("&bالصفحة السابقة").build());
            holder.getClickHandlers().put(45, e -> open(player, safePage - 1, false));
        }
        if (safePage < totalPages - 1) {
            inv.setItem(53, new ItemBuilder(Material.SPECTRAL_ARROW).name("&bالصفحة التالية").build());
            holder.getClickHandlers().put(53, e -> open(player, safePage + 1, false));
        }

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> open(player, safePage, false), recordHistory);
    }

    private void startPlaceBountyFlow(Player player) {
        plugin.getAnvilPromptManager().openPrompt(
                player,
                "&cاسم الهدف",
                "",
                "اكتب اسم اللاعب المطلوب",
                targetName -> {
                    OfflinePlayer target = plugin.getEconomyManager().findPlayerByName(targetName);
                    if (target == null || (!target.hasPlayedBefore() && !target.isOnline())) {
                        player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cلم يتم العثور على اللاعب &f" + targetName));
                        open(player, 0, false);
                        return;
                    }
                    plugin.getAnvilPromptManager().openPrompt(
                            player,
                            "&cقيمة المكافأة",
                            "",
                            "أدخل المبلغ (مثال: 10k, 1m)",
                            rawAmount -> {
                                double amount = NumberUtil.parseAmount(rawAmount);
                                plugin.getBountyManager().placeBounty(player, target, amount);
                                open(player, 0, false);
                            },
                            () -> open(player, 0, false)
                    );
                },
                () -> open(player, 0, false)
        );
    }
}
