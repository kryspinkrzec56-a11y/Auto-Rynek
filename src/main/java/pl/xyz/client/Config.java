package pl.xyz.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    // Domyslnie tryb testowy: bot tylko pisze, co by kupil.
    public boolean dryRun = true;
    public long budget = 100_000;

    public String openCommand = "ah";
    public String marketTitle = "(?i)(aukcj|rynek|market|auction)";
    public boolean ignoreTitle = false;
    public String priceRegex = "(?i)(?:cena|price|koszt|цена)\\D{0,6}?([0-9][0-9 .,']*(?:\\s?(?:kk|mld|mln|k|m|b)(?![a-z]))?)";
    public String sellerRegex = "(?i)(?:sprzedawca|sprzedający|seller)\\W*([A-Za-z0-9_]{3,16})";
    public String confirmTitle = "(?i)(potwierd|confirm)";
    public int confirmSlot = 11;
    public int refreshSlot = -1;
    public int delayTicks = 20;
    public boolean shiftClick = false;

    public boolean autoSell = false;
    public String sellCommand = "ah sell {price}";
    public int sellIntervalTicks = 100;

    public List<Rule> rules = new ArrayList<>();

    public static Config load(Path file) {
        try {
            if (Files.exists(file)) {
                Config c = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Config.class);
                if (c != null) {
                    if (c.rules == null) c.rules = new ArrayList<>();
                    c.rules.removeIf(r -> r == null);
                    return c;
                }
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[XYZ Client] Nie mozna odczytac configu: " + e);
            try {
                Files.copy(file, file.resolveSibling(file.getFileName() + ".bak"),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
                // brak kopii nie moze zablokowac startu gry
            }
        }
        return new Config();
    }

    public void save(Path file) {
        try {
            Files.writeString(file, GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("[XYZ Client] Nie mozna zapisac configu: " + e);
        }
    }
}
