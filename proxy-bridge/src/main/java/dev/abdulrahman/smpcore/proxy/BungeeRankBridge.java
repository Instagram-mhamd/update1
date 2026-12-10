package dev.abdulrahman.smpcore.proxy;

import net.md_5.bungee.api.config.ServerInfo;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.connection.Server;
import net.md_5.bungee.api.event.PluginMessageEvent;
import net.md_5.bungee.api.event.ServerConnectedEvent;
import net.md_5.bungee.api.plugin.Listener;
import net.md_5.bungee.api.plugin.Plugin;
import net.md_5.bungee.event.EventHandler;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

public final class BungeeRankBridge extends Plugin implements Listener {

    private RankStore store;

    @Override
    public void onEnable() {
        this.store = new RankStore(getDataFolder().toPath());
        getProxy().registerChannel(RankStore.CHANNEL);
        getProxy().registerChannel(RankStore.NETRANKS_CHANNEL);
        getProxy().getPluginManager().registerListener(this, this);
        getLogger().info("UltimateSMPCore ProxyBridge (BungeeCord/Waterfall) enabled.");
    }

    @EventHandler
    public void onServerConnected(ServerConnectedEvent event) {
        ProxiedPlayer player = event.getPlayer();
        store.recordName(player.getUniqueId(), player.getName());
        String pending = store.consumePendingNameRank(player.getName());
        if (pending != null && !pending.isBlank()) {
            store.setRank(player.getUniqueId(), player.getName(), pending);
        }

        ServerInfo serverInfo = event.getServer().getInfo();
        Runnable task = () -> {
            if (serverInfo.getPlayers().isEmpty()) return;
            String stored = store.getRank(player.getUniqueId(), player.getName());
            long epoch = store.getResetEpoch();
            byte[] payload = (stored != null && !stored.isBlank())
                    ? RankStore.encodeSync(player.getUniqueId(), player.getName(), stored, epoch)
                    : RankStore.encodeNone(player.getUniqueId(), player.getName(), epoch);
            sendBoth(serverInfo, payload);
        };

        getProxy().getScheduler().schedule(this, task, 500, TimeUnit.MILLISECONDS);
        getProxy().getScheduler().schedule(this, task, 1500, TimeUnit.MILLISECONDS);
    }

    @EventHandler
    public void onPluginMessage(PluginMessageEvent event) {
        if (!RankStore.CHANNEL.equals(event.getTag()) && !RankStore.NETRANKS_CHANNEL.equals(event.getTag())) return;
        event.setCancelled(true);

        if (!(event.getSender() instanceof Server sourceServer)) {
            return;
        }

        if (RankStore.isResetAll(event.getData())) {
            long epoch = store.clearAllRanks();
            broadcastBoth(RankStore.encodeResetAll(epoch));
            return;
        }

        RankStore.ParsedNamePacket namePacket = RankStore.decodeNamePacket(event.getData());
        if (namePacket != null) {
            ProxiedPlayer online = getProxy().getPlayer(namePacket.playerName());
            UUID resolved = online != null ? online.getUniqueId() : store.findUuidByName(namePacket.playerName());
            String exactName = online != null ? online.getName() : namePacket.playerName();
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

        ProxiedPlayer online = getProxy().getPlayer(packet.uuid());
        String resolvedName = !packet.playerName().isEmpty()
                ? packet.playerName()
                : (online != null ? online.getName() : "");
        if (!resolvedName.isEmpty()) store.recordName(packet.uuid(), resolvedName);

        if ("GET".equals(packet.action())) {
            String stored = store.getRank(packet.uuid(), resolvedName);
            long epoch = store.getResetEpoch();
            byte[] payload = (stored != null && !stored.isBlank())
                    ? RankStore.encodeSync(packet.uuid(), resolvedName, stored, epoch)
                    : RankStore.encodeNone(packet.uuid(), resolvedName, epoch);
            sendBoth(sourceServer.getInfo(), payload);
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

    private void sendBoth(ServerInfo info, byte[] payload) {
        info.sendData(RankStore.CHANNEL, payload);
        info.sendData(RankStore.NETRANKS_CHANNEL, payload);
    }

    private void broadcastBoth(byte[] payload) {
        for (ServerInfo info : getProxy().getServers().values()) {
            if (!info.getPlayers().isEmpty()) {
                sendBoth(info, payload);
            }
        }
    }
}
