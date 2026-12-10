package dev.abdulrahman.smpcore.command;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.gui.*;
import dev.abdulrahman.smpcore.manager.RankManager;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.NumberUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public final class CoreCommands implements TabExecutor {

    private final SMPCorePlugin plugin;
    private final Map<UUID, UUID> lastMessager = new HashMap<>();

    public CoreCommands(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void registerAll() {
        String[] cmds = {
                "menu", "admincore", "homes", "sethome", "home", "delhome",
                "trade", "bounty", "ah", "team", "tc",
                "shop", "sell", "rtp", "tpa", "tpahere",
                "tpaccept", "tpdeny", "ranks", "setrank", "ranksreset",
                "settings", "bal", "pay", "eco", "msg", "r", "clearlag"
        };
        for (String name : cmds) {
            var cmd = plugin.getCommand(name);
            if (cmd != null) {
                cmd.setExecutor(this);
                cmd.setTabCompleter(this);
            }
        }
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        String cmd = command.getName().toLowerCase(Locale.ROOT);

        if (cmd.equals("clearlag")) {
            if (!sender.hasPermission("ultimatesmp.admin.clearlag")) {
                sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cليست لديك صلاحية."));
                return true;
            }
            int cleared = plugin.getClearLagManager().clearGroundItems();
            if (sender instanceof Player p) {
                p.sendActionBar(ColorUtil.component("&a✔ تم تنظيف الأرض بصمت وإزالة &e" + cleared + " &aغرضاً."));
            }
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم تنظيف الأرض بصمت وإزالة &e" + cleared + " &aغرضاً."));
            return true;
        }

        if (cmd.equals("ranksreset")) {
            if (!plugin.isOwnerOrOp(sender)) {
                sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cهذا الأمر للأونر والأوبي فقط."));
                return true;
            }
            if (args.length < 1) {
                sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eالاستخدام: /ranksreset <player|all>"));
                return true;
            }
            if (args[0].equalsIgnoreCase("all") || args[0].equals("*")) {
                plugin.getRankManager().resetAllRanks();
                sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم تصفير جميع الرتب وإرجاع الجميع إلى Member عبر الشبكة بالكامل."));
                return true;
            }
            OfflinePlayer target = plugin.getEconomyManager().findPlayerByName(args[0]);
            if (target == null) {
                sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cلم يتم العثور على اللاعب."));
                return true;
            }
            plugin.getRankManager().resetRank(target.getUniqueId());
            String rName = target.getName() != null ? target.getName() : args[0];
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتمت إعادة رتبة &b" + rName + " &aإلى Member عبر الشبكة."));
            return true;
        }
        if (cmd.equals("setrank")) {
            if (sender instanceof Player) {
                sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cأمر /setrank معطّل داخل اللعبة."));
                return true;
            }
            if (args.length < 2) {
                sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eالاستخدام: /setrank <player> <rank>"));
                return true;
            }
            OfflinePlayer target = plugin.getEconomyManager().findPlayerByName(args[0]);
            RankManager.Rank rank = plugin.getRankManager().getRankByName(args[1]);
            if (target == null || rank == null) {
                sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cاللاعب أو الرتبة غير صحيحة."));
                return true;
            }
            plugin.getRankManager().setRank(target.getUniqueId(), rank.getId());
            if (target.isOnline() && target.getPlayer() != null) {
                plugin.getScoreboardManager().updatePlayer(target.getPlayer());
                plugin.getScoreboardManager().updateTablist(target.getPlayer());
                target.getPlayer().sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم تعيين رتبتك إلى " + rank.getPillPrefix()));
            }
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم تعيين رتبة &b" + target.getName() + " &aإلى " + rank.getPillPrefix()));
            return true;
        }

        if (cmd.equals("eco") && (!(sender instanceof Player) || args.length >= 3)) {
            if (!plugin.isOwnerOrOp(sender)) {
                sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cأمر /eco مخصص للأونر والـ OP فقط."));
                return true;
            }
            if (args.length < 3) {
                sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eالاستخدام: /eco <give|take|set> <player> <amount>"));
                return true;
            }
            OfflinePlayer target = plugin.getEconomyManager().findPlayerByName(args[1]);
            double amount = NumberUtil.parseAmount(args[2]);
            if (target == null || Double.isNaN(amount)) {
                sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cبيانات غير صالحة."));
                return true;
            }
            switch (args[0].toLowerCase(Locale.ROOT)) {
                case "give" -> plugin.getEconomyManager().deposit(target.getUniqueId(), amount);
                case "take" -> {
                    double cur = plugin.getEconomyManager().getBalance(target.getUniqueId());
                    plugin.getEconomyManager().setBalance(target.getUniqueId(), Math.max(0.0, cur - amount));
                }
                case "set" -> plugin.getEconomyManager().setBalance(target.getUniqueId(), amount);
                default -> {
                    sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eالاستخدام: /eco <give|take|set> <player> <amount>"));
                    return true;
                }
            }
            plugin.getEconomyManager().save();
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم تحديث رصيد &b" + target.getName()
                    + " &aإلى &e" + NumberUtil.formatMoney(plugin.getEconomyManager().getBalance(target.getUniqueId()))));
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command is for players only.");
            return true;
        }

        switch (cmd) {
            case "menu" -> {
                plugin.getGuiManager().clearHistory(player.getUniqueId());
                new MainMenuGui(plugin).open(player, false);
            }
            case "admincore" -> {
                if (!plugin.isAdminOrOwner(player)) {
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cليست لديك صلاحية الوصول للوحة الإدارة."));
                    return true;
                }
                new AdminCoreGui(plugin).openMain(player, 0, false);
            }
            case "homes" -> new HomesGui(plugin).open(player, 0, false);
            case "sethome" -> {
                String name = args.length > 0 ? args[0] : "home1";
                if (plugin.getHomeManager().setNamedHome(player, name)) {
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم حفظ المنزل &b" + name + "&a!"));
                } else {
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cوصلت للحد الأقصى للمنازل لرتبتك!"));
                }
            }
            case "home" -> {
                if (args.length == 0) {
                    new HomesGui(plugin).open(player, 0, false);
                    return true;
                }
                Location loc = plugin.getHomeManager().getNamedHome(player.getUniqueId(), args[0]);
                if (loc == null) {
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cلم يتم العثور على المنزل &f" + args[0]));
                    return true;
                }
                plugin.getHomeManager().startTeleportCountdown(player, loc, args[0]);
            }
            case "delhome" -> {
                String name = args.length > 0 ? args[0] : "home1";
                if (plugin.getHomeManager().deleteNamedHome(player.getUniqueId(), name)) {
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eتم حذف المنزل &f" + name + "&e."));
                } else {
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cلم يتم العثور على المنزل &f" + name));
                }
            }
            case "trade" -> {
                if (args.length == 0) {
                    TradeGui.openMain(plugin, player, false);
                } else {
                    Player target = Bukkit.getPlayerExact(args[0]);
                    if (target == null) {
                        player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cاللاعب غير متصل."));
                    } else {
                        plugin.getTradeManager().sendRequest(player, target);
                    }
                }
            }
            case "bounty" -> {
                if (args.length >= 3 && args[0].equalsIgnoreCase("set")) {
                    OfflinePlayer target = plugin.getEconomyManager().findPlayerByName(args[1]);
                    double amt = NumberUtil.parseAmount(args[2]);
                    plugin.getBountyManager().placeBounty(player, target, amt);
                } else {
                    new BountyGui(plugin).open(player, 0, false);
                }
            }
            case "ah" -> {
                if (args.length >= 2 && args[0].equalsIgnoreCase("sell")) {
                    double price = NumberUtil.parseAmount(args[1]);
                    plugin.getAuctionManager().listItem(player, player.getInventory().getItemInMainHand(), price);
                } else if (args.length >= 2 && args[0].equalsIgnoreCase("search")) {
                    String q = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                    new AuctionGui(plugin).open(player, q, 0, false, false);
                } else {
                    new AuctionGui(plugin).open(player, "", 0, false, false);
                }
            }
            case "team" -> {
                if (args.length == 0) {
                    new TeamGui(plugin).open(player, false);
                } else if (args[0].equalsIgnoreCase("create") && args.length >= 2) {
                    plugin.getTeamManager().createTeam(player, args[1]);
                } else if (args[0].equalsIgnoreCase("invite") && args.length >= 2) {
                    Player target = Bukkit.getPlayerExact(args[1]);
                    if (target != null) plugin.getTeamManager().invitePlayer(player, target);
                    else player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cاللاعب غير متصل."));
                } else if (args[0].equalsIgnoreCase("accept")) {
                    plugin.getTeamManager().acceptInvite(player);
                } else if (args[0].equalsIgnoreCase("leave")) {
                    plugin.getTeamManager().leaveOrDisband(player);
                } else {
                    new TeamGui(plugin).open(player, false);
                }
            }
            case "tc" -> {
                if (args.length == 0) {
                    boolean enabled = plugin.getTeamManager().toggleTeamChat(player.getUniqueId());
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + (enabled ? "&aتم تفعيل شات التيم." : "&eتم إيقاف شات التيم.")));
                } else {
                    plugin.getTeamManager().sendTeamChat(player, String.join(" ", args));
                }
            }
            case "shop" -> new ShopGui(plugin).openCategories(player, false);
            case "sell" -> {
                if (args.length == 0) {
                    new SellGui(plugin).open(player, false);
                } else if (args[0].equalsIgnoreCase("all")) {
                    sellAllInventory(player);
                } else if (args[0].equalsIgnoreCase("hand")) {
                    sellHand(player);
                } else {
                    new SellGui(plugin).open(player, false);
                }
            }
            case "rtp" -> new RtpGui(plugin).open(player, false);
            case "tpa" -> {
                if (args.length == 0) {
                    new TpaGui(plugin).open(player, false);
                } else {
                    Player target = Bukkit.getPlayerExact(args[0]);
                    if (target == null) player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cاللاعب غير متصل."));
                    else plugin.getTeleportManager().sendTpa(player, target, false);
                }
            }
            case "tpahere" -> {
                if (args.length == 0) {
                    new TpaGui(plugin).open(player, false);
                } else {
                    Player target = Bukkit.getPlayerExact(args[0]);
                    if (target == null) player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cاللاعب غير متصل."));
                    else plugin.getTeleportManager().sendTpa(player, target, true);
                }
            }
            case "tpaccept" -> plugin.getTeleportManager().acceptTpa(player);
            case "tpdeny" -> plugin.getTeleportManager().denyTpa(player);
            case "ranks" -> new RanksGui(plugin).open(player, false);
            case "settings" -> new SettingsGui(plugin).open(player, false);
            case "eco" -> {
                if (!plugin.isOwnerOrOp(player)) {
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cأمر /eco مخصص للأونر والـ OP فقط."));
                    return true;
                }
                new OwnerEconomyGui(plugin).openPlayerList(player, 0, false);
            }
            case "bal" -> {
                OfflinePlayer target = args.length > 0 ? plugin.getEconomyManager().findPlayerByName(args[0]) : player;
                if (target == null) {
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cاللاعب غير موجود."));
                } else {
                    double bal = plugin.getEconomyManager().getBalance(target.getUniqueId());
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&bرصيد &f" + target.getName() + "&b: &a" + NumberUtil.formatMoney(bal)
                            + " &7(" + NumberUtil.formatExact(bal) + ")"));
                }
            }
            case "pay" -> {
                if (args.length < 2) {
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eالاستخدام: /pay <player> <amount>"));
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[0]);
                double amount = NumberUtil.parseAmount(args[1]);
                if (target == null || target.getUniqueId().equals(player.getUniqueId()) || Double.isNaN(amount) || amount <= 0) {
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cتحقق من اسم اللاعب والمبلغ."));
                    return true;
                }
                if (!plugin.getEconomyManager().withdraw(player.getUniqueId(), amount)) {
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cرصيدك غير كافٍ."));
                    return true;
                }
                plugin.getEconomyManager().deposit(target.getUniqueId(), amount);
                player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aأرسلت &e" + NumberUtil.formatMoney(amount) + " &aإلى &b" + target.getName()));
                target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aاستلمت &e" + NumberUtil.formatMoney(amount) + " &aمن &b" + player.getName()));
            }
            case "msg" -> {
                if (args.length < 2) {
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eالاستخدام: /msg <player> <message>"));
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[0]);
                if (target == null) {
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cاللاعب غير متصل."));
                    return true;
                }
                sendPrivateMessage(player, target, String.join(" ", Arrays.copyOfRange(args, 1, args.length)));
            }
            case "r" -> {
                if (args.length < 1) {
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eالاستخدام: /r <message>"));
                    return true;
                }
                UUID last = lastMessager.get(player.getUniqueId());
                Player target = last != null ? Bukkit.getPlayer(last) : null;
                if (target == null) {
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cلا يوجد لاعب للرد عليه."));
                    return true;
                }
                sendPrivateMessage(player, target, String.join(" ", args));
            }
        }
        return true;
    }

    private void sendPrivateMessage(Player sender, Player target, String text) {
        if (!plugin.getSettingsManager().get(target.getUniqueId()).acceptPrivateMessages) {
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cاللاعب &f" + target.getName() + " &cأغلق الرسائل الخاصة."));
            return;
        }
        lastMessager.put(sender.getUniqueId(), target.getUniqueId());
        lastMessager.put(target.getUniqueId(), sender.getUniqueId());
        sender.sendMessage(ColorUtil.component("&8[&bأنت &8-> &f" + target.getName() + "&8] &7" + text));
        target.sendMessage(ColorUtil.component("&8[&f" + sender.getName() + " &8-> &bأنت&8] &7" + text));
        target.playSound(target.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.4f);
    }

    private void sellAllInventory(Player player) {
        double earned = 0.0;
        int count = 0;
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack item = contents[i];
            if (item == null || item.getType().isAir()) continue;
            double val = plugin.getShopManager().getSellValue(item);
            if (val > 0) {
                earned += val;
                count += item.getAmount();
                contents[i] = null;
            }
        }
        player.getInventory().setStorageContents(contents);
        if (count == 0) {
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cلا توجد أغراض قابلة للبيع في حقيبتك."));
            return;
        }
        plugin.getEconomyManager().deposit(player.getUniqueId(), earned);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.2f);
        player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم بيع &e" + count + " &aغرضاً مقابل &e" + NumberUtil.formatMoney(earned) + "&a!"));
    }

    private void sellHand(Player player) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        double val = plugin.getShopManager().getSellValue(hand);
        if (val <= 0) {
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cهذا الغرض غير قابل للبيع."));
            return;
        }
        int amt = hand.getAmount();
        player.getInventory().setItemInMainHand(null);
        plugin.getEconomyManager().deposit(player.getUniqueId(), val);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.25f);
        player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم بيع &e" + amt + " &aغرضاً مقابل &e" + NumberUtil.formatMoney(val) + "&a!"));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        String cmd = command.getName().toLowerCase(Locale.ROOT);
        if (args.length == 1) {
            return switch (cmd) {
                case "sell" -> Arrays.asList("all", "hand");
                case "bounty" -> Arrays.asList("set", "list");
                case "ah" -> Arrays.asList("sell", "search");
                case "team" -> Arrays.asList("create", "invite", "accept", "leave");
                case "eco" -> Arrays.asList("give", "take", "set");
                case "trade", "tpa", "tpahere", "pay", "bal", "msg" -> onlineNames();
                case "setrank" -> (sender instanceof Player) ? List.of() : onlineNames();
                default -> Collections.emptyList();
            };
        }
        if (args.length == 2 && cmd.equals("setrank") && !(sender instanceof Player)) {
            List<String> ranks = new ArrayList<>();
            for (RankManager.Rank r : plugin.getRankManager().getAllRanks()) ranks.add(r.getId());
            return ranks;
        }
        if (args.length == 2 && (cmd.equals("bounty") || cmd.equals("team") || cmd.equals("eco"))) {
            return onlineNames();
        }
        return Collections.emptyList();
    }

    private List<String> onlineNames() {
        List<String> names = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
        return names;
    }
}
