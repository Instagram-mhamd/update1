package dev.abdulrahman.smpcore.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

public final class ColorUtil {

    public static final String DEV_SIGNATURE = "&0&lDEV ABDULRAHMAN";
    public static final String PREFIX = "&0&lDEV ABDULRAHMAN &8» ";

    private static final LegacyComponentSerializer AMPERSAND = LegacyComponentSerializer.builder()
            .character('&')
            .hexColors()
            .useUnusualXRepeatedCharacterHexFormat()
            .build();

    private ColorUtil() {}

    public static Component component(String input) {
        if (input == null || input.isEmpty()) return Component.empty();
        return AMPERSAND.deserialize(input).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static String strip(String input) {
        if (input == null) return "";
        return PlainTextComponentSerializer.plainText().serialize(AMPERSAND.deserialize(input));
    }
}
