package dev.abdulrahman.smpcore.util;

import java.text.DecimalFormat;
import java.util.Locale;

public final class NumberUtil {

    private static final DecimalFormat DECIMAL_FORMAT = new DecimalFormat("#,##0.##");

    private NumberUtil() {
    }

    public static String formatCompact(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return "0";
        }
        boolean negative = value < 0;
        double abs = Math.abs(value);
        String formatted;
        if (abs >= 1_000_000_000_000.0) {
            formatted = trimZero(abs / 1_000_000_000_000.0) + "T";
        } else if (abs >= 1_000_000_000.0) {
            formatted = trimZero(abs / 1_000_000_000.0) + "B";
        } else if (abs >= 1_000_000.0) {
            formatted = trimZero(abs / 1_000_000.0) + "M";
        } else if (abs >= 1_000.0) {
            formatted = trimZero(abs / 1_000.0) + "K";
        } else {
            formatted = trimZero(abs);
        }
        return negative ? "-" + formatted : formatted;
    }

    public static String formatMoney(double value) {
        return "$" + formatCompact(value);
    }

    public static String formatExact(double value) {
        return "$" + DECIMAL_FORMAT.format(value);
    }

    private static String trimZero(double val) {
        String s = String.format(Locale.US, "%.2f", val);
        if (s.contains(".")) {
            s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        }
        return s;
    }

    /**
     * Parses compact numbers like 10k, 1.5m, 5b, 2t, $10k, or plain numbers.
     * Returns Double.NaN if invalid or negative.
     */
    public static double parseAmount(String input) {
        if (input == null) {
            return Double.NaN;
        }
        String clean = input.trim()
                .replace("$", "")
                .replace(",", "")
                .replace(" ", "")
                .toLowerCase(Locale.ROOT);
        if (clean.isEmpty()) {
            return Double.NaN;
        }

        double multiplier = 1.0;
        char last = clean.charAt(clean.length() - 1);
        if (last == 'k') {
            multiplier = 1_000.0;
            clean = clean.substring(0, clean.length() - 1);
        } else if (last == 'm') {
            multiplier = 1_000_000.0;
            clean = clean.substring(0, clean.length() - 1);
        } else if (last == 'b') {
            multiplier = 1_000_000_000.0;
            clean = clean.substring(0, clean.length() - 1);
        } else if (last == 't') {
            multiplier = 1_000_000_000_000.0;
            clean = clean.substring(0, clean.length() - 1);
        }

        if (clean.isEmpty()) {
            return Double.NaN;
        }
        try {
            double base = Double.parseDouble(clean);
            if (base < 0 || Double.isNaN(base) || Double.isInfinite(base)) {
                return Double.NaN;
            }
            return base * multiplier;
        } catch (NumberFormatException ex) {
            return Double.NaN;
        }
    }
}
