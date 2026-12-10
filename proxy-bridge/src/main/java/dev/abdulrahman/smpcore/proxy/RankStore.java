package dev.abdulrahman.smpcore.proxy;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import java.util.UUID;

public final class RankStore {

    public static final String CHANNEL = "smpcore:ranks";
    public static final String NETRANKS_CHANNEL = "netranks:sync";

    public record ParsedPacket(String action, UUID uuid, String playerName, String rankId) {
    }

    public record ParsedNamePacket(String action, String playerName, String rankId) {
    }

    private final Path filePath;
    private final Path nameRanksPath;
    private final Path namesPath;
    private final Path pendingNamesPath;
    private final Path metaPath;
    private final Properties props = new Properties();
    private final Properties nameRanksProps = new Properties();
    private final Properties namesProps = new Properties();
    private final Properties pendingNamesProps = new Properties();
    private final Properties metaProps = new Properties();

    public RankStore(Path dataDir) {
        this.filePath = dataDir.resolve("ranks-data.properties");
        this.nameRanksPath = dataDir.resolve("name-ranks.properties");
        this.namesPath = dataDir.resolve("player-names.properties");
        this.pendingNamesPath = dataDir.resolve("pending-name-ranks.properties");
        this.metaPath = dataDir.resolve("sync-meta.properties");
        load();
    }

    public synchronized void load() {
        try {
            Files.createDirectories(filePath.getParent());
            loadProps(filePath, props);
            loadProps(nameRanksPath, nameRanksProps);
            loadProps(namesPath, namesProps);
            loadProps(pendingNamesPath, pendingNamesProps);
            loadProps(metaPath, metaProps);
        } catch (IOException ignored) {
        }
    }

    private void loadProps(Path p, Properties target) throws IOException {
        if (Files.exists(p)) {
            try (InputStream in = Files.newInputStream(p)) {
                target.load(in);
            }
        }
    }

    public synchronized void save() {
        try {
            Files.createDirectories(filePath.getParent());
            saveProps(filePath, props, "UltimateSMPCore Centralized Proxy Rank Storage");
            saveProps(nameRanksPath, nameRanksProps, "UltimateSMPCore Name Rank Storage");
            saveProps(namesPath, namesProps, "UltimateSMPCore Known Names");
            saveProps(pendingNamesPath, pendingNamesProps, "UltimateSMPCore Pending Name Ranks");
            saveProps(metaPath, metaProps, "UltimateSMPCore Sync Metadata");
        } catch (IOException ignored) {
        }
    }

    private void saveProps(Path p, Properties src, String comment) throws IOException {
        try (OutputStream out = Files.newOutputStream(p)) {
            src.store(out, comment);
        }
    }

    public synchronized long getResetEpoch() {
        try {
            return Long.parseLong(metaProps.getProperty("reset-epoch", "0").trim());
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }

    public synchronized long incrementResetEpoch() {
        long next = Math.max(getResetEpoch() + 1L, System.currentTimeMillis());
        metaProps.setProperty("reset-epoch", String.valueOf(next));
        save();
        return next;
    }

    public synchronized void recordName(UUID uuid, String playerName) {
        if (uuid == null || playerName == null || playerName.isBlank()) return;
        String key = playerName.trim().toLowerCase(Locale.ROOT);
        boolean changed = false;
        if (!uuid.toString().equals(namesProps.getProperty(key))) {
            namesProps.setProperty(key, uuid.toString());
            changed = true;
        }
        String byName = nameRanksProps.getProperty(key);
        if (byName != null && !byName.isBlank() && props.getProperty(uuid.toString()) == null) {
            props.setProperty(uuid.toString(), byName);
            changed = true;
        }
        if (changed) save();
    }

    public synchronized UUID findUuidByName(String playerName) {
        if (playerName == null || playerName.isBlank()) return null;
        String raw = namesProps.getProperty(playerName.trim().toLowerCase(Locale.ROOT));
        if (raw == null) return null;
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public synchronized String getRank(UUID uuid, String playerName) {
        if (uuid != null) {
            String byUuid = props.getProperty(uuid.toString());
            if (byUuid != null && !byUuid.isBlank()) return byUuid;
        }
        if (playerName != null && !playerName.isBlank()) {
            String byName = nameRanksProps.getProperty(playerName.trim().toLowerCase(Locale.ROOT));
            if (byName != null && !byName.isBlank()) {
                if (uuid != null) {
                    props.setProperty(uuid.toString(), byName);
                    save();
                }
                return byName;
            }
        }
        return null;
    }

    public synchronized void setRank(UUID uuid, String playerName, String rankId) {
        if (rankId == null || rankId.isBlank()) return;
        String clean = rankId.trim();
        if (clean.equalsIgnoreCase("Member")) {
            removeRank(uuid, playerName);
            return;
        }
        if (uuid != null) props.setProperty(uuid.toString(), clean);
        if (playerName != null && !playerName.isBlank()) {
            String key = playerName.trim().toLowerCase(Locale.ROOT);
            nameRanksProps.setProperty(key, clean);
            if (uuid != null) namesProps.setProperty(key, uuid.toString());
            pendingNamesProps.remove(key);
        }
        save();
    }

    public synchronized void removeRank(UUID uuid, String playerName) {
        boolean changed = false;
        if (uuid != null && props.remove(uuid.toString()) != null) changed = true;
        if (playerName != null && !playerName.isBlank()) {
            String key = playerName.trim().toLowerCase(Locale.ROOT);
            if (nameRanksProps.remove(key) != null) changed = true;
            if (pendingNamesProps.remove(key) != null) changed = true;
        }
        if (changed) save();
    }

    public synchronized long clearAllRanks() {
        props.clear();
        nameRanksProps.clear();
        pendingNamesProps.clear();
        return incrementResetEpoch();
    }

    public synchronized void setPendingNameRank(String playerName, String rankId) {
        if (playerName == null || playerName.isBlank() || rankId == null || rankId.isBlank()) return;
        String key = playerName.trim().toLowerCase(Locale.ROOT);
        String clean = rankId.trim();
        if (clean.equalsIgnoreCase("Member")) {
            removeRank(findUuidByName(playerName), playerName);
            return;
        }
        nameRanksProps.setProperty(key, clean);
        pendingNamesProps.setProperty(key, clean);
        save();
    }

    public synchronized String consumePendingNameRank(String playerName) {
        if (playerName == null || playerName.isBlank()) return null;
        String key = playerName.trim().toLowerCase(Locale.ROOT);
        Object removed = pendingNamesProps.remove(key);
        if (removed == null) return null;
        save();
        return removed.toString();
    }

    public static byte[] encodeSync(UUID uuid, String playerName, String rankId, long epoch) {
        String safeName = (playerName == null || playerName.isBlank()) ? "-" : playerName.trim();
        return ("SYNC|" + uuid + "|" + safeName + "|" + rankId + "|" + epoch).getBytes(StandardCharsets.UTF_8);
    }

    public static byte[] encodeNone(UUID uuid, String playerName, long epoch) {
        String safeName = (playerName == null || playerName.isBlank()) ? "-" : playerName.trim();
        return ("NONE|" + uuid + "|" + safeName + "|" + epoch).getBytes(StandardCharsets.UTF_8);
    }

    public static byte[] encodeReset(UUID uuid, String playerName, long epoch) {
        String safeName = (playerName == null || playerName.isBlank()) ? "-" : playerName.trim();
        return ("RESET|" + uuid + "|" + safeName + "|" + epoch).getBytes(StandardCharsets.UTF_8);
    }

    public static byte[] encodeResetAll(long epoch) {
        return ("RESETALL|" + epoch).getBytes(StandardCharsets.UTF_8);
    }

    public static boolean isResetAll(byte[] data) {
        if (data == null || data.length == 0) return false;
        String raw = new String(data, StandardCharsets.UTF_8).trim();
        return raw.equals("RESETALL") || raw.startsWith("RESETALL|");
    }

    public static ParsedPacket decode(byte[] data) {
        if (data == null || data.length == 0) return null;
        String text = new String(data, StandardCharsets.UTF_8).trim();
        String[] parts = text.split("\\|");
        if (parts.length < 2) return null;
        String action = parts[0].trim();
        try {
            UUID uuid = UUID.fromString(parts[1].trim());
            if ("GET".equals(action) || "RESET".equals(action)) {
                String name = (parts.length >= 3 && !parts[2].trim().equals("-")) ? parts[2].trim() : "";
                return new ParsedPacket(action, uuid, name, "");
            }
            if ("SET".equals(action)) {
                if (parts.length >= 4) {
                    String name = parts[2].trim().equals("-") ? "" : parts[2].trim();
                    return new ParsedPacket(action, uuid, name, parts[3].trim());
                }
                if (parts.length == 3) {
                    return new ParsedPacket(action, uuid, "", parts[2].trim());
                }
            }
            return null;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public static ParsedNamePacket decodeNamePacket(byte[] data) {
        if (data == null || data.length == 0) return null;
        String raw = new String(data, StandardCharsets.UTF_8).trim();
        String[] parts = raw.split("\\|", 3);
        if (parts.length < 3 || !"SETNAME".equals(parts[0].trim())) return null;
        String name = parts[1].trim();
        String rankId = parts[2].trim();
        if (name.isEmpty() || rankId.isEmpty()) return null;
        return new ParsedNamePacket(parts[0].trim(), name, rankId);
    }
}
