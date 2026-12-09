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

    /**
     * Hierarchy Levels: Owner/OP (3) > Admin (2) > Normal Players (1).
     * Admins CANNOT moderate other Admins or Owners/OPs.
     * Owners/OPs CANNOT moderate other Owners/OPs, but CAN moderate Admins and Players.
     */
    public boolean canModerate(Player actor, Player target) {
        if (actor == null || target == null) return false;
        if (actor.getUniqueId().equals(target.getUniqueId())) return true;
        int actorLevel = plugin.getHierarchyLevel(actor);
        int targetLevel = plugin.getHierarchyLevel(target);
        return actorLevel > targetLevel;
    }

    public boolean canModerateOffline(Player actor, OfflinePlayer target) {
        if (actor == null || target == null) return false;
        if (target.isOnline() && target.getPlayer() != null) {
            return canModerate(actor, target.getPlayer());
        }
        if (actor.getUniqueId().equals(target.getUniqueId())) return true;
        int actorLevel = plugin.getHierarchyLevel(actor);
        return actorLevel > plugin.getHierarchyLevel(target);
    }

    public void sendHierarchyDenied(Player actor) {
        actor.sendMessage(ColorUtil.component(ColorUtil.PREFIX
                + "&cلا يمكنك تنفيذ هذا الإجراء على من هو بنفس رتبتك أو أعلى!"));
        actor.playSound(actor.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.9f, 0.9f);
    }

    public boolean canSeeVanished(Player viewer, Player vanished) {
        if (viewer.equals(vanished)) return true;
        return plugin.getHierarchyLevel(viewer) >= plugin.getHierarchyLevel(vanished);
    }

    public boolean toggleFreeze(Player admin, Player target) {
        if (!canModerate(admin, target)) {
            sendHierarchyDenied(admin);
            return isFrozen(target.getUniqueId());
        }
        UUID id = target.getUniqueId();
        if (frozenPlayers.remove(id)) {
            target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم فك تجميدك بواسطة الإدارة."));
            target.showTitle(Title.title(
                    ColorUtil.component("&a&lتم فك التجميد"),
                    ColorUtil.component("&7يمكنك التحرك الآن"),
                    Title.Times.times(Duration.ZERO, Duration.ofSeconds(2), Duration.ofMillis(300))
            ));
            target.playSound(target.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.2f);
            admin.sendActionBar(ColorUtil.component("&a✔ تم فك تجميد &b" + target.getName()));
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم فك تجميد اللاعب &b" + target.getName()));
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
            admin.sendActionBar(ColorUtil.component("&b❄ تم تجميد &f" + target.getName()));
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&bتم تجميد اللاعب &f" + target.getName()));
            return true;
        }
    }

    public boolean toggleVanish(Player admin) {
        UUID id = admin.getUniqueId();
        if (vanishedAdmins.remove(id)) {
            for (Player other : Bukkit.getOnlinePlayers()) {
                other.showPlayer(plugin, admin);
            }
            admin.sendActionBar(ColorUtil.component("&eالاختفاء التام: معطل (مرئي)"));
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eتم إيقاف وضع الاختفاء التام بصمت."));
            admin.playSound(admin.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.0f);
            return false;
        } else {
            vanishedAdmins.add(id);
            for (Player other : Bukkit.getOnlinePlayers()) {
                if (!canSeeVanished(other, admin)) {
                    other.hidePlayer(plugin, admin);
                } else {
                    other.showPlayer(plugin, admin);
                }
            }
            admin.sendActionBar(ColorUtil.component("&aالاختفاء التام: مفعل (Vanish ON)"));
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم تفعيل وضع الاختفاء التام بصمت (Vanish ON)."));
            admin.playSound(admin.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1.3f);
            return true;
        }
    }

    public boolean kickSilent(Player admin, Player target, String reason) {
        if (!canModerate(admin, target)) {
            sendHierarchyDenied(admin);
            return false;
        }
        String msg = (reason == null || reason.isBlank()) ? "تم طردك بواسطة الإدارة" : reason.trim();
        target.kick(ColorUtil.component(ColorUtil.DEV_SIGNATURE + "\n&c" + msg));
        admin.sendActionBar(ColorUtil.component("&c✔ تم طرد &f" + target.getName() + " &7(" + msg + ")"));
        admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cتم طرد &f" + target.getName() + " &7بصمت (" + msg + ")"));
        return true;
    }

    @SuppressWarnings("deprecation")
    public boolean banSilent(Player admin, OfflinePlayer target, String reason) {
        if (!canModerateOffline(admin, target)) {
            sendHierarchyDenied(admin);
            return false;
        }
        String targetName = target.getName();
        if (targetName == null || targetName.isBlank()) {
            admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cلم يتم العثور على اسم اللاعب."));
            return false;
        }
        String msg = (reason == null || reason.isBlank()) ? "تم حظرك بواسطة الإدارة" : reason.trim();
        Bukkit.getBanList(BanList.Type.NAME).addBan(targetName, msg, (Date) null, admin.getName());
        if (target.isOnline() && target.getPlayer() != null) {
            target.getPlayer().kick(ColorUtil.component(ColorUtil.DEV_SIGNATURE + "\n&4تم حظرك من السيرفر\n&cالسبب: &f" + msg));
        }
        admin.sendActionBar(ColorUtil.component("&4✔ تم حظر &f" + targetName + " &7(" + msg + ")"));
        admin.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&4تم حظر &f" + targetName + " &7بصمت (" + msg + ")"));
        return true;
    }

    public void handleJoinVisibility(Player joining) {
        for (UUID vanishedId : vanishedAdmins) {
            Player admin = Bukkit.getPlayer(vanishedId);
            if (admin != null && admin.isOnline() && !canSeeVanished(joining, admin)) {
                joining.hidePlayer(plugin, admin);
            }
        }
    }

    public void cleanupOnQuit(UUID uuid) {
        vanishedAdmins.remove(uuid);
    }
}
