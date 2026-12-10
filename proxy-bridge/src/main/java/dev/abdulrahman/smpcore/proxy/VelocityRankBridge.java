package dev.abdulrahman.smpcore.proxy;

import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.PluginMessageEvent;
import com.velocitypowered.api.event.player.ServerPostConnectEvent;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.ServerConnection;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import org.slf4j.Logger;

import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Plugin(
        id = "ultimatesmp-proxy",
        name = "UltimateSMPCore-ProxyBridge",
        version = "1.0.0",
        authors = {"DEV ABDULRAHMAN"},
        description = "Zero-Database Cross-Server Rank Sync Bridge for UltimateSMPCore"
)
public final class VelocityRankBridge {

    private static final MinecraftChannelIdentifier CHANNEL = MinecraftChannelIdentifier.from(RankStore.CHANNEL);
    private static final MinecraftChannelIdentifier NETRANKS_CHANNEL = MinecraftChannelIdentifier.from(RankStore.NETRANKS_CHANNEL);

    private final ProxyServer server;
    private final Logger logger;
    private final RankStore store;

    @Inject
    public VelocityRankBridge(ProxyServer server, Logger logger, @DataDirectory Path dataDirectory) {
        this.server = server;
        this.logger = logger;
        this.store = new RankStore(dataDirectory);
    }

    @Subscribe
    public void onProxyInit(ProxyInitializeEvent event) {
        server.getChannelRegistrar().register(CHANNEL, NETRANKS_CHANNEL);
        logger.info("UltimateSMPCore ProxyBridge (Velocity) enabled.");
    }

    @Subscribe
    public void onServerPostConnect(ServerPostConnectEvent event) {
        Player player = event.getPlayer();
        store.recordName(player.getUniqueId(), player.getUsername());
        String pending = store.consumePendingNameRank(player.getUsername());
        if (pending != null && !pending.isBlank()) {
            store.setRank(player.getUniqueId(), player.getUsername(), pending);
        }

        Runnable task = () -> {
            String stored = store.getRank(player.getUniqueId(), player.getUsername());
            long epoch = store.getResetEpoch();
            byte[] payload = (stored != null && !stored.isBlank())
                    ? RankStore.encodeSync(player.getUniqueId(), player.getUsername(), stored, epoch)
                    : RankStore.encodeNone(player.getUniqueId(), player.getUsername(), epoch);
            player.getCurrentServer().ifPresent(conn -> sendBoth(conn, payload));
        };

        server.getScheduler().buildTask(this, task).delay(500, TimeUnit.MILLISECONDS).schedule();
        server.getScheduler().buildTask(this, task).delay(1500, TimeUnit.MILLISECONDS).schedule();
    }

    @Subscribe
    public void onPluginMessage(PluginMessageEvent event) {
        if (!CHANNEL.equals(event.getIdentifier()) && !NETRANKS_CHANNEL.equals(event.getIdentifier())) return;
        event.setResult(PluginMessageEvent.ForwardResult.handled());

        if (!(event.getSource() instanceof ServerConnection sourceServer)) {
            return;
        }

        if (RankStore.isResetAll(event.getData())) {
            long epoch = store.clearAllRanks();
            broadcastBoth(RankStore.encodeResetAll(epoch));
            return;
        }

        RankStore.ParsedNamePacket namePacket = RankStore.decodeNamePacket(event.getData());
        if (namePacket != null) {
            Player online = server.getPlayer(namePacket.playerName()).orElse(null);
            UUID resolved = online != null ? online.getUniqueId() : store.findUuidByName(namePacket.playerName());
            String exactName = online != null ? online.getUsername() : namePacket.playerName();
            if (namePacket.rankId().equalsIgnoreCase("Member")) {
                store.removeRank(resolved, exactName);
                broadcastBoth(RankStore.encodeReset(resolved != null ? resolved : new UUID(0L, 0L), exactName, store.getResetEpoch()));
                return;
            }
            if (resolved != null) {
                store.setRank(resolved, exactName, namePacket.rankId());
                broadcastBoth(RankStore.encodeSync(resolved, exactName, namePacket.rankId(), store.getResetEpoch()));
            } else {
                store.setPendingNameRank(exactName, namePacket.rankId());
                broadcastBoth(RankStore.encodeSync(new UUID(0L, 0L), exactName, namePacket.rankId(), store.getResetEpoch()));
            }
            return;
        }

        RankStore.ParsedPacket packet = RankStore.decode(event.getData());
        if (packet == null) return;

        Player online = server.getPlayer(packet.uuid()).orElse(null);
        String resolvedName = !packet.playerName().isEmpty()
                ? packet.playerName()
                : (online != null ? online.getUsername() : "");
        if (!resolvedName.isEmpty()) store.recordName(packet.uuid(), resolvedName);

        if ("GET".equals(packet.action())) {
            String stored = store.getRank(packet.uuid(), resolvedName);
            long epoch = store.getResetEpoch();
            byte[] payload = (stored != null && !stored.isBlank())
                    ? RankStore.encodeSync(packet.uuid(), resolvedName, stored, epoch)
                    : RankStore.encodeNone(packet.uuid(), resolvedName, epoch);
            sendBoth(sourceServer, payload);
        } else if ("RESET".equals(packet.action())) {
            store.removeRank(packet.uuid(), resolvedName);
            broadcastBoth(RankStore.encodeReset(packet.uuid(), resolvedName, store.getResetEpoch()));
        } else if ("SET".equals(packet.action()) && !packet.rankId().isEmpty()) {
            if (packet.rankId().equalsIgnoreCase("Member")) {
                store.removeRank(packet.uuid(), resolvedName);
                broadcastBoth(RankStore.encodeReset(packet.uuid(), resolvedName, store.getResetEpoch()));
            } else {
                store.setRank(packet.uuid(), resolvedName, packet.rankId());
                broadcastBoth(RankStore.encodeSync(packet.uuid(), resolvedName, packet.rankId(), store.getResetEpoch()));
            }
        }
    }

    private void sendBoth(ServerConnection conn, byte[] payload) {
        conn.sendPluginMessage(CHANNEL, payload);
        conn.sendPluginMessage(NETRANKS_CHANNEL, payload);
    }

    private void broadcastBoth(byte[] payload) {
        for (RegisteredServer target : server.getAllServers()) {
            if (!target.getPlayersConnected().isEmpty()) {
                target.sendPluginMessage(CHANNEL, payload);
                target.sendPluginMessage(NETRANKS_CHANNEL, payload);
            }
        }
    }
}
