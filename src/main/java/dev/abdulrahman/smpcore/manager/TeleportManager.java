package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import org.bukkit.*;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public final class TeleportManager {

    public record TpaRequest(UUID sender, boolean here, long expiresAt) {}

    private final SMPCorePlugin plugin;
    private final Map<UUID, TpaRequest> tpaRequests = new HashMap<>();
    private final Map<UUID, Long> rtpCooldowns = new HashMap<>();
    private final Map<UUID, UUID> lastMessenger = new HashMap<>();

    public TeleportManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void sendTpa(Player sender, Player target, boolean here) {
        if (sender.getUniqueId().equals(target.getUniqueId())) return;
        if (!plugin.getSettingsManager().get(target.getUniqueId()).acceptTpa) {
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cهذا اللاعب أغلق طلبات الانتقال."));
            return;
        }
        tpaRequests.put(target.getUniqueId(), new TpaRequest(sender.getUniqueId(), here, System.currentTimeMillis() + 60_000L));
        sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم إرسال طلب الانتقال إلى &b" + target.getName()));
        target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eأرسل لك &b" + sender.getName() + " &eطلب انتقال (/tpaccept أو /tpdeny)."));
    }

    public void acceptTpa(Player target) {
        TpaRequest req = tpaRequests.remove(target.getUniqueId());
        if (req == null || req.expiresAt() < System.currentTimeMillis()) {
            target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cليست لديك طلبات انتقال صالحة."));
            return;
        }
        Player sender = Bukkit.getPlayer(req.sender());
        if (sender == null) return;
        if (req.here()) target.teleport(sender.getLocation());
        else sender.teleport(target.getLocation());
        target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم قبول طلب الانتقال."));
    }

    public void denyTpa(Player target) {
        if (tpaRequests.remove(target.getUniqueId()) != null) {
            target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cتم رفض طلب الانتقال."));
        }
    }

    public void randomTeleport(Player player, String worldName) {
        long now = System.currentTimeMillis();
        long cdMs = plugin.getConfig().getLong("rtp.cooldown-seconds", 30L) * 1000L;
        long last = rtpCooldowns.getOrDefault(player.getUniqueId(), 0L);
        if (now - last < cdMs && !plugin.isAdminOrOwner(player)) {
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cانتظر قليلاً قبل استخدام النقل العشوائي مجدداً."));
            return;
        }
        World w = Bukkit.getWorld(worldName);
        if (w == null) return;
        int min = plugin.getConfig().getInt("rtp.min-radius", 500);
        int max = plugin.getConfig().getInt("rtp.max-radius", 5000);
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int x = (rng.nextBoolean() ? 1 : -1) * rng.nextInt(min, max + 1);
        int z = (rng.nextBoolean() ? 1 : -1) * rng.nextInt(min, max + 1);
        int y = w.getEnvironment() == World.Environment.NETHER ? 70 : w.getHighestBlockYAt(x, z) + 1;
        Location dest = new Location(w, x + 0.5, y, z + 0.5);
        rtpCooldowns.put(player.getUniqueId(), now);
        player.teleport(dest);
        player.playSound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 1.1f);
        player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم نقلك عشوائياً إلى &e(" + x + ", " + y + ", " + z + ")"));
    }

    public void sendPrivateMessage(Player sender, Player target, String message) {
        if (!plugin.getSettingsManager().get(target.getUniqueId()).acceptPrivateMessages) {
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cهذا اللاعب أغلق الرسائل الخاصة."));
            return;
        }
        lastMessenger.put(sender.getUniqueId(), target.getUniqueId());
        lastMessenger.put(target.getUniqueId(), sender.getUniqueId());
        sender.sendMessage(ColorUtil.component("&8[&bأنت &8→ &b" + target.getName() + "&8] &f" + message));
        target.sendMessage(ColorUtil.component("&8[&b" + sender.getName() + " &8→ &bأنت&8] &f" + message));
    }

    public void replyPrivateMessage(Player sender, String message) {
        UUID last = lastMessenger.get(sender.getUniqueId());
        Player target = last != null ? Bukkit.getPlayer(last) : null;
        if (target == null) {
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cلا يوجد لاعب للرد عليه."));
            return;
        }
        sendPrivateMessage(sender, target, message);
    }
}
