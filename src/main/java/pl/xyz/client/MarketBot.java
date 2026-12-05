package pl.xyz.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public final class MarketBot {
    private static final int MIN_DELAY = 10;
    private static final int PURCHASE_TIMEOUT = 60;
    private static final int MAX_FAILED_OPENS = 5;

    private enum State { SCAN, BUYING, SELLING }

    private record Offer(Slot slot, Rule rule, String id, String name, int count, long price) {}

    private record Owned(String id, String name, int count, long sellPrice) {}

    private final Config config;
    private final Deque<String> log = new ArrayDeque<>();
    private final List<Owned> toSell = new ArrayList<>();

    private boolean running;
    private State state = State.SCAN;
    private long spent;
    private int cooldown;
    private int waited;
    private int sellTimer;
    private int failedOpens;
    private boolean confirmed;
    private Screen marketScreen;
    private Offer pending;
    private int countBefore;
    private int sellSlot;
    private Owned selling;
    private String lastDryHit = "";
    private Pattern title, price, seller, confirm;

    public MarketBot(Config config) {
        this.config = config;
    }

    public boolean running() { return running; }

    public long spent() { return spent; }

    public Iterable<String> log() { return log; }

    public void toggle(MinecraftClient mc) {
        if (running) stop(mc, "Zatrzymano");
        else start(mc);
    }

    private void start(MinecraftClient mc) {
        if (mc.player == null) return;
        if (config.rules.isEmpty()) {
            say(mc, "Dodaj najpierw ofertę w zakładce OFERTY");
            return;
        }
        try {
            title = Pattern.compile(config.marketTitle);
            price = Pattern.compile(config.priceRegex);
            seller = Pattern.compile(config.sellerRegex);
            confirm = Pattern.compile(config.confirmTitle);
        } catch (PatternSyntaxException e) {
            say(mc, "Błędny regex: " + e.getDescription());
            return;
        }
        if (price.matcher("").groupCount() < 1) {
            say(mc, "Regex ceny musi mieć grupę ( ) z liczbą");
            return;
        }
        running = true;
        state = State.SCAN;
        spent = 0;
        cooldown = 5;
        sellTimer = 0;
        failedOpens = 0;
        marketScreen = null;
        pending = null;
        lastDryHit = "";
        toSell.clear();
        say(mc, config.dryRun ? "Start (TRYB TESTOWY - nic nie kupuję)" : "Start");
    }

    public void stop(MinecraftClient mc, String reason) {
        if (!running) return;
        running = false;
        pending = null;
        toSell.clear();
        say(mc, reason);
    }

    public void tick(MinecraftClient mc) {
        if (!running) return;
        ClientPlayerEntity player = mc.player;
        if (player == null || mc.interactionManager == null || !player.isAlive()) {
            stop(mc, "Zatrzymano (brak gracza)");
            return;
        }
        // Gdy otwarte jest menu klienta, bot czeka.
        if (mc.currentScreen instanceof XyzScreen) return;
        if (sellTimer > 0) sellTimer--;
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        switch (state) {
            case SCAN -> scan(mc, player);
            case BUYING -> finishPurchase(mc, player);
            case SELLING -> finishSale(mc, player);
        }
    }

    private int delay() {
        return Math.max(MIN_DELAY, config.delayTicks);
    }

    private void scan(MinecraftClient mc, ClientPlayerEntity player) {
        Screen screen = mc.currentScreen;
        boolean wantSell = config.autoSell && !toSell.isEmpty() && sellTimer == 0;

        if (screen == null) {
            if (wantSell) {
                prepareSale(mc, player);
                return;
            }
            if (failedOpens >= MAX_FAILED_OPENS) {
                stop(mc, "Rynek się nie otwiera - sprawdź komendę i regex tytułu");
                return;
            }
            failedOpens++;
            player.networkHandler.sendChatCommand(stripSlash(config.openCommand));
            cooldown = Math.max(delay(), 40);
            return;
        }
        if (!(screen instanceof GenericContainerScreen container)) return; // czat, ekwipunek itp.

        String name = screen.getTitle().getString();
        if (confirm.matcher(name).find()) { // zostal otwarty stary ekran potwierdzenia
            player.closeHandledScreen();
            cooldown = delay();
            return;
        }
        if (!config.ignoreTitle && !title.matcher(name).find()) return;

        failedOpens = 0;
        if (screen != marketScreen) { // daj serwerowi czas na wyslanie przedmiotow
            marketScreen = screen;
            cooldown = delay();
            return;
        }
        if (wantSell) {
            player.closeHandledScreen();
            cooldown = delay();
            return;
        }

        Offer best = findBest(player, container);
        if (best != null) {
            String key = best.name + "|" + best.count + "|" + best.price;
            if (config.dryRun) {
                if (!key.equals(lastDryHit)) {
                    say(mc, "[TEST] Kupiłbym: " + best.name + " x" + best.count + " za " + best.price);
                    lastDryHit = key;
                }
            } else {
                pending = best;
                countBefore = countOwned(player, best.id, best.name);
                spent += best.price; // liczymy od razu, zeby nigdy nie przekroczyc budzetu
                confirmed = false;
                waited = 0;
                say(mc, "Kupuję: " + best.name + " x" + best.count + " za " + best.price);
                click(mc, player, container, best.slot.id, config.shiftClick);
                state = State.BUYING;
                cooldown = 5;
                return;
            }
        }
        refresh(mc, player, container);
    }

    private Offer findBest(ClientPlayerEntity player, GenericContainerScreen container) {
        Offer best = null;
        long left = config.budget - spent;
        String me = player.getGameProfile().getName();
        for (Slot slot : container.getScreenHandler().slots) {
            if (slot.inventory == player.getInventory()) continue;
            ItemStack stack = slot.getStack();
            if (stack.isEmpty()) continue;

            LoreComponent lore = stack.get(DataComponentTypes.LORE);
            if (lore == null) continue;
            long total = -1;
            boolean mine = false;
            for (Text line : lore.lines()) {
                String s = line.getString().replaceAll("§.", "");
                Matcher p = price.matcher(s);
                if (total < 0 && p.find() && p.group(1) != null) {
                    OptionalLong value = PriceParser.parse(p.group(1));
                    if (value.isPresent()) total = value.getAsLong();
                }
                Matcher who = seller.matcher(s);
                if (who.find() && who.groupCount() >= 1 && me.equalsIgnoreCase(who.group(1))) mine = true;
            }
            if (mine || total <= 0 || total > left) continue;

            String id = Registries.ITEM.getId(stack.getItem()).toString();
            String name = stack.getName().getString();
            for (Rule rule : config.rules) {
                if (!rule.matches(id, name) || !rule.affordable(total, stack.getCount())) continue;
                // wygrywa oferta najbardziej ponizej swojego limitu
                if (best == null || ratio(total, stack.getCount(), rule)
                        < ratio(best.price, best.count, best.rule)) {
                    best = new Offer(slot, rule, id, name, stack.getCount(), total);
                }
                break;
            }
        }
        return best;
    }

    private static double ratio(long total, int count, Rule rule) {
        return (double) total / count / rule.maxUnitPrice;
    }

    private void finishPurchase(MinecraftClient mc, ClientPlayerEntity player) {
        waited += 1;
        if (!confirmed && config.confirmSlot >= 0
                && mc.currentScreen instanceof GenericContainerScreen container
                && confirm.matcher(container.getTitle().getString()).find()) {
            if (config.confirmSlot < container.getScreenHandler().slots.size()) {
                click(mc, player, container, config.confirmSlot, false);
            }
            confirmed = true;
            cooldown = delay();
            return;
        }
        boolean arrived = countOwned(player, pending.id, pending.name) >= countBefore + pending.count;
        if (!arrived && waited < PURCHASE_TIMEOUT) return;

        if (arrived) {
            say(mc, "Kupiono: " + pending.name);
            if (config.autoSell && pending.rule.sellUnitPrice > 0) {
                toSell.add(new Owned(pending.id, pending.name, pending.count,
                        pending.rule.sellUnitPrice * pending.count));
            }
        } else {
            say(mc, "Zakup niepotwierdzony (ktoś był szybszy?)");
        }
        pending = null;
        marketScreen = null;
        state = State.SCAN;
        if (mc.currentScreen instanceof GenericContainerScreen) player.closeHandledScreen();
        cooldown = delay();
        if (spent >= config.budget) stop(mc, "Budżet wykorzystany");
    }

    private void prepareSale(MinecraftClient mc, ClientPlayerEntity player) {
        Owned next = toSell.remove(0);
        for (int i = 0; i < 9; i++) {
            if (same(player.getInventory().getStack(i), next)) {
                player.getInventory().selectedSlot = i;
                sellSlot = i;
                selling = next;
                state = State.SELLING;
                cooldown = 10;
                return;
            }
        }
        say(mc, "Nie sprzedaję " + next.name + " - nie ma go na pasku");
    }

    private void finishSale(MinecraftClient mc, ClientPlayerEntity player) {
        state = State.SCAN;
        // Sprawdzamy jeszcze raz, czy w rece nadal jest to, co kupilismy.
        if (mc.currentScreen != null || player.getInventory().selectedSlot != sellSlot
                || !same(player.getMainHandStack(), selling)) {
            say(mc, "Sprzedaż pominięta - zmieniła się ręka lub ekran");
            return;
        }
        String command = config.sellCommand.replace("{price}", Long.toString(selling.sellPrice));
        player.networkHandler.sendChatCommand(stripSlash(command));
        say(mc, "Wystawiono: " + selling.name + " za " + selling.sellPrice);
        sellTimer = Math.max(20, config.sellIntervalTicks);
        cooldown = delay();
    }

    private void refresh(MinecraftClient mc, ClientPlayerEntity player, GenericContainerScreen container) {
        int size = container.getScreenHandler().slots.size() - 36;
        if (config.refreshSlot >= 0 && config.refreshSlot < size) {
            click(mc, player, container, config.refreshSlot, false);
        } else {
            player.closeHandledScreen();
        }
        cooldown = delay();
    }

    private static void click(MinecraftClient mc, ClientPlayerEntity player,
                              GenericContainerScreen container, int slot, boolean shift) {
        mc.interactionManager.clickSlot(container.getScreenHandler().syncId, slot, 0,
                shift ? SlotActionType.QUICK_MOVE : SlotActionType.PICKUP, player);
    }

    private static boolean same(ItemStack stack, Owned owned) {
        return !stack.isEmpty() && stack.getCount() == owned.count
                && Registries.ITEM.getId(stack.getItem()).toString().equals(owned.id)
                && stack.getName().getString().equals(owned.name);
    }

    private static int countOwned(ClientPlayerEntity player, String id, String name) {
        int total = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = player.getInventory().getStack(i);
            if (!stack.isEmpty() && Registries.ITEM.getId(stack.getItem()).toString().equals(id)
                    && stack.getName().getString().equals(name)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static String stripSlash(String command) {
        return command.startsWith("/") ? command.substring(1) : command;
    }

    private void say(MinecraftClient mc, String message) {
        log.addFirst(message);
        while (log.size() > 8) log.removeLast();
        if (mc.player != null) mc.player.sendMessage(Text.literal("[XYZ] " + message), false);
    }
}
