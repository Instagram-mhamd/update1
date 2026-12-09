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
        server.getChannelRegistrar().register(CHANNEL);
        logger.info("UltimateSMPCore ProxyBridge (Velocity) enabled.");
    }

    @Subscribe
    public void onServerPostConnect(ServerPostConnectEvent event) {
        Player player = event.getPlayer();
        String storedRank = store.getRank(player.getUniqueId());
        if (storedRank == null || storedRank.isBlank()) return;

        server.getScheduler().buildTask(this, () -> player.getCurrentServer().ifPresent(conn ->
                conn.sendPluginMessage(CHANNEL, RankStore.encodeSync(player.getUniqueId(), storedRank))
        )).delay(300, TimeUnit.MILLISECONDS).schedule();
    }

    @Subscribe
    public void onPluginMessage(PluginMessageEvent event) {
        if (!CHANNEL.equals(event.getIdentifier())) return;
        event.setResult(PluginMessageEvent.ForwardResult.handled());

        // Only trust messages sent by backend servers, never directly from player clients
        if (!(event.getSource() instanceof ServerConnection sourceServer)) {
            return;
        }

        RankStore.ParsedPacket packet = RankStore.decode(event.getData());
        if (packet == null) return;

        if ("GET".equals(packet.action())) {
            String stored = store.getRank(packet.uuid());
            if (stored != null && !stored.isBlank()) {
                sourceServer.sendPluginMessage(CHANNEL, RankStore.encodeSync(packet.uuid(), stored));
            }
        } else if ("SET".equals(packet.action()) && !packet.rankId().isEmpty()) {
            store.setRank(packet.uuid(), packet.rankId());
            byte[] payload = RankStore.encodeSync(packet.uuid(), packet.rankId());
            for (RegisteredServer target : server.getAllServers()) {
                if (!target.getPlayersConnected().isEmpty()) {
                    target.sendPluginMessage(CHANNEL, payload);
                }
            }
        }
    }
}
