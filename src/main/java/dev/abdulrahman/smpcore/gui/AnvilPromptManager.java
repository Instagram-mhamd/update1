package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.Inventory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

public final class AnvilPromptManager implements Listener {

    private static final class PromptSession {
        final String hint;
        final Consumer<String> onConfirm;
        final Runnable onCancel;
        String latestText;
        boolean completed = false;

        PromptSession(String initialText, String hint, Consumer<String> onConfirm, Runnable onCancel) {
            this.latestText = initialText == null ? "" : initialText;
            this.hint = hint == null ? "" : hint;
            this.onConfirm = onConfirm;
            this.onCancel = onCancel;
        }
    }

    private final SMPCorePlugin plugin;
    private final Map<UUID, PromptSession> sessions = new HashMap<>();

    public AnvilPromptManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void openPrompt(
            Player player,
            String title,
            String initialText,
            String hint,
            Consumer<String> onConfirm,
            Runnable onCancel
    ) {
        PromptSession session = new PromptSession(initialText, hint, onConfirm, onCancel);
        sessions.put(player.getUniqueId(), session);

        Inventory anvil = Bukkit.createInventory(null, InventoryType.ANVIL, ColorUtil.component(title));
        anvil.setItem(0, new ItemBuilder(Material.PAPER)
                .name(initialText == null || initialText.isEmpty() ? "&f" : "&f" + initialText)
                .lore("&7" + session.hint, "&aاضغط على النتيجة في اليمين للتأكيد")
                .build());
        anvil.setItem(1, new ItemBuilder(Material.BARRIER)
                .name("&c&lإلغاء (Cancel)")
                .lore("&7اضغط للرجوع")
                .build());

        player.openInventory(anvil);
        player.playSound(player.getLocation(), Sound.BLOCK_ANVIL_PLACE, 0.5f, 1.4f);
    }

    @EventHandler
    public void onPrepare(PrepareAnvilEvent event) {
        if (!(event.getView().getPlayer() instanceof Player player)) return;
        PromptSession session = sessions.get(player.getUniqueId());
        if (session == null) return;

        AnvilInventory inv = event.getInventory();
        String typed = inv.getRenameText();
        if (typed != null && !typed.isEmpty()) {
            session.latestText = typed.trim();
        }
        String preview = session.latestText.isEmpty() ? "(فارغ)" : session.latestText;
        event.setResult(new ItemBuilder(Material.LIME_DYE)
                .name("&a&lتأكيد: &f" + preview)
                .lore("&7" + session.hint, "&aاضغط هنا للإدخال")
                .glow(true)
                .build());
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        PromptSession session = sessions.get(player.getUniqueId());
        if (session == null) return;
        if (event.getInventory().getType() != InventoryType.ANVIL) return;

        event.setCancelled(true);
        int raw = event.getRawSlot();
        if (raw == 1) {
            session.completed = true;
            sessions.remove(player.getUniqueId());
            Bukkit.getScheduler().runTask(plugin, () -> {
                player.closeInventory();
                if (session.onCancel != null) session.onCancel.run();
            });
            return;
        }
        if (raw == 2) {
            AnvilInventory anvil = (AnvilInventory) event.getInventory();
            String typed = anvil.getRenameText();
            String finalVal = (typed != null && !typed.isBlank()) ? typed.trim() : session.latestText.trim();
            session.completed = true;
            sessions.remove(player.getUniqueId());
            Bukkit.getScheduler().runTask(plugin, () -> {
                player.closeInventory();
                session.onConfirm.accept(finalVal);
            });
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;
        PromptSession session = sessions.remove(player.getUniqueId());
        if (session != null && !session.completed && session.onCancel != null) {
            Bukkit.getScheduler().runTask(plugin, session.onCancel);
        }
    }
}
