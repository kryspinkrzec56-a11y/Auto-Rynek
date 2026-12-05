package pl.xyz.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class XyzScreen extends Screen {
    static final int INK = 0xFF161616;
    private static final int PAPER = 0xFFF4EEDC;
    private static final int YELLOW = 0xFFFFC233;
    private static final int CORAL = 0xFFFF6B5A;
    private static final int GREEN = 0xFF7BD88F;
    private static final int WHITE = 0xFFFFFFFF;

    private static final int W = 316, H = 222, RAIL = 70;
    private static final String[] TABS = {"START", "OFERTY", "RYNEK", "SPRZEDAŻ"};
    private static final int RULES_PER_PAGE = 4;

    private static int tab;
    private static int page;

    private record Label(String text, int x, int y) {}

    private final List<Label> labels = new ArrayList<>();
    private int left, top;

    public XyzScreen() {
        super(Text.literal("XYZ Client"));
    }

    @Override
    protected void init() {
        labels.clear();
        left = (width - W) / 2;
        top = (height - H) / 2;
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            button(left + 8, top + 34 + i * 22, RAIL - 14, 16, TABS[i],
                    () -> tab == index ? YELLOW : WHITE, () -> { tab = index; rebuild(); });
        }
        int x = left + RAIL + 8, y = top + 34;
        switch (tab) {
            case 0 -> startTab(x, y);
            case 1 -> rulesTab(x, y);
            case 2 -> marketTab(x, y);
            default -> sellTab(x, y);
        }
    }

    private void rebuild() {
        clearAndInit();
    }

    private void startTab(int x, int y) {
        Config c = XyzClient.config();
        MarketBot bot = XyzClient.bot();
        addDrawableChild(new FlatButton(x, y, 232, 26,
                () -> bot.running() ? "■  ZATRZYMAJ" : "▶  URUCHOM AUTO RYNEK",
                () -> bot.running() ? CORAL : GREEN,
                () -> {
                    XyzClient.save();
                    bot.toggle(client);
                    if (bot.running()) close();
                }));
        addDrawableChild(new FlatButton(x, y + 34, 232, 16,
                () -> c.dryRun ? "TRYB TESTOWY: WŁĄCZONY" : "TRYB TESTOWY: WYŁĄCZONY (kupuje!)",
                () -> c.dryRun ? YELLOW : CORAL,
                () -> c.dryRun = !c.dryRun));
        number("Budżet na sesję", x, y + 56, c.budget, v -> c.budget = v);
        label("Klawisz Y: start / stop", x, y + 78);
    }

    private void rulesTab(int x, int y) {
        Config c = XyzClient.config();
        int pages = Math.max(1, (c.rules.size() + RULES_PER_PAGE - 1) / RULES_PER_PAGE);
        page = Math.min(page, pages - 1);
        for (int row = 0; row < RULES_PER_PAGE; row++) {
            int index = page * RULES_PER_PAGE + row;
            if (index >= c.rules.size()) break;
            Rule r = c.rules.get(index);
            String text = r.item + "  ≤" + r.maxUnitPrice + (r.sellUnitPrice > 0 ? "  →" + r.sellUnitPrice : "");
            label(textRenderer.trimToWidth(text, 208), x, y + 4 + row * 18);
            button(x + 216, y + row * 18, 16, 14, "x", () -> CORAL, () -> {
                c.rules.remove(r);
                rebuild();
            });
        }
        if (pages > 1) {
            button(x + 150, y + 74, 38, 14, "<", () -> WHITE, () -> { page = Math.max(0, page - 1); rebuild(); });
            button(x + 194, y + 74, 38, 14, ">", () -> WHITE, () -> { page++; rebuild(); });
        }
        label((page + 1) + "/" + pages, x + 122, y + 77);

        label("Przedmiot (id lub nazwa)", x, y + 94);
        TextFieldWidget item = field(x, y + 105, 176, "");
        button(x + 182, y + 105, 50, 14, "Z ręki", () -> WHITE, () -> {
            ItemStack held = client.player.getMainHandStack();
            if (!held.isEmpty()) item.setText(Registries.ITEM.getId(held.getItem()).toString());
        });
        label("Max za szt.", x, y + 124);
        label("Sprzedaj za szt.", x + 90, y + 124);
        TextFieldWidget max = field(x, y + 135, 82, "");
        TextFieldWidget sell = field(x + 90, y + 135, 82, "");
        button(x + 182, y + 135, 50, 14, "DODAJ", () -> GREEN, () -> {
            long limit = PriceParser.parse(max.getText()).orElse(0);
            if (item.getText().isBlank() || limit <= 0) return;
            long resale = PriceParser.parse(sell.getText()).orElse(0);
            c.rules.add(new Rule(item.getText().trim(), limit, resale));
            page = (c.rules.size() - 1) / RULES_PER_PAGE;
            rebuild();
        });
    }

    private void marketTab(int x, int y) {
        Config c = XyzClient.config();
        text("Komenda", x, y, c.openCommand, v -> c.openCommand = v);
        text("Tytuł (regex)", x, y + 18, c.marketTitle, v -> c.marketTitle = v);
        button(x, y + 36, 232, 14, "", () -> c.ignoreTitle ? CORAL : WHITE, () -> c.ignoreTitle = !c.ignoreTitle,
                () -> "Ignoruj tytuł rynku: " + yesNo(c.ignoreTitle));
        text("Cena (regex)", x, y + 54, c.priceRegex, v -> c.priceRegex = v);
        integer("Slot odświeżania", x, y + 72, c.refreshSlot, -1, v -> c.refreshSlot = v);
        integer("Slot potwierdz.", x, y + 90, c.confirmSlot, -1, v -> c.confirmSlot = v);
        text("Tytuł potwierdz.", x, y + 108, c.confirmTitle, v -> c.confirmTitle = v);
        integer("Opóźnienie (ticki)", x, y + 126, c.delayTicks, 10, v -> c.delayTicks = v);
        button(x, y + 144, 232, 14, "", () -> c.shiftClick ? YELLOW : WHITE, () -> c.shiftClick = !c.shiftClick,
                () -> "Kupowanie shift-klikiem: " + yesNo(c.shiftClick));
    }

    private void sellTab(int x, int y) {
        Config c = XyzClient.config();
        button(x, y, 232, 16, "", () -> c.autoSell ? GREEN : WHITE, () -> c.autoSell = !c.autoSell,
                () -> "Auto sprzedaż: " + yesNo(c.autoSell));
        text("Komenda", x, y + 24, c.sellCommand, v -> c.sellCommand = v);
        integer("Odstęp (ticki)", x, y + 44, c.sellIntervalTicks, 20, v -> c.sellIntervalTicks = v);
        text("Sprzedawca (rgx)", x, y + 64, c.sellerRegex, v -> c.sellerRegex = v);
        label("{price} = cena za cały stos.", x, y + 90);
        label("Sprzedaje tylko kupione w tej sesji,", x, y + 104);
        label("które trafiły na pasek (sloty 1-9).", x, y + 115);
    }

    // ---- pomocnicze ----

    private static String yesNo(boolean b) {
        return b ? "TAK" : "NIE";
    }

    private void label(String text, int x, int y) {
        labels.add(new Label(text, x, y));
    }

    private void button(int x, int y, int w, int h, String text,
                        java.util.function.Supplier<Integer> color, Runnable action) {
        addDrawableChild(new FlatButton(x, y, w, h, () -> text, color, action));
    }

    private void button(int x, int y, int w, int h, String unused, java.util.function.Supplier<Integer> color,
                        Runnable action, java.util.function.Supplier<String> dynamic) {
        addDrawableChild(new FlatButton(x, y, w, h, dynamic, color, action));
    }

    private TextFieldWidget field(int x, int y, int w, String value) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, x + 3, y + 3, w - 6, 10, Text.empty());
        f.setDrawsBackground(false);
        f.setMaxLength(256);
        f.setEditableColor(WHITE);
        f.setText(value);
        f.setCursorToStart(false);
        return addDrawableChild(f);
    }

    private void text(String name, int x, int y, String value, Consumer<String> save) {
        label(name, x, y + 3);
        field(x + 94, y, 138, value).setChangedListener(save);
    }

    private void number(String name, int x, int y, long value, Consumer<Long> save) {
        label(name, x, y + 3);
        field(x + 94, y, 138, Long.toString(value))
                .setChangedListener(s -> PriceParser.parse(s).ifPresent(save::accept));
    }

    private void integer(String name, int x, int y, int value, int min, Consumer<Integer> save) {
        label(name, x, y + 3);
        field(x + 94, y, 138, Integer.toString(value)).setChangedListener(s -> {
            try {
                save.accept(Math.max(min, Integer.parseInt(s.trim())));
            } catch (NumberFormatException ignored) {
                // czekamy, az uzytkownik dokonczy wpisywanie
            }
        });
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0x90000000);
        context.fill(left + 6, top + 6, left + W + 6, top + H + 6, INK);
        context.fill(left - 2, top - 2, left + W + 2, top + H + 2, INK);
        context.fill(left, top, left + W, top + H, PAPER);
        context.fill(left, top, left + W, top + 24, YELLOW);
        context.fill(left, top + 24, left + W, top + 26, INK);
        context.fill(left + RAIL, top + 26, left + RAIL + 2, top + H, INK);
        // ciemne tla pod polami tekstowymi
        for (var child : children()) {
            if (child instanceof TextFieldWidget f) {
                context.fill(f.getX() - 3, f.getY() - 3, f.getX() + f.getWidth() + 3, f.getY() + 11, INK);
            }
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawText(textRenderer, "XYZ CLIENT", left + 8, top + 8, INK, false);
        String status = XyzClient.bot().running() ? "DZIAŁA" : "STOP";
        context.drawText(textRenderer, status, left + W - 8 - textRenderer.getWidth(status), top + 8, INK, false);
        for (Label l : labels) context.drawText(textRenderer, l.text, l.x, l.y, INK, false);
        if (tab == 0) {
            int x = left + RAIL + 8, y = top + 128;
            context.drawText(textRenderer, "DZIENNIK  (wydano: " + XyzClient.bot().spent() + ")", x, y, INK, false);
            context.fill(x, y + 11, x + 232, y + 13, INK);
            int line = 0;
            for (String s : XyzClient.bot().log()) {
                context.drawText(textRenderer, textRenderer.trimToWidth(s, 232), x, y + 17 + line * 10, INK, false);
                if (++line == 7) break;
            }
        }
    }

    @Override
    public void removed() {
        XyzClient.save();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
