package pl.xyz.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Path;

public final class XyzClient implements ClientModInitializer {
    private static Config config;
    private static MarketBot bot;
    private static Path file;

    public static Config config() { return config; }

    public static MarketBot bot() { return bot; }

    public static void save() { config.save(file); }

    @Override
    public void onInitializeClient() {
        file = FabricLoader.getInstance().getConfigDir().resolve("xyz-client.json");
        config = Config.load(file);
        bot = new MarketBot(config);

        KeyBinding menu = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Menu XYZ Client", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "XYZ Client"));
        KeyBinding toggle = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Auto rynek start/stop", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_Y, "XYZ Client"));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menu.wasPressed()) mc.setScreen(new XyzScreen());
            while (toggle.wasPressed()) bot.toggle(mc);
            bot.tick(mc);
        });

        // Zwykle klawisze nie dzialaja przy otwartym rynku, wiec stop trzeba obsluzyc osobno.
        ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
            if (!(screen instanceof HandledScreen<?>)) return;
            ScreenKeyboardEvents.afterKeyPress(screen).register((s, key, scancode, modifiers) -> {
                if (bot.running() && toggle.matchesKey(key, scancode)) {
                    bot.stop(MinecraftClient.getInstance(), "Zatrzymano klawiszem");
                }
            });
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) ->
                mc.execute(() -> bot.stop(mc, "Rozłączono")));

        HudRenderCallback.EVENT.register((context, tickCounter) -> {
            if (!bot.running()) return;
            MinecraftClient mc = MinecraftClient.getInstance();
            String text = "XYZ · RYNEK " + (config.dryRun ? "[TEST]" : "[KUPUJE]")
                    + "  " + bot.spent() + "/" + config.budget;
            int w = mc.textRenderer.getWidth(text) + 12;
            context.fill(7, 7, 9 + w, 25, 0xFF111111);
            context.fill(5, 5, 5 + w, 21, 0xFFFFC233);
            context.drawText(mc.textRenderer, text, 11, 9, 0xFF111111, false);
        });
    }
}
