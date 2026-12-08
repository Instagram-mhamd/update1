package dev.abdulrahman.smpcore.feature;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.gui.GuiManager;
import dev.abdulrahman.smpcore.gui.MenuTheme;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import dev.abdulrahman.smpcore.util.NumberUtil;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.ShulkerBox;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Collections;
import java.util.List;

public final class SellFixTool implements CommandExecutor, TabCompleter, Listener {

    private final SMPCorePlugin plugin;
    private final NamespacedKey toolKey;

    public SellFixTool(SMPCorePlugin plugin) {
        this.plugin = plugin;
        this.toolKey = new NamespacedKey(plugin, "sellfix_axe");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player) || !plugin.isOwnerOrOp(player)) {
            sender.sendMessage(ColorUtil.component("&cUnknown command. Type \"/help\" for help."));
            return true;
        }
        ItemStack axe = createTool();
        player.getInventory().addItem(axe);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.3f);
        player.sendActionBar(ColorUtil.component("&6تم إعطاؤك أداة &eSellFix Multi-Tool"));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return Collections.emptyList();
    }

    private ItemStack createTool() {
        ItemStack axe = new ItemBuilder(Material.GOLDEN_AXE)
                .name("&6&lSellFix Multi-Tool")
                .lore(
                        "&7كليك على Shulker Box / Chest: بيع كامل المحتويات",
                        "&7كليك على لاعب: فتح قائمة المكافأة (Bounty)"
                )
                .build();
        ItemMeta meta = axe.getItemMeta();
        if (meta != null) {
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            meta.getPersistentDataContainer().set(toolKey, PersistentDataType.BYTE, (byte) 1);
            axe.setItemMeta(meta);
        }
        return axe;
    }

    private boolean isSellFixTool(ItemStack item) {
        if (item == null || item.getType() != Material.GOLDEN_AXE || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(toolKey, PersistentDataType.BYTE);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK && event.getAction() != Action.LEFT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        if (!plugin.isOwnerOrOp(player)) return;
        if (!isSellFixTool(player.getInventory().getItemInMainHand())) return;

        Block block = event.getClickedBlock();
        if (block == null) return;

        Inventory containerInv = null;
        if (block.getState() instanceof ShulkerBox shulker) {
            containerInv = shulker.getInventory();
        } else if (block.getState() instanceof Chest chest) {
            containerInv = chest.getInventory();
        }
        if (containerInv == null) return;

        event.setCancelled(true);
        double totalEarned = 0.0;
        int soldCount = 0;

        for (int i = 0; i < containerInv.getSize(); i++) {
            ItemStack item = containerInv.getItem(i);
            if (item == null || item.getType().isAir()) continue;
            double price = plugin.getShopManager().getSellPrice(item.getType());
            if (price > 0) {
                totalEarned += price * item.getAmount();
                soldCount += item.getAmount();
                containerInv.setItem(i, null);
            }
        }

        if (soldCount == 0) {
            player.sendActionBar(ColorUtil.component("&7لا توجد أغراض قابلة للبيع داخل الصندوق."));
            return;
        }

        plugin.getEconomyManager().deposit(player.getUniqueId(), totalEarned);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.3f);
        player.sendActionBar(ColorUtil.component("&aتم بيع &e" + soldCount + " &aغرضاً مقابل &e" + NumberUtil.formatMoney(totalEarned)));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (!(event.getRightClicked() instanceof Player target)) return;

        Player player = event.getPlayer();
        if (!plugin.isOwnerOrOp(player)) return;
        if (!isSellFixTool(player.getInventory().getItemInMainHand())) return;

        event.setCancelled(true);
        openQuickBountyGui(player, target);
    }

    private void openQuickBountyGui(Player player, Player target) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(27, MenuTheme.guiTitle("&cمكافأة &7| &b" + target.getName()), holder);

        inv.setItem(4, new ItemBuilder(Material.PLAYER_HEAD)
                .skullOwner(target)
                .name("&c&lوضع مكافأة على " + target.getName())
                .lore("&7اختر مبلغ المكافأة")
                .build());

        double[] presets = {1000.0, 5000.0, 10000.0, 50000.0};
        int[] slots = {10, 11, 12, 13};
        for (int i = 0; i < presets.length; i++) {
            double amt = presets[i];
            inv.setItem(slots[i], new ItemBuilder(Material.GOLD_INGOT)
                    .name("&e&l" + NumberUtil.formatMoney(amt))
                    .lore("&7اضغط لوضع المكافأة فوراً")
                    .build());
            holder.getClickHandlers().put(slots[i], e -> {
                plugin.getBountyManager().placeBounty(player, target, amt);
                player.closeInventory();
            });
        }

        inv.setItem(15, new ItemBuilder(Material.ANVIL)
                .name("&b&lمبلغ مخصص (Anvil)")
                .lore("&7اكتب أي مبلغ مثل 25k أو 1m")
                .build());
        holder.getClickHandlers().put(15, e -> plugin.getAnvilPromptManager().openPrompt(
                player,
                "&cمبلغ المكافأة",
                "",
                "مثال: 25k",
                raw -> {
                    double amt = NumberUtil.parseAmount(raw);
                    if (!Double.isNaN(amt) && amt > 0) {
                        plugin.getBountyManager().placeBounty(player, target, amt);
                    } else {
                        player.sendActionBar(ColorUtil.component("&cمبلغ غير صالح."));
                    }
                    player.closeInventory();
                },
                () -> openQuickBountyGui(player, target)
        ));

        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, player, plugin.getGuiManager(), holder.getClickHandlers(), true);
        plugin.getGuiManager().open(player, inv, () -> openQuickBountyGui(player, target), true);
    }
}
