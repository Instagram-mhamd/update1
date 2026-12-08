package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.manager.RankManager;
import dev.abdulrahman.smpcore.manager.TradeManager;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import dev.abdulrahman.smpcore.util.NumberUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;

public final class TradeGui {

    public static final int[] YOUR_SLOTS = {
            9, 10, 11, 12,
            18, 19, 20, 21,
            27, 28, 29, 30
    };

    public static final int[] PARTNER_SLOTS = {
            14, 15, 16, 17,
            23, 24, 25, 26,
            32, 33, 34, 35
    };

    private TradeGui() {
    }

    public static void openMain(SMPCorePlugin plugin, Player player, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(54, MenuTheme.guiTitle("&aالمقايضة"), holder);

        List<TradeManager.TradeRequest> requests = plugin.getTradeManager().getIncomingRequests(player.getUniqueId());

        // Search player button via Anvil GUI
        inv.setItem(3, new ItemBuilder(Material.ANVIL)
                .name("&b&lبحث عن لاعب لإرسال مقايضة (Search Player)")
                .lore("&7اضغط لكتابة اسم اللاعب عبر السندان")
                .build());
        holder.getClickHandlers().put(3, e -> plugin.getAnvilPromptManager().openPrompt(
                player,
                "&bبحث للمقايضة",
                "",
                "اكتب اسم اللاعب",
                name -> {
                    Player target = Bukkit.getPlayerExact(name);
                    if (target == null) {
                        player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cاللاعب &f" + name + " &cغير متصل."));
                    } else {
                        plugin.getTradeManager().sendRequest(player, target);
                    }
                    openMain(plugin, player, false);
                },
                () -> openMain(plugin, player, false)
        ));

        // Incoming Trades button
        inv.setItem(5, new ItemBuilder(Material.WRITABLE_BOOK)
                .name("&e&lطلبات المقايضة الواردة (Incoming Trades)")
                .lore("&7عدد الطلبات الحالية: &a" + requests.size(), "&eاضغط لعرض الطلبات الواردة")
                .glow(!requests.isEmpty())
                .build());
        holder.getClickHandlers().put(5, e -> openIncomingList(plugin, player, true));

        // Online player heads
        int slot = 10;
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other.getUniqueId().equals(player.getUniqueId())) continue;
            if (slot > 43) break;
            if (slot % 9 == 0) slot++;
            if (slot % 9 == 8) slot += 2;
            if (slot > 43) break;

            inv.setItem(slot, new ItemBuilder(Material.PLAYER_HEAD)
                    .skullOwner(other)
                    .name("&b" + other.getName())
                    .lore("&7اضغط لإرسال طلب مقايضة")
                    .build());
            holder.getClickHandlers().put(slot, e -> {
                plugin.getTradeManager().sendRequest(player, other);
                player.closeInventory();
            });
            slot++;
        }

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> openMain(plugin, player, false), recordHistory);
    }

    public static void openIncomingList(SMPCorePlugin plugin, Player player, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(45, MenuTheme.guiTitle("&eطلبات المقايضة الواردة"), holder);

        List<TradeManager.TradeRequest> requests = plugin.getTradeManager().getIncomingRequests(player.getUniqueId());
        int slot = 10;
        for (TradeManager.TradeRequest req : requests) {
            Player sender = Bukkit.getPlayer(req.getSender());
            if (sender == null) continue;
            if (slot > 34) break;
            if (slot % 9 == 0) slot++;
            if (slot % 9 == 8) slot += 2;
            if (slot > 34) break;

            UUID senderId = sender.getUniqueId();
            inv.setItem(slot, new ItemBuilder(Material.PLAYER_HEAD)
                    .skullOwner(sender)
                    .name("&eطلب مقايضة من: &b" + sender.getName())
                    .lore("&7اضغط لاختيار قبول أو رفض الطلب")
                    .build());
            holder.getClickHandlers().put(slot, e -> openRequestDecision(plugin, player, senderId, true));
            slot++;
        }

        if (requests.isEmpty()) {
            inv.setItem(22, new ItemBuilder(Material.BARRIER)
                    .name("&cلا توجد طلبات مقايضة واردة")
                    .lore("&7عندما يرسل لك لاعب طلباً سيظهر هنا")
                    .build());
        }

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> openIncomingList(plugin, player, false), recordHistory);
    }

    public static void openRequestDecision(SMPCorePlugin plugin, Player player, UUID senderId, boolean recordHistory) {
        Player sender = Bukkit.getPlayer(senderId);
        String senderName = sender != null ? sender.getName() : "Player";

        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(27, MenuTheme.guiTitle("&eطلب من " + senderName), holder);

        // Green Accept button
        inv.setItem(11, new ItemBuilder(Material.LIME_WOOL)
                .name("&a&lقبول المقايضة (Accept)")
                .lore("&7اضغط لبدء المقايضة المباشرة مع &b" + senderName)
                .glow(true)
                .build());
        holder.getClickHandlers().put(11, e -> plugin.getTradeManager().acceptRequest(player, senderId));

        // Player info
        if (sender != null) {
            inv.setItem(13, new ItemBuilder(Material.PLAYER_HEAD)
                    .skullOwner(sender)
                    .name("&b" + senderName)
                    .lore("&7يرغب في المقايضة معك")
                    .build());
        }

        // Red Reject button
        inv.setItem(15, new ItemBuilder(Material.RED_WOOL)
                .name("&c&lحذف / رفض المقايضة (Decline)")
                .lore("&7اضغط لرفض الطلب")
                .build());
        holder.getClickHandlers().put(15, e -> {
            plugin.getTradeManager().declineRequest(player.getUniqueId(), senderId);
            openIncomingList(plugin, player, false);
        });

        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> openRequestDecision(plugin, player, senderId, false), recordHistory);
    }

    public static void openLiveTrade(SMPCorePlugin plugin, Player player, TradeManager.TradeSession session) {
        Player partner = Bukkit.getPlayer(session.getOther(player.getUniqueId()));
        String partnerName = partner != null ? partner.getName() : "Partner";

        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(54, MenuTheme.guiTitle("&aمقايضة &7| &b" + partnerName), holder);

        holder.setAllowPlayerInventoryClick(true);

        // Clicking player's bottom inventory adds the item to their first free unlocked trade slot
        holder.setBottomClickHandler(event -> {
            event.setCancelled(true);
            ItemStack clicked = event.getCurrentItem();
            if (clicked == null || clicked.getType().isAir()) return;

            int allowedSlots = plugin.getRankManager().getRank(player.getUniqueId()).getTradeSlots();
            ItemStack[] offer = session.getItems(player.getUniqueId());
            int freeIdx = -1;
            for (int i = 0; i < Math.min(12, allowedSlots); i++) {
                if (offer[i] == null || offer[i].getType().isAir()) {
                    freeIdx = i;
                    break;
                }
            }
            if (freeIdx == -1) {
                player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cوصلت للحد الأقصى لخانات المقايضة المتاحة لرتبتك (&e" + allowedSlots + "&c)."));
                player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1.0f);
                return;
            }

            offer[freeIdx] = clicked.clone();
            event.setCurrentItem(null);
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.2f);
            plugin.getTradeManager().resetConfirmations(session);
            plugin.getTradeManager().refreshBoth(session);
        });

        // Clicking one of YOUR_SLOTS returns item back to player inventory
        int allowedSlots = plugin.getRankManager().getRank(player.getUniqueId()).getTradeSlots();
        for (int i = 0; i < 12; i++) {
            final int idx = i;
            if (i < allowedSlots) {
                holder.getClickHandlers().put(YOUR_SLOTS[i], e -> {
                    ItemStack[] offer = session.getItems(player.getUniqueId());
                    ItemStack current = offer[idx];
                    if (current == null || current.getType().isAir()) return;
                    offer[idx] = null;
                    var left = player.getInventory().addItem(current);
                    for (ItemStack drop : left.values()) {
                        player.getWorld().dropItemNaturally(player.getLocation(), drop);
                    }
                    plugin.getTradeManager().resetConfirmations(session);
                    plugin.getTradeManager().refreshBoth(session);
                });
            }
        }

        // Money Anvil button (slot 39)
        holder.getClickHandlers().put(39, e -> {
            session.setInAnvil(player.getUniqueId(), true);
            plugin.getTradeManager().resetConfirmations(session);
            plugin.getAnvilPromptManager().openPrompt(
                    player,
                    "&eالمبلغ المالي",
                    "",
                    "أدخل المبلغ (مثال: 10k أو 1m)",
                    raw -> {
                        session.setInAnvil(player.getUniqueId(), false);
                        if (session.isFinished()) return;
                        double amount = NumberUtil.parseAmount(raw);
                        if (Double.isNaN(amount) || amount < 0) {
                            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cمبلغ غير صالح."));
                        } else if (!plugin.getEconomyManager().has(player.getUniqueId(), amount)) {
                            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cرصيدك غير كافٍ لهذا المبلغ!"));
                        } else {
                            session.setMoney(player.getUniqueId(), amount);
                            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم تحديد المبلغ المعروض: &e" + NumberUtil.formatMoney(amount)));
                        }
                        openLiveTrade(plugin, player, session);
                        plugin.getTradeManager().refreshBoth(session);
                    },
                    () -> {
                        session.setInAnvil(player.getUniqueId(), false);
                        if (!session.isFinished()) {
                            openLiveTrade(plugin, player, session);
                            plugin.getTradeManager().refreshBoth(session);
                        }
                    }
            );
        });

        // Confirm Trade button (slot 40)
        holder.getClickHandlers().put(40, e -> plugin.getTradeManager().toggleConfirm(player, session));

        // Cancel button (slot 49)
        holder.getClickHandlers().put(49, e -> plugin.getTradeManager().cancelSession(session, "&cتم إلغاء المقايضة."));

        // Close handler cancels session unless transitioning to Anvil
        holder.setCloseHandler(event -> {
            if (!session.isFinished() && !session.isInAnvil(player.getUniqueId())) {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!session.isFinished() && !session.isInAnvil(player.getUniqueId())) {
                        plugin.getTradeManager().cancelSession(session, "&cتم إغلاق واجهة المقايضة وإعادة الأغراض.");
                    }
                });
            }
        });

        plugin.getGuiManager().reopenWithoutHistory(player, inv, () -> openLiveTrade(plugin, player, session));
        refreshInventoryContents(plugin, player, session);
    }

    public static void refreshInventoryContents(SMPCorePlugin plugin, Player player, TradeManager.TradeSession session) {
        if (!(player.getOpenInventory().getTopInventory().getHolder() instanceof GuiManager.CustomGuiHolder)) {
            return;
        }
        Inventory inv = player.getOpenInventory().getTopInventory();
        if (inv.getSize() != 54) return;

        UUID selfId = player.getUniqueId();
        UUID partnerId = session.getOther(selfId);
        Player partner = Bukkit.getPlayer(partnerId);
        String partnerName = partner != null ? partner.getName() : "Partner";

        int selfAllowed = plugin.getRankManager().getRank(selfId).getTradeSlots();
        int partnerAllowed = plugin.getRankManager().getRank(partnerId).getTradeSlots();

        // Top headers & dividers
        for (int s = 0; s < 54; s++) {
            int row = s / 9;
            int col = s % 9;
            if (row == 0 || row == 5 || col == 4) {
                inv.setItem(s, MenuTheme.gradientPane(s));
            }
        }

        inv.setItem(1, new ItemBuilder(Material.PLAYER_HEAD).skullOwner(player)
                .name("&bعرضك أنت (" + player.getName() + ")")
                .lore("&7رتبتك تتيح لك: &e" + selfAllowed + " &7خانات")
                .build());
        inv.setItem(7, new ItemBuilder(Material.PLAYER_HEAD).skullOwner(partner)
                .name("&eعرض الطرف الآخر (" + partnerName + ")")
                .lore("&7رتبته تتيح له: &e" + partnerAllowed + " &7خانات")
                .build());

        // Populate YOUR_SLOTS
        ItemStack[] myItems = session.getItems(selfId);
        for (int i = 0; i < 12; i++) {
            if (i >= selfAllowed) {
                RankManager.Rank req = plugin.getRankManager().getRequiredRankForTradeSlot(i);
                String reqName = req != null ? req.getDisplayName() : "&cأعلى";
                inv.setItem(YOUR_SLOTS[i], new ItemBuilder(Material.IRON_BARS)
                        .name("&cخانة مقفلة")
                        .lore("&7يتطلب رتبة: " + reqName)
                        .build());
            } else if (myItems[i] != null && !myItems[i].getType().isAir()) {
                inv.setItem(YOUR_SLOTS[i], myItems[i].clone());
            } else {
                inv.setItem(YOUR_SLOTS[i], null);
            }
        }

        // Populate PARTNER_SLOTS
        ItemStack[] partnerItems = session.getItems(partnerId);
        for (int i = 0; i < 12; i++) {
            if (i >= partnerAllowed) {
                RankManager.Rank req = plugin.getRankManager().getRequiredRankForTradeSlot(i);
                String reqName = req != null ? req.getDisplayName() : "&cأعلى";
                inv.setItem(PARTNER_SLOTS[i], new ItemBuilder(Material.IRON_BARS)
                        .name("&cخانة مقفلة لدى الطرف الآخر")
                        .lore("&7يتطلب رتبة: " + reqName)
                        .build());
            } else if (partnerItems[i] != null && !partnerItems[i].getType().isAir()) {
                inv.setItem(PARTNER_SLOTS[i], partnerItems[i].clone());
            } else {
                inv.setItem(PARTNER_SLOTS[i], null);
            }
        }

        // Row 4 controls
        for (int s = 36; s <= 44; s++) {
            inv.setItem(s, MenuTheme.gradientPane(s));
        }

        double myMoney = session.getMoney(selfId);
        double partnerMoney = session.getMoney(partnerId);

        inv.setItem(38, new ItemBuilder(Material.GOLD_INGOT)
                .name("&6المال المعروض منك: &e" + NumberUtil.formatMoney(myMoney))
                .lore("&7سيُخصم منك عند إتمام المقايضة")
                .build());

        inv.setItem(39, new ItemBuilder(Material.ANVIL)
                .name("&e&lإضافة/تعديل المبلغ المالي")
                .lore("&7اضغط لإدخال المبلغ بالسندان (يدعم 10k, 1m)")
                .build());

        boolean selfReady = session.isConfirmed(selfId);
        boolean partnerReady = session.isConfirmed(partnerId);
        int cd = session.getCountdown();
        if (cd >= 0) {
            inv.setItem(40, new ItemBuilder(Material.CLOCK)
                    .name("&a&lجارٍ إتمام المقايضة خلال &e&l" + cd + " &a&lثوانٍ...")
                    .lore("&7أي تعديل أو إغلاق سيلغي العد التنازلي")
                    .amount(Math.max(1, cd))
                    .glow(true)
                    .build());
        } else {
            inv.setItem(40, new ItemBuilder(selfReady ? Material.LIME_DYE : Material.EMERALD)
                    .name(selfReady ? "&a&lتم التأكيد - بانتظار الطرف الآخر" : "&a&lبدء المقايضة / تأكيد (Confirm Trade)")
                    .lore(
                            "&7تأكيدك: " + (selfReady ? "&aنعم" : "&cلا"),
                            "&7تأكيد " + partnerName + ": " + (partnerReady ? "&aنعم" : "&cلا"),
                            "&eاضغط للتأكيد أو الإلغاء"
                    )
                    .glow(selfReady)
                    .build());
        }

        inv.setItem(42, new ItemBuilder(Material.GOLD_BLOCK)
                .name("&e&lالمال المعروض من " + partnerName + ": &a" + NumberUtil.formatMoney(partnerMoney))
                .lore("&7ستحصل على هذا المبلغ فور إتمام الصفقة")
                .glow(partnerMoney > 0)
                .build());

        inv.setItem(4, new ItemBuilder(partnerReady ? Material.LIME_STAINED_GLASS_PANE : Material.ORANGE_STAINED_GLASS_PANE)
                .name(partnerReady ? "&aالطرف الآخر جاهز للتأكيد" : "&eالطرف الآخر لم يؤكد بعد")
                .build());

        inv.setItem(49, new ItemBuilder(Material.BARRIER)
                .name("&c&lإلغاء المقايضة")
                .lore("&7اضغط لإلغاء المقايضة واسترداد أغراضك")
                .build());
    }
}
