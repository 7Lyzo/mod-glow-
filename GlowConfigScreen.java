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

    private static final String[] TABS = {"Treffer", "Mace", "Totem", "Block", "Design"};
    private static final int DESIGN_TAB = 4;

    // Hintergrund-Partikel (viereckige Punkte: Schnee, Glut, Sand, Blüten ...)
    private static final int FLAKES = 160;
    private static final float[] FX = new float[FLAKES];
    private static final float[] SPEED = new float[FLAKES];
    private static final float[] PHASE = new float[FLAKES];
    private static final float[] OFF = new float[FLAKES];
    private static final int[] SIZE = new int[FLAKES];
    private static final int[] ALPHA = new int[FLAKES];
    private static final int[] CI = new int[FLAKES];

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
            CI[i] = r.nextInt(8);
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
        GlowThemes.Theme th = GlowThemes.current();

        int tw = 82, gap = 6;
        int total = TABS.length * tw + (TABS.length - 1) * gap;
        int tx = this.width / 2 - total / 2;
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            addRenderableWidget(new StyledButton(tx + i * (tw + gap), 28, tw, 22,
                    Component.literal(TABS[i]), b -> { tab = idx; rebuildWidgets(); }, i == tab));
        }

        if (tab == DESIGN_TAB) {
            int cw = 98, ch = 60, cg = 8, cols = 4;
            int gx = this.width / 2 - (cols * cw + (cols - 1) * cg) / 2;
            int gy = 74;
            for (int i = 0; i < GlowThemes.ALL.size(); i++) {
                final GlowThemes.Theme t = GlowThemes.ALL.get(i);
                int col = i % cols, row = i / cols;
                addRenderableWidget(new ThemeCard(gx + col * (cw + cg), gy + row * (ch + cg), cw, ch,
                        t, t.id.equals(th.id),
                        b -> { c.theme = t.id; GlowConfig.save(); rebuildWidgets(); }));
            }
        } else {
            int lx = this.width / 2 - 215, rx = this.width / 2 + 5;
            int w = 210, h = 22, step = 26, y = 74;

            // links: An/Aus + Farbe
            addRenderableWidget(new StyledToggle(lx, y, w, h, "Effekt aktiv", () -> f.enabled, v -> f.enabled = v));
            addRenderableWidget(new StyledSlider(lx, y + step, w, h, "Rot", 0, 255, "%.0f", 0xFFFF7B7B, () -> (float) f.r, v -> f.r = Math.round(v)));
            addRenderableWidget(new StyledSlider(lx, y + step * 2, w, h, "Grün", 0, 255, "%.0f", 0xFF7BFFA6, () -> (float) f.g, v -> f.g = Math.round(v)));
            addRenderableWidget(new StyledSlider(lx, y + step * 3, w, h, "Blau", 0, 255, "%.0f", 0xFF7BB8FF, () -> (float) f.b, v -> f.b = Math.round(v)));

            // rechts: Eigenschaften
            int ry = y;
            int acc = th.accent;
            {
                boolean reach = tab == 0 || tab == 3;
                String label = reach ? "Reichweite" : tab == 2 ? "Größe" : "Ring-Radius";
                float min = reach ? 0.2f : tab == 2 ? 0.3f : 0.5f;
                float max = tab == 1 ? 8f : 3f;
                addRenderableWidget(new StyledSlider(rx, ry, w, h, label, min, max, "%.1f", acc, () -> f.size, v -> f.size = v));
                ry += step;
            }
            if (tab == 0) {
                addRenderableWidget(new StyledSlider(rx, ry, w, h, "Abstand (Rüstung)", 0f, 0.3f, "%.2f", acc, () -> f.offset, v -> f.offset = v));
                ry += step;
            }
            addRenderableWidget(new StyledSlider(rx, ry, w, h, "Breite", 0.2f, 3, "%.2f", acc, () -> f.width, v -> f.width = v));
            addRenderableWidget(new StyledSlider(rx, ry + step, w, h, "Dauer (s)", 0.1f, 2, "%.2f", acc, () -> f.seconds, v -> f.seconds = v));
            addRenderableWidget(new StyledSlider(rx, ry + step * 2, w, h, "Qualität", 0.5f, 3, "%.2f", acc, () -> f.density, v -> f.density = v));
            if (tab == 2) {
                addRenderableWidget(new StyledToggle(rx, ry + step * 3, w, h, "Auch eigene Totems", () -> c.totemIncludeSelf, v -> c.totemIncludeSelf = v));
            }
        }

        addRenderableWidget(new StyledButton(this.width / 2 - 100, this.height - 28, 200, 20,
                Component.literal("Fertig"), b -> onClose(), false));
    }

    /** Das normale Menue-Hintergrundbild samt Unschaerfe wird bewusst nicht gezeichnet. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
    }

    private void drawThemeBackground(GuiGraphics g, GlowThemes.Theme th) {
        if (th.bgMode == GlowThemes.GRADIENT) {
            g.fillGradient(0, 0, this.width, this.height, th.gradTop, th.gradBot);
        } else {
            int px = Math.max(2, Math.round(this.height / 54f));
            int ts = px * 16;
            for (int ty = 0; ty < this.height; ty += ts) {
                for (int tx = 0; tx < this.width; tx += ts) {
                    GlowThemes.drawTile(g, th, tx, ty, px);
                }
            }
            g.fillGradient(0, 0, this.width, this.height, 0x77000000, 0xAA000000); // Lesbarkeit
        }

        // Partikel je Design
        if (th.particleMode != GlowThemes.P_NONE) {
            double t = System.currentTimeMillis() / 1000.0;
            int n = Math.min(FLAKES, th.particleCount);
            for (int i = 0; i < n; i++) {
                double x, y;
                switch (th.particleMode) {
                    case GlowThemes.P_RISE -> {
                        y = (this.height + 5) - ((t * SPEED[i] * 0.8 + OFF[i]) % (this.height + 10));
                        x = FX[i] * this.width + Math.sin(t * 0.9 + PHASE[i]) * 6;
                    }
                    case GlowThemes.P_DRIFT -> {
                        x = ((t * SPEED[i] * 1.6 + OFF[i]) % (this.width + 10)) - 5;
                        y = FX[i] * this.height + Math.sin(t * 1.3 + PHASE[i]) * 5;
                    }
                    default -> {
                        y = ((t * SPEED[i] + OFF[i]) % (this.height + 10)) - 5;
                        x = FX[i] * this.width + Math.sin(t * 0.8 + PHASE[i]) * 8;
                    }
                }
                int col = th.particleColors[CI[i] % th.particleColors.length] & 0xFFFFFF;
                int xi = (int) x, yi = (int) y;
                g.fill(xi, yi, xi + SIZE[i], yi + SIZE[i], (ALPHA[i] << 24) | col);
            }
        }

        // Panel mit weichem Schatten
        int px = this.width / 2 - 225, py = 6, pw = 450, ph = this.height - 40;
        for (int i = 5; i >= 1; i--) {
            g.fill(px - i, py - i, px + pw + i, py + ph + i, 0x14000000);
        }
        g.fill(px, py, px + pw, py + ph, th.panel);
        g.fillGradient(px, py, px + pw, py + 40, GlowThemes.withAlpha(th.accent, 0x44), 0x00000000);
        g.fill(px, py, px + pw, py + 1, th.accent);
        g.fill(px, py + ph - 1, px + pw, py + ph, th.border);
        g.fill(px, py, px + 1, py + ph, th.border);
        g.fill(px + pw - 1, py, px + pw, py + ph, th.border);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        GlowThemes.Theme th = GlowThemes.current();
        drawThemeBackground(g, th);
        super.render(g, mouseX, mouseY, partialTick);

        g.drawCenteredString(this.font, "G L O W   E F F E C T S", this.width / 2, 12, th.title);

        int lx = this.width / 2 - 215, rx = this.width / 2 + 5;
        if (tab == DESIGN_TAB) {
            g.drawCenteredString(this.font, "MENÜ-DESIGN WÄHLEN", this.width / 2, 62, th.muted);
        } else {
            g.drawString(this.font, "FARBE", lx, 62, th.muted);
            g.drawString(this.font, "EIGENSCHAFTEN", rx, 62, th.muted);

            // Farbvorschau mit Hex-Code
            int py = 74 + 4 * 26;
            int rgb = fx().rgb();
            g.fill(lx, py, lx + 210, py + 20, th.accent);
            g.fill(lx + 1, py + 1, lx + 209, py + 19, 0xFF000000 | rgb);
            int lum = (fx().r * 3 + fx().g * 6 + fx().b) / 10;
            String hex = String.format("#%06X", rgb);
            g.drawCenteredString(this.font, hex, lx + 105, py + 6, lum > 140 ? 0xFF0A1B33 : 0xFFFFFFFF);
        }

        g.drawCenteredString(this.font, "K  Menü     J  Effekte testen", this.width / 2, this.height - 34 - 14, th.muted);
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

    private static class StyledButton extends Button {
        private final boolean selected;

        StyledButton(int x, int y, int w, int h, Component msg, Button.OnPress press, boolean selected) {
            super(x, y, w, h, msg, press, DEFAULT_NARRATION);
            this.selected = selected;
        }

        @Override
        public void renderContents(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            GlowThemes.Theme th = GlowThemes.current();
            boolean hov = this.isHoveredOrFocused();
            glass(g, getX(), getY(), getWidth(), getHeight(),
                    GlowThemes.btnTop(th, hov, selected), GlowThemes.btnBottom(th, hov, selected),
                    GlowThemes.btnBorder(th, hov, selected));
            Font font = Minecraft.getInstance().font;
            g.drawCenteredString(font, getMessage(), getX() + getWidth() / 2, getY() + (getHeight() - 8) / 2, 0xFFFFFFFF);
        }
    }

    private static class StyledToggle extends Button {
        private final String label;
        private final Supplier<Boolean> state;

        StyledToggle(int x, int y, int w, int h, String label, Supplier<Boolean> state, Consumer<Boolean> set) {
            super(x, y, w, h, Component.literal(label), b -> set.accept(!state.get()), DEFAULT_NARRATION);
            this.label = label;
            this.state = state;
        }

        @Override
        public void renderContents(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            GlowThemes.Theme th = GlowThemes.current();
            boolean on = state.get();
            boolean hov = this.isHoveredOrFocused();
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            glass(g, x, y, w, h,
                    GlowThemes.mix(th.base, 0xFF000000, hov ? 0.05f : 0.15f),
                    GlowThemes.mix(th.base, 0xFF000000, 0.40f),
                    GlowThemes.btnBorder(th, hov, false));
            Font font = Minecraft.getInstance().font;
            g.drawString(font, label, x + 8, y + (h - 8) / 2, th.text);
            int pw = 28, ph = 12;
            int px = x + w - pw - 8, py = y + (h - ph) / 2;
            g.fill(px, py, px + pw, py + ph, on ? th.accent : GlowThemes.mix(th.base, 0xFF000000, 0.35f));
            int kx = on ? px + pw - ph + 1 : px + 1;
            g.fill(kx, py + 1, kx + ph - 2, py + ph - 1, 0xFFFFFFFF);
        }
    }

    private static class StyledSlider extends AbstractSliderButton {
        private final String label, fmt;
        private final float min, max;
        private final int accent;
        private final Consumer<Float> set;

        StyledSlider(int x, int y, int w, int h, String label, float min, float max, String fmt, int accent,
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
            GlowThemes.Theme th = GlowThemes.current();
            boolean hov = this.isHoveredOrFocused();
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            glass(g, x, y, w, h,
                    GlowThemes.mix(th.base, 0xFF000000, hov ? 0.05f : 0.15f),
                    GlowThemes.mix(th.base, 0xFF000000, 0.45f),
                    GlowThemes.btnBorder(th, hov, false));
            Font font = Minecraft.getInstance().font;

            g.drawString(font, label, x + 8, y + 3, th.text);
            String v = String.format(fmt, current());
            g.drawString(font, v, x + w - 8 - font.width(v), y + 3, accent);

            int tx = x + 8, tw = w - 16, ty = y + h - 7;
            g.fill(tx, ty, tx + tw, ty + 3, GlowThemes.sliderTrack(th));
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

    /** Auswahlkarte fuer ein Menue-Design mit Block-Vorschau. */
    private static class ThemeCard extends Button {
        private final GlowThemes.Theme theme;
        private final boolean selected;

        ThemeCard(int x, int y, int w, int h, GlowThemes.Theme theme, boolean selected, Button.OnPress press) {
            super(x, y, w, h, Component.literal(theme.name), press, DEFAULT_NARRATION);
            this.theme = theme;
            this.selected = selected;
        }

        @Override
        public void renderContents(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            GlowThemes.Theme cur = GlowThemes.current();
            boolean hov = this.isHoveredOrFocused();
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            glass(g, x, y, w, h,
                    GlowThemes.btnTop(cur, hov, false), GlowThemes.btnBottom(cur, hov, false),
                    selected ? cur.accent : GlowThemes.btnBorder(cur, hov, false));
            if (selected) {
                g.fill(x + 1, y + 1, x + w - 1, y + 3, cur.accent);
            }

            // Vorschau 64x32 (zwei 16x16-Bloecke mit Pixelgroesse 2)
            int pxw = 64, pxh = 32;
            int ox = x + (w - pxw) / 2, oy = y + 7;
            if (theme.bgMode == GlowThemes.GRADIENT) {
                g.fillGradient(ox, oy, ox + pxw, oy + pxh, theme.gradTop, theme.gradBot);
                int[][] dots = {{6, 5}, {20, 14}, {34, 7}, {48, 20}, {56, 9}, {12, 24}, {40, 26}};
                for (int[] d : dots) g.fill(ox + d[0], oy + d[1], ox + d[0] + 2, oy + d[1] + 2, 0xFFFFFFFF);
            } else {
                GlowThemes.drawTile(g, theme, ox, oy, 2);
                GlowThemes.drawTile(g, theme, ox + 32, oy, 2);
            }
            g.fill(ox - 1, oy - 1, ox + pxw + 1, oy, theme.border);
            g.fill(ox - 1, oy + pxh, ox + pxw + 1, oy + pxh + 1, theme.border);
            g.fill(ox - 1, oy, ox, oy + pxh, theme.border);
            g.fill(ox + pxw, oy, ox + pxw + 1, oy + pxh, theme.border);

            Font font = Minecraft.getInstance().font;
            g.drawCenteredString(font, theme.name, x + w / 2, y + h - 14, selected ? cur.accent : cur.text);
        }
    }
}
