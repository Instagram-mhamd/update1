package dev.abdulrahman.smpcore.gui;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.*;
import java.util.function.Consumer;

public final class GuiManager implements Listener {

    public static final class CustomGuiHolder implements InventoryHolder {
        private Inventory inventory;
        private final Map<Integer, Consumer<InventoryClickEvent>> clickHandlers = new HashMap<>();
        private Consumer<InventoryClickEvent> bottomClickHandler;

        public void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }

        public Map<Integer, Consumer<InventoryClickEvent>> getClickHandlers() {
            return clickHandlers;
        }

        public Consumer<InventoryClickEvent> getBottomClickHandler() {
            return bottomClickHandler;
        }

        public void setBottomClickHandler(Consumer<InventoryClickEvent> bottomClickHandler) {
            this.bottomClickHandler = bottomClickHandler;
        }
    }

    private final SMPCorePlugin plugin;
    private final Map<UUID, Deque<Runnable>> history = new HashMap<>();
    private final Map<UUID, Runnable> currentOpen = new HashMap<>();

    public GuiManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
    }

    public Inventory createGui(int size, Component title, CustomGuiHolder holder) {
        Inventory inv = Bukkit.createInventory(holder, size, title);
        holder.setInventory(inv);
        return inv;
    }

    public void open(Player player, Inventory inv, Runnable reopenAction, boolean recordHistory) {
        UUID id = player.getUniqueId();
        if (recordHistory) {
            Runnable prev = currentOpen.get(id);
            if (prev != null) {
                history.computeIfAbsent(id, k -> new ArrayDeque<>()).push(prev);
            }
        }
        currentOpen.put(id, reopenAction);
        player.openInventory(inv);
    }

    public void goBack(Player player) {
        Deque<Runnable> stack = history.get(player.getUniqueId());
        if (stack != null && !stack.isEmpty()) {
            Runnable prev = stack.pop();
            prev.run();
        } else {
            openMainMenu(player);
        }
    }

    public void openMainMenu(Player player) {
        clearHistory(player.getUniqueId());
        new MainMenuGui(plugin).open(player, false);
    }

    public void clearHistory(UUID uuid) {
        history.remove(uuid);
        currentOpen.remove(uuid);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        if (!(event.getInventory().getHolder() instanceof CustomGuiHolder holder)) return;

        event.setCancelled(true);
        int raw = event.getRawSlot();
        if (raw >= 0 && raw < event.getInventory().getSize()) {
            Consumer<InventoryClickEvent> handler = holder.getClickHandlers().get(raw);
            if (handler != null) {
                handler.accept(event);
            }
        } else if (holder.getBottomClickHandler() != null && raw >= event.getInventory().getSize()) {
            holder.getBottomClickHandler().accept(event);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof CustomGuiHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        // Keep history intact across sub-menu navigation; cleared on player quit or main menu open
    }
}
