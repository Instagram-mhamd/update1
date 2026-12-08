package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;

public final class TeamManager {

    public static final class Team {
        private final String id;
        private String name;
        private UUID leader;
        private final Set<UUID> members = new LinkedHashSet<>();

        public Team(String id, String name, UUID leader) {
            this.id = id;
            this.name = name;
            this.leader = leader;
            this.members.add(leader);
        }

        public String getId() { return id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public UUID getLeader() { return leader; }
        public void setLeader(UUID leader) { this.leader = leader; }
        public Set<UUID> getMembers() { return members; }
    }

    private final SMPCorePlugin plugin;
    private final Map<String, Team> teams = new LinkedHashMap<>();
    private final Map<UUID, String> playerTeamMap = new HashMap<>();
    private final Map<UUID, String> pendingInvites = new HashMap<>();
    private final Set<UUID> teamChatToggled = new HashSet<>();
    private File file;
    private FileConfiguration config;

    public TeamManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        file = new File(plugin.getDataFolder(), "data/teams.yml");
        if (!file.exists()) {
            file.getParentFile().mkdirs();
            try {
                file.createNewFile();
            } catch (IOException ignored) {
            }
        }
        config = YamlConfiguration.loadConfiguration(file);
        teams.clear();
        playerTeamMap.clear();

        ConfigurationSection sec = config.getConfigurationSection("teams");
        if (sec != null) {
            for (String id : sec.getKeys(false)) {
                ConfigurationSection t = sec.getConfigurationSection(id);
                if (t == null) continue;
                String name = t.getString("name", id);
                String leaderStr = t.getString("leader", "");
                try {
                    UUID leader = UUID.fromString(leaderStr);
                    Team team = new Team(id, name, leader);
                    for (String mStr : t.getStringList("members")) {
                        try {
                            UUID m = UUID.fromString(mStr);
                            team.getMembers().add(m);
                            playerTeamMap.put(m, id);
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                    playerTeamMap.put(leader, id);
                    teams.put(id, team);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }

    public void save() {
        if (config == null || file == null) return;
        config.set("teams", null);
        for (Team team : teams.values()) {
            String base = "teams." + team.getId() + ".";
            config.set(base + "name", team.getName());
            config.set(base + "leader", team.getLeader().toString());
            List<String> mems = new ArrayList<>();
            for (UUID u : team.getMembers()) {
                mems.add(u.toString());
            }
            config.set(base + "members", mems);
        }
        try {
            config.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save teams.yml: " + e.getMessage());
        }
    }

    public Team getTeamByPlayer(UUID uuid) {
        String id = playerTeamMap.get(uuid);
        return id == null ? null : teams.get(id);
    }

    public Team getTeamByName(String name) {
        if (name == null) return null;
        return teams.get(name.toLowerCase(Locale.ROOT));
    }

    public String getPendingInvite(UUID player) {
        return pendingInvites.get(player);
    }

    public boolean isTeamChatToggled(UUID player) {
        return teamChatToggled.contains(player);
    }

    public boolean toggleTeamChat(UUID player) {
        if (teamChatToggled.contains(player)) {
            teamChatToggled.remove(player);
            return false;
        }
        teamChatToggled.add(player);
        return true;
    }

    public boolean createTeam(Player leader, String rawName) {
        if (getTeamByPlayer(leader.getUniqueId()) != null) {
            leader.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cأنت بالفعل عضو في تيم!"));
            return false;
        }
        String clean = rawName == null ? "" : rawName.trim().replaceAll("[^A-Za-z0-9_\\u0600-\\u06FF]", "");
        if (clean.length() < 2 || clean.length() > 16) {
            leader.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cاسم التيم يجب أن يكون بين 2 و 16 حرفاً."));
            return false;
        }
        String id = clean.toLowerCase(Locale.ROOT);
        if (teams.containsKey(id)) {
            leader.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cيوجد تيم بهذا الاسم بالفعل."));
            return false;
        }

        Team team = new Team(id, clean, leader.getUniqueId());
        teams.put(id, team);
        playerTeamMap.put(leader.getUniqueId(), id);
        save();

        leader.playSound(leader.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.2f);
        leader.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم إنشاء التيم &b" + clean + " &aبنجاح! &7(القتال الحر مفعل بين الأعضاء)"));
        return true;
    }

    public void invitePlayer(Player sender, Player target) {
        Team team = getTeamByPlayer(sender.getUniqueId());
        if (team == null) {
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cليس لديك تيم."));
            return;
        }
        if (!team.getLeader().equals(sender.getUniqueId())) {
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cفقط قائد التيم يمكنه إرسال الدعوات."));
            return;
        }
        if (getTeamByPlayer(target.getUniqueId()) != null) {
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cهذا اللاعب منضم بالفعل لتيم آخر."));
            return;
        }
        pendingInvites.put(target.getUniqueId(), team.getId());
        sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم إرسال دعوة انضمام إلى &b" + target.getName()));
        target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eدعاك اللاعب &b" + sender.getName()
                + " &eللانضمام إلى تيم &b" + team.getName() + "&e! افتح &b/team &eللقبول."));
        target.playSound(target.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.2f);
    }

    public void acceptInvite(Player player) {
        String teamId = pendingInvites.remove(player.getUniqueId());
        if (teamId == null) {
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cليست لديك دعوات تيم حالية."));
            return;
        }
        Team team = teams.get(teamId);
        if (team == null) {
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cهذا التيم لم يعد موجوداً."));
            return;
        }
        if (getTeamByPlayer(player.getUniqueId()) != null) {
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cأنت في تيم بالفعل."));
            return;
        }
        team.getMembers().add(player.getUniqueId());
        playerTeamMap.put(player.getUniqueId(), team.getId());
        save();

        broadcastTeam(team, "&aانضم اللاعب &b" + player.getName() + " &aإلى التيم!");
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.2f);
    }

    public void declineInvite(Player player) {
        if (pendingInvites.remove(player.getUniqueId()) != null) {
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cتم رفض دعوة التيم."));
        }
    }

    public void leaveOrDisband(Player player) {
        Team team = getTeamByPlayer(player.getUniqueId());
        if (team == null) {
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cأنت لست في أي تيم."));
            return;
        }
        if (team.getLeader().equals(player.getUniqueId())) {
            for (UUID member : team.getMembers()) {
                playerTeamMap.remove(member);
                teamChatToggled.remove(member);
                Player p = Bukkit.getPlayer(member);
                if (p != null) {
                    p.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cتم حل التيم &f" + team.getName() + " &cبواسطة القائد."));
                }
            }
            teams.remove(team.getId());
        } else {
            team.getMembers().remove(player.getUniqueId());
            playerTeamMap.remove(player.getUniqueId());
            teamChatToggled.remove(player.getUniqueId());
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eغادرت التيم &f" + team.getName() + "&e."));
            broadcastTeam(team, "&eغادر اللاعب &f" + player.getName() + " &eالتيم.");
        }
        save();
    }

    public void kickMember(Player leader, UUID targetUuid) {
        Team team = getTeamByPlayer(leader.getUniqueId());
        if (team == null || !team.getLeader().equals(leader.getUniqueId())) return;
        if (leader.getUniqueId().equals(targetUuid)) return;
        if (team.getMembers().remove(targetUuid)) {
            playerTeamMap.remove(targetUuid);
            teamChatToggled.remove(targetUuid);
            save();
            Player target = Bukkit.getPlayer(targetUuid);
            if (target != null) {
                target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cتم طردك من التيم &f" + team.getName() + "&c."));
            }
            broadcastTeam(team, "&cتم طرد عضو من التيم.");
        }
    }

    public void sendTeamChat(Player sender, String message) {
        Team team = getTeamByPlayer(sender.getUniqueId());
        if (team == null) {
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cأنت لست في تيم."));
            return;
        }
        String formatted = "&b[Team: " + team.getName() + "] &f" + sender.getName() + " &8» &7" + message;
        for (UUID memberId : team.getMembers()) {
            Player p = Bukkit.getPlayer(memberId);
            if (p != null && p.isOnline()) {
                p.sendMessage(ColorUtil.component(formatted));
            }
        }
    }

    public void broadcastTeam(Team team, String msg) {
        for (UUID memberId : team.getMembers()) {
            Player p = Bukkit.getPlayer(memberId);
            if (p != null && p.isOnline()) {
                p.sendMessage(ColorUtil.component(ColorUtil.PREFIX + msg));
            }
        }
    }
}
