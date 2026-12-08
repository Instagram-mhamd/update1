package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

public final class AnvilPromptManager implements Listener {

    private static final class AnvilSession {
        final String hint;
        final Consumer<String> onSubmit;
        final Runnable onCancel;
        String lastText;
        boolean submitted = false;

        AnvilSession(String hint, String initialText, Consumer<String> onSubmit, Runnable onCancel) {
            this.hint = hint;
            this.lastText = initialText == null ? "" : initialText;
            this.onSubmit = onSubmit;
            this.onCancel = onCancel;
        }
    }

    private final SMPCorePlugin plugin;
    private final Map<UUID, AnvilSession> sessions = new HashMap<>();

    public AnvilPromptManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public boolean hasActiveSession(UUID uuid) {
        return sessions.containsKey(uuid);
    }

    @SuppressWarnings("deprecation")
    public void openPrompt(Player player, String title, String initialText, String hint,
                           Consumer<String> onSubmit, Runnable onCancel) {
        UUID uuid = player.getUniqueId();
        sessions.remove(uuid);

        InventoryView view = player.openAnvil(null, true);
        if (view == null || !(view.getTopInventory() instanceof AnvilInventory anvil)) {
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cتعذر فتح واجهة السندان."));
            return;
        }

        view.setTitle(ColorUtil.legacySection(MenuTheme.guiTitle(title)));
        String startText = (initialText == null || initialText.isEmpty()) ? " " : initialText;
        ItemStack inputItem = new ItemBuilder(Material.PAPER)
                .name(startText)
                .lore(
                        "&b" + hint,
                        "&7اكتب النص في الأعلى ثم اضغط على النتيجة في اليمين"
                )
                .build();
        ItemStack resultItem = new ItemBuilder(Material.EMERALD)
                .name("&a&lتأكيد الإدخال")
                .lore("&b" + hint, "&7اضغط هنا لتأكيد القيمة")
                .glow(true)
                .build();

        anvil.setItem(0, inputItem);
        anvil.setItem(2, resultItem);
        anvil.setRepairCost(0);

        sessions.put(uuid, new AnvilSession(hint, "", onSubmit, onCancel));
    }

    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        if (!(event.getView().getPlayer() instanceof Player player)) return;
        AnvilSession session = sessions.get(player.getUniqueId());
        if (session == null) return;

        AnvilInventory anvil = event.getInventory();
        String rename = anvil.getRenameText();
        String cleaned = rename == null ? "" : rename.trim();
        session.lastText = cleaned;

        ItemStack resultItem = new ItemBuilder(Material.EMERALD)
                .name("&a&lتأكيد: &f" + (cleaned.isEmpty() ? "..." : cleaned))
                .lore("&b" + session.hint, "&7اضغط هنا للتأكيد")
                .glow(true)
                .build();
        event.setResult(resultItem);
        anvil.setRepairCost(0);
    }

    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        AnvilSession session = sessions.get(player.getUniqueId());
        if (session == null) return;

        event.setCancelled(true);
        if (event.getRawSlot() == 2 && event.getView().getTopInventory() instanceof AnvilInventory anvil) {
            String raw = anvil.getRenameText();
            String finalText = (raw != null && !raw.trim().isEmpty()) ? raw.trim() : session.lastText.trim();
            session.submitted = true;
            sessions.remove(player.getUniqueId());
            anvil.clear();
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.25f);
            Bukkit.getScheduler().runTask(plugin, () -> {
                player.closeInventory();
                session.onSubmit.accept(finalText);
            });
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;
        AnvilSession session = sessions.remove(player.getUniqueId());
        if (session == null) return;
        event.getInventory().clear();
        if (!session.submitted && session.onCancel != null) {
            Bukkit.getScheduler().runTask(plugin, session.onCancel);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sessions.remove(event.getPlayer().getUniqueId());
    }
}
