package pl.xyz.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;

import java.util.function.Supplier;

/** Przycisk w stylu "neo-brutalizm": gruba ramka i twardy cien. */
final class FlatButton extends ClickableWidget {
    private final Supplier<String> label;
    private final Supplier<Integer> color;
    private final Runnable action;

    FlatButton(int x, int y, int w, int h, Supplier<String> label, Supplier<Integer> color, Runnable action) {
        super(x, y, w, h, Text.literal(label.get()));
        this.label = label;
        this.color = color;
        this.action = action;
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        action.run();
    }

    @Override
    protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
        int shift = isHovered() ? 1 : 0;
        int x = getX() + shift, y = getY() + shift;
        context.fill(getX() + 2, getY() + 2, getX() + width + 2, getY() + height + 2, XyzScreen.INK);
        context.fill(x, y, x + width, y + height, XyzScreen.INK);
        context.fill(x + 1, y + 1, x + width - 1, y + height - 1, color.get());
        TextRenderer font = MinecraftClient.getInstance().textRenderer;
        String text = label.get();
        context.drawText(font, text, x + (width - font.getWidth(text)) / 2, y + (height - 8) / 2,
                XyzScreen.INK, false);
    }

    @Override
    protected void appendClickableNarrations(NarrationMessageBuilder builder) {
        appendDefaultNarrations(builder);
    }
}
