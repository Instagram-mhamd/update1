package dev.abdulrahman.smpcore.util;

import java.text.DecimalFormat;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class NumberUtil {

    private static final Pattern AMOUNT_PATTERN = Pattern.compile("^(\\d+(?:\\.\\d+)?)([kmb]?)$");
    private static final DecimalFormat EXACT_FORMAT = new DecimalFormat("#,##0.##");

    private NumberUtil() {}

    public static String formatMoney(double amount) {
        if (amount >= 1_000_000_000.0) return "$" + EXACT_FORMAT.format(amount / 1_000_000_000.0) + "B";
        if (amount >= 1_000_000.0) return "$" + EXACT_FORMAT.format(amount / 1_000_000.0) + "M";
        if (amount >= 1_000.0) return "$" + EXACT_FORMAT.format(amount / 1_000.0) + "K";
        return "$" + EXACT_FORMAT.format(amount);
    }

    public static String formatExact(double amount) {
        return "$" + EXACT_FORMAT.format(amount);
    }

    public static double parseAmount(String raw) {
        if (raw == null) return Double.NaN;
        String clean = raw.trim().toLowerCase(Locale.ROOT).replace("$", "").replace(",", "").replace(" ", "");
        Matcher m = AMOUNT_PATTERN.matcher(clean);
        if (!m.matches()) return Double.NaN;
        double base = Double.parseDouble(m.group(1));
        return switch (m.group(2)) {
            case "k" -> base * 1_000.0;
            case "m" -> base * 1_000_000.0;
            case "b" -> base * 1_000_000_000.0;
            default -> base;
        };
    }
}
