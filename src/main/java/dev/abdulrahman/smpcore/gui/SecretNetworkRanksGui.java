package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.manager.RankManager;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class SecretNetworkRanksGui {

    private static final String SECRET_PASSWORD = "20102014";
    private static final long CLICK_TIMEOUT_MS = 15_000L;
    private static final long SESSION_TTL_MS = 15 * 60_000L;
    private static final int[] PLAYER_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    private final SMPCorePlugin plugin;
    private final Map<UUID, Integer> clickCounts = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastClickAt = new ConcurrentHashMap<>();
    private final Map<UUID, Long> verifiedSessions = new ConcurrentHashMap<>();
    private final Set<UUID> transitioning = ConcurrentHashMap.newKeySet();

    public SecretNetworkRanksGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void resetClicks(UUID uuid) {
        if (uuid == null) return;
        clickCounts.remove(uuid);
        lastClickAt.remove(uuid);
    }

    public void cleanupOnQuit(UUID uuid) {
        if (uuid == null) return;
        resetClicks(uuid);
        verifiedSessions.remove(uuid);
        transitioning.remove(uuid);
    }

    private boolean isAuthorized(Player player) {
        if (player == null || !plugin.isOwnerOrOp(player)) return false;
        Long expiresAt = verifiedSessions.get(player.getUniqueId());
        if (expiresAt == null || expiresAt <= System.currentTimeMillis()) {
            verifiedSessions.remove(player.getUniqueId());
            return false;
        }
        return true;
    }

    private void grantSession(UUID uuid) {
        verifiedSessions.put(uuid, System.currentTimeMillis() + SESSION_TTL_MS);
    }

    private void revokeSession(UUID uuid) {
        verifiedSessions.remove(uuid);
        transitioning.remove(uuid);
    }

    private void markTransitioning(Player player) {
        transitioning.add(player.getUniqueId());
    }

    public void handleHiddenSlotClick(Player player) {
        if (player == null || !plugin.isOwnerOrOp(player)) {
            return;
        }
        UUID uuid = player.getUniqueId();
        long now = System.currentTimeMillis();
        Long prevAt = lastClickAt.get(uuid);
        int count = (prevAt != null && (now - prevAt) <= CLICK_TIMEOUT_MS)
                ? clickCounts.getOrDefault(uuid, 0) + 1
                : 1;

        if (count < 5) {
            clickCounts.put(uuid, count);
            lastClickAt.put(uuid, now);
            return;
        }

        resetClicks(uuid);
        plugin.getAnvilPromptManager().openPrompt(
                player,
                "&8...",
                "",
                "أدخل كلمة السر",
                input -> {
                    if (!plugin.isOwnerOrOp(player)) return;
                    if (SECRET_PASSWORD.equals(input.trim())) {
                        grantSession(player.getUniqueId());
                        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.8f, 1.35f);
                        openPlayerManager(player, 0);
                    } else {
                        revokeSession(player.getUniqueId());
                        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 0.9f);
                        player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cكلمة السر غير صحيحة."));
                        new MainMenuGui(plugin).open(player, false);
                    }
                },
                () -> new MainMenuGui(plugin).open(player, false)
        );
    }

    public void openPlayerManager(Player admin, int page) {
        if (!isAuthorized(admin)) {
            admin.closeInventory();
            return;
        }

        List<OfflinePlayer> players = collectAllPlayers();
        int perPage = PLAYER_SLOTS.length;
        int totalPages = Math.max(1, (int) Math.ceil(players.size() / (double) perPage));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));

        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(
                54,
                MenuTheme.guiTitle("&4إدارة رتب الشبكة &8(" + (safePage + 1) + "/" + totalPages + ")"),
                holder
        );

        int start = safePage * perPage;
        for (int i = 0; i < perPage && (start + i) < players.size(); i++) {
            OfflinePlayer target = players.get(start + i);
            int slot = PLAYER_SLOTS[i];
            boolean online = target.isOnline();
            String targetName = target.getName() != null ? target.getName() : target.getUniqueId().toString().substring(0, 8);
            RankManager.Rank currentRank = plugin.getRankManager().getRank(target.getUniqueId());

            inv.setItem(slot, new ItemBuilder(Material.PLAYER_HEAD)
                    .skullOwner(target)
                    .name((online ? "&a● " : "&7○ ") + "&f&l" + targetName)
                    .lore(
                            "&7الرتبة الحالية: " + currentRank.getPillPrefix() + currentRank.getDisplayName(),
                            "&7الحالة: " + (online ? "&aمتصل" : "&7غير متصل / بسيرفر آخر"),
                            "",
                            "&eاضغط لإدارة رتبته في جميع السيرفرات"
                    )
                    .build());

            UUID targetUuid = target.getUniqueId();
            holder.getClickHandlers().put(slot, e -> {
                markTransitioning(admin);
                openRankSelector(admin, targetUuid, targetName);
            });
        }

        if (safePage > 0) {
            inv.setItem(45, new ItemBuilder(Material.ARROW)
                    .name("&bالصفحة السابقة")
                    .build());
            holder.getClickHandlers().put(45, e -> {
                markTransitioning(admin);
                openPlayerManager(admin, safePage - 1);
            });
        }

        inv.setItem(47, new ItemBuilder(Material.NAME_TAG)
                .name("&b&lتحديد لاعب بالاسم (Anvil)")
                .lore(
                        "&7اكتب اسم أي لاعب في الشبكة",
                        "&7(حتى لو كان باللوبي أو سيرفر آخر)",
                        "&eاضغط للإدخال"
                )
                .glow(true)
                .build());
        holder.getClickHandlers().put(47, e -> {
            markTransitioning(admin);
            plugin.getAnvilPromptManager().openPrompt(
                    admin,
                    "&4إدارة رتبة لاعب",
                    "",
                    "اكتب اسم اللاعب",
                    rawName -> {
                        if (!isAuthorized(admin)) return;
                        String clean = rawName == null ? "" : rawName.trim();
                        if (clean.isEmpty()) {
                            markTransitioning(admin);
                            openPlayerManager(admin, safePage);
                            return;
                        }
                        OfflinePlayer found = plugin.getEconomyManager().findPlayerByName(clean);
                        UUID foundUuid = found != null ? found.getUniqueId() : null;
                        String resolvedName = (found != null && found.getName() != null) ? found.getName() : clean;
                        grantSession(admin.getUniqueId());
                        openRankSelector(admin, foundUuid, resolvedName);
                    },
                    () -> {
                        if (isAuthorized(admin)) {
                            openPlayerManager(admin, safePage);
                        }
                    }
            );
        });

        inv.setItem(48, new ItemBuilder(Material.NETHER_STAR)
                .name("&e&lمنح رتبة مباشرة عبر الشبكة")
                .lore(
                        "&7اختر الرتبة أولاً ثم اكتب اسم اللاعب",
                        "&7سيتم تطبيقها في اللوبي وكل السيرفرات"
                )
                .glow(true)
                .build());
        holder.getClickHandlers().put(48, e -> {
            markTransitioning(admin);
            openQuickRankGrantList(admin);
        });

        inv.setItem(49, new ItemBuilder(Material.BARRIER)
                .name("&c&lإغلاق لوحة الرتب السرية")
                .lore("&7إنهاء الجلسة والعودة للقائمة الرئيسية")
                .build());
        holder.getClickHandlers().put(49, e -> {
            revokeSession(admin.getUniqueId());
            new MainMenuGui(plugin).open(admin, false);
        });

        inv.setItem(50, new ItemBuilder(Material.ENDER_EYE)
                .name("&a&lمزامنة جميع الرتب مع البروكسي")
                .lore(
                        "&7إرسال كل الرتب المحفوظة إلى البروكسي",
                        "&7لتحديث اللوبي وجميع السيرفرات فوراً"
                )
                .glow(true)
                .build());
        holder.getClickHandlers().put(50, e -> {
            int synced = plugin.getRankManager().syncAllToProxy(admin);
            admin.playSound(admin.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.3f);
            admin.sendActionBar(ColorUtil.component("&a✔ تمت مزامنة &e" + synced + " &aرتبة مع البروكسي وكل السيرفرات"));
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتمت مزامنة &e" + synced + " &aرتبة عبر البروكسي بنجاح."));
        });

        inv.setItem(51, new ItemBuilder(Material.REDSTONE_BLOCK)
                .name("&c&lتصفير كل الرتب (Reset All)")
                .lore(
                        "&7حذف جميع الرتب المحفوظة وإرجاع الكل لـ Member",
                        "&7في السيرفر واللوبي والبروكسي بالكامل"
                )
                .build());
        holder.getClickHandlers().put(51, e -> {
            plugin.getRankManager().resetAllRanks();
            admin.playSound(admin.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 0.9f);
            admin.sendActionBar(ColorUtil.component("&c✔ تم تصفير جميع الرتب عبر الشبكة بالكامل"));
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم تصفير جميع الرتب وإرجاع الكل إلى Member عبر الشبكة."));
            markTransitioning(admin);
            openPlayerManager(admin, 0);
        });
        if (safePage + 1 < totalPages) {
            inv.setItem(53, new ItemBuilder(Material.ARROW)
                    .name("&bالصفحة التالية")
                    .build());
            holder.getClickHandlers().put(53, e -> {
                markTransitioning(admin);
                openPlayerManager(admin, safePage + 1);
            });
        }

        holder.setCloseHandler(e -> {
            if (!transitioning.remove(admin.getUniqueId())) {
                verifiedSessions.remove(admin.getUniqueId());
            }
        });

        MenuTheme.fillEmptyWithGradient(inv);
        plugin.getGuiManager().reopenWithoutHistory(admin, inv, () -> openPlayerManager(admin, safePage));
    }

    public void openRankSelector(Player admin, UUID targetUuid, String targetName) {
        if (!isAuthorized(admin)) {
            admin.closeInventory();
            return;
        }

        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(
                36,
                MenuTheme.guiTitle("&4تعديل رتبة: &f" + targetName),
                holder
        );

        RankManager.Rank current = targetUuid != null ? plugin.getRankManager().getRank(targetUuid) : null;
        List<RankManager.Rank> allRanks = new ArrayList<>(plugin.getRankManager().getAllRanks());
        int[] slots = {11, 12, 13, 14, 15, 20, 21, 22, 23, 24};

        for (int i = 0; i < allRanks.size() && i < slots.length; i++) {
            RankManager.Rank rank = allRanks.get(i);
            int slot = slots[i];
            boolean isCurrent = current != null && rank.getId().equalsIgnoreCase(current.getId());

            inv.setItem(slot, new ItemBuilder(rank.getMaterial())
                    .name(rank.getPillPrefix() + rank.getDisplayName() + (isCurrent ? " &a✔" : ""))
                    .lore(
                            "&7الأولوية: &f" + rank.getWeight(),
                            isCurrent ? "&a● الرتبة الحالية للاعب" : "&eاضغط لتعيين هذه الرتبة",
                            "&7سيتم الحفظ والمزامنة مع البروكسي وكل السيرفرات"
                    )
                    .glow(isCurrent)
                    .build());

            holder.getClickHandlers().put(slot, e -> {
                if (!isAuthorized(admin)) {
                    admin.closeInventory();
                    return;
                }
                if (targetUuid != null) {
                    plugin.getRankManager().setRank(targetUuid, rank.getId());
                }
                plugin.getProxyRankMessenger().pushRankByName(admin, targetName, rank.getId());

                if (targetUuid != null) {
                    Player onlineTarget = Bukkit.getPlayer(targetUuid);
                    if (onlineTarget != null && onlineTarget.isOnline()) {
                        plugin.getScoreboardManager().updatePlayer(onlineTarget);
                        plugin.getScoreboardManager().updateTablist(onlineTarget);
                        onlineTarget.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم تعيين رتبتك إلى " + rank.getPillPrefix()));
                        onlineTarget.playSound(onlineTarget.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.2f);
                    }
                }

                admin.playSound(admin.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.25f);
                admin.sendActionBar(ColorUtil.component("&a✔ تم منح " + rank.getPillPrefix() + " &aلـ &f" + targetName + " &7(كل السيرفرات)"));
                admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم تعيين رتبة &f" + targetName + " &aإلى " + rank.getPillPrefix() + " &aومزامنتها مع كل السيرفرات."));

                markTransitioning(admin);
                openRankSelector(admin, targetUuid, targetName);
            });
        }

        inv.setItem(30, new ItemBuilder(Material.ARROW)
                .name("&b&lرجوع لقائمة اللاعبين")
                .build());
        holder.getClickHandlers().put(30, e -> {
            markTransitioning(admin);
            openPlayerManager(admin, 0);
        });

        inv.setItem(31, new ItemBuilder(Material.BARRIER)
                .name("&c&lإغلاق الجلسة السرية")
                .build());
        holder.getClickHandlers().put(31, e -> {
            revokeSession(admin.getUniqueId());
            new MainMenuGui(plugin).open(admin, false);
        });

        holder.setCloseHandler(e -> {
            if (!transitioning.remove(admin.getUniqueId())) {
                verifiedSessions.remove(admin.getUniqueId());
            }
        });

        MenuTheme.fillEmptyWithGradient(inv);
        plugin.getGuiManager().reopenWithoutHistory(admin, inv, () -> openRankSelector(admin, targetUuid, targetName));
    }

    public void openQuickRankGrantList(Player admin) {
        if (!isAuthorized(admin)) {
            admin.closeInventory();
            return;
        }

        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(
                36,
                MenuTheme.guiTitle("&4اختر رتبة لمنحها عبر الشبكة"),
                holder
        );

        List<RankManager.Rank> allRanks = new ArrayList<>(plugin.getRankManager().getAllRanks());
        int[] slots = {11, 12, 13, 14, 15, 20, 21, 22, 23, 24};

        for (int i = 0; i < allRanks.size() && i < slots.length; i++) {
            RankManager.Rank rank = allRanks.get(i);
            int slot = slots[i];

            inv.setItem(slot, new ItemBuilder(rank.getMaterial())
                    .name(rank.getPillPrefix() + rank.getDisplayName())
                    .lore(
                            "&7اضغط لاختيار اسم اللاعب بالسندان",
                            "&7سيتم منح الرتبة في اللوبي وجميع السيرفرات"
                    )
                    .build());

            holder.getClickHandlers().put(slot, e -> {
                markTransitioning(admin);
                plugin.getAnvilPromptManager().openPrompt(
                        admin,
                        "&4منح " + rank.getId(),
                        "",
                        "اكتب اسم اللاعب",
                        rawName -> {
                            if (!isAuthorized(admin)) return;
                            String clean = rawName == null ? "" : rawName.trim();
                            if (clean.isEmpty()) {
                                markTransitioning(admin);
                                openQuickRankGrantList(admin);
                                return;
                            }
                            OfflinePlayer target = plugin.getEconomyManager().findPlayerByName(clean);
                            String resolved = (target != null && target.getName() != null) ? target.getName() : clean;
                            if (target != null) {
                                plugin.getRankManager().setRank(target.getUniqueId(), rank.getId());
                                Player onlineTarget = Bukkit.getPlayer(target.getUniqueId());
                                if (onlineTarget != null && onlineTarget.isOnline()) {
                                    plugin.getScoreboardManager().updatePlayer(onlineTarget);
                                    plugin.getScoreboardManager().updateTablist(onlineTarget);
                                    onlineTarget.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم تعيين رتبتك إلى " + rank.getPillPrefix()));
                                }
                            }
                            plugin.getProxyRankMessenger().pushRankByName(admin, resolved, rank.getId());
                            admin.playSound(admin.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.25f);
                            admin.sendActionBar(ColorUtil.component("&a✔ تم منح " + rank.getPillPrefix() + " &aلـ &f" + resolved + " &7(كل السيرفرات)"));
                            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم تعيين رتبة &f" + resolved + " &aإلى " + rank.getPillPrefix() + " &aعبر الشبكة."));
                            grantSession(admin.getUniqueId());
                            openPlayerManager(admin, 0);
                        },
                        () -> {
                            if (isAuthorized(admin)) {
                                openQuickRankGrantList(admin);
                            }
                        }
                );
            });
        }

        inv.setItem(30, new ItemBuilder(Material.ARROW)
                .name("&b&lرجوع لقائمة اللاعبين")
                .build());
        holder.getClickHandlers().put(30, e -> {
            markTransitioning(admin);
            openPlayerManager(admin, 0);
        });

        inv.setItem(31, new ItemBuilder(Material.BARRIER)
                .name("&c&lإغلاق الجلسة السرية")
                .build());
        holder.getClickHandlers().put(31, e -> {
            revokeSession(admin.getUniqueId());
            new MainMenuGui(plugin).open(admin, false);
        });

        holder.setCloseHandler(e -> {
            if (!transitioning.remove(admin.getUniqueId())) {
                verifiedSessions.remove(admin.getUniqueId());
            }
        });

        MenuTheme.fillEmptyWithGradient(inv);
        plugin.getGuiManager().reopenWithoutHistory(admin, inv, () -> openQuickRankGrantList(admin));
    }

    private List<OfflinePlayer> collectAllPlayers() {
        Map<UUID, OfflinePlayer> byUuid = new LinkedHashMap<>();
        for (Player online : Bukkit.getOnlinePlayers()) {
            byUuid.put(online.getUniqueId(), online);
        }
        for (OfflinePlayer off : Bukkit.getOfflinePlayers()) {
            byUuid.putIfAbsent(off.getUniqueId(), off);
        }
        List<OfflinePlayer> list = new ArrayList<>(byUuid.values());
        list.sort((a, b) -> {
            int onlineCmp = Boolean.compare(b.isOnline(), a.isOnline());
            if (onlineCmp != 0) return onlineCmp;
            String na = a.getName() != null ? a.getName() : a.getUniqueId().toString();
            String nb = b.getName() != null ? b.getName() : b.getUniqueId().toString();
            return na.compareToIgnoreCase(nb);
        });
        return list;
    }
}
