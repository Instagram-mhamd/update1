package dev.abdulrahman.smpcore.listener;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.gui.SpawnerGui;
import dev.abdulrahman.smpcore.manager.SpawnerManager;
import dev.abdulrahman.smpcore.util.ColorUtil;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class PlayerCoreListener implements Listener {

    private final SMPCorePlugin plugin;

    public PlayerCoreListener(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.getAdminManager().handleJoinVisibility(player);
        plugin.getSettingsManager().applyNightVision(player);
        plugin.getSettingsManager().applyScoreboardState(player);
        plugin.getScoreboardManager().updateTablist(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        plugin.getAdminManager().cleanupOnQuit(player.getUniqueId());
        plugin.getGuiManager().clearHistory(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (plugin.getAdminManager().isFrozen(event.getPlayer().getUniqueId())) {
            if (event.getFrom().getBlockX() != event.getTo().getBlockX()
                    || event.getFrom().getBlockY() != event.getTo().getBlockY()
                    || event.getFrom().getBlockZ() != event.getTo().getBlockZ()) {
                event.setTo(event.getFrom());
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCommandPreprocess(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (plugin.getAdminManager().isFrozen(player.getUniqueId())) {
            event.setCancelled(true);
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cلا يمكنك استخدام الأوامر أثناء التجميد!"));
            return;
        }

        String msg = event.getMessage().trim();
        String[] parts = msg.split("\\s+");
        if (parts.length >= 2 && (parts[0].equalsIgnoreCase("/tp") || parts[0].equalsIgnoreCase("/minecraft:tp") || parts[0].equalsIgnoreCase("/spectate"))) {
            Player target = Bukkit.getPlayerExact(parts[1]);
            if (target != null && plugin.isAdminOrOwner(player) && !plugin.getAdminManager().canModerate(player, target)) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer != null) {
            plugin.getBountyManager().claimBounty(victim, killer);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawnerBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (block.getType() != Material.SPAWNER) return;
        ItemStack dropped = plugin.getSpawnerManager().breakSpawner(block);
        if (dropped != null && event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            event.setDropItems(false);
            event.setExpToDrop(0);
            block.getWorld().dropItemNaturally(block.getLocation(), dropped);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawnerInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block block = event.getClickedBlock();
        if (block == null || block.getType() != Material.SPAWNER) return;

        Player player = event.getPlayer();
        if (player.isSneaking() && player.getInventory().getItemInMainHand().getType() != Material.AIR) {
            return;
        }

        SpawnerManager.SmartSpawnerData data = plugin.getSpawnerManager().getSpawner(block.getLocation());
        if (data == null) return;

        event.setCancelled(true);
        new SpawnerGui(plugin).open(player, data, true);
    }
}
