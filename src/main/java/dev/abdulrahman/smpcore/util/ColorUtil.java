package dev.abdulrahman.smpcore.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.ArrayList;
import java.util.List;

public final class ColorUtil {

    public static final String DEV_SIGNATURE = "&0&lDEV ABDULRAHMAN";
    public static final String PREFIX = "&0&lDEV ABDULRAHMAN &8» ";

    private static final LegacyComponentSerializer AMPERSAND = LegacyComponentSerializer.legacyAmpersand();
    private static final LegacyComponentSerializer SECTION = LegacyComponentSerializer.legacySection();

    private ColorUtil() {
    }

    public static Component component(String text) {
        if (text == null) {
            return Component.empty();
        }
        return AMPERSAND.deserialize(text)
                .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static List<Component> componentList(List<String> lines) {
        List<Component> result = new ArrayList<>();
        if (lines == null) {
            return result;
        }
        for (String line : lines) {
            result.add(component(line));
        }
        return result;
    }

    public static String legacySection(String text) {
        if (text == null) {
            return "";
        }
        return SECTION.serialize(AMPERSAND.deserialize(text));
    }

    public static String strip(String text) {
        if (text == null) {
            return "";
        }
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                .serialize(AMPERSAND.deserialize(text));
    }
}
