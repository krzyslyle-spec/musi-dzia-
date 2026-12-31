package enchbot;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.screen.*;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.*;
import org.lwjgl.glfw.GLFW;

public class Bot implements ClientModInitializer {
    enum State { OFF, MINE, GO, OPEN_TABLE, ENCHANT, OPEN_CHEST, STORE, OPEN_GRIND, GRIND, BACK }

    static Config cfg;
    static State state = State.OFF;
    static final MinecraftClient mc = MinecraftClient.getInstance();
    private static int ticks, wait, point, step, itemInv, miningSlot;

    public static boolean mining() { return state == State.MINE && !(mc.currentScreen instanceof BotScreen); }

    @Override
    public void onInitializeClient() {
        cfg = Config.load();
        KeyBinding key = KeyBindingHelper.registerKeyBinding(new KeyBinding("Menu EnchBot",
                InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_F8,
                KeyBinding.Category.create(Identifier.of("enchbot", "main"))));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (key.wasPressed()) { release(); mc.setScreen(new BotScreen()); }
            if (state == State.OFF) return;
            if (mc.player == null || mc.world == null) { state = State.OFF; return; }
            if (mc.currentScreen instanceof BotScreen) return;
            if (wait > 0) { wait--; return; }
            tick();
        });
    }

    static void start() {
        if (cfg.blocks.isEmpty() || cfg.route.isEmpty() || cfg.table == null
                || cfg.grindstone == null || cfg.chest == null) {
            say("Zaznacz bloki, trase, stol, kamien szlifierski i enderchest");
            return;
        }
        miningSlot = mc.player.getInventory().getSelectedSlot();
        mc.options.pauseOnLostFocus = false;
        ticks = wait = 0;
        go(State.MINE);
        say("Start (stoj na 1. punkcie trasy, z kilofem w rece)");
    }

    static void stop(String why) {
        release();
        if (mc.interactionManager != null) mc.interactionManager.cancelBlockBreaking();
        state = State.OFF;
        say("Stop: " + why);
    }

    private static void say(String s) { if (mc.player != null) mc.player.sendMessage(Text.literal("[EnchBot] " + s), false); }

    private static void release() {
        mc.options.forwardKey.setPressed(false);
        mc.options.jumpKey.setPressed(false);
    }

    private static void go(State next) { state = next; step = 0; }

    private static BlockPos pos(int[] a) { return new BlockPos(a[0], a[1], a[2]); }

    private static void tick() {
        ScreenHandler h = mc.player.currentScreenHandler;
        switch (state) {
            case MINE -> mine();
            case GO -> walk(true);
            case BACK -> walk(false);
            case OPEN_TABLE -> {
                itemInv = findItem(false);
                if (itemInv < 0) stop("brak niezaklietego przedmiotu: " + cfg.item);
                else open(cfg.table, h instanceof EnchantmentScreenHandler, State.ENCHANT);
            }
            case ENCHANT -> enchant(h);
            case OPEN_CHEST -> open(cfg.chest, h instanceof GenericContainerScreenHandler, State.STORE);
            case STORE -> {
                int slots = h.slots.size() - 36;
                if (step++ == 0) { click(h, slot(slots, itemInv), 0, SlotActionType.QUICK_MOVE); wait = 10; }
                else if (h.getSlot(slot(slots, itemInv)).hasStack()) stop("enderchest jest pelny");
                else { close(); say("Odlozono do enderchesta"); next(); }
            }
            case OPEN_GRIND -> open(cfg.grindstone, h instanceof GrindstoneScreenHandler, State.GRIND);
            case GRIND -> grind(h);
            default -> {}
        }
    }

    private static void mine() {
        if (++ticks % 600 == 0 && mc.player.experienceLevel >= 30) {
            mc.interactionManager.cancelBlockBreaking();
            point = 0;
            go(State.GO);
            return;
        }
        mc.player.getInventory().setSelectedSlot(miningSlot);
        for (int[] b : cfg.blocks) {
            BlockPos p = pos(b);
            if (mc.world.getBlockState(p).isAir()) continue;
            if (mc.player.getEyePos().distanceTo(Vec3d.ofCenter(p)) > 4.8) continue;
            look(Vec3d.ofCenter(p));
            if (mc.interactionManager.updateBlockBreakingProgress(p, Direction.UP))
                mc.player.swingHand(Hand.MAIN_HAND);
            return;
        }
    }

    private static void walk(boolean forth) {
        if (point >= cfg.route.size()) {
            release();
            if (forth) go(State.OPEN_TABLE);
            else { ticks = 0; go(State.MINE); }
            return;
        }
        int[] r = cfg.route.get(forth ? point : cfg.route.size() - 1 - point);
        double dx = r[0] + 0.5 - mc.player.getX(), dz = r[2] + 0.5 - mc.player.getZ();
        if (dx * dx + dz * dz < 0.12) { point++; step = 0; release(); wait = 2; return; }
        if (++step > 200) { stop("utknalem na trasie, dodaj wiecej punktow"); return; }
        mc.player.setYaw((float) Math.toDegrees(Math.atan2(-dx, dz)));
        mc.options.forwardKey.setPressed(true);
        mc.options.jumpKey.setPressed(mc.player.horizontalCollision && mc.player.isOnGround());
    }

    private static void look(Vec3d t) {
        Vec3d d = t.subtract(mc.player.getEyePos());
        mc.player.setYaw((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        mc.player.setPitch((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
    }

    private static void open(int[] a, boolean opened, State then) {
        if (opened) { go(then); wait = 8; return; }
        if (step > 100) { stop("nie moge otworzyc bloku, sprawdz zasieg"); return; }
        if (step++ % 30 == 0) {
            Vec3d c = Vec3d.ofCenter(pos(a));
            look(c);
            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND,
                    new BlockHitResult(c, Direction.UP, pos(a), false));
        }
    }

    private static void enchant(ScreenHandler raw) {
        if (!(raw instanceof EnchantmentScreenHandler h)) { stop("stol sie zamknal"); return; }
        wait = 10;
        switch (step++) {
            case 0 -> click(h, slot(2, itemInv), 0, SlotActionType.QUICK_MOVE);
            case 1 -> {
                for (int i = 2; i < h.slots.size(); i++)
                    if (h.getSlot(i).getStack().isOf(Items.LAPIS_LAZULI)) {
                        click(h, i, 0, SlotActionType.QUICK_MOVE);
                        break;
                    }
            }
            case 2 -> {
                if (h.getSlot(1).getStack().getCount() < 3) stop("brak lapisu");
                else if (h.enchantmentPower[2] < 30) stop("stol nie daje 30 (potrzeba 15 biblioteczek)");
                else mc.interactionManager.clickButton(h.syncId, 2);
            }
            default -> {
                ItemStack s = h.getSlot(0).getStack();
                if (EnchantmentHelper.getEnchantments(s).isEmpty()) { stop("enchant sie nie udal"); return; }
                boolean good = matches(s);
                // odkladamy dokladnie na ten sam slot, zeby nie ruszac innych przedmiotow
                click(h, 0, 0, SlotActionType.PICKUP);
                click(h, slot(2, itemInv), 0, SlotActionType.PICKUP);
                close();
                go(good ? State.OPEN_CHEST : State.OPEN_GRIND);
            }
        }
    }

    private static void grind(ScreenHandler h) {
        wait = 10;
        switch (step++) {
            case 0 -> click(h, slot(3, itemInv), 0, SlotActionType.QUICK_MOVE);
            case 1 -> {
                click(h, 2, 0, SlotActionType.PICKUP);
                click(h, slot(3, itemInv), 0, SlotActionType.PICKUP);
            }
            default -> {
                ItemStack s = h.getSlot(slot(3, itemInv)).getStack();
                if (s.isEmpty() || !EnchantmentHelper.getEnchantments(s).isEmpty()) {
                    stop("kamien szlifierski nie zadzialal");
                    return;
                }
                close();
                next();
            }
        }
    }

    // po probie: enchantuj dalej albo wroc kopac
    private static void next() {
        if (mc.player.experienceLevel >= 30) go(State.OPEN_TABLE);
        else { point = 0; go(State.BACK); }
    }

    private static boolean matches(ItemStack s) {
        var have = EnchantmentHelper.getEnchantments(s);
        for (String want : cfg.wanted.toLowerCase().split(",")) {
            String[] p = want.trim().split(":");
            int min = p.length > 1 ? Integer.parseInt(p[1].trim()) : 1;
            boolean found = have.getEnchantmentEntries().stream().anyMatch(e ->
                    e.getKey().getIdAsString().equals("minecraft:" + p[0].trim()) && e.getIntValue() >= min);
            if (!found) return false;
        }
        return true;
    }

    private static int findItem(boolean enchanted) {
        for (int i = 0; i < 36; i++) {
            if (i == miningSlot) continue;
            ItemStack s = mc.player.getInventory().getStack(i);
            if (!s.isEmpty() && Registries.ITEM.getId(s.getItem()).getPath().equals(cfg.item)
                    && EnchantmentHelper.getEnchantments(s).isEmpty() != enchanted) return i;
        }
        return -1;
    }

    // numer slotu ekwipunku (0-35) -> numer slotu w otwartym oknie
    private static int slot(int containerSize, int inv) {
        return containerSize + (inv >= 9 ? inv - 9 : 27 + inv);
    }

    private static void click(ScreenHandler h, int slot, int button, SlotActionType type) {
        mc.interactionManager.clickSlot(h.syncId, slot, button, type, mc.player);
    }

    private static void close() { mc.player.closeHandledScreen(); wait = 10; }
}
