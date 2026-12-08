package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.NumberUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.*;

public final class AuctionManager {

    public static final class AuctionListing {
        private final UUID id;
        private final UUID seller;
        private final String sellerName;
        private final ItemStack item;
        private final double price;
        private final long expiresAt;

        public AuctionListing(UUID id, UUID seller, String sellerName, ItemStack item, double price, long expiresAt) {
            this.id = id;
            this.seller = seller;
            this.sellerName = sellerName;
            this.item = item;
            this.price = price;
            this.expiresAt = expiresAt;
        }

        public UUID getId() { return id; }
        public UUID getSeller() { return seller; }
        public String getSellerName() { return sellerName; }
        public ItemStack getItem() { return item; }
        public double getPrice() { return price; }
        public long getExpiresAt() { return expiresAt; }
    }

    private final SMPCorePlugin plugin;
    private final Map<UUID, AuctionListing> listings = new LinkedHashMap<>();
    private File file;
    private FileConfiguration config;

    public AuctionManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        file = new File(plugin.getDataFolder(), "data/auctions.yml");
        if (!file.exists()) {
            file.getParentFile().mkdirs();
            try { file.createNewFile(); } catch (IOException ignored) {}
        }
        config = YamlConfiguration.loadConfiguration(file);
        listings.clear();
        ConfigurationSection sec = config.getConfigurationSection("listings");
        if (sec != null) {
            for (String idStr : sec.getKeys(false)) {
                try {
                    UUID id = UUID.fromString(idStr);
                    ConfigurationSection s = sec.getConfigurationSection(idStr);
                    if (s == null) continue;
                    UUID seller = UUID.fromString(s.getString("seller", ""));
                    ItemStack item = s.getItemStack("item");
                    if (item != null && !item.getType().isAir()) {
                        listings.put(id, new AuctionListing(
                                id, seller, s.getString("seller-name", "Player"),
                                item, s.getDouble("price", 10.0),
                                s.getLong("expires-at", System.currentTimeMillis() + 86400000L)
                        ));
                    }
                } catch (IllegalArgumentException ignored) {}
            }
        }
    }

    public void save() {
        if (config == null || file == null) return;
        config.set("listings", null);
        for (AuctionListing l : listings.values()) {
            String base = "listings." + l.getId() + ".";
            config.set(base + "seller", l.getSeller().toString());
            config.set(base + "seller-name", l.getSellerName());
            config.set(base + "item", l.getItem());
            config.set(base + "price", l.getPrice());
            config.set(base + "expires-at", l.getExpiresAt());
        }
        try { config.save(file); } catch (IOException ignored) {}
    }

    public List<AuctionListing> getActiveListings(String filter) {
        long now = System.currentTimeMillis();
        listings.values().removeIf(l -> l.getExpiresAt() <= now);
        String q = filter == null ? "" : filter.trim().toLowerCase(Locale.ROOT);
        List<AuctionListing> res = new ArrayList<>();
        for (AuctionListing l : listings.values()) {
            if (q.isEmpty() || l.getItem().getType().name().toLowerCase(Locale.ROOT).contains(q)
                    || l.getSellerName().toLowerCase(Locale.ROOT).contains(q)) {
                res.add(l);
            }
        }
        return res;
    }

    public boolean listItem(Player player, ItemStack handItem, double price) {
        double min = plugin.getConfig().getDouble("auction.min-price", 10.0);
        if (handItem == null || handItem.getType().isAir()) {
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cأمسك غرضاً بيدك لعرضه في المزاد."));
            return false;
        }
        if (Double.isNaN(price) || price < min) {
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cأقل سعر هو " + NumberUtil.formatMoney(min)));
            return false;
        }
        long hours = plugin.getConfig().getLong("auction.listing-duration-hours", 48L);
        AuctionListing l = new AuctionListing(UUID.randomUUID(), player.getUniqueId(), player.getName(),
                handItem.clone(), price, System.currentTimeMillis() + hours * 3600_000L);
        player.getInventory().setItemInMainHand(null);
        listings.put(l.getId(), l);
        save();
        player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم عرض الغرض بسعر &e" + NumberUtil.formatMoney(price)));
        return true;
    }

    public void buyListing(Player buyer, UUID id) {
        AuctionListing l = listings.get(id);
        if (l == null) return;
        if (l.getSeller().equals(buyer.getUniqueId())) {
            listings.remove(id);
            save();
            buyer.getInventory().addItem(l.getItem());
            buyer.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eتم سحب الغرض."));
            return;
        }
        if (!plugin.getEconomyManager().withdraw(buyer.getUniqueId(), l.getPrice())) {
            buyer.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cرصيدك غير كافٍ."));
            return;
        }
        listings.remove(id);
        save();
        plugin.getEconomyManager().deposit(l.getSeller(), l.getPrice());
        buyer.getInventory().addItem(l.getItem());
        buyer.playSound(buyer.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.2f);
        buyer.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم الشراء مقابل &e" + NumberUtil.formatMoney(l.getPrice())));
        OfflinePlayer seller = Bukkit.getOfflinePlayer(l.getSeller());
        if (seller.isOnline() && seller.getPlayer() != null) {
            seller.getPlayer().sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aاشترى &b" + buyer.getName() + " &aغرضك مقابل &e" + NumberUtil.formatMoney(l.getPrice())));
        }
    }
}
