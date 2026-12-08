package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.manager.TeamManager;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.UUID;

public final class TeamGui {

    private final SMPCorePlugin plugin;

    public TeamGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(36, MenuTheme.guiTitle("&3التيمات (Teams)"), holder);

        TeamManager.Team team = plugin.getTeamManager().getTeamByPlayer(player.getUniqueId());
        if (team == null) {
            inv.setItem(12, new ItemBuilder(Material.SHIELD)
                    .name("&a&lإنشاء تيم جديد")
                    .lore("&7اكتب اسم التيم (2-16 حرفاً)")
                    .glow(true)
                    .build());
            holder.getClickHandlers().put(12, e -> plugin.getAnvilPromptManager().openPrompt(
                    player,
                    "&3إنشاء تيم",
                    "",
                    "اسم التيم",
                    name -> {
                        plugin.getTeamManager().createTeam(player, name);
                        open(player, false);
                    },
                    () -> open(player, false)
            ));

            String invite = plugin.getTeamManager().getPendingInvite(player.getUniqueId());
            inv.setItem(14, new ItemBuilder(invite != null ? Material.EMERALD : Material.PAPER)
                    .name(invite != null ? "&b&lقبول الدعوة لتيم: &e" + invite : "&7لا توجد دعوات حالية")
                    .build());
            if (invite != null) {
                holder.getClickHandlers().put(14, e -> {
                    plugin.getTeamManager().acceptInvite(player);
                    open(player, false);
                });
            }
        } else {
            inv.setItem(4, new ItemBuilder(Material.SHIELD)
                    .name("&b&lتيم: &f" + team.getName())
                    .lore("&7عدد الأعضاء: &e" + team.getMembers().size())
                    .build());

            if (team.getLeader().equals(player.getUniqueId())) {
                inv.setItem(12, new ItemBuilder(Material.PLAYER_HEAD)
                        .name("&a&lدعوة لاعب للتيم")
                        .lore("&7اكتب اسم اللاعب المتصل")
                        .build());
                holder.getClickHandlers().put(12, e -> plugin.getAnvilPromptManager().openPrompt(
                        player,
                        "&aدعوة لاعب",
                        "",
                        "اسم اللاعب",
                        targetName -> {
                            Player t = Bukkit.getPlayerExact(targetName);
                            if (t != null) plugin.getTeamManager().invitePlayer(player, t);
                            open(player, false);
                        },
                        () -> open(player, false)
                ));
            }

            inv.setItem(14, new ItemBuilder(Material.REDSTONE_BLOCK)
                    .name(team.getLeader().equals(player.getUniqueId()) ? "&c&lحل التيم (Disband)" : "&c&lمغادرة التيم")
                    .build());
            holder.getClickHandlers().put(14, e -> {
                plugin.getTeamManager().leaveOrDisband(player);
                open(player, false);
            });

            int slot = 19;
            for (UUID m : team.getMembers()) {
                if (slot >= 26) break;
                var op = Bukkit.getOfflinePlayer(m);
                inv.setItem(slot++, new ItemBuilder(Material.PLAYER_HEAD)
                        .skullOwner(op)
                        .name("&f" + (op.getName() != null ? op.getName() : "Member"))
                        .lore(team.getLeader().equals(m) ? "&6القائد" : "&7عضو")
                        .build());
            }
        }

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> open(player, false), recordHistory);
    }
}
