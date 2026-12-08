package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.manager.TeamManager;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.UUID;

public final class TeamGui {

    private final SMPCorePlugin plugin;

    public TeamGui(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, boolean recordHistory) {
        TeamManager.Team team = plugin.getTeamManager().getTeamByPlayer(player.getUniqueId());
        if (team == null) {
            openNoTeam(player, recordHistory);
        } else {
            openTeamDashboard(player, team, recordHistory);
        }
    }

    private void openNoTeam(Player player, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(36, MenuTheme.guiTitle("&9التيمات"), holder);

        // Create team via Anvil
        inv.setItem(12, new ItemBuilder(Material.ANVIL)
                .name("&a&lإنشاء تيم جديد")
                .lore("&7اضغط لكتابة اسم التيم عبر السندان", "&7ملاحظة: القتال الحر مفعل بين أعضاء التيم")
                .glow(true)
                .build());
        holder.getClickHandlers().put(12, e -> plugin.getAnvilPromptManager().openPrompt(
                player,
                "&9إنشاء تيم جديد",
                "",
                "اكتب اسم التيم (2-16 حرف)",
                name -> {
                    plugin.getTeamManager().createTeam(player, name);
                    open(player, false);
                },
                () -> openNoTeam(player, false)
        ));

        String pendingId = plugin.getTeamManager().getPendingInvite(player.getUniqueId());
        TeamManager.Team invited = pendingId != null ? plugin.getTeamManager().getTeamByName(pendingId) : null;
        if (invited != null) {
            inv.setItem(14, new ItemBuilder(Material.LIME_WOOL)
                    .name("&e&lدعوة انضمام لتيم: &b" + invited.getName())
                    .lore("&aكليك يسار: قبول الدعوة", "&cكليك يمين: رفض الدعوة")
                    .glow(true)
                    .build());
            holder.getClickHandlers().put(14, e -> {
                if (e.isRightClick()) {
                    plugin.getTeamManager().declineInvite(player);
                } else {
                    plugin.getTeamManager().acceptInvite(player);
                }
                open(player, false);
            });
        } else {
            inv.setItem(14, new ItemBuilder(Material.PAPER)
                    .name("&7لا توجد دعوات حالية")
                    .lore("&7اطلب من قائد تيم دعوتك أو أنشئ تيمك الخاص")
                    .build());
        }

        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> openNoTeam(player, false), recordHistory);
    }

    private void openTeamDashboard(Player player, TeamManager.Team team, boolean recordHistory) {
        boolean isLeader = team.getLeader().equals(player.getUniqueId());

        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(54, MenuTheme.guiTitle("&9تيم: &b" + team.getName()), holder);

        inv.setItem(4, new ItemBuilder(Material.SHIELD)
                .name("&b&lتيم " + team.getName())
                .lore(
                        "&7الأعضاء: &e" + team.getMembers().size(),
                        "&7القتال الحر: &aمفعل (Friendly Fire ON)",
                        "&7شات التيم: &b/tc <message>"
                )
                .hideFlags()
                .glow(true)
                .build());

        if (isLeader) {
            inv.setItem(2, new ItemBuilder(Material.PLAYER_HEAD)
                    .name("&a&lدعوة لاعبين للتيم")
                    .lore("&7اضغط لاختيار اللاعبين ودعوتهم بالضغط على رؤوسهم")
                    .build());
            holder.getClickHandlers().put(2, e -> openInvitePlayersGui(player, true));
        }

        inv.setItem(6, new ItemBuilder(Material.BARRIER)
                .name(isLeader ? "&c&lحذف التيم (Disband)" : "&c&lمغادرة التيم (Leave)")
                .lore("&7اضغط للخروج من التيم")
                .build());
        holder.getClickHandlers().put(6, e -> {
            plugin.getTeamManager().leaveOrDisband(player);
            open(player, false);
        });

        int slot = 10;
        for (UUID memberId : team.getMembers()) {
            while (slot % 9 == 0 || slot % 9 == 8) slot++;
            if (slot >= 44) break;
            OfflinePlayer op = Bukkit.getOfflinePlayer(memberId);
            String mName = op.getName() != null ? op.getName() : "Member";
            boolean leaderFlag = team.getLeader().equals(memberId);

            inv.setItem(slot, new ItemBuilder(Material.PLAYER_HEAD)
                    .skullOwner(op)
                    .name((leaderFlag ? "&6★ " : "&b") + mName)
                    .lore(
                            "&7الدور: " + (leaderFlag ? "&6قائد التيم" : "&fعضو"),
                            "&7الحالة: " + (op.isOnline() ? "&aمتصل" : "&7غير متصل"),
                            (isLeader && !leaderFlag) ? "&cكليك يمين لطرد العضو" : ""
                    )
                    .build());
            if (isLeader && !leaderFlag) {
                holder.getClickHandlers().put(slot, e -> {
                    if (e.isRightClick()) {
                        plugin.getTeamManager().kickMember(player, memberId);
                        open(player, false);
                    }
                });
            }
            slot++;
        }

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> open(player, false), recordHistory);
    }

    private void openInvitePlayersGui(Player leader, boolean recordHistory) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(54, MenuTheme.guiTitle("&aدعوة لاعب للتيم"), holder);

        int slot = 10;
        for (Player target : Bukkit.getOnlinePlayers()) {
            if (target.getUniqueId().equals(leader.getUniqueId())) continue;
            if (plugin.getTeamManager().getTeamByPlayer(target.getUniqueId()) != null) continue;
            while (slot % 9 == 0 || slot % 9 == 8) slot++;
            if (slot >= 44) break;

            inv.setItem(slot, new ItemBuilder(Material.PLAYER_HEAD)
                    .skullOwner(target)
                    .name("&b" + target.getName())
                    .lore("&aاضغط لإرسال دعوة انضمام للتيم")
                    .build());
            holder.getClickHandlers().put(slot, e -> {
                plugin.getTeamManager().invitePlayer(leader, target);
                leader.closeInventory();
            });
            slot++;
        }

        MenuTheme.fillBorders(inv);
        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, leader, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(leader, inv, () -> openInvitePlayersGui(leader, false), recordHistory);
    }
}
