package dev.abdulrahman.smpcore.feature;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.gui.GuiManager;
import dev.abdulrahman.smpcore.gui.MenuTheme;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import dev.abdulrahman.smpcore.util.NumberUtil;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.block.Container;
import org.bukkit.block.ShulkerBox;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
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
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

public final class SellFixTool implements TabExecutor, Listener {

    private final SMPCorePlugin plugin;
    private final NamespacedKey axeKey;

    public SellFixTool(SMPCorePlugin plugin) {
        this.plugin = plugin;
        this.axeKey = new NamespacedKey(plugin, "sellfix_axe");
    }

    public ItemStack createSellFixAxe() {
        ItemStack axe = new ItemBuilder(Material.GOLDEN_AXE)
                .name("&6&lSellFix Axe &8(&cOP&8)")
                .lore(
                        "&7أداة خاصة بالأونر والـ OP فقط",
                        "&e• كليك على Shulker Box / Chest: &aبيع كل المحتويات فوراً",
                        "&e• كليك يمين على لاعب: &cفتح قائمة المكافأة السريعة"
                )
                .build();
        ItemMeta meta = axe.getItemMeta();
        if (meta != null) {
            Enchantment unbreaking = Registry.ENCHANTMENT.get(NamespacedKey.minecraft("unbreaking"));
            if (unbreaking != null) {
                meta.addEnchant(unbreaking, 10, true);
            }
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(axeKey, PersistentDataType.BYTE, (byte) 1);
            axe.setItemMeta(meta);
        }
        return axe;
    }

    public boolean isSellFixAxe(ItemStack item) {
        if (item == null || item.getType() != Material.GOLDEN_AXE || !item.hasItemMeta()) {
            return false;
        }
        return item.getItemMeta().getPersistentDataContainer().has(axeKey, PersistentDataType.BYTE);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player) || !plugin.isOwnerOrOp(player)) {
            sender.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cليست لديك صلاحية استخدام هذا الأمر."));
            return true;
        }
        var leftovers = player.getInventory().addItem(createSellFixAxe());
        for (ItemStack drop : leftovers.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), drop);
        }
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.3f);
        player.sendActionBar(ColorUtil.component("&a✔ تم تسليمك أداة SellFix Axe بنجاح."));
        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        return Collections.emptyList();
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onContainerClick(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Action action = event.getAction();
        if (action != Action.LEFT_CLICK_BLOCK && action != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (!isSellFixAxe(hand)) return;

        Block block = event.getClickedBlock();
        if (block == null) return;
        BlockState state = block.getState();
        if (!(state instanceof ShulkerBox || state instanceof Chest)) return;

        event.setCancelled(true);
        if (!plugin.isOwnerOrOp(player)) {
            return;
        }

        Container container = (Container) state;
        Inventory inv = container.getInventory();
        double totalEarned = 0.0;
        int soldCount = 0;

        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack item = inv.getItem(i);
            if (item == null || item.getType().isAir()) continue;
            double value = plugin.getShopManager().getSellValue(item);
            if (value > 0) {
                totalEarned += value;
                soldCount += item.getAmount();
                inv.setItem(i, null);
            }
        }

        if (soldCount <= 0) {
            player.sendActionBar(ColorUtil.component("&7لا توجد أغراض قابلة للبيع داخل هذا الصندوق."));
            player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1.0f);
            return;
        }

        plugin.getEconomyManager().deposit(player.getUniqueId(), totalEarned);
        plugin.getEconomyManager().save();
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.3f);
        player.sendActionBar(ColorUtil.component("&a✔ تم بيع &e" + soldCount + " &aغرضاً من الصندوق مقابل &e"
                + NumberUtil.formatMoney(totalEarned)));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerRightClick(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (!(event.getRightClicked() instanceof Player target)) return;

        Player player = event.getPlayer();
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (!isSellFixAxe(hand)) return;

        event.setCancelled(true);
        if (!plugin.isOwnerOrOp(player)) return;

        openQuickBountyGui(player, target);
    }

    private void openQuickBountyGui(Player placer, Player target) {
        GuiManager.CustomGuiHolder holder = new GuiManager.CustomGuiHolder();
        Inventory inv = plugin.getGuiManager().createGui(36, MenuTheme.guiTitle("&cمكافأة سريعة &7| &b" + target.getName()), holder);

        double currentBounty = plugin.getBountyManager().getBounty(target.getUniqueId());
        inv.setItem(4, new ItemBuilder(Material.PLAYER_HEAD)
                .skullOwner(target)
                .name("&b&l" + target.getName())
                .lore("&7المكافأة الحالية: &e" + NumberUtil.formatMoney(currentBounty))
                .build());

        double[] amounts = {1000.0, 5000.0, 10000.0, 50000.0};
        String[] labels = {"$1,000", "$5,000", "$10,000", "$50,000"};
        int[] slots = {11, 12, 14, 15};

        for (int i = 0; i < amounts.length; i++) {
            double amt = amounts[i];
            String label = labels[i];
            inv.setItem(slots[i], new ItemBuilder(Material.GOLD_INGOT)
                    .name("&e&lوضع مكافأة " + label)
                    .lore("&7اضغط لوضع مكافأة على &b" + target.getName())
                    .build());
            holder.getClickHandlers().put(slots[i], e -> {
                if (plugin.getBountyManager().placeBounty(placer, target, amt)) {
                    openQuickBountyGui(placer, target);
                }
            });
        }

        inv.setItem(22, new ItemBuilder(Material.ANVIL)
                .name("&c&lتحديد مبلغ مخصص (Anvil)")
                .lore("&7اضغط لإدخال مبلغ مخصص (يدعم 10k, 50k, 1m)")
                .glow(true)
                .build());
        holder.getClickHandlers().put(22, e -> plugin.getAnvilPromptManager().openPrompt(
                placer,
                "&cمكافأة على " + target.getName(),
                "",
                "أدخل المبلغ (مثال: 25k)",
                raw -> {
                    double amt = NumberUtil.parseAmount(raw);
                    if (Double.isNaN(amt) || amt <= 0) {
                        placer.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cمبلغ غير صالح: &f" + raw));
                    } else {
                        plugin.getBountyManager().placeBounty(placer, target, amt);
                    }
                    openQuickBountyGui(placer, target);
                },
                () -> openQuickBountyGui(placer, target)
        ));

        MenuTheme.fillEmptyWithGradient(inv);
        MenuTheme.addNavigationBar(inv, placer, plugin.getGuiManager(), holder.getClickHandlers(), false);
        plugin.getGuiManager().open(placer, inv, () -> openQuickBountyGui(placer, target), false);
    }
}
