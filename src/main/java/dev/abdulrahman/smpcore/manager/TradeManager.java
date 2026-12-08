package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.gui.TradeGui;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.NumberUtil;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

public final class TradeManager {

    public static final class TradeRequest {
        private final UUID sender;
        private final UUID target;
        private final long createdAt;

        public TradeRequest(UUID sender, UUID target) {
            this.sender = sender;
            this.target = target;
            this.createdAt = System.currentTimeMillis();
        }

        public UUID getSender() { return sender; }
        public UUID getTarget() { return target; }
        public long getCreatedAt() { return createdAt; }
    }

    public static final class TradeSession {
        private final UUID playerA;
        private final UUID playerB;
        private final ItemStack[] itemsA = new ItemStack[12];
        private final ItemStack[] itemsB = new ItemStack[12];
        private double moneyA = 0.0;
        private double moneyB = 0.0;
        private boolean confirmedA = false;
        private boolean confirmedB = false;
        private boolean inAnvilA = false;
        private boolean inAnvilB = false;
        private int countdown = -1;
        private BukkitTask countdownTask;
        private boolean finished = false;

        public TradeSession(UUID playerA, UUID playerB) {
            this.playerA = playerA;
            this.playerB = playerB;
        }

        public UUID getPlayerA() { return playerA; }
        public UUID getPlayerB() { return playerB; }
        public boolean isA(UUID uuid) { return playerA.equals(uuid); }
        public UUID getOther(UUID uuid) { return isA(uuid) ? playerB : playerA; }
        public ItemStack[] getItems(UUID uuid) { return isA(uuid) ? itemsA : itemsB; }
        public ItemStack[] getOtherItems(UUID uuid) { return isA(uuid) ? itemsB : itemsA; }
        public double getMoney(UUID uuid) { return isA(uuid) ? moneyA : moneyB; }
        public double getOtherMoney(UUID uuid) { return isA(uuid) ? moneyB : moneyA; }
        public void setMoney(UUID uuid, double amount) {
            if (isA(uuid)) moneyA = amount;
            else moneyB = amount;
        }
        public boolean isConfirmed(UUID uuid) { return isA(uuid) ? confirmedA : confirmedB; }
        public boolean isOtherConfirmed(UUID uuid) { return isA(uuid) ? confirmedB : confirmedA; }
        public void setConfirmed(UUID uuid, boolean val) {
            if (isA(uuid)) confirmedA = val;
            else confirmedB = val;
        }
        public boolean isInAnvil(UUID uuid) { return isA(uuid) ? inAnvilA : inAnvilB; }
        public void setInAnvil(UUID uuid, boolean val) {
            if (isA(uuid)) inAnvilA = val;
            else inAnvilB = val;
        }
        public int getCountdown() { return countdown; }
        public void setCountdown(int countdown) { this.countdown = countdown; }
        public BukkitTask getCountdownTask() { return countdownTask; }
        public void setCountdownTask(BukkitTask task) { this.countdownTask = task; }
        public boolean isFinished() { return finished; }
        public void setFinished(boolean finished) { this.finished = finished; }
    }

    private final SMPCorePlugin plugin;
    private final Map<UUID, List<TradeRequest>> incomingRequests = new HashMap<>();
    private final Map<UUID, TradeSession> activeSessions = new HashMap<>();

    public TradeManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public List<TradeRequest> getIncomingRequests(UUID target) {
        long expireMs = plugin.getConfig().getLong("trade.request-expire-seconds", 60L) * 1000L;
        List<TradeRequest> list = incomingRequests.computeIfAbsent(target, k -> new ArrayList<>());
        list.removeIf(r -> (System.currentTimeMillis() - r.getCreatedAt()) > expireMs || Bukkit.getPlayer(r.getSender()) == null);
        return list;
    }

    public void sendRequest(Player sender, Player target) {
        if (sender.getUniqueId().equals(target.getUniqueId())) {
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cلا يمكنك إرسال طلب مقايضة لنفسك."));
            return;
        }
        if (!plugin.getSettingsManager().get(target.getUniqueId()).acceptTrade) {
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cاللاعب &f" + target.getName() + " &cأغلق استقبال طلبات المقايضة."));
            return;
        }
        if (activeSessions.containsKey(target.getUniqueId()) || activeSessions.containsKey(sender.getUniqueId())) {
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cأحد الطرفين مشغول في مقايضة حالية."));
            return;
        }

        List<TradeRequest> list = getIncomingRequests(target.getUniqueId());
        boolean exists = list.stream().anyMatch(r -> r.getSender().equals(sender.getUniqueId()));
        if (exists) {
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eلقد أرسلت طلب مقايضة بالفعل إلى &f" + target.getName() + "&e."));
            return;
        }

        list.add(new TradeRequest(sender.getUniqueId(), target.getUniqueId()));
        sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم إرسال طلب مقايضة إلى &b" + target.getName() + "&a."));
        target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eوصلك طلب مقايضة من &b" + sender.getName() + "&e! افتح &b/trade &eلعرض الطلبات الواردة."));
        target.playSound(target.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.2f);
    }

    public void declineRequest(UUID target, UUID sender) {
        List<TradeRequest> list = getIncomingRequests(target);
        list.removeIf(r -> r.getSender().equals(sender));
        Player s = Bukkit.getPlayer(sender);
        Player t = Bukkit.getPlayer(target);
        if (s != null && t != null) {
            s.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cرفض اللاعب &f" + t.getName() + " &cطلب المقايضة."));
        }
    }

    public void acceptRequest(Player target, UUID senderId) {
        List<TradeRequest> list = getIncomingRequests(target.getUniqueId());
        boolean removed = list.removeIf(r -> r.getSender().equals(senderId));
        Player sender = Bukkit.getPlayer(senderId);
        if (!removed || sender == null || !sender.isOnline()) {
            target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cانتهى طلب المقايضة أو اللاعب غير متصل."));
            return;
        }
        if (activeSessions.containsKey(senderId) || activeSessions.containsKey(target.getUniqueId())) {
            target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cأحد اللاعبين في مقايضة أخرى."));
            return;
        }

        TradeSession session = new TradeSession(sender.getUniqueId(), target.getUniqueId());
        activeSessions.put(sender.getUniqueId(), session);
        activeSessions.put(target.getUniqueId(), session);

        TradeGui.openLiveTrade(plugin, sender, session);
        TradeGui.openLiveTrade(plugin, target, session);
    }

    public TradeSession getSession(UUID uuid) {
        return activeSessions.get(uuid);
    }

    public void resetConfirmations(TradeSession session) {
        session.setConfirmed(session.getPlayerA(), false);
        session.setConfirmed(session.getPlayerB(), false);
        if (session.getCountdownTask() != null) {
            session.getCountdownTask().cancel();
            session.setCountdownTask(null);
        }
        session.setCountdown(-1);
    }

    public void refreshBoth(TradeSession session) {
        Player a = Bukkit.getPlayer(session.getPlayerA());
        Player b = Bukkit.getPlayer(session.getPlayerB());
        if (a != null && !session.isInAnvil(a.getUniqueId())) {
            TradeGui.refreshInventoryContents(plugin, a, session);
        }
        if (b != null && !session.isInAnvil(b.getUniqueId())) {
            TradeGui.refreshInventoryContents(plugin, b, session);
        }
    }

    public void toggleConfirm(Player player, TradeSession session) {
        UUID uuid = player.getUniqueId();
        boolean next = !session.isConfirmed(uuid);
        session.setConfirmed(uuid, next);

        if (!next) {
            resetConfirmations(session);
            refreshBoth(session);
            return;
        }

        if (session.isConfirmed(session.getPlayerA()) && session.isConfirmed(session.getPlayerB())) {
            startCountdown(session);
        } else {
            refreshBoth(session);
        }
    }

    private void startCountdown(TradeSession session) {
        if (session.getCountdownTask() != null) {
            session.getCountdownTask().cancel();
        }
        int total = Math.max(1, plugin.getConfig().getInt("trade.confirm-countdown-seconds", 3));
        session.setCountdown(total);
        refreshBoth(session);

        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                if (session.isFinished()) {
                    cancel();
                    return;
                }
                Player a = Bukkit.getPlayer(session.getPlayerA());
                Player b = Bukkit.getPlayer(session.getPlayerB());
                if (a == null || b == null || !a.isOnline() || !b.isOnline()) {
                    cancelSession(session, "&cتم إلغاء المقايضة لانقطاع اتصال أحد اللاعبين.");
                    cancel();
                    return;
                }

                int current = session.getCountdown();
                if (current <= 0) {
                    cancel();
                    completeTrade(session, a, b);
                    return;
                }

                a.playSound(a.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.3f);
                b.playSound(b.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.3f);
                refreshBoth(session);
                session.setCountdown(current - 1);
            }
        }.runTaskTimer(plugin, 20L, 20L);

        session.setCountdownTask(task);
    }

    private void completeTrade(TradeSession session, Player a, Player b) {
        if (session.isFinished()) return;

        double mA = session.getMoney(a.getUniqueId());
        double mB = session.getMoney(b.getUniqueId());

        if (!plugin.getEconomyManager().has(a.getUniqueId(), mA) || !plugin.getEconomyManager().has(b.getUniqueId(), mB)) {
            cancelSession(session, "&cفشلت المقايضة لعدم توفر الرصيد الكافي لدى أحد الطرفين.");
            return;
        }

        session.setFinished(true);
        if (session.getCountdownTask() != null) {
            session.getCountdownTask().cancel();
        }
        activeSessions.remove(a.getUniqueId());
        activeSessions.remove(b.getUniqueId());

        if (mA > 0) {
            plugin.getEconomyManager().withdraw(a.getUniqueId(), mA);
            plugin.getEconomyManager().deposit(b.getUniqueId(), mA);
        }
        if (mB > 0) {
            plugin.getEconomyManager().withdraw(b.getUniqueId(), mB);
            plugin.getEconomyManager().deposit(a.getUniqueId(), mB);
        }

        giveItems(b, session.getItems(a.getUniqueId()));
        giveItems(a, session.getItems(b.getUniqueId()));

        a.closeInventory();
        b.closeInventory();

        a.playSound(a.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.2f);
        b.playSound(b.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.2f);

        a.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتمت المقايضة بنجاح مع &b" + b.getName() + "&a!"
                + (mB > 0 ? " &7(+&e" + NumberUtil.formatMoney(mB) + "&7)" : "")));
        b.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتمت المقايضة بنجاح مع &b" + a.getName() + "&a!"
                + (mA > 0 ? " &7(+&e" + NumberUtil.formatMoney(mA) + "&7)" : "")));
    }

    public void cancelSession(TradeSession session, String reason) {
        if (session.isFinished()) return;
        session.setFinished(true);
        if (session.getCountdownTask() != null) {
            session.getCountdownTask().cancel();
        }
        activeSessions.remove(session.getPlayerA());
        activeSessions.remove(session.getPlayerB());

        Player a = Bukkit.getPlayer(session.getPlayerA());
        Player b = Bukkit.getPlayer(session.getPlayerB());

        if (a != null) {
            giveItems(a, session.getItems(a.getUniqueId()));
            if (!session.isInAnvil(a.getUniqueId())) {
                a.closeInventory();
            }
            a.sendMessage(ColorUtil.component(ColorUtil.PREFIX + reason));
            a.playSound(a.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
        }
        if (b != null) {
            giveItems(b, session.getItems(b.getUniqueId()));
            if (!session.isInAnvil(b.getUniqueId())) {
                b.closeInventory();
            }
            b.sendMessage(ColorUtil.component(ColorUtil.PREFIX + reason));
            b.playSound(b.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
        }
    }

    private void giveItems(Player player, ItemStack[] items) {
        for (ItemStack item : items) {
            if (item == null || item.getType().isAir()) continue;
            Map<Integer, ItemStack> left = player.getInventory().addItem(item.clone());
            for (ItemStack overflow : left.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), overflow);
            }
        }
    }

    public void shutdownAll() {
        for (TradeSession session : new HashSet<>(activeSessions.values())) {
            cancelSession(session, "&cتم إغلاق المقايضة بسبب إعادة تشغيل الخادم.");
        }
    }
}
