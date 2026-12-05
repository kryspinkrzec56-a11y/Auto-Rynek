package pl.xyz.client;

import java.util.Locale;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Zamienia napisy typu "1 000", "12.500", "2,5m", "10k" na liczbe. */
public final class PriceParser {
    private static final Pattern NUMBER =
            Pattern.compile("^\\$?\\s*([0-9][0-9 \\u00a0.,']*?)\\s*(kk|mld|mln|k|m|b)?\\s*\\$?$");

    private PriceParser() {}

    public static OptionalLong parse(String text) {
        if (text == null) return OptionalLong.empty();
        Matcher m = NUMBER.matcher(text.trim().toLowerCase(Locale.ROOT));
        if (!m.matches()) return OptionalLong.empty();
        String digits = m.group(1).replaceAll("[ \\u00a0']", "");
        String suffix = m.group(2);
        long multiplier = suffix == null ? 1 : switch (suffix) {
            case "k" -> 1_000L;
            case "m", "mln", "kk" -> 1_000_000L;
            default -> 1_000_000_000L;
        };
        // Ostatni separator jest dziesietny, gdy: jest skrot (2,5m) albo zostaja po nim 1-2 cyfry (12.50).
        int last = Math.max(digits.lastIndexOf('.'), digits.lastIndexOf(','));
        String whole = digits;
        String fraction = "";
        if (last >= 0) {
            int after = digits.length() - last - 1;
            boolean single = digits.indexOf('.') < 0 || digits.indexOf(',') < 0;
            boolean once = digits.chars().filter(c -> c == digits.charAt(last)).count() == 1;
            if (once && (after == 1 || after == 2 || (suffix != null && single))) {
                whole = digits.substring(0, last);
                fraction = digits.substring(last + 1);
            }
        }
        whole = whole.replaceAll("[.,]", "");
        if (whole.isEmpty()) return OptionalLong.empty();
        try {
            double value = Double.parseDouble(whole + (fraction.isEmpty() ? "" : "." + fraction)) * multiplier;
            if (value < 0 || value > 1e15) return OptionalLong.empty();
            return OptionalLong.of(Math.round(value));
        } catch (NumberFormatException e) {
            return OptionalLong.empty();
        }
    }
}
