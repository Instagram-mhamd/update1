package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;

import java.io.File;
import java.util.*;

public final class ShopManager {

    public static final class ShopItem {
        private final String id;
        private final Material material;
        private final EntityType spawnerType;
        private final String name;
        private final double buyPrice;
        private final double sellPrice;

        public ShopItem(String id, Material material, EntityType spawnerType, String name, double buyPrice, double sellPrice) {
            this.id = id;
            this.material = material;
            this.spawnerType = spawnerType;
            this.name = name;
            this.buyPrice = buyPrice;
            this.sellPrice = sellPrice;
        }

        public String getId() { return id; }
        public Material getMaterial() { return material; }
        public EntityType getSpawnerType() { return spawnerType; }
        public String getName() { return name; }
        public double getBuyPrice() { return buyPrice; }
        public double getSellPrice() { return sellPrice; }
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
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        categories.clear();
        sellPrices.clear();

        ConfigurationSection cats = cfg.getConfigurationSection("categories");
        if (cats == null) return;
        for (String catId : cats.getKeys(false)) {
            ConfigurationSection c = cats.getConfigurationSection(catId);
            if (c == null) continue;
            Material icon = Material.matchMaterial(c.getString("icon", "CHEST"));
            if (icon == null) icon = Material.CHEST;
            List<ShopItem> items = new ArrayList<>();
            ConfigurationSection iSec = c.getConfigurationSection("items");
            if (iSec != null) {
                for (String itemId : iSec.getKeys(false)) {
                    ConfigurationSection is = iSec.getConfigurationSection(itemId);
                    if (is == null) continue;
                    Material mat = Material.matchMaterial(is.getString("material", "STONE"));
                    if (mat == null) continue;
                    EntityType spawnerType = null;
                    if (mat == Material.SPAWNER) {
                        String rawType = is.getString("spawner-type", "ZOMBIE");
                        try {
                            spawnerType = EntityType.valueOf(rawType.toUpperCase(Locale.ROOT));
                        } catch (IllegalArgumentException ex) {
                            spawnerType = EntityType.ZOMBIE;
                        }
                    }
                    double buy = is.getDouble("buy-price", 0.0);
                    double sell = is.getDouble("sell-price", 0.0);
                    if (sell > 0 && mat != Material.SPAWNER) {
                        sellPrices.put(mat, sell);
                    }
                    items.add(new ShopItem(itemId, mat, spawnerType, is.getString("name", mat.name()), buy, sell));
                }
            }
            categories.put(catId, new ShopCategory(catId, c.getString("name", catId), icon, c.getInt("slot", 10), items));
        }
    }

    public Collection<ShopCategory> getCategories() {
        return categories.values();
    }

    public double getSellPrice(Material mat) {
        if (mat == null || mat == Material.SPAWNER) return 0.0;
        return sellPrices.getOrDefault(mat, 0.0);
    }
}
