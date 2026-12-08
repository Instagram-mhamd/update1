package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import dev.abdulrahman.smpcore.util.NumberUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.List;

public final class OwnerEconomyGui {

    private final SMPCorePlugin plugin;

    public OwnerEconomyGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void openPlayerList(Player admin, int page, boolean recordHistory) {
        if (!plugin.isOwnerOrOp(admin)) {
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cهذه اللوحة مخصصة للأونر والـ OP فقط."));
            return;
        }

        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(54, MenuTheme.guiTitle("&4إدارة أموال اللاعبين"), holder);

        // Search player by name via Anvil GUI
        inv.setItem(4, new ItemBuilder(Material.ANVIL)
                .name("&b&lبحث عن لاعب بالاسم")
                .lore("&7اضغط لإدخال اسم اللاعب (متصل أو غير متصل)")
                .glow(true)
                .build());
        holder.getClickHandlers().put(4, e -> plugin.getAnvilPromptManager().openPrompt(
                admin,
                "&4بحث عن لاعب",
                "",
                "اكتب اسم اللاعب",
                name -> {
                    OfflinePlayer target = plugin.getEconomyManager().findPlayerByName(name);
                    if (target == null || (!target.hasPlayedBefore() && !target.isOnline())) {
                        admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cلم يتم العثور على اللاعب &f" + name));
                        openPlayerList(admin, page, false);
                    } else {
                        openPlayerActions(admin, target, true);
                    }
                },
                () -> openPlayerList(admin, page, false)
        ));

        List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());
        int perPage = 28;
        int totalPages = Math.max(1, (int) Math.ceil(online.size() / (double) perPage));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * perPage;

        int slot = 10;
        for (int i = start; i < Math.min(online.size(), start + perPage); i++) {
            while (slot % 9 == 0 || slot % 9 == 8) slot++;
            if (slot >= 44) break;
            Player target = online.get(i);
            double bal = plugin.getEconomyManager().getBalance(target.getUniqueId());
            inv.setItem(slot, new ItemBuilder(Material.PLAYER_HEAD)
                    .skullOwner(target)
                    .name("&b" + target.getName())
                    .lore(
                            "&7الرصيد الحالي: &a" + NumberUtil.formatMoney(bal),
                            "&eاضغط لإدارة أموال هذا اللاعب"
                    )
                    .build());
            holder.getClickHandlers().put(slot, e -> openPlayerActions(admin, target, true));
            slot++;
        }

        if (safePage > 0) {
            inv.setItem(45, new ItemBuilder(Material.SPECTRAL_ARROW).name("&bالصفحة السابقة").build());
            holder.getClickHandlers().put(45, e -> openPlayerList(admin, safePage - 1, false));
        }
        if (safePage < totalPages - 1) {
            inv.setItem(53, new ItemBuilder(Material.SPECTRAL_ARROW).name("&bالصفحة التالية").build());
            holder.getClickHandlers().put(53, e -> openPlayerList(admin, safePage + 1, false));
        }

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, admin, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(admin, inv, () -> openPlayerList(admin, safePage, false), recordHistory);
    }

    public void openPlayerActions(Player admin, OfflinePlayer target, boolean recordHistory) {
        if (!plugin.isOwnerOrOp(admin)) {
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cهذه اللوحة مخصصة للأونر والـ OP فقط."));
            return;
        }
        String targetName = target.getName() != null ? target.getName() : target.getUniqueId().toString();
        double bal = plugin.getEconomyManager().getBalance(target.getUniqueId());

        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(36, MenuTheme.guiTitle("&4أرصدة &7| &b" + targetName), holder);

        inv.setItem(4, new ItemBuilder(Material.PLAYER_HEAD)
                .skullOwner(target)
                .name("&b&l" + targetName)
                .lore("&7الرصيد الحالي: &a" + NumberUtil.formatMoney(bal), "&7الدقيق: &f" + NumberUtil.formatExact(bal))
                .build());

        // Give
        inv.setItem(11, new ItemBuilder(Material.EMERALD_BLOCK)
                .name("&a&lإعطاء أموال (Give)")
                .lore("&7اضغط لكتابة المبلغ بالسندان (يدعم 10k, 5m, 1b)")
                .build());
        holder.getClickHandlers().put(11, e -> promptAmount(admin, target, "give"));

        // Take
        inv.setItem(13, new ItemBuilder(Material.REDSTONE_BLOCK)
                .name("&c&lسحب أموال (Take)")
                .lore("&7اضغط لكتابة المبلغ بالسندان (يدعم 10k, 5m, 1b)")
                .build());
        holder.getClickHandlers().put(13, e -> promptAmount(admin, target, "take"));

        // Set
        inv.setItem(15, new ItemBuilder(Material.GOLD_BLOCK)
                .name("&e&lتحديد الرصيد (Set)")
                .lore("&7اضغط لكتابة الرصيد الجديد بالسندان (يدعم 10k, 5m, 1b)")
                .build());
        holder.getClickHandlers().put(15, e -> promptAmount(admin, target, "set"));

        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, admin, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(admin, inv, () -> openPlayerActions(admin, target, false), recordHistory);
    }

    private void promptAmount(Player admin, OfflinePlayer target, String action) {
        String targetName = target.getName() != null ? target.getName() : "Player";
        String title = switch (action) {
            case "give" -> "&aإعطاء إلى " + targetName;
            case "take" -> "&cسحب من " + targetName;
            default -> "&eتحديد رصيد " + targetName;
        };

        plugin.getAnvilPromptManager().openPrompt(
                admin,
                title,
                "",
                "أدخل المبلغ (مثال: 10k, 5m, 1b)",
                raw -> {
                    double amount = NumberUtil.parseAmount(raw);
                    if (Double.isNaN(amount) || amount < 0) {
                        admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cمبلغ غير صالح: &f" + raw));
                        openPlayerActions(admin, target, false);
                        return;
                    }
                    switch (action) {
                        case "give" -> {
                            plugin.getEconomyManager().deposit(target.getUniqueId(), amount);
                            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم إعطاء &e" + NumberUtil.formatMoney(amount)
                                    + " &aإلى &b" + targetName + "&a."));
                        }
                        case "take" -> {
                            double cur = plugin.getEconomyManager().getBalance(target.getUniqueId());
                            plugin.getEconomyManager().setBalance(target.getUniqueId(), Math.max(0.0, cur - amount));
                            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cتم سحب &e" + NumberUtil.formatMoney(amount)
                                    + " &cمن &b" + targetName + "&c."));
                        }
                        case "set" -> {
                            plugin.getEconomyManager().setBalance(target.getUniqueId(), amount);
                            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eتم تحديد رصيد &b" + targetName
                                    + " &eإلى &a" + NumberUtil.formatMoney(amount) + "&e."));
                        }
                    }
                    plugin.getEconomyManager().save();
                    admin.playSound(admin.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.3f);
                    openPlayerActions(admin, target, false);
                },
                () -> openPlayerActions(admin, target, false)
        );
    }
}
