package net.dtappy;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class DTappyScreen extends Screen {
    private static final int W = 270, H = 258;

    private static final int BG = 0xF0181520, CARD = 0xFF251F33, CARD_H = 0xFF2E2740;
    private static final int ACCENT = 0xFFB48CFF, PINK = 0xFFFF9EC7, OFF = 0xFF3A3350;
    private static final int TEXT = 0xFFEDE7F6, MUTED = 0xFF9A93AD, GOOD = 0xFF8FE3B0, BAD = 0xFFFF8A9B;

    private boolean dragging, listening;
    private float animInv, animBack;
    private int px, py;

    public DTappyScreen() { super(Text.literal("Dtappy")); }

    @Override
    protected void init() {
        animInv = DTabConfig.I.useInventory ? 1 : 0;
        animBack = DTabConfig.I.switchBack ? 1 : 0;
    }

    @Override public boolean shouldPause() { return false; }
    @Override public void removed() { DTabConfig.save(); }

    // ---------- Zeichnen ----------

    private static void rrect(DrawContext c, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        c.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            double d = r - i - 0.5;
            int inset = r - (int) Math.round(Math.sqrt(r * r - d * d));
            c.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            c.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
        }
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void txt(DrawContext c, String s, int x, int y, int color) {
        c.drawText(textRenderer, s, x, y, color, false);
    }

    private void txtR(DrawContext c, String s, int xRight, int y, int color) {
        c.drawText(textRenderer, s, xRight - textRenderer.getWidth(s), y, color, false);
    }

    private void toggle(DrawContext c, int y, String label, float anim, boolean on, boolean hover) {
        rrect(c, px + 14, y, W - 28, 26, 7, hover ? CARD_H : CARD);
        txt(c, label, px + 24, y + 9, TEXT);
        int tx = px + W - 24 - 30, ty = y + 6;
        rrect(c, tx, ty, 30, 14, 7, on ? ACCENT : OFF);
        rrect(c, tx + 2 + (int) (anim * 16), ty + 2, 10, 10, 5, 0xFFFFFFFF);
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        DTabConfig cfg = DTabConfig.I;
        px = (width - W) / 2;
        py = (height - H) / 2;

        animInv += ((cfg.useInventory ? 1 : 0) - animInv) * 0.3f;
        animBack += ((cfg.switchBack ? 1 : 0) - animBack) * 0.3f;

        c.fill(0, 0, width, height, 0x99100C18);
        rrect(c, px - 1, py - 1, W + 2, H + 2, 11, 0x66B48CFF);
        rrect(c, px, py, W, H, 10, BG);

        // Header
        txt(c, "Dtappy", px + 16, py + 14, PINK);
        txt(c, "cozy double-tap helper", px + 16, py + 27, MUTED);
        c.fill(px + 16, py + 41, px + W - 16, py + 42, 0x33B48CFF);

        // Slider
        int sx = px + 16, sw = W - 32, sy = py + 68;
        txt(c, "Geschwindigkeit", px + 16, py + 52, TEXT);
        String val = cfg.delayTicks == 0 ? "Instant" : cfg.delayTicks + " Tick" + (cfg.delayTicks > 1 ? "s" : "")
                + " (" + cfg.delayTicks * 50 + " ms)";
        txtR(c, val, px + W - 16, py + 52, ACCENT);
        rrect(c, sx, sy, sw, 8, 4, CARD);
        float t = cfg.delayTicks / 10f;
        int fill = Math.max(8, (int) (t * sw));
        // links = langsam, rechts = schnell: wir zeigen "Tempo" invertiert
        float speed = 1f - t;
        int sf = Math.max(8, (int) (speed * sw));
        rrect(c, sx, sy, sf, 8, 4, ACCENT);
        rrect(c, sx + sf - 6, sy - 2, 10, 12, 5, 0xFFFFFFFF);
        txt(c, "langsam", sx, sy + 12, MUTED);
        txtR(c, "schnell", sx + sw, sy + 12, MUTED);

        // Toggles
        toggle(c, py + 100, "Inventar durchsuchen", animInv, cfg.useInventory, in(mx, my, px + 14, py + 100, W - 28, 26));
        toggle(c, py + 130, "Danach alten Slot waehlen", animBack, cfg.switchBack, in(mx, my, px + 14, py + 130, W - 28, 26));

        // Keybind
        int ky = py + 160;
        rrect(c, px + 14, ky, W - 28, 26, 7, CARD);
        txt(c, "D-Tab Hotkey", px + 24, ky + 9, TEXT);
        int bx = px + W - 24 - 76, by = ky + 4;
        boolean bh = in(mx, my, bx, by, 76, 18);
        rrect(c, bx, by, 76, 18, 6, listening ? PINK : (bh ? 0xFF4A3F66 : OFF));
        String key = listening ? "Taste druecken..." : DTappyMod.RUN.getBoundKeyLocalizedText().getString();
        c.drawText(textRenderer, key, bx + 38 - textRenderer.getWidth(key) / 2, by + 5,
                listening ? 0xFF1A1426 : TEXT, false);

        // Status
        int yy = py + 194;
        rrect(c, px + 14, yy, W - 28, 50, 7, CARD);
        txt(c, "Erkannte Items", px + 24, yy + 7, MUTED);
        String o = DTabRunner.describe(mc, Items.OBSIDIAN);
        String k = DTabRunner.describe(mc, Items.END_CRYSTAL);
        txt(c, "Obsidian", px + 24, yy + 21, TEXT);
        txtR(c, o, px + W - 24, yy + 21, o.startsWith("nicht") ? BAD : GOOD);
        txt(c, "End Crystals", px + 24, yy + 34, TEXT);
        txtR(c, k, px + W - 24, yy + 34, k.startsWith("nicht") ? BAD : GOOD);
    }

    // ---------- Eingaben ----------

    private void setSpeedFromMouse(double mx) {
        int sx = px + 16, sw = W - 32;
        float speed = (float) Math.max(0, Math.min(1, (mx - sx) / sw));
        DTabConfig.I.delayTicks = Math.round((1f - speed) * 10f);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        if (click.button() == 0) {
            if (in(mx, my, px + 12, py + 62, W - 24, 22)) { dragging = true; setSpeedFromMouse(mx); return true; }
            if (in(mx, my, px + 14, py + 100, W - 28, 26)) { DTabConfig.I.useInventory ^= true; DTabConfig.save(); return true; }
            if (in(mx, my, px + 14, py + 130, W - 28, 26)) { DTabConfig.I.switchBack ^= true; DTabConfig.save(); return true; }
            if (in(mx, my, px + W - 24 - 76, py + 164, 76, 18)) { listening = !listening; return true; }
        }
        listening = false;
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (dragging) { setSpeedFromMouse(click.x()); return true; }
        return super.mouseDragged(click, dx, dy);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (dragging) { dragging = false; DTabConfig.save(); }
        return super.mouseReleased(click);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (listening) {
            if (input.key() != GLFW.GLFW_KEY_ESCAPE) {
                DTappyMod.RUN.setBoundKey(InputUtil.Type.KEYSYM.createFromCode(input.key()));
                KeyBinding.updateKeysByCode();
                client.options.write();
            }
            listening = false;
            return true;
        }
        return super.keyPressed(input);
    }
}
