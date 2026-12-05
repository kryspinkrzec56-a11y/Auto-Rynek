package pl.xyz.client;

import java.util.Locale;

/** Jedna oferta, ktorej szukamy. */
public final class Rule {
    /** ID przedmiotu ("minecraft:diamond") albo fragment nazwy. */
    public String item = "";
    public long maxUnitPrice;
    /** Cena sprzedazy za sztuke; 0 = nie sprzedawaj. */
    public long sellUnitPrice;

    public Rule() {}

    public Rule(String item, long maxUnitPrice, long sellUnitPrice) {
        this.item = item;
        this.maxUnitPrice = maxUnitPrice;
        this.sellUnitPrice = sellUnitPrice;
    }

    public boolean matches(String itemId, String displayName) {
        String query = item == null ? "" : item.trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) return false; // pusta regula nigdy nie kupuje
        String id = itemId.toLowerCase(Locale.ROOT);
        if (query.contains(":")) return id.equals(query);
        return id.equals("minecraft:" + query) || displayName.toLowerCase(Locale.ROOT).contains(query);
    }

    /** Czy oferta za `total` za `count` sztuk miesci sie w limicie. */
    public boolean affordable(long total, int count) {
        if (total <= 0 || count <= 0 || maxUnitPrice <= 0) return false;
        return (double) total / count <= maxUnitPrice;
    }
}
