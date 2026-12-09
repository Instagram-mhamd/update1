package dev.abdulrahman.smpcore.proxy;

import net.md_5.bungee.api.config.ServerInfo;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.connection.Server;
import net.md_5.bungee.api.event.PluginMessageEvent;
import net.md_5.bungee.api.event.ServerConnectedEvent;
import net.md_5.bungee.api.plugin.Listener;
import net.md_5.bungee.api.plugin.Plugin;
import net.md_5.bungee.event.EventHandler;

import java.util.concurrent.TimeUnit;

public final class BungeeRankBridge extends Plugin implements Listener {

    private RankStore store;

    @Override
    public void onEnable() {
        this.store = new RankStore(getDataFolder().toPath());
        getProxy().registerChannel(RankStore.CHANNEL);
        getProxy().getPluginManager().registerListener(this, this);
        getLogger().info("UltimateSMPCore ProxyBridge (BungeeCord/Waterfall) enabled.");
    }

    @EventHandler
    public void onServerConnected(ServerConnectedEvent event) {
        ProxiedPlayer player = event.getPlayer();
        String storedRank = store.getRank(player.getUniqueId());
        if (storedRank == null || storedRank.isBlank()) return;

        ServerInfo serverInfo = event.getServer().getInfo();
        getProxy().getScheduler().schedule(this, () -> {
            if (!serverInfo.getPlayers().isEmpty()) {
                serverInfo.sendData(RankStore.CHANNEL, RankStore.encodeSync(player.getUniqueId(), storedRank));
            }
        }, 300, TimeUnit.MILLISECONDS);
    }

    @EventHandler
    public void onPluginMessage(PluginMessageEvent event) {
        if (!RankStore.CHANNEL.equals(event.getTag())) return;
        event.setCancelled(true);

        // Only trust messages sent by backend servers, never directly from player clients
        if (!(event.getSender() instanceof Server sourceServer)) {
            return;
        }

        RankStore.ParsedPacket packet = RankStore.decode(event.getData());
        if (packet == null) return;

        if ("GET".equals(packet.action())) {
            String stored = store.getRank(packet.uuid());
            if (stored != null && !stored.isBlank()) {
                sourceServer.getInfo().sendData(RankStore.CHANNEL, RankStore.encodeSync(packet.uuid(), stored));
            }
        } else if ("SET".equals(packet.action()) && !packet.rankId().isEmpty()) {
            store.setRank(packet.uuid(), packet.rankId());
            byte[] payload = RankStore.encodeSync(packet.uuid(), packet.rankId());
            for (ServerInfo info : getProxy().getServers().values()) {
                if (!info.getPlayers().isEmpty()) {
                    info.sendData(RankStore.CHANNEL, payload);
                }
            }
        }
    }
}
