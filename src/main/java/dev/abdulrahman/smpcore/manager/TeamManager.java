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
        private final String name;
        private final UUID leader;
        private final Set<UUID> members = new LinkedHashSet<>();

        public Team(String id, String name, UUID leader) {
            this.id = id;
            this.name = name;
            this.leader = leader;
            this.members.add(leader);
        }

        public String getId() { return id; }
        public String getName() { return name; }
        public UUID getLeader() { return leader; }
        public Set<UUID> getMembers() { return members; }
    }

    private final SMPCorePlugin plugin;
    private final Map<String, Team> teams = new LinkedHashMap<>();
    private final Map<UUID, String> playerTeamMap = new HashMap<>();
    private final Map<UUID, String> pendingInvites = new HashMap<>();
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
            try { file.createNewFile(); } catch (IOException ignored) {}
        }
        config = YamlConfiguration.loadConfiguration(file);
        teams.clear();
        playerTeamMap.clear();
        ConfigurationSection sec = config.getConfigurationSection("teams");
        if (sec != null) {
            for (String id : sec.getKeys(false)) {
                ConfigurationSection t = sec.getConfigurationSection(id);
                if (t == null) continue;
                try {
                    UUID leader = UUID.fromString(t.getString("leader", ""));
                    Team team = new Team(id, t.getString("name", id), leader);
                    for (String mStr : t.getStringList("members")) {
                        UUID m = UUID.fromString(mStr);
                        team.getMembers().add(m);
                        playerTeamMap.put(m, id);
                    }
                    playerTeamMap.put(leader, id);
                    teams.put(id, team);
                } catch (IllegalArgumentException ignored) {}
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
            for (UUID u : team.getMembers()) mems.add(u.toString());
            config.set(base + "members", mems);
        }
        try { config.save(file); } catch (IOException ignored) {}
    }

    public Team getTeamByPlayer(UUID uuid) {
        String id = playerTeamMap.get(uuid);
        return id == null ? null : teams.get(id);
    }

    public String getPendingInvite(UUID uuid) { return pendingInvites.get(uuid); }

    public void createTeam(Player leader, String rawName) {
        if (getTeamByPlayer(leader.getUniqueId()) != null) return;
        String clean = rawName == null ? "" : rawName.trim().replaceAll("[^A-Za-z0-9_\\u0600-\\u06FF]", "");
        if (clean.length() < 2 || clean.length() > 16) return;
        String id = clean.toLowerCase(Locale.ROOT);
        if (teams.containsKey(id)) return;
        Team t = new Team(id, clean, leader.getUniqueId());
        teams.put(id, t);
        playerTeamMap.put(leader.getUniqueId(), id);
        save();
        leader.playSound(leader.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.2f);
        leader.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم إنشاء التيم &b" + clean));
    }

    public void invitePlayer(Player sender, Player target) {
        Team team = getTeamByPlayer(sender.getUniqueId());
        if (team == null || !team.getLeader().equals(sender.getUniqueId())) return;
        pendingInvites.put(target.getUniqueId(), team.getId());
        sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم إرسال الدعوة إلى &b" + target.getName()));
        target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eدعاك &b" + sender.getName() + " &eلتيم &b" + team.getName()));
    }

    public void acceptInvite(Player player) {
        String id = pendingInvites.remove(player.getUniqueId());
        if (id == null) return;
        Team team = teams.get(id);
        if (team == null || getTeamByPlayer(player.getUniqueId()) != null) return;
        team.getMembers().add(player.getUniqueId());
        playerTeamMap.put(player.getUniqueId(), id);
        save();
        player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aانضممت إلى تيم &b" + team.getName()));
    }

    public void leaveOrDisband(Player player) {
        Team team = getTeamByPlayer(player.getUniqueId());
        if (team == null) return;
        if (team.getLeader().equals(player.getUniqueId())) {
            for (UUID m : team.getMembers()) playerTeamMap.remove(m);
            teams.remove(team.getId());
        } else {
            team.getMembers().remove(player.getUniqueId());
            playerTeamMap.remove(player.getUniqueId());
        }
        save();
    }

    public void sendTeamChat(Player sender, String msg) {
        Team team = getTeamByPlayer(sender.getUniqueId());
        if (team == null) return;
        var comp = ColorUtil.component("&b[Team: " + team.getName() + "] &f" + sender.getName() + " &8» &7" + msg);
        for (UUID m : team.getMembers()) {
            Player p = Bukkit.getPlayer(m);
            if (p != null) p.sendMessage(comp);
        }
    }
}
