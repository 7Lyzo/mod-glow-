package de.glowmod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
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

    // Layout: links eine schmale Leiste mit den Reitern, rechts eine einzelne Spalte mit Einstellungen
    private int panelX, panelY, panelW = 330, panelH;
    private int railX, railW = 106, ctrlX, ctrlW;
    private final List<Object[]> headers = new ArrayList<>(); // {Text, y}
    private int swatchY = -1;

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

        headers.clear();
        swatchY = -1;
        panelW = 330;
        panelX = this.width / 2 - panelW / 2;
        panelY = 4;
        panelH = this.height - 8;
        railX = panelX + 10;
        ctrlX = panelX + 126;
        ctrlW = panelW - 126 - 10;

        // linke Leiste: Reiter untereinander, unten "Fertig"
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            addRenderableWidget(new StyledButton(railX, 30 + i * 26, railW, 22,
                    Component.literal(TABS[i]), b -> { tab = idx; rebuildWidgets(); }, i == tab));
        }
        addRenderableWidget(new StyledButton(railX, panelY + panelH - 30, railW, 22,
                Component.literal("Fertig"), b -> onClose(), false));

        int y = 28;
        if (tab == DESIGN_TAB) {
            headers.add(new Object[]{"MENÜ-DESIGN", y});
            y += 12;
            for (int i = 0; i < GlowThemes.ALL.size(); i++) {
                final GlowThemes.Theme t = GlowThemes.ALL.get(i);
                addRenderableWidget(new ThemeCard(ctrlX, y + i * 24, ctrlW, 22,
                        t, t.id.equals(th.id),
                        b -> { c.theme = t.id; GlowConfig.save(); rebuildWidgets(); }));
            }
            return;
        }

        final int h = 18, step = 20;
        int acc = th.accent;

        // Allgemein
        addRenderableWidget(new StyledToggle(ctrlX, y, ctrlW, h, "Effekt aktiv", () -> f.enabled, v -> f.enabled = v));
        y += step;
        if (tab == 2) {
            addRenderableWidget(new StyledToggle(ctrlX, y, ctrlW, h, "Auch eigene Totems", () -> c.totemIncludeSelf, v -> c.totemIncludeSelf = v));
            y += step;
        }
        y += 4;

        // Farbe
        headers.add(new Object[]{"FARBE", y});
        swatchY = y;
        y += 12;
        addRenderableWidget(new StyledSlider(ctrlX, y, ctrlW, h, "Rot", 0, 255, "%.0f", 0xFFFF7B7B, () -> (float) f.r, v -> f.r = Math.round(v)));
        y += step;
        addRenderableWidget(new StyledSlider(ctrlX, y, ctrlW, h, "Grün", 0, 255, "%.0f", 0xFF7BFFA6, () -> (float) f.g, v -> f.g = Math.round(v)));
        y += step;
        addRenderableWidget(new StyledSlider(ctrlX, y, ctrlW, h, "Blau", 0, 255, "%.0f", 0xFF7BB8FF, () -> (float) f.b, v -> f.b = Math.round(v)));
        y += step + 4;

        // Form
        headers.add(new Object[]{"FORM", y});
        y += 12;
        boolean reach = tab == 0 || tab == 3;
        String sizeLabel = reach ? "Reichweite" : tab == 2 ? "Größe" : "Ring-Radius";
        float sizeMin = reach ? 0.2f : tab == 2 ? 0.3f : 0.5f;
        float sizeMax = tab == 1 ? 8f : 3f;
        addRenderableWidget(new StyledSlider(ctrlX, y, ctrlW, h, sizeLabel, sizeMin, sizeMax, "%.1f", acc, () -> f.size, v -> f.size = v));
        y += step;
        if (tab == 0) {
            addRenderableWidget(new StyledSlider(ctrlX, y, ctrlW, h, "Abstand (Rüstung)", 0f, 0.3f, "%.2f", acc, () -> f.offset, v -> f.offset = v));
            y += step;
        }
        addRenderableWidget(new StyledSlider(ctrlX, y, ctrlW, h, "Breite", 0.2f, 3, "%.2f", acc, () -> f.width, v -> f.width = v));
        y += step + 4;

        // Animation
        headers.add(new Object[]{"ANIMATION", y});
        y += 12;
        addRenderableWidget(new StyledSlider(ctrlX, y, ctrlW, h, "Dauer (s)", 0.1f, 2, "%.2f", acc, () -> f.seconds, v -> f.seconds = v));
        y += step;
        addRenderableWidget(new StyledSlider(ctrlX, y, ctrlW, h, "Qualität", 0.5f, 3, "%.2f", acc, () -> f.density, v -> f.density = v));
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
        int px = panelX, py = panelY, pw = panelW, ph = panelH;
        for (int i = 5; i >= 1; i--) {
            g.fill(px - i, py - i, px + pw + i, py + ph + i, 0x14000000);
        }
        g.fill(px, py, px + pw, py + ph, th.panel);
        g.fillGradient(px, py, px + pw, py + 40, GlowThemes.withAlpha(th.accent, 0x44), 0x00000000);
        g.fill(px, py, px + pw, py + 1, th.accent);
        g.fill(px, py + ph - 1, px + pw, py + ph, th.border);
        g.fill(px, py, px + 1, py + ph, th.border);
        g.fill(px + pw - 1, py, px + pw, py + ph, th.border);

        // Trennlinie zwischen Reitern und Einstellungen
        g.fill(px + 118, py + 24, px + 119, py + ph - 8, GlowThemes.withAlpha(th.border, 0x88));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        GlowThemes.Theme th = GlowThemes.current();
        drawThemeBackground(g, th);
        super.render(g, mouseX, mouseY, partialTick);

        g.drawCenteredString(this.font, "G L O W   E F F E C T S", this.width / 2, panelY + 8, th.title);

        for (Object[] hd : headers) {
            g.drawString(this.font, (String) hd[0], ctrlX, (Integer) hd[1], th.muted);
        }

        // Farbvorschau rechts neben der Ueberschrift "FARBE"
        if (swatchY >= 0 && tab != DESIGN_TAB) {
            int rgb = fx().rgb();
            int bw = 30;
            int bx = ctrlX + ctrlW - bw;
            g.fill(bx - 1, swatchY - 1, bx + bw + 1, swatchY + 10, th.accent);
            g.fill(bx, swatchY, bx + bw, swatchY + 9, 0xFF000000 | rgb);
            String hex = String.format("#%06X", rgb);
            g.drawString(this.font, hex, bx - 6 - this.font.width(hex), swatchY, th.muted);
        }

        // Tastenhinweis unten in der linken Leiste
        int hy = panelY + panelH - 30 - 26;
        g.drawString(this.font, "K  Menü", railX + 2, hy, th.muted);
        g.drawString(this.font, "J  Testen", railX + 2, hy + 11, th.muted);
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
            int pw = 26, ph = 10;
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

            g.drawString(font, label, x + 8, y + 2, th.text);
            String v = String.format(fmt, current());
            g.drawString(font, v, x + w - 8 - font.width(v), y + 2, accent);

            int tx = x + 8, tw = w - 16, ty = y + h - 6;
            g.fill(tx, ty, tx + tw, ty + 2, GlowThemes.sliderTrack(th));
            int fw = (int) (tw * this.value);
            g.fill(tx, ty, tx + fw, ty + 2, accent);
            int hx = tx + fw - 2;
            g.fill(hx, ty - 2, hx + 4, ty + 5, 0xFFFFFFFF);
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

    /** Zeile fuer ein Menue-Design: kleine Block-Vorschau links, Name rechts. */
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
                    GlowThemes.btnTop(cur, hov, selected), GlowThemes.btnBottom(cur, hov, selected),
                    GlowThemes.btnBorder(cur, hov, selected));

            // Vorschau 32x16 (zwei 16x16-Bloecke mit Pixelgroesse 1)
            int ox = x + 4, oy = y + (h - 16) / 2;
            if (theme.bgMode == GlowThemes.GRADIENT) {
                g.fillGradient(ox, oy, ox + 32, oy + 16, theme.gradTop, theme.gradBot);
                g.fill(ox + 5, oy + 3, ox + 7, oy + 5, 0xFFFFFFFF);
                g.fill(ox + 17, oy + 9, ox + 19, oy + 11, 0xFFFFFFFF);
                g.fill(ox + 26, oy + 4, ox + 28, oy + 6, 0xFFFFFFFF);
            } else {
                GlowThemes.drawTile(g, theme, ox, oy, 1);
                GlowThemes.drawTile(g, theme, ox + 16, oy, 1);
            }
            g.fill(ox - 1, oy - 1, ox + 33, oy, theme.border);
            g.fill(ox - 1, oy + 16, ox + 33, oy + 17, theme.border);
            g.fill(ox - 1, oy, ox, oy + 16, theme.border);
            g.fill(ox + 32, oy, ox + 33, oy + 16, theme.border);

            Font font = Minecraft.getInstance().font;
            g.drawString(font, theme.name, x + 44, y + (h - 8) / 2, selected ? cur.accent : cur.text);
            if (selected) {
                g.fill(x + w - 10, y + 7, x + w - 6, y + h - 7, cur.accent);
            }
        }
    }
}
