package de.glowmod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class GlowConfigScreen extends Screen {

    private static final int ACCENT = 0xFF7FD6FF;
    private static final String[] TABS = {"Treffer", "Mace", "Totem", "Block"};

    // Schneeflocken (viereckige weisse Punkte)
    private static final int FLAKES = 140;
    private static final float[] FX = new float[FLAKES];
    private static final float[] SPEED = new float[FLAKES];
    private static final float[] PHASE = new float[FLAKES];
    private static final float[] OFF = new float[FLAKES];
    private static final int[] SIZE = new int[FLAKES];
    private static final int[] ALPHA = new int[FLAKES];

    static {
        Random r = new Random(11);
        for (int i = 0; i < FLAKES; i++) {
            boolean big = r.nextInt(4) == 0;
            FX[i] = r.nextFloat();
            SIZE[i] = big ? 3 : 2;
            SPEED[i] = big ? 40f + r.nextFloat() * 30f : 16f + r.nextFloat() * 24f;
            PHASE[i] = r.nextFloat() * 6.28f;
            OFF[i] = r.nextFloat() * 1000f;
            ALPHA[i] = big ? 200 + r.nextInt(55) : 110 + r.nextInt(80);
        }
    }

    private final Screen parent;
    private int tab = 0;

    public GlowConfigScreen(Screen parent) {
        super(Component.literal("Glow Effects"));
        this.parent = parent;
    }

    private GlowConfig.Fx fx() {
        GlowConfig c = GlowConfig.get();
        return switch (tab) {
            case 0 -> c.hit;
            case 1 -> c.mace;
            case 2 -> c.totem;
            default -> c.block;
        };
    }

    @Override
    protected void init() {
        GlowConfig c = GlowConfig.get();
        GlowConfig.Fx f = fx();

        int tw = 100, gap = 6;
        int total = TABS.length * tw + (TABS.length - 1) * gap;
        int tx = this.width / 2 - total / 2;
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            addRenderableWidget(new IceButton(tx + i * (tw + gap), 28, tw, 22,
                    Component.literal(TABS[i]), b -> { tab = idx; rebuildWidgets(); }, i == tab));
        }

        int lx = this.width / 2 - 215, rx = this.width / 2 + 5;
        int w = 210, h = 22, step = 26, y = 74;

        // links: An/Aus + Farbe
        addRenderableWidget(new IceToggle(lx, y, w, h, "Effekt aktiv", () -> f.enabled, v -> f.enabled = v));
        addRenderableWidget(new IceSlider(lx, y + step, w, h, "Rot", 0, 255, "%.0f", 0xFFFF7B7B, () -> (float) f.r, v -> f.r = Math.round(v)));
        addRenderableWidget(new IceSlider(lx, y + step * 2, w, h, "Grün", 0, 255, "%.0f", 0xFF7BFFA6, () -> (float) f.g, v -> f.g = Math.round(v)));
        addRenderableWidget(new IceSlider(lx, y + step * 3, w, h, "Blau", 0, 255, "%.0f", 0xFF7BB8FF, () -> (float) f.b, v -> f.b = Math.round(v)));

        // rechts: Eigenschaften
        int ry = y;
        if (tab != 3) {
            String label = tab == 0 ? "Reichweite" : "Ring-Radius";
            float max = tab == 0 ? 4f : 8f;
            addRenderableWidget(new IceSlider(rx, ry, w, h, label, 0.5f, max, "%.1f", ACCENT, () -> f.size, v -> f.size = v));
            ry += step;
        }
        if (tab == 0) {
            addRenderableWidget(new IceSlider(rx, ry, w, h, "Abstand (Rüstung)", 0f, 0.3f, "%.2f", ACCENT, () -> f.offset, v -> f.offset = v));
            ry += step;
        }
        addRenderableWidget(new IceSlider(rx, ry, w, h, "Breite", 0.2f, 3, "%.2f", ACCENT, () -> f.width, v -> f.width = v));
        addRenderableWidget(new IceSlider(rx, ry + step, w, h, "Dauer (s)", 0.1f, 2, "%.2f", ACCENT, () -> f.seconds, v -> f.seconds = v));
        addRenderableWidget(new IceSlider(rx, ry + step * 2, w, h, "Dichte", 0.3f, 3, "%.2f", ACCENT, () -> f.density, v -> f.density = v));
        if (tab == 2) {
            addRenderableWidget(new IceToggle(rx, ry + step * 3, w, h, "Auch eigene Totems", () -> c.totemIncludeSelf, v -> c.totemIncludeSelf = v));
        }

        addRenderableWidget(new IceButton(this.width / 2 - 100, this.height - 28, 200, 20,
                Component.literal("Fertig"), b -> onClose(), false));
    }

    /** Das normale Menue-Hintergrundbild samt Unschaerfe wird bewusst nicht gezeichnet. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
    }

    private void drawWinterBackground(GuiGraphics g) {
        g.fillGradient(0, 0, this.width, this.height, 0xFF071226, 0xFF1D4F7A);

        double t = System.currentTimeMillis() / 1000.0;
        for (int i = 0; i < FLAKES; i++) {
            double y = ((t * SPEED[i] + OFF[i]) % (this.height + 10)) - 5;
            double x = FX[i] * this.width + Math.sin(t * 0.8 + PHASE[i]) * 8;
            int xi = (int) x, yi = (int) y;
            g.fill(xi, yi, xi + SIZE[i], yi + SIZE[i], (ALPHA[i] << 24) | 0xFFFFFF);
        }

        // Frost am unteren Rand
        g.fillGradient(0, this.height - 50, this.width, this.height, 0x00BFE8FF, 0x44DFF4FF);

        // Panel mit weichem Schatten
        int px = this.width / 2 - 225, py = 6, pw = 450, ph = this.height - 40;
        for (int i = 5; i >= 1; i--) {
            g.fill(px - i, py - i, px + pw + i, py + ph + i, 0x14000000);
        }
        g.fill(px, py, px + pw, py + ph, 0xB00A1B33);
        g.fillGradient(px, py, px + pw, py + 40, 0x4458C8FF, 0x00000000);
        int bc = 0xFF5FB4E6;
        g.fill(px, py, px + pw, py + 1, ACCENT);
        g.fill(px, py + ph - 1, px + pw, py + ph, bc);
        g.fill(px, py, px + 1, py + ph, bc);
        g.fill(px + pw - 1, py, px + pw, py + ph, bc);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        drawWinterBackground(g);
        super.render(g, mouseX, mouseY, partialTick);

        g.drawCenteredString(this.font, "G L O W   E F F E C T S", this.width / 2, 12, 0xFFEAF8FF);

        int lx = this.width / 2 - 215, rx = this.width / 2 + 5;
        g.drawString(this.font, "FARBE", lx, 62, 0xFF7FB8E0);
        g.drawString(this.font, "EIGENSCHAFTEN", rx, 62, 0xFF7FB8E0);

        // Farbvorschau mit Hex-Code
        int py = 74 + 4 * 26;
        int rgb = fx().rgb();
        g.fill(lx, py, lx + 210, py + 20, ACCENT);
        g.fill(lx + 1, py + 1, lx + 209, py + 19, 0xFF000000 | rgb);
        int lum = (fx().r * 3 + fx().g * 6 + fx().b) / 10;
        String hex = String.format("#%06X", rgb);
        g.drawCenteredString(this.font, hex, lx + 105, py + 6, lum > 140 ? 0xFF0A1B33 : 0xFFFFFFFF);

        // Hinweis unten im Panel
        g.drawCenteredString(this.font, "K  Menü     J  Effekte testen", this.width / 2, this.height - 34 - 14, 0xFF7FA8C9);
    }

    @Override
    public void onClose() {
        GlowConfig.save();
        this.minecraft.setScreen(parent);
    }

    // ------------------------------------------------------------------ Widgets

    private static void glass(GuiGraphics g, int x, int y, int w, int h, int top, int bottom, int border) {
        g.fillGradient(x, y, x + w, y + h, top, bottom);
        g.fill(x, y, x + w, y + 1, border);
        g.fill(x, y + h - 1, x + w, y + h, border);
        g.fill(x, y, x + 1, y + h, border);
        g.fill(x + w - 1, y, x + w, y + h, border);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, 0x22FFFFFF);
    }

    private static class IceButton extends Button {
        private final boolean selected;

        IceButton(int x, int y, int w, int h, Component msg, Button.OnPress press, boolean selected) {
            super(x, y, w, h, msg, press, DEFAULT_NARRATION);
            this.selected = selected;
        }

        @Override
        public void renderContents(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean hov = this.isHoveredOrFocused();
            int top = selected ? 0xFF3A86BD : hov ? 0xFF2A6396 : 0xFF1B4770;
            int bot = selected ? 0xFF1F5E91 : hov ? 0xFF1B4B78 : 0xFF11304F;
            int border = selected ? ACCENT : hov ? 0xFF8FD0F5 : 0xFF4A8DBF;
            glass(g, getX(), getY(), getWidth(), getHeight(), top, bot, border);
            Font font = Minecraft.getInstance().font;
            g.drawCenteredString(font, getMessage(), getX() + getWidth() / 2, getY() + (getHeight() - 8) / 2, 0xFFFFFFFF);
        }
    }

    private static class IceToggle extends Button {
        private final String label;
        private final Supplier<Boolean> state;

        IceToggle(int x, int y, int w, int h, String label, Supplier<Boolean> state, Consumer<Boolean> set) {
            super(x, y, w, h, Component.literal(label), b -> set.accept(!state.get()), DEFAULT_NARRATION);
            this.label = label;
            this.state = state;
        }

        @Override
        public void renderContents(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean on = state.get();
            boolean hov = this.isHoveredOrFocused();
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            glass(g, x, y, w, h, hov ? 0xFF1F4A75 : 0xFF153B5F, 0xFF0F2C49, hov ? 0xFF8FD0F5 : 0xFF3F7FB0);
            Font font = Minecraft.getInstance().font;
            g.drawString(font, label, x + 8, y + (h - 8) / 2, 0xFFD6EEFF);
            int pw = 28, ph = 12;
            int px = x + w - pw - 8, py = y + (h - ph) / 2;
            g.fill(px, py, px + pw, py + ph, on ? 0xFF3DB8FF : 0xFF2A4258);
            int kx = on ? px + pw - ph + 1 : px + 1;
            g.fill(kx, py + 1, kx + ph - 2, py + ph - 1, 0xFFFFFFFF);
        }
    }

    private static class IceSlider extends AbstractSliderButton {
        private final String label, fmt;
        private final float min, max;
        private final int accent;
        private final Consumer<Float> set;

        IceSlider(int x, int y, int w, int h, String label, float min, float max, String fmt, int accent,
                  Supplier<Float> get, Consumer<Float> set) {
            super(x, y, w, h, Component.empty(), Math.max(0f, Math.min(1f, (get.get() - min) / (max - min))));
            this.label = label; this.fmt = fmt; this.min = min; this.max = max;
            this.accent = accent; this.set = set;
            updateMessage();
        }

        private float current() {
            return min + (float) this.value * (max - min);
        }

        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean hov = this.isHoveredOrFocused();
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            glass(g, x, y, w, h, hov ? 0xFF16406A : 0xFF10355A, 0xFF0B2640, hov ? 0xFF8FD0F5 : 0xFF3F7FB0);
            Font font = Minecraft.getInstance().font;

            g.drawString(font, label, x + 8, y + 3, 0xFFD6EEFF);
            String v = String.format(fmt, current());
            g.drawString(font, v, x + w - 8 - font.width(v), y + 3, accent);

            int tx = x + 8, tw = w - 16, ty = y + h - 7;
            g.fill(tx, ty, tx + tw, ty + 3, 0xFF1B3856);
            int fw = (int) (tw * this.value);
            g.fill(tx, ty, tx + fw, ty + 3, accent);
            int hx = tx + fw - 2;
            g.fill(hx, ty - 3, hx + 4, ty + 6, 0xFFFFFFFF);
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(label + ": " + String.format(fmt, current())));
        }

        @Override
        protected void applyValue() {
            set.accept(current());
        }
    }
}
