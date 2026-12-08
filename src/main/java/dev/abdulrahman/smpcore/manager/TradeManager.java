package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.*;

public final class TradeManager {

    private final SMPCorePlugin plugin;
    private final Map<UUID, Set<UUID>> incomingRequests = new HashMap<>();

    public TradeManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public Set<UUID> getIncomingRequests(UUID target) {
        return incomingRequests.getOrDefault(target, Collections.emptySet());
    }

    public void sendRequest(Player sender, Player target) {
        if (sender.getUniqueId().equals(target.getUniqueId())) return;
        if (!plugin.getSettingsManager().get(target.getUniqueId()).acceptTrade) {
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cهذا اللاعب أغلق استقبال طلبات المقايضة."));
            return;
        }
        incomingRequests.computeIfAbsent(target.getUniqueId(), k -> new LinkedHashSet<>()).add(sender.getUniqueId());
        sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم إرسال طلب مقايضة إلى &b" + target.getName()));
        target.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eأرسل لك &b" + sender.getName() + " &eطلب مقايضة!"));
    }

    public void clearRequest(UUID target, UUID sender) {
        Set<UUID> set = incomingRequests.get(target);
        if (set != null) set.remove(sender);
    }

    public void shutdownAll() {
        incomingRequests.clear();
    }
}
