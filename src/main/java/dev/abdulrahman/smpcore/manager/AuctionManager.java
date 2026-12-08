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
    private final Map<UUID, List<ItemStack>> expiredReturns = new HashMap<>();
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
            try {
                file.createNewFile();
            } catch (IOException ignored) {
            }
        }
        config = YamlConfiguration.loadConfiguration(file);
        listings.clear();
        expiredReturns.clear();

        ConfigurationSection sec = config.getConfigurationSection("listings");
        if (sec != null) {
            for (String idStr : sec.getKeys(false)) {
                try {
                    UUID id = UUID.fromString(idStr);
                    ConfigurationSection s = sec.getConfigurationSection(idStr);
                    if (s == null) continue;
                    UUID seller = UUID.fromString(s.getString("seller", ""));
                    String sellerName = s.getString("seller-name", "Player");
                    ItemStack item = s.getItemStack("item");
                    double price = s.getDouble("price", 10.0);
                    long expiresAt = s.getLong("expires-at", System.currentTimeMillis() + 86400000L);
                    if (item != null && !item.getType().isAir()) {
                        listings.put(id, new AuctionListing(id, seller, sellerName, item, price, expiresAt));
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        }

        ConfigurationSection retSec = config.getConfigurationSection("returns");
        if (retSec != null) {
            for (String uuidStr : retSec.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(uuidStr);
                    List<?> rawList = retSec.getList(uuidStr);
                    if (rawList == null) continue;
                    List<ItemStack> items = new ArrayList<>();
                    for (Object obj : rawList) {
                        if (obj instanceof ItemStack is && !is.getType().isAir()) {
                            items.add(is);
                        }
                    }
                    if (!items.isEmpty()) {
                        expiredReturns.put(uuid, items);
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        purgeExpired();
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
        config.set("returns", null);
        for (Map.Entry<UUID, List<ItemStack>> e : expiredReturns.entrySet()) {
            config.set("returns." + e.getKey(), e.getValue());
        }
        try {
            config.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save auctions.yml: " + e.getMessage());
        }
    }

    public void purgeExpired() {
        long now = System.currentTimeMillis();
        boolean changed = false;
        Iterator<Map.Entry<UUID, AuctionListing>> it = listings.entrySet().iterator();
        while (it.hasNext()) {
            AuctionListing l = it.next().getValue();
            if (l.getExpiresAt() <= now) {
                expiredReturns.computeIfAbsent(l.getSeller(), k -> new ArrayList<>()).add(l.getItem());
                it.remove();
                changed = true;
            }
        }
        if (changed) save();
    }

    public List<AuctionListing> getActiveListings(String filter) {
        purgeExpired();
        String q = filter == null ? "" : filter.trim().toLowerCase(Locale.ROOT);
        List<AuctionListing> result = new ArrayList<>();
        for (AuctionListing l : listings.values()) {
            if (q.isEmpty()) {
                result.add(l);
                continue;
            }
            String matName = l.getItem().getType().name().toLowerCase(Locale.ROOT).replace("_", " ");
            String displayName = l.getItem().hasItemMeta() && l.getItem().getItemMeta().hasDisplayName()
                    ? ColorUtil.strip(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacyAmpersand()
                    .serialize(Objects.requireNonNull(l.getItem().getItemMeta().displayName()))).toLowerCase(Locale.ROOT)
                    : "";
            if (matName.contains(q) || displayName.contains(q) || l.getSellerName().toLowerCase(Locale.ROOT).contains(q)) {
                result.add(l);
            }
        }
        return result;
    }

    public List<AuctionListing> getPlayerListings(UUID uuid) {
        purgeExpired();
        List<AuctionListing> res = new ArrayList<>();
        for (AuctionListing l : listings.values()) {
            if (l.getSeller().equals(uuid)) {
                res.add(l);
            }
        }
        return res;
    }

    public List<ItemStack> getExpiredReturns(UUID uuid) {
        return expiredReturns.getOrDefault(uuid, Collections.emptyList());
    }

    public void claimReturns(Player player) {
        List<ItemStack> items = expiredReturns.remove(player.getUniqueId());
        if (items == null || items.isEmpty()) {
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&7لا توجد أغراض مستردة حالياً."));
            return;
        }
        for (ItemStack item : items) {
            Map<Integer, ItemStack> left = player.getInventory().addItem(item);
            for (ItemStack drop : left.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), drop);
            }
        }
        save();
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.2f);
        player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم استلام &e" + items.size() + " &aغرضاً من المزاد."));
    }

    public boolean listItem(Player player, ItemStack handItem, double price) {
        double minPrice = plugin.getConfig().getDouble("auction.min-price", 10.0);
        int maxListings = plugin.getConfig().getInt("auction.max-listings-per-player", 10);
        if (handItem == null || handItem.getType().isAir()) {
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cيجب أن تمسك غرضاً في يدك لعرضه في المزاد!"));
            return false;
        }
        if (Double.isNaN(price) || price < minPrice) {
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cأقل سعر للعرض هو &e" + NumberUtil.formatMoney(minPrice)));
            return false;
        }
        if (getPlayerListings(player.getUniqueId()).size() >= maxListings) {
            player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cوصلت للحد الأقصى للعروض في المزاد (&e" + maxListings + "&c)."));
            return false;
        }

        long hours = plugin.getConfig().getLong("auction.listing-duration-hours", 48L);
        long expiresAt = System.currentTimeMillis() + (hours * 3600_000L);
        AuctionListing listing = new AuctionListing(
                UUID.randomUUID(),
                player.getUniqueId(),
                player.getName(),
                handItem.clone(),
                price,
                expiresAt
        );
        player.getInventory().setItemInMainHand(null);
        listings.put(listing.getId(), listing);
        save();

        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.25f);
        player.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم عرض الغرض في المزاد بسعر &e" + NumberUtil.formatMoney(price) + "&a!"));
        return true;
    }

    public boolean buyListing(Player buyer, UUID listingId) {
        purgeExpired();
        AuctionListing listing = listings.get(listingId);
        if (listing == null) {
            buyer.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cهذا العرض لم يعد متوفراً."));
            return false;
        }
        if (listing.getSeller().equals(buyer.getUniqueId())) {
            // Cancel own listing
            listings.remove(listingId);
            save();
            Map<Integer, ItemStack> left = buyer.getInventory().addItem(listing.getItem());
            for (ItemStack drop : left.values()) {
                buyer.getWorld().dropItemNaturally(buyer.getLocation(), drop);
            }
            buyer.playSound(buyer.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.0f);
            buyer.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&eتم سحب الغرض وإعادته إلى حقيبتك."));
            return true;
        }
        if (!plugin.getEconomyManager().withdraw(buyer.getUniqueId(), listing.getPrice())) {
            buyer.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&cرصيدك غير كافٍ لشراء هذا الغرض."));
            return false;
        }

        listings.remove(listingId);
        save();
        plugin.getEconomyManager().deposit(listing.getSeller(), listing.getPrice());

        Map<Integer, ItemStack> left = buyer.getInventory().addItem(listing.getItem());
        for (ItemStack drop : left.values()) {
            buyer.getWorld().dropItemNaturally(buyer.getLocation(), drop);
        }

        buyer.playSound(buyer.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.2f);
        buyer.sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aتم شراء الغرض بنجاح مقابل &e" + NumberUtil.formatMoney(listing.getPrice()) + "&a!"));

        OfflinePlayer seller = Bukkit.getOfflinePlayer(listing.getSeller());
        if (seller.isOnline() && seller.getPlayer() != null) {
            seller.getPlayer().sendMessage(ColorUtil.component(ColorUtil.PREFIX + "&aاشترى &b" + buyer.getName()
                    + " &aغرضك من المزاد مقابل &e" + NumberUtil.formatMoney(listing.getPrice()) + "&a!"));
            seller.getPlayer().playSound(seller.getPlayer().getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.3f);
        }
        return true;
    }
}
