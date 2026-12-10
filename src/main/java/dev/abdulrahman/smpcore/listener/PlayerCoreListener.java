package dev.abdulrahman.smpcore.listener;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.gui.SpawnerGui;
import dev.abdulrahman.smpcore.manager.RankManager;
import dev.abdulrahman.smpcore.manager.SpawnerManager;
import dev.abdulrahman.smpcore.util.ColorUtil;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.SpawnerSpawnEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;

public final class PlayerCoreListener implements Listener {

    private final SMPCorePlugin plugin;

    public PlayerCoreListener(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.getEconomyManager().createAccount(player.getUniqueId());
        plugin.getSettingsManager().applyNightVision(player);
        plugin.getRankManager().syncPlayerFromDatabaseAsync(player);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                plugin.getProxyRankMessenger().requestRank(player);
            }
        }, 15L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline()) {
                plugin.getProxyRankMessenger().requestRank(player);
            }
        }, 40L);
        plugin.getScoreboardManager().updatePlayer(player);
        plugin.getScoreboardManager().updateTablist(player);
        plugin.getAdminManager().handleJoinVisibility(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        plugin.getHomeManager().cancelPendingTeleport(player.getUniqueId());
        plugin.getAdminManager().cleanupOnQuit(player.getUniqueId());
        plugin.getSecretNetworkRanksGui().cleanupOnQuit(player.getUniqueId());
        var session = plugin.getTradeManager().getSession(player.getUniqueId());
        if (session != null) {
            plugin.getTradeManager().cancelSession(session, "&cتم إلغاء المقايضة لانقطاع اتصال أحد اللاعبين.");
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFrozenMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!plugin.getAdminManager().isFrozen(player.getUniqueId())) return;
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to.getX() != from.getX() || to.getZ() != from.getZ() || to.getY() > from.getY()) {
            Location locked = from.clone();
            locked.setYaw(to.getYaw());
            locked.setPitch(to.getPitch());
            event.setTo(locked);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFrozenCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (plugin.getAdminManager().isFrozen(player.getUniqueId())) {
            event.setCancelled(true);
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cأنت مجمد حالياً ولا يمكنك استخدام الأوامر."));
            return;
        }

        // Hierarchy protection for /tp and /spectate commands + Creative protection
        String rawMsg = event.getMessage().trim();
        String[] parts = rawMsg.split("\\s+");
        if (parts.length >= 1) {
            String cmdLower = parts[0].toLowerCase(Locale.ROOT);
            if ((cmdLower.equals("/gmc") || cmdLower.equals("/gamemode") || cmdLower.equals("/minecraft:gamemode") || cmdLower.equals("/gm"))
                    && !plugin.isOwnerOrOp(player)) {
                String joined = rawMsg.toLowerCase(Locale.ROOT);
                if (cmdLower.equals("/gmc") || joined.contains("creative") || (parts.length >= 2 && (parts[1].equals("1") || parts[1].equalsIgnoreCase("c")))) {
                    event.setCancelled(true);
                    player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cوضع Creative مخصص للأونر والـ OP فقط!"));
                    return;
                }
            }
            if (parts.length >= 2 && (cmdLower.equals("/tp") || cmdLower.equals("/teleport")
                    || cmdLower.equals("/minecraft:tp")
                    || cmdLower.equals("/spectate")
                    || cmdLower.equals("/minecraft:spectate"))) {
                for (int i = 1; i < parts.length; i++) {
                    Player target = Bukkit.getPlayerExact(parts[i]);
                    if (target != null && !target.equals(player) && !plugin.getAdminManager().canModerate(player, target)) {
                        event.setCancelled(true);
                        plugin.getAdminManager().sendHierarchyDenied(player);
                        return;
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        if (event.getNewGameMode() != GameMode.CREATIVE) return;
        Player player = event.getPlayer();
        if (event.getCause() != PlayerGameModeChangeEvent.Cause.PLUGIN && !plugin.isOwnerOrOp(player)) {
            event.setCancelled(true);
            player.sendActionBar(ColorUtil.component("&cوضع Creative مخصص للأونر والـ OP فقط!"));
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cوضع Creative مخصص للأونر والـ OP فقط!"));
        }
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Player killer = victim.getKiller();
        if (killer != null) {
            plugin.getBountyManager().claimBounty(victim, killer);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onTeamPvP(EntityDamageByEntityEvent event) {
        // Friendly Fire is explicitly ENABLED between team members: never cancel team PvP damage.
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        if (plugin.getTeamManager().isTeamChatToggled(player.getUniqueId())) {
            event.setCancelled(true);
            String plain = PlainTextComponentSerializer.plainText().serialize(event.message());
            Bukkit.getScheduler().runTask(plugin, () -> plugin.getTeamManager().sendTeamChat(player, plain));
            return;
        }

        RankManager.Rank rank = plugin.getRankManager().getRank(player.getUniqueId());
        event.renderer((source, sourceDisplayName, message, viewer) ->
                ColorUtil.component(rank.getPillPrefix() + rank.getTabColor() + source.getName() + " &8» &f")
                        .append(message)
        );
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSpawnerPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (plugin.getAdminManager().isFrozen(player.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        if (event.getBlockPlaced().getType() != Material.SPAWNER) return;

        ItemStack item = event.getItemInHand();
        EntityType type = plugin.getSpawnerManager().readSpawnerType(item);
        int perItemStack = plugin.getSpawnerManager().readSpawnerStack(item);
        int handAmount = Math.max(1, item.getAmount());
        int maxStack = plugin.getSpawnerManager().getMaxStackSize();
        int totalPlaced = Math.min(maxStack, perItemStack * handAmount);

        Block block = event.getBlockPlaced();
        if (block.getState() instanceof CreatureSpawner cs) {
            cs.setSpawnedType(type);
            cs.update(true, false);
        }
        plugin.getSpawnerManager().registerOrStack(block, type, totalPlaced);

        if (player.getGameMode() != GameMode.CREATIVE && handAmount > 1) {
            EquipmentSlot handSlot = event.getHand();
            int consumedFromStack = perItemStack == 1 ? totalPlaced : handAmount;
            int remaining = handAmount - consumedFromStack;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) return;
                ItemStack updated = remaining > 0 ? plugin.getSpawnerManager().createSpawnerItem(type, 1) : null;
                if (updated != null) updated.setAmount(remaining);
                if (handSlot == EquipmentSlot.OFF_HAND) {
                    player.getInventory().setItemInOffHand(updated);
                } else {
                    player.getInventory().setItemInMainHand(updated);
                }
            });
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSpawnerInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Player player = event.getPlayer();
        Block clickedBlock = event.getClickedBlock();
        if (clickedBlock == null) return;

        ItemStack hand = player.getInventory().getItemInMainHand();

        // New Instant Full-Stack Spawner Placement on Left-Click
        if (event.getAction() == Action.LEFT_CLICK_BLOCK && hand.getType() == Material.SPAWNER) {
            event.setCancelled(true);
            if (plugin.getAdminManager().isFrozen(player.getUniqueId())) {
                return;
            }
            Block placeAt = clickedBlock.isReplaceable()
                    ? clickedBlock
                    : clickedBlock.getRelative(event.getBlockFace());
            plugin.getSpawnerManager().placeFullStackInstant(player, placeAt, hand);
            return;
        }

        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (clickedBlock.getType() != Material.SPAWNER) return;

        // Allow sneaking right-click to place next to spawner if holding a block, otherwise open SpawnerGui
        SpawnerManager.SmartSpawnerData data = plugin.getSpawnerManager().getSpawner(clickedBlock.getLocation());
        if (data == null && clickedBlock.getState() instanceof CreatureSpawner cs) {
            EntityType type = cs.getSpawnedType() != null ? cs.getSpawnedType() : EntityType.ZOMBIE;
            data = plugin.getSpawnerManager().registerOrStack(clickedBlock, type, 1);
        }

        if (data != null && !player.isSneaking()) {
            event.setCancelled(true);
            new SpawnerGui(plugin).open(player, data, false);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSpawnerBreak(BlockBreakEvent event) {
        if (plugin.getAdminManager().isFrozen(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        Block block = event.getBlock();
        if (block.getType() != Material.SPAWNER) return;

        SpawnerManager.SmartSpawnerData data = plugin.getSpawnerManager().getSpawner(block.getLocation());
        if (data == null) return;

        event.setDropItems(false);
        event.setExpToDrop(0);
        ItemStack drop = plugin.getSpawnerManager().breakSpawner(block);
        if (drop != null) {
            block.getWorld().dropItemNaturally(block.getLocation(), drop);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSpawnerSpawn(SpawnerSpawnEvent event) {
        if (event.getSpawner() == null) return;
        if (plugin.getSpawnerManager().getSpawner(event.getSpawner().getLocation()) != null) {
            event.setCancelled(true);
        }
    }
}
