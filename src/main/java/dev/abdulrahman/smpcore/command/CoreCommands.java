package dev.abdulrahman.smpcore.command;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.gui.*;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.NumberUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;

public final class CoreCommands implements CommandExecutor {

    private final SMPCorePlugin plugin;

    public CoreCommands(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void registerAll() {
        String[] cmds = {
                "menu", "admincore", "homes", "sethome", "home", "delhome",
                "trade", "bounty", "ah", "team", "tc", "shop", "sell",
                "rtp", "tpa", "tpahere", "tpaccept", "tpdeny",
                "ranks", "setrank", "settings", "bal", "pay", "eco",
                "msg", "r", "clearlag"
        };
        for (String name : cmds) {
            PluginCommand pc = plugin.getCommand(name);
            if (pc != null) pc.setExecutor(this);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String cmd = command.getName().toLowerCase();

        if (cmd.equals("setrank")) {
            if (!plugin.isOwnerOrOp(sender)) {
                sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cليست لديك صلاحية."));
                return true;
            }
            if (args.length < 2) {
                sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&e/setrank <player> <rank>"));
                return true;
            }
            OfflinePlayer t = plugin.getEconomyManager().findPlayerByName(args[0]);
            if (t == null) {
                sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cاللاعب غير موجود."));
                return true;
            }
            plugin.getRankManager().setRank(t.getUniqueId(), args[1]);
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم تعيين رتبة &b" + args[0] + " &aإلى &e" + args[1]));
            return true;
        }

        if (cmd.equals("eco")) {
            if (!plugin.isOwnerOrOp(sender)) {
                sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cهذا الأمر للأونر والـ OP فقط."));
                return true;
            }
            if (args.length == 0 && sender instanceof Player p) {
                new OwnerEconomyGui(plugin).open(p, true);
                return true;
            }
            if (args.length < 3) {
                sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&e/eco <give|take|set> <player> <amount>"));
                return true;
            }
            OfflinePlayer t = plugin.getEconomyManager().findPlayerByName(args[1]);
            double amt = NumberUtil.parseAmount(args[2]);
            if (t == null || Double.isNaN(amt)) {
                sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cاسم لاعب أو مبلغ غير صالح."));
                return true;
            }
            switch (args[0].toLowerCase()) {
                case "give" -> plugin.getEconomyManager().deposit(t.getUniqueId(), amt);
                case "take" -> plugin.getEconomyManager().withdraw(t.getUniqueId(), amt);
                case "set" -> plugin.getEconomyManager().setBalance(t.getUniqueId(), amt);
            }
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم تحديث رصيد &b" + args[1]));
            return true;
        }

        if (cmd.equals("clearlag")) {
            if (sender instanceof Player p && !plugin.isAdminOrOwner(p)) {
                p.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cليست لديك صلاحية."));
                return true;
            }
            int cleared = plugin.getClearLagManager().clearGroundItems();
            if (sender instanceof Player p) {
                p.sendActionBar(ColorUtil.component("&bتم تنظيف &e" + cleared + " &bغرضاً من الأرض بصمت."));
            } else {
                sender.sendMessage("Cleared " + cleared + " ground items.");
            }
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage("Players only.");
            return true;
        }

        switch (cmd) {
            case "menu" -> plugin.getGuiManager().openMainMenu(player);
            case "admincore" -> new AdminCoreGui(plugin).openMain(player, 0, true);
            case "homes" -> new HomesGui(plugin).open(player, true);
            case "sethome" -> plugin.getHomeManager().setHome(player, args.length > 0 ? args[0] : "home");
            case "home" -> {
                if (args.length == 0) new HomesGui(plugin).open(player, true);
                else plugin.getHomeManager().teleportHome(player, args[0]);
            }
            case "delhome" -> {
                if (args.length > 0) plugin.getHomeManager().deleteHome(player, args[0]);
            }
            case "trade" -> {
                if (args.length == 0) new TradeGui(plugin).open(player, true);
                else {
                    Player target = Bukkit.getPlayerExact(args[0]);
                    if (target != null) plugin.getTradeManager().sendRequest(player, target);
                }
            }
            case "bounty" -> {
                if (args.length < 2) new BountyGui(plugin).open(player, true);
                else {
                    OfflinePlayer target = plugin.getEconomyManager().findPlayerByName(args[0]);
                    plugin.getBountyManager().placeBounty(player, target, NumberUtil.parseAmount(args[1]));
                }
            }
            case "ah" -> {
                if (args.length >= 2 && args[0].equalsIgnoreCase("sell")) {
                    plugin.getAuctionManager().listItem(player, player.getInventory().getItemInMainHand(), NumberUtil.parseAmount(args[1]));
                } else {
                    new AuctionGui(plugin).open(player, "", true);
                }
            }
            case "team" -> new TeamGui(plugin).open(player, true);
            case "tc" -> {
                if (args.length > 0) plugin.getTeamManager().sendTeamChat(player, String.join(" ", args));
            }
            case "shop" -> new ShopGui(plugin).openCategories(player, true);
            case "sell" -> {
                if (args.length > 0 && args[0].equalsIgnoreCase("hand")) new SellGui(plugin).sellHand(player);
                else new SellGui(plugin).open(player, true);
            }
            case "rtp" -> new RtpGui(plugin).open(player, true);
            case "tpa" -> {
                if (args.length == 0) new TpaGui(plugin).open(player, false, true);
                else {
                    Player target = Bukkit.getPlayerExact(args[0]);
                    if (target != null) plugin.getTeleportManager().sendTpa(player, target, false);
                }
            }
            case "tpahere" -> {
                if (args.length == 0) new TpaGui(plugin).open(player, true, true);
                else {
                    Player target = Bukkit.getPlayerExact(args[0]);
                    if (target != null) plugin.getTeleportManager().sendTpa(player, target, true);
                }
            }
            case "tpaccept" -> plugin.getTeleportManager().acceptTpa(player);
            case "tpdeny" -> plugin.getTeleportManager().denyTpa(player);
            case "ranks" -> new RanksGui(plugin).open(player, true);
            case "settings" -> new SettingsGui(plugin).open(player, true);
            case "bal" -> player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&7رصيدك الحالي: &a" + NumberUtil.formatMoney(plugin.getEconomyManager().getBalance(player.getUniqueId()))));
            case "pay" -> {
                if (args.length >= 2) {
                    Player target = Bukkit.getPlayerExact(args[0]);
                    double amt = NumberUtil.parseAmount(args[1]);
                    if (target != null && !target.equals(player) && !Double.isNaN(amt) && amt > 0) {
                        if (plugin.getEconomyManager().withdraw(player.getUniqueId(), amt)) {
                            plugin.getEconomyManager().deposit(target.getUniqueId(), amt);
                            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aأرسلت &e" + NumberUtil.formatMoney(amt) + " &aإلى &b" + target.getName()));
                            target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aاستلمت &e" + NumberUtil.formatMoney(amt) + " &aمن &b" + player.getName()));
                        } else {
                            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cرصيدك غير كافٍ."));
                        }
                    }
                }
            }
            case "msg" -> {
                if (args.length >= 2) {
                    Player target = Bukkit.getPlayerExact(args[0]);
                    if (target != null) {
                        plugin.getTeleportManager().sendPrivateMessage(player, target, String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)));
                    }
                }
            }
            case "r" -> {
                if (args.length >= 1) {
                    plugin.getTeleportManager().replyPrivateMessage(player, String.join(" ", args));
                }
            }
        }
        return true;
    }
}
