package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.jetbrains.annotations.NotNull;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ProxyRankMessenger implements PluginMessageListener {

    public static final String CHANNEL = "smpcore:ranks";
    public static final String NETRANKS_CHANNEL = "netranks:sync";

    private final SMPCorePlugin plugin;
    private final Map<UUID, String> pendingPushes = new ConcurrentHashMap<>();
    private final Map<String, String> pendingNamePushes = new ConcurrentHashMap<>();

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
        byte[] payload = ("GET|" + player.getUniqueId()).getBytes(StandardCharsets.UTF_8);
        player.sendPluginMessage(plugin, CHANNEL, payload);
        player.sendPluginMessage(plugin, NETRANKS_CHANNEL, payload);
    }

    public void pushRank(UUID targetUuid, String rankId) {
        if (targetUuid == null || rankId == null) return;
        if (!plugin.getRankManager().isProxySyncEnabled()) return;
        Player carrier = Bukkit.getPlayer(targetUuid);
        if (carrier == null || !carrier.isOnline()) {
            carrier = Bukkit.getOnlinePlayers().stream().findFirst().orElse(null);
        }
        if (carrier == null || !carrier.isOnline()) {
            pendingPushes.put(targetUuid, rankId);
            return;
        }
        byte[] payload = ("SET|" + targetUuid + "|" + rankId).getBytes(StandardCharsets.UTF_8);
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
        carrier.sendPluginMessage(plugin, NETRANKS_CHANNEL, payload);
    }

    private void flushPending(Player carrier) {
        if (!carrier.isOnline()) return;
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
                carrier.sendPluginMessage(plugin, NETRANKS_CHANNEL, payload);
                pendingNamePushes.remove(entry.getKey());
            }
        }
    }

    @Override
    public void onPluginMessageReceived(@NotNull String channel, @NotNull Player player, byte @NotNull [] message) {
        if (!CHANNEL.equals(channel) && !NETRANKS_CHANNEL.equals(channel)) return;
        String decoded = new String(message, StandardCharsets.UTF_8);
        String[] parts = decoded.split("\\|", 3);
        if (parts.length < 3 || !parts[0].equals("SYNC")) return;
        try {
            UUID uuid = UUID.fromString(parts[1]);
            String rankId = parts[2].trim();
            plugin.getRankManager().applySyncedRank(uuid, rankId);
        } catch (IllegalArgumentException ignored) {
        }
    }
}
