package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.*;

public final class ShopManager {

    public static final class ShopItem {
        private final String id;
        private final Material material;
        private final String name;
        private final double buyPrice;
        private final double sellPrice;
        private final @Nullable EntityType spawnerType;

        public ShopItem(String id, Material material, String name, double buyPrice, double sellPrice) {
            this(id, material, name, buyPrice, sellPrice, null);
        }

        public ShopItem(String id, Material material, String name, double buyPrice, double sellPrice,
                        @Nullable EntityType spawnerType) {
            this.id = id;
            this.material = material;
            this.name = name;
            this.buyPrice = buyPrice;
            this.sellPrice = sellPrice;
            this.spawnerType = spawnerType;
        }

        public String getId() { return id; }
        public Material getMaterial() { return material; }
        public String getName() { return name; }
        public double getBuyPrice() { return buyPrice; }
        public double getSellPrice() { return sellPrice; }
        public @Nullable EntityType getSpawnerType() { return spawnerType; }
    }

    public static final class ShopCategory {
        private final String id;
        private final String name;
        private final Material icon;
        private final int slot;
        private final List<ShopItem> items;

        public ShopCategory(String id, String name, Material icon, int slot, List<ShopItem> items) {
            this.id = id;
            this.name = name;
            this.icon = icon;
            this.slot = slot;
            this.items = items;
        }

        public String getId() { return id; }
        public String getName() { return name; }
        public Material getIcon() { return icon; }
        public int getSlot() { return slot; }
        public List<ShopItem> getItems() { return items; }
    }

    private final SMPCorePlugin plugin;
    private final Map<String, ShopCategory> categories = new LinkedHashMap<>();
    private final Map<Material, Double> sellPrices = new EnumMap<>(Material.class);

    public ShopManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        File file = new File(plugin.getDataFolder(), "shops.yml");
        if (!file.exists()) {
            plugin.saveResource("shops.yml", false);
        }
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        categories.clear();
        sellPrices.clear();

        ConfigurationSection catSec = cfg.getConfigurationSection("categories");
        if (catSec != null) {
            for (String catId : catSec.getKeys(false)) {
                ConfigurationSection c = catSec.getConfigurationSection(catId);
                if (c == null) continue;
                String name = c.getString("name", "&b" + catId);
                Material icon = Material.matchMaterial(c.getString("icon", "CHEST"));
                if (icon == null) icon = Material.CHEST;
                int slot = c.getInt("slot", 10);

                List<ShopItem> items = new ArrayList<>();
                ConfigurationSection itemsSec = c.getConfigurationSection("items");
                if (itemsSec != null) {
                    for (String itemId : itemsSec.getKeys(false)) {
                        ConfigurationSection it = itemsSec.getConfigurationSection(itemId);
                        if (it == null) continue;
                        Material mat = Material.matchMaterial(it.getString("material", "STONE"));
                        if (mat == null) continue;
                        String itemName = it.getString("name", "&f" + mat.name());
                        double buy = it.getDouble("buy-price", -1.0);
                        double sell = it.getDouble("sell-price", -1.0);

                        EntityType spawnerType = null;
                        if (mat == Material.SPAWNER) {
                            String rawType = it.getString("spawner-type", "ZOMBIE");
                            try {
                                spawnerType = EntityType.valueOf(rawType.toUpperCase(Locale.ROOT));
                            } catch (IllegalArgumentException ignored) {
                                spawnerType = EntityType.ZOMBIE;
                            }
                        }

                        items.add(new ShopItem(itemId, mat, itemName, buy, sell, spawnerType));
                        if (mat != Material.SPAWNER && sell > 0) {
                            sellPrices.put(mat, sell);
                        }
                    }
                }
                categories.put(catId, new ShopCategory(catId, name, icon, slot, items));
            }
        }
    }

    public Collection<ShopCategory> getCategories() {
        return categories.values();
    }

    public double getSellPrice(Material material) {
        return sellPrices.getOrDefault(material, 0.0);
    }

    public double getSellValue(ItemStack item) {
        if (item == null || item.getType().isAir()) return 0.0;
        double unit = getSellPrice(item.getType());
        if (unit <= 0) return 0.0;
        return unit * item.getAmount();
    }
}
