package dev.abdulrahman.smpcore.manager;

import dev.abdulrahman.smpcore.SMPCorePlugin;
import dev.abdulrahman.smpcore.util.ColorUtil;
import dev.abdulrahman.smpcore.util.ItemBuilder;
import dev.abdulrahman.smpcore.util.NumberUtil;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.*;

public final class SpawnerManager implements Listener {

    public static final class SmartSpawnerData {
        private final String key;
        private final Location location;
        private EntityType entityType;
        private int stackSize;
        private int storedXp;
        private final Map<Material, Integer> storedLoot = new LinkedHashMap<>();
        private UUID hologramUuid;

        public SmartSpawnerData(String key, Location location, EntityType entityType, int stackSize, int storedXp) {
            this.key = key;
            this.location = location;
            this.entityType = entityType;
            this.stackSize = stackSize;
            this.storedXp = storedXp;
        }

        public String getKey() { return key; }
        public Location getLocation() { return location; }
        public EntityType getEntityType() { return entityType; }
        public void setEntityType(EntityType entityType) { this.entityType = entityType; }
        public int getStackSize() { return stackSize; }
        public void setStackSize(int stackSize) { this.stackSize = stackSize; }
        public int getStoredXp() { return storedXp; }
        public void setStoredXp(int storedXp) { this.storedXp = storedXp; }
        public Map<Material, Integer> getStoredLoot() { return storedLoot; }
        public int getTotalStoredItems() {
            int total = 0;
            for (int v : storedLoot.values()) total += v;
            return total;
        }
    }

    private final SMPCorePlugin plugin;
    private final NamespacedKey stackKey;
    private final NamespacedKey typeKey;
    private final Map<String, SmartSpawnerData> spawners = new LinkedHashMap<>();
    private File file;
    private FileConfiguration config;
    private BukkitTask generatorTask;

    public SpawnerManager(SMPCorePlugin plugin) {
        this.plugin = plugin;
        this.stackKey = new NamespacedKey(plugin, "spawner_stack");
        this.typeKey = new NamespacedKey(plugin, "spawner_type");
        load();
        startGeneratorTask();
    }

    public static String locKey(Location loc) {
        return loc.getWorld().getName() + ";" + loc.getBlockX() + ";" + loc.getBlockY() + ";" + loc.getBlockZ();
    }

    public void load() {
        file = new File(plugin.getDataFolder(), "data/spawners.yml");
        if (!file.exists()) {
            file.getParentFile().mkdirs();
            try { file.createNewFile(); } catch (IOException ignored) {}
        }
        config = YamlConfiguration.loadConfiguration(file);
        spawners.clear();

        ConfigurationSection sec = config.getConfigurationSection("spawners");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                ConfigurationSection s = sec.getConfigurationSection(key);
                if (s == null) continue;
                World world = Bukkit.getWorld(s.getString("world", "world"));
                if (world == null) continue;
                Location loc = new Location(world, s.getInt("x"), s.getInt("y"), s.getInt("z"));
                EntityType type;
                try {
                    type = EntityType.valueOf(s.getString("type", "ZOMBIE"));
                } catch (IllegalArgumentException ex) {
                    type = EntityType.ZOMBIE;
                }
                int stack = Math.max(1, s.getInt("stack", 1));
                int xp = Math.max(0, s.getInt("xp", 0));

                SmartSpawnerData data = new SmartSpawnerData(key, loc, type, stack, xp);
                ConfigurationSection lootSec = s.getConfigurationSection("loot");
                if (lootSec != null) {
                    for (String matName : lootSec.getKeys(false)) {
                        Material mat = Material.matchMaterial(matName);
                        if (mat != null) {
                            int count = lootSec.getInt(matName, 0);
                            if (count > 0) data.getStoredLoot().put(mat, count);
                        }
                    }
                }
                spawners.put(key, data);
            }
        }
        Bukkit.getScheduler().runTask(plugin, this::refreshAllHolograms);
    }

    public void save() {
        if (config == null || file == null) return;
        config.set("spawners", null);
        for (SmartSpawnerData d : spawners.values()) {
            if (d.getLocation().getWorld() == null) continue;
            String base = "spawners." + d.getKey() + ".";
            config.set(base + "world", d.getLocation().getWorld().getName());
            config.set(base + "x", d.getLocation().getBlockX());
            config.set(base + "y", d.getLocation().getBlockY());
            config.set(base + "z", d.getLocation().getBlockZ());
            config.set(base + "type", d.getEntityType().name());
            config.set(base + "stack", d.getStackSize());
            config.set(base + "xp", d.getStoredXp());
            for (Map.Entry<Material, Integer> l : d.getStoredLoot().entrySet()) {
                if (l.getValue() > 0) config.set(base + "loot." + l.getKey().name(), l.getValue());
            }
        }
        try { config.save(file); } catch (IOException ignored) {}
    }

    public void shutdown() {
        if (generatorTask != null) generatorTask.cancel();
        removeAllHolograms();
        save();
    }

    private void startGeneratorTask() {
        long intervalTicks = Math.max(1L, plugin.getConfig().getLong("spawners.virtual-tick-interval-seconds", 5L)) * 20L;
        generatorTask = new BukkitRunnable() {
            @Override
            public void run() {
                int xpPerMob = plugin.getConfig().getInt("spawners.xp-per-mob", 12);
                int maxStored = plugin.getConfig().getInt("spawners.max-stored-items", 540);
                for (SmartSpawnerData data : new ArrayList<>(spawners.values())) {
                    Location loc = data.getLocation();
                    if (loc.getWorld() == null || !loc.getWorld().isChunkLoaded(loc.getBlockX() >> 4, loc.getBlockZ() >> 4)) {
                        continue;
                    }
                    if (loc.getBlock().getType() != Material.SPAWNER) {
                        removeHologram(data);
                        spawners.remove(data.getKey());
                        continue;
                    }
                    int rolls = data.getStackSize();
                    data.setStoredXp(data.getStoredXp() + (rolls * xpPerMob));
                    Material drop = getPrimaryDrop(data.getEntityType());
                    int currentTotal = data.getTotalStoredItems();
                    if (currentTotal < maxStored) {
                        int add = Math.min(rolls, maxStored - currentTotal);
                        data.getStoredLoot().merge(drop, add, Integer::sum);
                    }
                    updateHologram(data);
                }
            }
        }.runTaskTimer(plugin, intervalTicks, intervalTicks);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLeftClickInstantStackPlace(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.LEFT_CLICK_BLOCK) return;
        Block clicked = event.getClickedBlock();
        if (clicked == null || event.getBlockFace() == null) return;

        Player player = event.getPlayer();
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getType() != Material.SPAWNER) return;

        event.setCancelled(true);
        Block targetBlock = clicked.getRelative(event.getBlockFace());
        if (!targetBlock.getType().isAir() && !targetBlock.isReplaceable()) {
            player.sendActionBar(ColorUtil.component("&cلا يمكن وضع السبونر هنا."));
            return;
        }
        placeFullHandStack(player, targetBlock, hand);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onNormalPlace(BlockPlaceEvent event) {
        ItemStack hand = event.getItemInHand();
        if (hand.getType() != Material.SPAWNER) return;
        Player player = event.getPlayer();
        Block placed = event.getBlockPlaced();

        EntityType type = readSpawnerType(hand);
        int perItemStack = readSpawnerStack(hand);
        int totalAmount = Math.min(
                plugin.getConfig().getInt("spawners.max-stack-size", 64),
                perItemStack * Math.max(1, hand.getAmount())
        );

        Bukkit.getScheduler().runTask(plugin, () -> {
            if (placed.getState() instanceof CreatureSpawner cs) {
                cs.setSpawnedType(type);
                cs.update(true, false);
            }
        });

        registerOrStack(placed, type, totalAmount);
        player.getInventory().setItemInMainHand(null);
        player.sendActionBar(ColorUtil.component("&aتم وضع &e" + totalAmount + "x " + formatMobName(type) + " Spawner"));
    }

    private void placeFullHandStack(Player player, Block targetBlock, ItemStack hand) {
        EntityType type = readSpawnerType(hand);
        int maxStack = plugin.getConfig().getInt("spawners.max-stack-size", 64);
        int totalAmount = Math.min(maxStack, readSpawnerStack(hand) * Math.max(1, hand.getAmount()));

        targetBlock.setType(Material.SPAWNER, true);
        if (targetBlock.getState() instanceof CreatureSpawner cs) {
            cs.setSpawnedType(type);
            cs.update(true, false);
        }

        player.getInventory().setItemInMainHand(null);
        registerOrStack(targetBlock, type, totalAmount);
        player.playSound(targetBlock.getLocation(), Sound.BLOCK_STONE_PLACE, 1.0f, 1.1f);
        player.sendActionBar(ColorUtil.component("&aتم وضع &e" + totalAmount + "x " + formatMobName(type) + " Spawner"));
    }

    public Material getPrimaryDrop(EntityType type) {
        return switch (type) {
            case ZOMBIE -> Material.ROTTEN_FLESH;
            case SKELETON -> Material.BONE;
            case SPIDER, CAVE_SPIDER -> Material.STRING;
            case CREEPER -> Material.GUNPOWDER;
            case ENDERMAN -> Material.ENDER_PEARL;
            case BLAZE -> Material.BLAZE_ROD;
            case SLIME -> Material.SLIME_BALL;
            case MAGMA_CUBE -> Material.MAGMA_CREAM;
            case IRON_GOLEM -> Material.IRON_INGOT;
            case COW -> Material.LEATHER;
            case CHICKEN -> Material.FEATHER;
            case WITHER_SKELETON -> Material.COAL;
            case PIG -> Material.COOKED_PORKCHOP;
            case SHEEP -> Material.WHITE_WOOL;
            default -> Material.BONE;
        };
    }

    public SmartSpawnerData getSpawner(Location loc) {
        if (loc == null || loc.getWorld() == null) return null;
        return spawners.get(locKey(loc));
    }

    public SmartSpawnerData registerOrStack(Block block, EntityType type, int amountToAdd) {
        Location loc = block.getLocation();
        String key = locKey(loc);
        int maxStack = plugin.getConfig().getInt("spawners.max-stack-size", 64);

        SmartSpawnerData created = new SmartSpawnerData(key, loc, type, Math.min(maxStack, Math.max(1, amountToAdd)), 0);
        spawners.put(key, created);
        updateHologram(created);
        save();
        return created;
    }

    public ItemStack breakSpawner(Block block) {
        SmartSpawnerData data = spawners.remove(locKey(block.getLocation()));
        if (data == null) return null;
        removeHologram(data);
        for (Map.Entry<Material, Integer> entry : data.getStoredLoot().entrySet()) {
            int rem = entry.getValue();
            while (rem > 0) {
                int amt = Math.min(64, rem);
                block.getWorld().dropItemNaturally(block.getLocation(), new ItemStack(entry.getKey(), amt));
                rem -= amt;
            }
        }
        save();
        return createSpawnerItem(data.getEntityType(), data.getStackSize());
    }

    public ItemStack createSpawnerItem(EntityType type, int stackSize) {
        String mobDisplay = formatMobName(type);
        ItemStack item = new ItemBuilder(Material.SPAWNER)
                .name("&b&l" + mobDisplay + " Spawner &8(&e" + stackSize + "x&8)")
                .lore(
                        "&7النوع: &b" + mobDisplay,
                        "&7العدد: &e" + stackSize + "x",
                        "&7اضغط كليك يسار على أي بلوك لوضع كامل الستاك فوراً"
                )
                .build();
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof BlockStateMeta bsm) {
            CreatureSpawner cs = (CreatureSpawner) bsm.getBlockState();
            cs.setSpawnedType(type);
            bsm.setBlockState(cs);
            bsm.getPersistentDataContainer().set(stackKey, PersistentDataType.INTEGER, Math.max(1, stackSize));
            bsm.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, type.name());
            item.setItemMeta(bsm);
        }
        return item;
    }

    public EntityType readSpawnerType(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return EntityType.ZOMBIE;
        ItemMeta meta = item.getItemMeta();
        String pdc = meta.getPersistentDataContainer().get(typeKey, PersistentDataType.STRING);
        if (pdc != null) {
            try { return EntityType.valueOf(pdc); } catch (IllegalArgumentException ignored) {}
        }
        if (meta instanceof BlockStateMeta bsm && bsm.getBlockState() instanceof CreatureSpawner cs && cs.getSpawnedType() != null) {
            return cs.getSpawnedType();
        }
        return EntityType.ZOMBIE;
    }

    public int readSpawnerStack(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return 1;
        Integer stack = item.getItemMeta().getPersistentDataContainer().get(stackKey, PersistentDataType.INTEGER);
        return stack != null ? Math.max(1, stack) : 1;
    }

    private String formatMobName(EntityType type) {
        String[] parts = type.name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
        }
        return sb.toString();
    }

    public void collectXp(Player player, SmartSpawnerData data) {
        int xp = data.getStoredXp();
        if (xp <= 0) {
            player.sendActionBar(ColorUtil.component("&7لا توجد خبرة متجمعة حالياً."));
            return;
        }
        data.setStoredXp(0);
        player.giveExp(xp);
        updateHologram(data);
        save();
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.35f);
        player.sendActionBar(ColorUtil.component("&aتم جمع &e" + xp + " XP"));
    }

    public void collectLoot(Player player, SmartSpawnerData data) {
        if (data.getTotalStoredItems() <= 0) {
            player.sendActionBar(ColorUtil.component("&7لا توجد غنائم متجمعة حالياً."));
            return;
        }
        int given = 0;
        for (Map.Entry<Material, Integer> entry : new ArrayList<>(data.getStoredLoot().entrySet())) {
            int rem = entry.getValue();
            while (rem > 0) {
                int amt = Math.min(64, rem);
                Map<Integer, ItemStack> left = player.getInventory().addItem(new ItemStack(entry.getKey(), amt));
                for (ItemStack drop : left.values()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), drop);
                }
                given += amt;
                rem -= amt;
            }
        }
        data.getStoredLoot().clear();
        updateHologram(data);
        save();
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.9f, 1.15f);
        player.sendActionBar(ColorUtil.component("&aتم جمع &e" + given + " &aغرضاً"));
    }

    public void sellAllLoot(Player player, SmartSpawnerData data) {
        if (data.getTotalStoredItems() <= 0) {
            player.sendActionBar(ColorUtil.component("&7لا توجد غنائم للبيع حالياً."));
            return;
        }
        double totalEarned = 0.0;
        int soldItems = 0;
        Iterator<Map.Entry<Material, Integer>> it = data.getStoredLoot().entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Material, Integer> entry = it.next();
            double price = plugin.getShopManager().getSellPrice(entry.getKey());
            if (price > 0) {
                totalEarned += price * entry.getValue();
                soldItems += entry.getValue();
                it.remove();
            }
        }
        if (soldItems == 0) {
            player.sendActionBar(ColorUtil.component("&cالغنائم المخزنة ليس لها سعر بيع محدد."));
            return;
        }
        plugin.getEconomyManager().deposit(player.getUniqueId(), totalEarned);
        updateHologram(data);
        save();
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.9f, 1.25f);
        player.sendActionBar(ColorUtil.component("&aتم بيع &e" + soldItems + " &aغرضاً مقابل &e" + NumberUtil.formatMoney(totalEarned)));
    }

    public void refreshAllHolograms() {
        for (SmartSpawnerData data : spawners.values()) updateHologram(data);
    }

    public void removeAllHolograms() {
        for (SmartSpawnerData data : spawners.values()) removeHologram(data);
    }

    public void removeHologram(SmartSpawnerData data) {
        if (data.hologramUuid != null) {
            var ent = Bukkit.getEntity(data.hologramUuid);
            if (ent != null) ent.remove();
            data.hologramUuid = null;
        }
    }

    public void updateHologram(SmartSpawnerData data) {
        Location loc = data.getLocation();
        if (loc.getWorld() == null || !loc.getWorld().isChunkLoaded(loc.getBlockX() >> 4, loc.getBlockZ() >> 4)) {
            return;
        }
        Location holoLoc = loc.clone().add(0.5, 1.45, 0.5);
        String text = "&b&l" + data.getStackSize() + "x " + formatMobName(data.getEntityType()) + " Spawner"
                + "\n&7Loot: &f" + data.getTotalStoredItems() + " &8| &7XP: &a" + data.getStoredXp();

        TextDisplay td = null;
        if (data.hologramUuid != null && Bukkit.getEntity(data.hologramUuid) instanceof TextDisplay existing) {
            td = existing;
        }
        if (td == null || !td.isValid()) {
            td = loc.getWorld().spawn(holoLoc, TextDisplay.class);
            td.setBillboard(Display.Billboard.CENTER);
            td.setPersistent(false);
            td.setSeeThrough(false);
            td.setShadowed(true);
            data.hologramUuid = td.getUniqueId();
        }
        td.text(ColorUtil.component(text));
    }
}
