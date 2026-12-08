package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.manager.RankManager;
import dev.abdulrahman.smpcore.manager.TeamManager;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import dev.abdulrahman.smpcore.util.NumberUtil;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.List;

public final class AdminCoreGui {

    private final SMPCorePlugin plugin;

    public AdminCoreGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void openMain(Player admin, int page, boolean recordHistory) {
        if (!plugin.isAdminOrOwner(admin)) {
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cليست لديك صلاحية الوصول للوحة الإدارة."));
            return;
        }

        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(54, MenuTheme.guiTitle("&cلوحة الإدارة والتفتيش"), holder);

        inv.setItem(4, new ItemBuilder(Material.ANVIL)
                .name("&b&lبحث عن لاعب بالاسم (Search Player)")
                .lore("&7اضغط لكتابة اسم اللاعب وفتح ملف التفتيش الخاص به")
                .glow(true)
                .build());
        holder.getClickHandlers().put(4, e -> plugin.getAnvilPromptManager().openPrompt(
                admin,
                "&cبحث عن لاعب",
                "",
                "اكتب اسم اللاعب المتصل",
                name -> {
                    Player target = Bukkit.getPlayerExact(name);
                    if (target == null) {
                        admin.sendActionBar(ColorUtil.component("&cاللاعب &f" + name + " &cغير متصل حالياً."));
                        openMain(admin, page, false);
                    } else if (plugin.getAdminManager().canModerate(admin, target)) {
                        openPlayerInspector(admin, target, true);
                    } else {
                        openMain(admin, page, false);
                    }
                },
                () -> openMain(admin, page, false)
        ));

        List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());
        int perPage = 21;
        int totalPages = Math.max(1, (int) Math.ceil(online.size() / (double) perPage));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int start = safePage * perPage;

        int slot = 10;
        for (int i = start; i < Math.min(online.size(), start + perPage); i++) {
            while (slot % 9 == 0 || slot % 9 == 8) slot++;
            if (slot >= 35) break;
            Player target = online.get(i);
            RankManager.Rank r = plugin.getRankManager().getRank(target.getUniqueId());
            double bal = plugin.getEconomyManager().getBalance(target.getUniqueId());
            boolean frozen = plugin.getAdminManager().isFrozen(target.getUniqueId());

            inv.setItem(slot, new ItemBuilder(Material.PLAYER_HEAD)
                    .skullOwner(target)
                    .name((frozen ? "&c[مجمد] " : "&b") + target.getName())
                    .lore(
                            "&7الرتبة: " + r.getPillPrefix(),
                            "&7الرصيد: &a" + NumberUtil.formatMoney(bal),
                            "&7البينغ: &e" + target.getPing() + "ms",
                            "",
                            "&eاضغط لفتح ملف التفتيش"
                    )
                    .build());
            holder.getClickHandlers().put(slot, e -> {
                if (plugin.getAdminManager().canModerate(admin, target)) {
                    openPlayerInspector(admin, target, true);
                }
            });
            slot++;
        }

        boolean vanished = plugin.getAdminManager().isVanished(admin.getUniqueId());
        inv.setItem(37, new ItemBuilder(vanished ? Material.ENDER_EYE : Material.GRAY_DYE)
                .name(vanished ? "&a&lالاختفاء التام: مفعل (Vanish ON)" : "&7&lالاختفاء التام: معطل (Vanish OFF)")
                .lore("&7تبديل صامت عبر ActionBar")
                .glow(vanished)
                .build());
        holder.getClickHandlers().put(37, e -> {
            plugin.getAdminManager().toggleVanish(admin);
            openMain(admin, safePage, false);
        });

        GameMode gm = admin.getGameMode();
        inv.setItem(38, new ItemBuilder(Material.GRASS_BLOCK)
                .name("&b&lتغيير وضع اللعب (Gamemode)")
                .lore("&7الوضع الحالي: &e" + gm.name(), "&7Survival / Creative / Spectator")
                .build());
        holder.getClickHandlers().put(38, e -> {
            GameMode next = switch (admin.getGameMode()) {
                case SURVIVAL -> GameMode.CREATIVE;
                case CREATIVE -> GameMode.SPECTATOR;
                default -> GameMode.SURVIVAL;
            };
            admin.setGameMode(next);
            admin.playSound(admin.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.2f);
            admin.sendActionBar(ColorUtil.component("&aوضع اللعب: &e" + next.name()));
            openMain(admin, safePage, false);
        });

        inv.setItem(39, new ItemBuilder(Material.IRON_BOOTS)
                .name("&6&lطرد لاعب (Kick Player)")
                .lore("&7يفتح سندان لكتابة: اسم_اللاعب السبب")
                .build());
        holder.getClickHandlers().put(39, e -> promptAnvilKick(admin, safePage));

        inv.setItem(40, new ItemBuilder(Material.BARRIER)
                .name("&4&lحظر لاعب (Ban Player)")
                .lore("&7يفتح سندان لكتابة: اسم_اللاعب السبب")
                .build());
        holder.getClickHandlers().put(40, e -> promptAnvilBan(admin, safePage));

        boolean clEnabled = plugin.getClearLagManager().isEnabled();
        int clInterval = plugin.getClearLagManager().getIntervalSeconds();
        inv.setItem(41, new ItemBuilder(Material.CLOCK)
                .name("&b&lضبط مؤقت التنظيف (Set Clear Interval)")
                .lore(
                        "&7الحالة: " + (clEnabled ? "&aمفعل (" + clInterval + "s)" : "&cمعطل (OFF)"),
                        "&7اضغط لإدخال المدة بالسندان (60s, 15m, 1h)",
                        "&eكليك يمين لتشغيل/إيقاف التلقائي"
                )
                .glow(clEnabled)
                .build());
        holder.getClickHandlers().put(41, e -> {
            if (e.isRightClick()) {
                plugin.getClearLagManager().setEnabledAndSave(!clEnabled);
                admin.sendActionBar(ColorUtil.component(!clEnabled ? "&aتم تفعيل التنظيف التلقائي" : "&cتم إيقاف التنظيف التلقائي"));
                openMain(admin, safePage, false);
                return;
            }
            plugin.getAnvilPromptManager().openPrompt(
                    admin,
                    "&bمؤقت التنظيف",
                    "15m",
                    "مثال: 60s أو 15m أو 1h",
                    raw -> {
                        int seconds = plugin.getClearLagManager().parseDurationSeconds(raw);
                        if (seconds <= 0) {
                            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cمدة غير صالحة! استخدم: 60s, 15m, 1h"));
                        } else {
                            plugin.getClearLagManager().setCustomIntervalAndRestart(seconds);
                            admin.sendActionBar(ColorUtil.component("&aتم ضبط ClearLag كل &e" + raw + " &7(" + seconds + "s)"));
                            admin.playSound(admin.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.2f);
                        }
                        openMain(admin, safePage, false);
                    },
                    () -> openMain(admin, safePage, false)
            );
        });

        inv.setItem(42, new ItemBuilder(Material.BLAZE_POWDER)
                .name("&6&lتنظيف فوري (Instant Clear Items)")
                .lore("&7يحذف جميع الأغراض الملقاة على الأرض فوراً بدون إزعاج")
                .build());
        holder.getClickHandlers().put(42, e -> {
            int cleared = plugin.getClearLagManager().clearGroundItems();
            admin.playSound(admin.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.2f);
            admin.sendActionBar(ColorUtil.component("&bتم مسح &e" + cleared + " &bغرضاً من الأرض بصمت."));
        });

        inv.setItem(43, new ItemBuilder(Material.REPEATER)
                .name("&a&lإعادة تحميل الإعدادات (Reload)")
                .lore("&7إعادة قراءة config.yml و ranks.yml و shops.yml")
                .build());
        holder.getClickHandlers().put(43, e -> {
            plugin.reloadCoreConfigs();
            admin.playSound(admin.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.2f);
            admin.sendActionBar(ColorUtil.component("&aتمت إعادة تحميل الإعدادات بنجاح!"));
        });

        if (safePage > 0) {
            inv.setItem(45, new ItemBuilder(Material.SPECTRAL_ARROW).name("&bالصفحة السابقة").build());
            holder.getClickHandlers().put(45, e -> openMain(admin, safePage - 1, false));
        }
        if (safePage < totalPages - 1) {
            inv.setItem(53, new ItemBuilder(Material.SPECTRAL_ARROW).name("&bالصفحة التالية").build());
            holder.getClickHandlers().put(53, e -> openMain(admin, safePage + 1, false));
        }

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, admin, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(admin, inv, () -> openMain(admin, safePage, false), recordHistory);
    }

    private void promptAnvilKick(Player admin, int page) {
        plugin.getAnvilPromptManager().openPrompt(
                admin,
                "&6طرد لاعب (Name Reason)",
                "",
                "PlayerName السبب",
                input -> {
                    String[] parts = input.trim().split("\\s+", 2);
                    Player target = parts.length > 0 ? Bukkit.getPlayerExact(parts[0]) : null;
                    if (target == null) {
                        admin.sendActionBar(ColorUtil.component("&cاللاعب غير متصل."));
                    } else {
                        plugin.getAdminManager().kickSilent(admin, target, parts.length > 1 ? parts[1] : "");
                    }
                    openMain(admin, page, false);
                },
                () -> openMain(admin, page, false)
        );
    }

    private void promptAnvilBan(Player admin, int page) {
        plugin.getAnvilPromptManager().openPrompt(
                admin,
                "&4حظر لاعب (Name Reason)",
                "",
                "PlayerName السبب",
                input -> {
                    String[] parts = input.trim().split("\\s+", 2);
                    if (parts.length == 0 || parts[0].isEmpty()) {
                        admin.sendActionBar(ColorUtil.component("&cأدخل اسم اللاعب."));
                    } else {
                        OfflinePlayer target = plugin.getEconomyManager().findPlayerByName(parts[0]);
                        if (target == null) target = Bukkit.getOfflinePlayer(parts[0]);
                        plugin.getAdminManager().banSilent(admin, target, parts.length > 1 ? parts[1] : "");
                    }
                    openMain(admin, page, false);
                },
                () -> openMain(admin, page, false)
        );
    }

    public void openPlayerInspector(Player admin, Player target, boolean recordHistory) {
        if (!target.isOnline()) {
            admin.sendActionBar(ColorUtil.component("&cاللاعب لم يعد متصلاً."));
            openMain(admin, 0, false);
            return;
        }
        if (!plugin.getAdminManager().canModerate(admin, target)) {
            openMain(admin, 0, false);
            return;
        }

        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(45, MenuTheme.guiTitle("&cملف التفتيش &7| &b" + target.getName()), holder);

        RankManager.Rank rank = plugin.getRankManager().getRank(target.getUniqueId());
        double bal = plugin.getEconomyManager().getBalance(target.getUniqueId());
        TeamManager.Team team = plugin.getTeamManager().getTeamByPlayer(target.getUniqueId());
        String teamName = team != null ? team.getName() : "لا يوجد";
        int homesCount = plugin.getHomeManager().getHomesCount(target.getUniqueId());
        Location loc = target.getLocation();
        String worldName = loc.getWorld() != null ? loc.getWorld().getName() : "world";
        String ip = target.getAddress() != null && target.getAddress().getAddress() != null
                ? target.getAddress().getAddress().getHostAddress()
                : "N/A";
        boolean frozen = plugin.getAdminManager().isFrozen(target.getUniqueId());

        inv.setItem(4, new ItemBuilder(Material.PLAYER_HEAD)
                .skullOwner(target)
                .name("&b&lبطاقة معلومات: &f" + target.getName())
                .lore(
                        "&7الرصيد: &a" + NumberUtil.formatMoney(bal),
                        "&7الرتبة: " + rank.getPillPrefix(),
                        "&7التيم: &b" + teamName,
                        "&7المنازل: &e" + homesCount + "/" + rank.getHomesLimit(),
                        "&7الإحداثيات: &f" + worldName + " (" + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ() + ")",
                        "&7الصحة والجوع: &c" + Math.round(target.getHealth()) + "/20 ❤ &8| &6" + target.getFoodLevel() + "/20",
                        "&7البينغ: &e" + target.getPing() + "ms",
                        "&7عنوان IP: &f" + ip,
                        "&7التجميد: " + (frozen ? "&cمجمد" : "&aغير مجمد")
                )
                .build());

        inv.setItem(19, new ItemBuilder(Material.CHEST)
                .name("&b&lفحص وتعديل الحقيبة")
                .lore("&7فتح حقيبة اللاعب الحية")
                .build());
        holder.getClickHandlers().put(19, e -> {
            if (target.isOnline() && plugin.getAdminManager().canModerate(admin, target)) {
                admin.openInventory(target.getInventory());
            }
        });

        inv.setItem(20, new ItemBuilder(Material.ENDER_CHEST)
                .name("&5&lفحص وتعديل صندوق الإندر")
                .lore("&7فتح الإندر تشيست للاعب")
                .build());
        holder.getClickHandlers().put(20, e -> {
            if (target.isOnline() && plugin.getAdminManager().canModerate(admin, target)) {
                admin.openInventory(target.getEnderChest());
            }
        });

        inv.setItem(21, new ItemBuilder(Material.TNT)
                .name("&c&lمسح الحقيبة (Clear Inventory)")
                .lore("&7تأكيد قبل المسح")
                .build());
        holder.getClickHandlers().put(21, e -> openClearConfirm(admin, target, true));

        inv.setItem(23, new ItemBuilder(Material.ENDER_PEARL)
                .name("&b&lالانتقال إليه (Teleport To)")
                .lore("&7انتقال صامت لموقع &b" + target.getName())
                .build());
        holder.getClickHandlers().put(23, e -> {
            if (!plugin.getAdminManager().canModerate(admin, target)) return;
            admin.closeInventory();
            admin.teleport(target.getLocation());
            admin.playSound(admin.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 1.1f);
            admin.sendActionBar(ColorUtil.component("&aتم نقلك إلى &b" + target.getName()));
        });

        inv.setItem(24, new ItemBuilder(Material.FEATHER)
                .name("&3&lسحبه إليك (Teleport Here)")
                .lore("&7سحب &b" + target.getName() + " &7إليك")
                .build());
        holder.getClickHandlers().put(24, e -> {
            if (!plugin.getAdminManager().canModerate(admin, target)) return;
            target.teleport(admin.getLocation());
            target.playSound(target.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 1.1f);
            admin.sendActionBar(ColorUtil.component("&aتم سحب &b" + target.getName()));
        });

        inv.setItem(25, new ItemBuilder(Material.PACKED_ICE)
                .name(frozen ? "&a&lفك تجميد اللاعب (Unfreeze)" : "&b&lتجميد اللاعب (Freeze)")
                .lore("&7الحالة الحالية: " + (frozen ? "&cمجمد" : "&aحر"))
                .glow(frozen)
                .build());
        holder.getClickHandlers().put(25, e -> {
            plugin.getAdminManager().toggleFreeze(admin, target);
            openPlayerInspector(admin, target, false);
        });

        inv.setItem(30, new ItemBuilder(Material.GOLDEN_APPLE)
                .name("&a&lشفاؤه وإطعامه (Heal & Feed)")
                .lore("&7استعادة صحة وجوع اللاعب")
                .build());
        holder.getClickHandlers().put(30, e -> {
            if (!plugin.getAdminManager().canModerate(admin, target)) return;
            var attr = target.getAttribute(Attribute.GENERIC_MAX_HEALTH);
            double maxHp = attr != null ? attr.getValue() : 20.0;
            target.setHealth(maxHp);
            target.setFoodLevel(20);
            target.setSaturation(20.0f);
            target.setFireTicks(0);
            admin.sendActionBar(ColorUtil.component("&aتم شفاء وإطعام &b" + target.getName()));
            openPlayerInspector(admin, target, false);
        });

        inv.setItem(31, new ItemBuilder(Material.IRON_BOOTS)
                .name("&6&lطرد اللاعب (Kick)")
                .lore("&7كتابة السبب بالسندان وطرده")
                .build());
        holder.getClickHandlers().put(31, e -> plugin.getAnvilPromptManager().openPrompt(
                admin,
                "&6سبب الطرد",
                "مخالفة القوانين",
                "اكتب سبب الطرد",
                reason -> {
                    if (target.isOnline()) plugin.getAdminManager().kickSilent(admin, target, reason);
                    openMain(admin, 0, false);
                },
                () -> openPlayerInspector(admin, target, false)
        ));

        inv.setItem(32, new ItemBuilder(Material.BARRIER)
                .name("&4&lحظر اللاعب (Ban)")
                .lore("&7كتابة السبب بالسندان وحظره")
                .build());
        holder.getClickHandlers().put(32, e -> plugin.getAnvilPromptManager().openPrompt(
                admin,
                "&4سبب الحظر",
                "حظر إداري",
                "اكتب سبب الحظر",
                reason -> {
                    plugin.getAdminManager().banSilent(admin, target, reason);
                    openMain(admin, 0, false);
                },
                () -> openPlayerInspector(admin, target, false)
        ));

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, admin, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(admin, inv, () -> openPlayerInspector(admin, target, false), recordHistory);
    }

    private void openClearConfirm(Player admin, Player target, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(27, MenuTheme.guiTitle("&cتأكيد مسح الحقيبة"), holder);

        inv.setItem(11, new ItemBuilder(Material.EMERALD_BLOCK)
                .name("&a&lتأكيد مسح حقيبة " + target.getName())
                .lore("&cتحذير: سيتم حذف جميع أغراض الحقيبة فوراً!")
                .glow(true)
                .build());
        holder.getClickHandlers().put(11, e -> {
            if (target.isOnline() && plugin.getAdminManager().canModerate(admin, target)) {
                target.getInventory().clear();
                target.playSound(target.getLocation(), Sound.ENTITY_ITEM_BREAK, 0.9f, 0.8f);
                admin.sendActionBar(ColorUtil.component("&aتم مسح حقيبة &b" + target.getName()));
            }
            openPlayerInspector(admin, target, false);
        });

        inv.setItem(13, new ItemBuilder(Material.PLAYER_HEAD)
                .skullOwner(target)
                .name("&f" + target.getName())
                .lore("&7هل أنت متأكد من مسح الحقيبة؟")
                .build());

        inv.setItem(15, new ItemBuilder(Material.REDSTONE_BLOCK)
                .name("&c&lإلغاء (Cancel)")
                .lore("&7الرجوع بدون مسح")
                .build());
        holder.getClickHandlers().put(15, e -> openPlayerInspector(admin, target, false));

        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, admin, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(admin, inv, () -> openClearConfirm(admin, target, false), recordHistory);
    }
}
