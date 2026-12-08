package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.*;

public final class TeleportManager {

    public static final class TpaRequest {
        private final UUID sender;
        private final UUID target;
        private final boolean here;
        private final long createdAt;

        public TpaRequest(UUID sender, UUID target, boolean here) {
            this.sender = sender;
            this.target = target;
            this.here = here;
            this.createdAt = System.currentTimeMillis();
        }

        public UUID getSender() { return sender; }
        public UUID getTarget() { return target; }
        public boolean isHere() { return here; }
        public long getCreatedAt() { return createdAt; }
    }

    private final SMPCorePlugin plugin;
    private final Map<UUID, TpaRequest> tpaRequests = new HashMap<>();
    private final Map<UUID, BukkitTask> activeRtpTasks = new HashMap<>();
    private final Map<UUID, Long> rtpCooldowns = new HashMap<>();
    private final Random random = new Random();

    public TeleportManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void sendTpa(Player sender, Player target, boolean here) {
        if (sender.getUniqueId().equals(target.getUniqueId())) {
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cلا يمكنك إرسال طلب انتقال لنفسك."));
            return;
        }
        if (!plugin.getSettingsManager().get(target.getUniqueId()).acceptTpa) {
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cاللاعب &f" + target.getName() + " &cأغلق استقبال طلبات الانتقال."));
            return;
        }

        tpaRequests.put(target.getUniqueId(), new TpaRequest(sender.getUniqueId(), target.getUniqueId(), here));
        sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم إرسال طلب انتقال إلى &b" + target.getName() + "&a."));
        String desc = here ? "&eطلب اللاعب &b" + sender.getName() + " &eأن تنتقل إليه!" : "&eطلب اللاعب &b" + sender.getName() + " &eالانتقال إليك!";
        target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + desc + " &7(/tpaccept أو /tpdeny)"));
        target.playSound(target.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.2f);
    }

    public void acceptTpa(Player target) {
        TpaRequest req = tpaRequests.remove(target.getUniqueId());
        if (req == null || System.currentTimeMillis() - req.getCreatedAt() > 60_000L) {
            target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cلا توجد طلبات انتقال حالية."));
            return;
        }
        Player sender = Bukkit.getPlayer(req.getSender());
        if (sender == null || !sender.isOnline()) {
            target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cاللاعب المرسل غير متصل حالياً."));
            return;
        }
        if (req.isHere()) {
            target.teleport(sender.getLocation());
            target.playSound(target.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
            target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم نقلك إلى &b" + sender.getName() + "&a!"));
        } else {
            sender.teleport(target.getLocation());
            sender.playSound(sender.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم نقلك إلى &b" + target.getName() + "&a!"));
            target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم قبول انتقال &b" + sender.getName() + " &aإليك."));
        }
    }

    public void denyTpa(Player target) {
        TpaRequest req = tpaRequests.remove(target.getUniqueId());
        if (req == null) {
            target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cلا توجد طلبات انتقال حالية."));
            return;
        }
        target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cتم رفض طلب الانتقال."));
        Player sender = Bukkit.getPlayer(req.getSender());
        if (sender != null && sender.isOnline()) {
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cرفض &f" + target.getName() + " &cطلب الانتقال."));
        }
    }

    public void startRtp(Player player, World world, String worldDisplay) {
        UUID uuid = player.getUniqueId();
        long cooldownMs = plugin.getConfig().getLong("rtp.cooldown-seconds", 30L) * 1000L;
        long now = System.currentTimeMillis();
        if (rtpCooldowns.containsKey(uuid) && !player.isOp()) {
            long diff = (rtpCooldowns.get(uuid) + cooldownMs) - now;
            if (diff > 0) {
                long sec = (diff / 1000L) + 1;
                player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cانتظر &e" + sec + " &cثانية قبل استخدام النقل العشوائي مجدداً."));
                return;
            }
        }
        if (world == null) {
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cهذا العالم غير متوفر حالياً."));
            return;
        }

        BukkitTask existing = activeRtpTasks.remove(uuid);
        if (existing != null) existing.cancel();

        int countdownSeconds = Math.max(1, plugin.getConfig().getInt("rtp.countdown-seconds", 5));
        Location startLoc = player.getLocation().clone();

        BukkitTask task = new BukkitRunnable() {
            int secLeft = countdownSeconds;

            @Override
            public void run() {
                if (!player.isOnline()) {
                    activeRtpTasks.remove(uuid);
                    cancel();
                    return;
                }
                Location cur = player.getLocation();
                if (!Objects.equals(cur.getWorld(), startLoc.getWorld()) || cur.distanceSquared(startLoc) > 0.35) {
                    activeRtpTasks.remove(uuid);
                    cancel();
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cتم إلغاء النقل العشوائي بسبب الحركة!"));
                    player.showTitle(Title.title(
                            ColorUtil.component("&c&lتم الإلغاء"),
                            ColorUtil.component("&7تحركت أثناء العد التنازلي"),
                            Title.Times.times(Duration.ZERO, Duration.ofSeconds(1), Duration.ofMillis(300))
                    ));
                    player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.8f, 1.0f);
                    return;
                }

                if (secLeft <= 0) {
                    activeRtpTasks.remove(uuid);
                    cancel();
                    Location safe = findSafeLocation(world);
                    if (safe == null) {
                        player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cلم يتم العثور على موقع آمن، حاول مرة أخرى."));
                        return;
                    }
                    rtpCooldowns.put(uuid, System.currentTimeMillis());
                    player.teleport(safe);
                    player.playSound(safe, Sound.ENTITY_ENDERMAN_TELEPORT, 1.0f, 1.0f);
                    player.showTitle(Title.title(
                            ColorUtil.component("&a&lتم النقل العشوائي!"),
                            ColorUtil.component(worldDisplay),
                            Title.Times.times(Duration.ZERO, Duration.ofSeconds(1), Duration.ofMillis(300))
                    ));
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم نقلك إلى موقع عشوائي آمن في " + worldDisplay
                            + " &7(" + safe.getBlockX() + ", " + safe.getBlockY() + ", " + safe.getBlockZ() + ")"));
                    return;
                }

                player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.15f);
                player.showTitle(Title.title(
                        ColorUtil.component("&b&l" + secLeft),
                        ColorUtil.component("&7النقل العشوائي إلى " + worldDisplay + " - لا تتحرك"),
                        Title.Times.times(Duration.ZERO, Duration.ofMillis(1100), Duration.ZERO)
                ));
                secLeft--;
            }
        }.runTaskTimer(plugin, 0L, 20L);

        activeRtpTasks.put(uuid, task);
    }

    private Location findSafeLocation(World world) {
        int minR = plugin.getConfig().getInt("rtp.min-radius", 500);
        int maxR = plugin.getConfig().getInt("rtp.max-radius", 5000);

        for (int attempt = 0; attempt < 25; attempt++) {
            int x = (random.nextBoolean() ? 1 : -1) * (minR + random.nextInt(Math.max(1, maxR - minR)));
            int z = (random.nextBoolean() ? 1 : -1) * (minR + random.nextInt(Math.max(1, maxR - minR)));

            if (world.getEnvironment() == World.Environment.NETHER) {
                for (int y = 100; y >= 32; y--) {
                    Block feet = world.getBlockAt(x, y, z);
                    Block head = world.getBlockAt(x, y + 1, z);
                    Block ground = world.getBlockAt(x, y - 1, z);
                    if (feet.getType().isAir() && head.getType().isAir() && ground.getType().isSolid()
                            && ground.getType() != Material.LAVA && ground.getType() != Material.MAGMA_BLOCK) {
                        return new Location(world, x + 0.5, y, z + 0.5);
                    }
                }
            } else {
                int y = world.getHighestBlockYAt(x, z);
                if (y <= world.getMinHeight() + 2) continue;
                Block ground = world.getBlockAt(x, y, z);
                if (ground.getType().isSolid() && !ground.isLiquid()
                        && ground.getType() != Material.LAVA && ground.getType() != Material.CACTUS) {
                    return new Location(world, x + 0.5, y + 1.0, z + 0.5);
                }
            }
        }
        return world.getSpawnLocation();
    }
}
