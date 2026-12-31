package enchbot;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

public class BotScreen extends Screen {
    private final int[] looked;
    private String info = "";

    BotScreen() {
        super(Text.literal("EnchBot"));
        looked = Bot.mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                ? arr(hit.getBlockPos()) : null;
    }

    private static int[] arr(BlockPos p) { return new int[]{p.getX(), p.getY(), p.getZ()}; }

    @Override
    protected void init() {
        Config c = Bot.cfg;
        field(30, c.item, v -> c.item = v.trim());
        field(65, c.wanted, v -> c.wanted = v);
        button(0, 0, "+ Blok do kopania", () -> {
            if (looked == null) { info = "Patrz na blok"; return; }
            if (c.blocks.size() >= 4) c.blocks.remove(0);
            c.blocks.add(looked);
        });
        button(1, 0, "+ Punkt trasy (tu stoje)", () -> c.route.add(arr(client.player.getBlockPos())));
        button(0, 1, "Stol do enchantu", () -> c.table = looked);
        button(1, 1, "Kamien szlifierski", () -> c.grindstone = looked);
        button(0, 2, "Enderchest", () -> c.chest = looked);
        button(1, 2, "Wyczysc zaznaczenia", () -> {
            c.blocks.clear(); c.route.clear(); c.table = c.grindstone = c.chest = null;
        });
        button(0, 3, "START", () -> { close(); Bot.start(); });
        button(1, 3, "STOP", () -> { Bot.stop("recznie"); close(); });
    }

    private void field(int y, String value, java.util.function.Consumer<String> change) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, width / 2 - 154, y, 308, 18, Text.empty());
        f.setMaxLength(200);
        f.setText(value);
        f.setChangedListener(change);
        addDrawableChild(f);
    }

    private void button(int col, int row, String label, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> { action.run(); Bot.cfg.save(); })
                .dimensions(width / 2 - 154 + col * 156, 92 + row * 24, 152, 20).build());
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        Config c = Bot.cfg;
        int x = width / 2 - 154;
        ctx.drawTextWithShadow(textRenderer, "Przedmiot (np. diamond_sword):", x, 19, 0xFFFFFFFF);
        ctx.drawTextWithShadow(textRenderer, "Enchanty (np. sharpness:4,unbreaking:3):", x, 54, 0xFFFFFFFF);
        ctx.drawTextWithShadow(textRenderer, "Bloki " + c.blocks.size() + "/4, trasa " + c.route.size()
                + ", stol " + ok(c.table) + ", szlif. " + ok(c.grindstone) + ", ender " + ok(c.chest)
                + "  " + info, x, 192, 0xFFFFFF55);
    }

    private static String ok(int[] a) { return a == null ? "-" : "OK"; }

    @Override
    public void close() { Bot.cfg.save(); super.close(); }

    @Override
    public boolean shouldPause() { return false; }
}
