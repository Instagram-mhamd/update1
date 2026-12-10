package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.jetbrains.annotations.NotNull;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ProxyRankMessenger implements PluginMessageListener {

    public static final String CHANNEL = "smpcore:ranks";
    public static final String NETRANKS_CHANNEL = "netranks:sync";

    private final SMPCorePlugin plugin;
    private final Map<UUID, String> pendingPushes = new ConcurrentHashMap<>();
    private final Map<String, String> pendingNamePushes = new ConcurrentHashMap<>();
    private final Set<UUID> pendingResets = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean pendingResetAll = new AtomicBoolean(false);

    public ProxyRankMessenger(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void register() {
        var messenger = Bukkit.getMessenger();
        messenger.registerOutgoingPluginChannel(plugin, CHANNEL);
        messenger.registerIncomingPluginChannel(plugin, CHANNEL, this);
        messenger.registerOutgoingPluginChannel(plugin, NETRANKS_CHANNEL);
        messenger.registerIncomingPluginChannel(plugin, NETRANKS_CHANNEL, this);
    }

    public void unregister() {
        var messenger = Bukkit.getMessenger();
        messenger.unregisterOutgoingPluginChannel(plugin, CHANNEL);
        messenger.unregisterIncomingPluginChannel(plugin, CHANNEL, this);
        messenger.unregisterOutgoingPluginChannel(plugin, NETRANKS_CHANNEL);
        messenger.unregisterIncomingPluginChannel(plugin, NETRANKS_CHANNEL, this);
    }

    public void requestRank(Player player) {
        if (player == null || !player.isOnline()) return;
        if (!plugin.getRankManager().isProxySyncEnabled()) return;
        flushPending(player);
        byte[] payload = ("GET|" + player.getUniqueId() + "|" + player.getName()).getBytes(StandardCharsets.UTF_8);
        player.sendPluginMessage(plugin, CHANNEL, payload);
        player.sendPluginMessage(plugin, NETRANKS_CHANNEL, payload);
    }

    public void pushRank(UUID targetUuid, String playerName, String rankId) {
        if (targetUuid == null || rankId == null) return;
        if (!plugin.getRankManager().isProxySyncEnabled()) return;
        pendingResets.remove(targetUuid);
        String safeName = (playerName == null || playerName.isBlank()) ? "-" : playerName.trim();
        Player carrier = Bukkit.getPlayer(targetUuid);
        if (carrier == null || !carrier.isOnline()) {
            carrier = Bukkit.getOnlinePlayers().stream().findFirst().orElse(null);
        }
        if (carrier == null || !carrier.isOnline()) {
            pendingPushes.put(targetUuid, safeName + "|" + rankId);
            return;
        }
        byte[] payload = ("SET|" + targetUuid + "|" + safeName + "|" + rankId).getBytes(StandardCharsets.UTF_8);
        carrier.sendPluginMessage(plugin, CHANNEL, payload);
        carrier.sendPluginMessage(plugin, NETRANKS_CHANNEL, payload);
    }

    public void pushRankByName(Player carrierHint, String playerName, String rankId) {
        if (playerName == null || playerName.isBlank() || rankId == null || rankId.isBlank()) return;
        if (!plugin.getRankManager().isProxySyncEnabled()) return;
        Player carrier = (carrierHint != null && carrierHint.isOnline())
                ? carrierHint
                : Bukkit.getOnlinePlayers().stream().findFirst().orElse(null);
        if (carrier == null || !carrier.isOnline()) {
            pendingNamePushes.put(playerName.trim(), rankId);
            return;
        }
        byte[] payload = ("SETNAME|" + playerName.trim() + "|" + rankId).getBytes(StandardCharsets.UTF_8);
        carrier.sendPluginMessage(plugin, CHANNEL, payload);
        carrier.sendPluginMessage(plugin, NETRANKS_CHANNEL, payload);
    }

    public void pushReset(UUID targetUuid, String playerName) {
        if (targetUuid == null) return;
        if (!plugin.getRankManager().isProxySyncEnabled()) return;
        pendingPushes.remove(targetUuid);
        String safeName = (playerName == null || playerName.isBlank()) ? "-" : playerName.trim();
        Player carrier = Bukkit.getPlayer(targetUuid);
        if (carrier == null || !carrier.isOnline()) {
            carrier = Bukkit.getOnlinePlayers().stream().findFirst().orElse(null);
        }
        if (carrier == null || !carrier.isOnline()) {
            pendingResets.add(targetUuid);
            return;
        }
        byte[] payload = ("RESET|" + targetUuid + "|" + safeName).getBytes(StandardCharsets.UTF_8);
        carrier.sendPluginMessage(plugin, CHANNEL, payload);
        carrier.sendPluginMessage(plugin, NETRANKS_CHANNEL, payload);
    }

    public void pushResetAll() {
        if (!plugin.getRankManager().isProxySyncEnabled()) return;
        pendingPushes.clear();
        pendingNamePushes.clear();
        pendingResets.clear();
        Player carrier = Bukkit.getOnlinePlayers().stream().findFirst().orElse(null);
        if (carrier == null || !carrier.isOnline()) {
            pendingResetAll.set(true);
            return;
        }
        byte[] payload = "RESETALL".getBytes(StandardCharsets.UTF_8);
        carrier.sendPluginMessage(plugin, CHANNEL, payload);
        carrier.sendPluginMessage(plugin, NETRANKS_CHANNEL, payload);
    }

    private void flushPending(Player carrier) {
        if (!carrier.isOnline()) return;
        if (pendingResetAll.compareAndSet(true, false)) {
            byte[] payload = "RESETALL".getBytes(StandardCharsets.UTF_8);
            carrier.sendPluginMessage(plugin, CHANNEL, payload);
            carrier.sendPluginMessage(plugin, NETRANKS_CHANNEL, payload);
        }
        if (!pendingResets.isEmpty()) {
            for (UUID uuid : pendingResets) {
                byte[] payload = ("RESET|" + uuid + "|-").getBytes(StandardCharsets.UTF_8);
                carrier.sendPluginMessage(plugin, CHANNEL, payload);
                carrier.sendPluginMessage(plugin, NETRANKS_CHANNEL, payload);
                pendingResets.remove(uuid);
            }
        }
        if (!pendingPushes.isEmpty()) {
            for (Map.Entry<UUID, String> entry : pendingPushes.entrySet()) {
                byte[] payload = ("SET|" + entry.getKey() + "|" + entry.getValue()).getBytes(StandardCharsets.UTF_8);
                carrier.sendPluginMessage(plugin, CHANNEL, payload);
                carrier.sendPluginMessage(plugin, NETRANKS_CHANNEL, payload);
                pendingPushes.remove(entry.getKey());
            }
        }
        if (!pendingNamePushes.isEmpty()) {
            for (Map.Entry<String, String> entry : pendingNamePushes.entrySet()) {
                byte[] payload = ("SETNAME|" + entry.getKey() + "|" + entry.getValue()).getBytes(StandardCharsets.UTF_8);
                carrier.sendPluginMessage(plugin, CHANNEL, payload);
                carrier.sendPluginMessage(plugin, NETRANKS_CHANNEL, payload);
                pendingNamePushes.remove(entry.getKey());
            }
        }
    }

    @Override
    public void onPluginMessageReceived(@NotNull String channel, @NotNull Player player, byte @NotNull [] message) {
        if (!CHANNEL.equals(channel) && !NETRANKS_CHANNEL.equals(channel)) return;
        String decoded = new String(message, StandardCharsets.UTF_8).trim();
        String[] parts = decoded.split("\\|");
        if (parts.length == 0) return;

        String action = parts[0].trim();
        if ("RESETALL".equals(action)) {
            long epoch = parts.length >= 2 ? parseEpoch(parts[1]) : System.currentTimeMillis();
            plugin.getRankManager().applySyncedResetAll(epoch);
            return;
        }
        if (parts.length < 2) return;

        UUID uuid = parseUuid(parts[1]);
        if ("RESET".equals(action)) {
            String name = (parts.length >= 3 && !parts[2].trim().equals("-")) ? parts[2].trim() : "";
            long epoch = parts.length >= 4 ? parseEpoch(parts[3]) : 0L;
            plugin.getRankManager().applySyncedReset(uuid, name, epoch);
            return;
        }
        if ("NONE".equals(action)) {
            String name = (parts.length >= 3 && !parts[2].trim().equals("-")) ? parts[2].trim() : "";
            long epoch = parts.length >= 4 ? parseEpoch(parts[3]) : 0L;
            plugin.getRankManager().applySyncedNone(uuid, name, epoch);
            return;
        }
        if ("SYNC".equals(action)) {
            if (parts.length >= 4) {
                String name = parts[2].trim().equals("-") ? "" : parts[2].trim();
                String rankId = parts[3].trim();
                long epoch = parts.length >= 5 ? parseEpoch(parts[4]) : 0L;
                if (!rankId.isEmpty()) {
                    plugin.getRankManager().applySyncedRank(uuid, name, rankId, epoch);
                }
            } else if (parts.length == 3) {
                String rankId = parts[2].trim();
                if (!rankId.isEmpty()) {
                    plugin.getRankManager().applySyncedRank(uuid, "", rankId, 0L);
                }
            }
        }
    }

    private UUID parseUuid(String raw) {
        try {
            return UUID.fromString(raw.trim());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private long parseEpoch(String raw) {
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }
}
