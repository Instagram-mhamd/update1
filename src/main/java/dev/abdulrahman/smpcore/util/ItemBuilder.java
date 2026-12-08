package dev.abdulrahman.smpcore.util;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;

public final class ItemBuilder {

    private final ItemStack item;
    private final ItemMeta meta;

    public ItemBuilder(Material material) {
        this.item = new ItemStack(material);
        this.meta = this.item.getItemMeta();
    }

    public ItemBuilder amount(int amount) {
        item.setAmount(Math.max(1, amount));
        return this;
    }

    public ItemBuilder name(String name) {
        if (meta != null) meta.displayName(ColorUtil.component(name));
        return this;
    }

    public ItemBuilder lore(String... lines) {
        if (meta != null) {
            List<Component> list = new ArrayList<>(lines.length);
            for (String line : lines) list.add(ColorUtil.component(line));
            meta.lore(list);
        }
        return this;
    }

    public ItemBuilder lore(List<String> lines) {
        if (meta != null) {
            List<Component> list = new ArrayList<>(lines.size());
            for (String line : lines) list.add(ColorUtil.component(line));
            meta.lore(list);
        }
        return this;
    }

    public ItemBuilder skullOwner(OfflinePlayer owner) {
        if (meta instanceof SkullMeta skull && owner != null) {
            skull.setOwningPlayer(owner);
        }
        return this;
    }

    public ItemBuilder glow(boolean enabled) {
        if (enabled && meta != null) {
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        return this;
    }

    public ItemBuilder hideFlags() {
        if (meta != null) {
            meta.addItemFlags(ItemFlag.values());
        }
        return this;
    }

    public ItemStack build() {
        if (meta != null) item.setItemMeta(meta);
        return item;
    }
}
