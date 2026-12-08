package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.function.Consumer;

public final class GuiManager implements Listener {

    public static final class CustomGuiHolder implements InventoryHolder {
        private Inventory inventory;
        private final Map<Integer, Consumer<InventoryClickEvent>> clickHandlers = new HashMap<>();
        private final Set<Integer> unlockedSlots = new HashSet<>();
        private boolean allowPlayerInventoryClick = false;
        private Consumer<InventoryClickEvent> anyTopClickHandler;
        private Consumer<InventoryClickEvent> bottomClickHandler;
        private Consumer<InventoryCloseEvent> closeHandler;

        public void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public @NotNull Inventory getInventory() {
            return inventory;
        }

        public Map<Integer, Consumer<InventoryClickEvent>> getClickHandlers() {
            return clickHandlers;
        }

        public Set<Integer> getUnlockedSlots() {
            return unlockedSlots;
        }

        public boolean isAllowPlayerInventoryClick() {
            return allowPlayerInventoryClick;
        }

        public void setAllowPlayerInventoryClick(boolean allow) {
            this.allowPlayerInventoryClick = allow;
        }

        public void setAnyTopClickHandler(Consumer<InventoryClickEvent> handler) {
            this.anyTopClickHandler = handler;
        }

        public void setBottomClickHandler(Consumer<InventoryClickEvent> handler) {
            this.bottomClickHandler = handler;
        }

        public void setCloseHandler(Consumer<InventoryCloseEvent> handler) {
            this.closeHandler = handler;
        }
    }

    private final SMPCorePlugin plugin;
    private final Map<UUID, Deque<Runnable>> history = new HashMap<>();
    private final Map<UUID, Runnable> currentOpener = new HashMap<>();

    public GuiManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public Inventory createGui(int size, String title, CustomGuiHolder holder) {
        Inventory inv = Bukkit.createInventory(holder, size, ColorUtil.component(title));
        holder.setInventory(inv);
        return inv;
    }

    public void open(Player player, Inventory inv, Runnable opener, boolean recordHistory) {
        UUID uuid = player.getUniqueId();
        if (recordHistory) {
            Runnable prev = currentOpener.get(uuid);
            if (prev != null) {
                history.computeIfAbsent(uuid, k -> new ArrayDeque<>()).push(prev);
            }
        }
        currentOpener.put(uuid, opener);
        player.openInventory(inv);
    }

    public void reopenWithoutHistory(Player player, Inventory inv, Runnable opener) {
        currentOpener.put(player.getUniqueId(), opener);
        player.openInventory(inv);
    }

    public void goBack(Player player) {
        UUID uuid = player.getUniqueId();
        Deque<Runnable> stack = history.get(uuid);
        if (stack != null && !stack.isEmpty()) {
            Runnable prev = stack.pop();
            currentOpener.remove(uuid);
            prev.run();
        } else {
            clearHistory(uuid);
            openMainMenu(player);
        }
    }

    public void clearHistory(UUID uuid) {
        history.remove(uuid);
        currentOpener.remove(uuid);
    }

    public void openMainMenu(Player player) {
        new MainMenuGui(plugin).open(player, false);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof CustomGuiHolder holder)) return;

        int rawSlot = event.getRawSlot();
        if (rawSlot < 0) return;

        if (rawSlot >= top.getSize()) {
            // Clicked player's bottom inventory
            if (!holder.isAllowPlayerInventoryClick()) {
                event.setCancelled(true);
            } else if (holder.bottomClickHandler != null) {
                holder.bottomClickHandler.accept(event);
            }
            return;
        }

        // Clicked top custom GUI
        if (holder.getUnlockedSlots().contains(rawSlot)) {
            if (holder.anyTopClickHandler != null) {
                holder.anyTopClickHandler.accept(event);
            }
            return;
        }

        event.setCancelled(true);
        Consumer<InventoryClickEvent> handler = holder.getClickHandlers().get(rawSlot);
        if (handler != null) {
            player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.15f);
            handler.accept(event);
        } else if (holder.anyTopClickHandler != null) {
            holder.anyTopClickHandler.accept(event);
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof CustomGuiHolder holder)) return;
        for (int rawSlot : event.getRawSlots()) {
            if (rawSlot < top.getSize() && !holder.getUnlockedSlots().contains(rawSlot)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (top.getHolder() instanceof CustomGuiHolder holder && holder.closeHandler != null) {
            holder.closeHandler.accept(event);
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        clearHistory(event.getPlayer().getUniqueId());
    }
}
