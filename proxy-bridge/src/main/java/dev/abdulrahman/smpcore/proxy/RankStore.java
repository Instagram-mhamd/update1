package dev.abdulrahman.smpcore.proxy;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.UUID;

public final class RankStore {

    public static final String CHANNEL = "smpcore:ranks";

    public record ParsedPacket(String action, UUID uuid, String rankId) {
    }

    private final Path filePath;
    private final Properties props = new Properties();

    public RankStore(Path dataDir) {
        this.filePath = dataDir.resolve("ranks-data.properties");
        load();
    }

    public synchronized void load() {
        try {
            Files.createDirectories(filePath.getParent());
            if (Files.exists(filePath)) {
                try (InputStream in = Files.newInputStream(filePath)) {
                    props.load(in);
                }
            }
        } catch (IOException ignored) {
        }
    }

    public synchronized void save() {
        try {
            Files.createDirectories(filePath.getParent());
            try (OutputStream out = Files.newOutputStream(filePath)) {
                props.store(out, "UltimateSMPCore Centralized Proxy Rank Storage");
            }
        } catch (IOException ignored) {
        }
    }

    public synchronized String getRank(UUID uuid) {
        if (uuid == null) return null;
        return props.getProperty(uuid.toString());
    }

    public synchronized void setRank(UUID uuid, String rankId) {
        if (uuid == null || rankId == null || rankId.isBlank()) return;
        props.setProperty(uuid.toString(), rankId.trim());
        save();
    }

    public static byte[] encodeSync(UUID uuid, String rankId) {
        return ("SYNC|" + uuid + "|" + rankId).getBytes(StandardCharsets.UTF_8);
    }

    public static ParsedPacket decode(byte[] data) {
        if (data == null || data.length == 0) return null;
        String text = new String(data, StandardCharsets.UTF_8);
        String[] parts = text.split("\\|", 3);
        if (parts.length < 2) return null;
        try {
            UUID uuid = UUID.fromString(parts[1].trim());
            String rankId = parts.length >= 3 ? parts[2].trim() : "";
            return new ParsedPacket(parts[0].trim(), uuid, rankId);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
