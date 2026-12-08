package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import net.kyori.adventure.title.Title;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class AdminManager {

    private final SMPCorePlugin plugin;
    private final Set<UUID> frozenPlayers = new HashSet<>();
    private final Set<UUID> vanishedAdmins = new HashSet<>();

    public AdminManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isFrozen(UUID uuid) {
        return frozenPlayers.contains(uuid);
    }

    public boolean isVanished(UUID uuid) {
        return vanishedAdmins.contains(uuid);
    }

    public boolean canModerate(Player actor, Player target) {
        if (actor.getUniqueId().equals(target.getUniqueId())) {
            return true;
        }
        int actorTier = plugin.getHierarchyLevel(actor);
        if (actorTier < 2) {
            actor.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cليست لديك صلاحية الوصول لأوامر الإدارة."));
            return false;
        }
        if (actorTier == 2 && plugin.getHierarchyLevel(target) >= 2) {
            actor.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cحماية الرتب: لا يمكنك تنفيذ أي إجراء إداري على أدمن آخر أو أونر/OP!"));
            actor.playSound(actor.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.9f, 1.0f);
            return false;
        }
        return true;
    }

    public boolean canModerateOffline(Player actor, OfflinePlayer target) {
        if (target.isOnline() && target.getPlayer() != null) {
            return canModerate(actor, target.getPlayer());
        }
        int actorTier = plugin.getHierarchyLevel(actor);
        if (actorTier < 2) return false;
        if (actorTier == 2) {
            if (target.isOp()) {
                actor.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cحماية الرتب: لا يمكنك معاقبة أونر أو OP."));
                return false;
            }
            String rankId = plugin.getRankManager().getRank(target.getUniqueId()).getId();
            if (rankId.equalsIgnoreCase("Admin") || rankId.equalsIgnoreCase("Owner")) {
                actor.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cحماية الرتب: لا يمكنك معاقبة أدمن أو أونر."));
                return false;
            }
        }
        return true;
    }

    public boolean toggleFreeze(Player admin, Player target) {
        if (!canModerate(admin, target)) return isFrozen(target.getUniqueId());
        UUID id = target.getUniqueId();
        if (frozenPlayers.remove(id)) {
            target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم فك تجميدك بواسطة الإدارة."));
            target.showTitle(Title.title(
                    ColorUtil.component("&a&lتم فك التجميد"),
                    ColorUtil.component("&7يمكنك التحرك الآن"),
                    Title.Times.times(Duration.ZERO, Duration.ofSeconds(2), Duration.ofMillis(300))
            ));
            target.playSound(target.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.2f);
            admin.sendActionBar(ColorUtil.component("&aتم فك تجميد &b" + target.getName()));
            return false;
        } else {
            frozenPlayers.add(id);
            target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&c&lتم تجميدك بواسطة الإدارة! لا تغادر السيرفر."));
            target.showTitle(Title.title(
                    ColorUtil.component("&c&lتم تجميدك!"),
                    ColorUtil.component("&7انتظر تعليمات الإدارة"),
                    Title.Times.times(Duration.ZERO, Duration.ofSeconds(3), Duration.ofMillis(300))
            ));
            target.playSound(target.getLocation(), Sound.BLOCK_GLASS_BREAK, 0.9f, 0.8f);
            admin.sendActionBar(ColorUtil.component("&bتم تجميد &f" + target.getName()));
            return true;
        }
    }

    public boolean toggleVanish(Player admin) {
        UUID id = admin.getUniqueId();
        if (vanishedAdmins.remove(id)) {
            for (Player other : Bukkit.getOnlinePlayers()) {
                other.showPlayer(plugin, admin);
            }
            admin.sendActionBar(ColorUtil.component("&eVanish OFF &7| أصبحت مرئياً"));
            admin.playSound(admin.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.0f);
            return false;
        } else {
            vanishedAdmins.add(id);
            int adminTier = plugin.getHierarchyLevel(admin);
            for (Player other : Bukkit.getOnlinePlayers()) {
                if (other.equals(admin)) continue;
                int otherTier = plugin.getHierarchyLevel(other);
                if (otherTier < adminTier) {
                    other.hidePlayer(plugin, admin);
                }
            }
            admin.sendActionBar(ColorUtil.component("&aVanish ON &7| وضع الاختفاء مفعل"));
            admin.playSound(admin.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1.3f);
            return true;
        }
    }

    public void kickSilent(Player admin, Player target, String reason) {
        if (!canModerate(admin, target)) return;
        String msg = (reason == null || reason.isBlank()) ? "تم طردك بواسطة الإدارة" : reason.trim();
        target.kick(ColorUtil.component(ColorUtil.DEV_SIGNATURE + "\n&c" + msg));
        admin.sendActionBar(ColorUtil.component("&cتم طرد &f" + target.getName() + " &7(" + msg + ")"));
    }

    public void banSilent(Player admin, OfflinePlayer target, String reason) {
        if (!canModerateOffline(admin, target)) return;
        String targetName = target.getName() != null ? target.getName() : target.getUniqueId().toString();
        String msg = (reason == null || reason.isBlank()) ? "تم حظرك من السيرفر" : reason.trim();
        Bukkit.getBanList(BanList.Type.NAME).addBan(targetName, msg, (Date) null, admin.getName());
        if (target.isOnline() && target.getPlayer() != null) {
            target.getPlayer().kick(ColorUtil.component(ColorUtil.DEV_SIGNATURE + "\n&4BANNED\n&c" + msg));
        }
        admin.sendActionBar(ColorUtil.component("&4تم حظر &f" + targetName + " &7(" + msg + ")"));
    }

    public void handleJoinVisibility(Player joining) {
        int joinTier = plugin.getHierarchyLevel(joining);
        for (UUID vanishedId : vanishedAdmins) {
            Player admin = Bukkit.getPlayer(vanishedId);
            if (admin != null && admin.isOnline() && !joining.equals(admin) && joinTier < plugin.getHierarchyLevel(admin)) {
                joining.hidePlayer(plugin, admin);
            }
        }
    }

    public void cleanupOnQuit(UUID uuid) {
        vanishedAdmins.remove(uuid);
    }
}
