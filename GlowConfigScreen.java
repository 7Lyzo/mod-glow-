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

/**
 * Einstellungsmenue. Aufbau von oben nach unten:
 * Reiter (Treffer, Mace, Totem, Block, Design) -> Effekt an/aus -> Farbe -> Aussehen -> Groesse und Zeit.
 */
public class GlowConfigScreen extends Screen {

    private static final String[] TABS = {"Treffer", "Mace", "Totem", "Block", "Crystal", "Cleaner"};
    private static final int CLEANER_TAB = 5;
    private static final int DESIGN_TAB = 6;

    // Farben zum schnellen Auswaehlen
    private static final int[] PRESETS = {
            0xFFFFFF, 0x8CDCFF, 0x00E6FF, 0x5AFF8C, 0xFFD700, 0xFF8C28, 0xFF4646, 0xFF78C8, 0xAA6EFF
    };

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

    // Schneeflocken-Sprites (jedes '#' ist ein Pixel)
    private static final String[] FLAKE3 = {".#.", "###", ".#."};
    private static final String[] FLAKE5 = {"..#..", "#.#.#", ".###.", "#.#.#", "..#.."};
    private static final String[] FLAKE7 = {"#..#..#", ".#.#.#.", "..###..", "#######", "..###..", ".#.#.#.", "#..#..#"};

    private static void drawFlake(GuiGraphics g, String[] sprite, int x, int y, int argb) {
        for (int r = 0; r < sprite.length; r++) {
            for (int c = 0; c < sprite[r].length(); c++) {
                if (sprite[r].charAt(c) == '#') g.fill(x + c, y + r, x + c + 1, y + r + 1, argb);
            }
        }
    }

    private final Screen parent;
    private int tab = 0;

    private int panelX, panelY, panelW = 300, panelH;
    private int cx, cw;                                       // Inhaltsbereich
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
            case 3 -> c.block;
            default -> c.crystal;
        };
    }

    @Override
    protected void init() {
        GlowConfig c = GlowConfig.get();
        GlowConfig.Fx f = fx();
        GlowThemes.Theme th = GlowThemes.current();

        headers.clear();
        swatchY = -1;
        panelW = 300;
        panelX = this.width / 2 - panelW / 2;
        panelY = 4;
        panelH = this.height - 8;
        cx = panelX + 10;
        cw = panelW - 20;

        // oben rechts: Fertig
        addRenderableWidget(new StyledButton(panelX + panelW - 66, panelY + 5, 56, 14,
                Component.literal("Fertig"), b -> onClose(), false));

        // oben in der Mitte: Hauptschalter der ganzen Mod
        addRenderableWidget(new StyledButton(panelX + 90, panelY + 5, 84, 14,
                Component.literal(c.modEnabled ? "Mod: AN" : "Mod: AUS"),
                b -> { c.modEnabled = !c.modEnabled; GlowConfig.save(); rebuildWidgets(); }, c.modEnabled));

        // oben rechts neben Fertig: Menue-Design
        addRenderableWidget(new StyledButton(panelX + panelW - 66 - 54, panelY + 5, 50, 14,
                Component.literal("Design"), b -> { tab = DESIGN_TAB; rebuildWidgets(); }, tab == DESIGN_TAB));

        // Reiter in einer Zeile
        int tabW = 44, tabGap = (cw - TABS.length * tabW) / (TABS.length - 1);
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            addRenderableWidget(new StyledButton(cx + i * (tabW + tabGap), 24, tabW, 20,
                    Component.literal(TABS[i]), b -> { tab = idx; rebuildWidgets(); }, i == tab));
        }

        int y = 50;
        if (tab == DESIGN_TAB) {
            headers.add(new Object[]{"MENÜ-DESIGN WÄHLEN", y});
            y += 12;
            for (int i = 0; i < GlowThemes.ALL.size(); i++) {
                final GlowThemes.Theme t = GlowThemes.ALL.get(i);
                addRenderableWidget(new ThemeCard(cx, y + i * 24, cw, 22,
                        t, t.id.equals(th.id),
                        b -> { c.theme = t.id; GlowConfig.save(); rebuildWidgets(); }));
            }
            return;
        }

        if (tab == CLEANER_TAB) {
            headers.add(new Object[]{"CLEANER HIT (NUR OPTIK)", y});
            y += 12;
            addRenderableWidget(new StyledToggle(cx, y, cw, 18, "Cleaner Hit aktiv", () -> c.cleanerHit, v -> c.cleanerHit = v));
            y += 22;
            addRenderableWidget(new StyledToggle(cx, y, cw, 18, "Hand bleibt oben (kein Absenken)", () -> c.cleanerKeepHand, v -> c.cleanerKeepHand = v));
            y += 22;
            addRenderableWidget(new StyledSlider(cx, y, cw, 18, "Schwung-Tempo", 1.0f, 3.0f, "%.2f", th.accent, () -> c.cleanerSpeed, v -> c.cleanerSpeed = v));
            y += 22;
            addRenderableWidget(new StyledSlider(cx, y, cw, 18, "Schwung zur Mitte", 0.3f, 2.0f, "%.2f", th.accent, () -> c.cleanerPush, v -> c.cleanerPush = v));
            return;
        }

        final int h = 18, step = 20;
        int acc = th.accent;

        // ---- Effekt an/aus
        if (tab == 2) {
            int half = (cw - 4) / 2;
            addRenderableWidget(new StyledToggle(cx, y, half, h, "Aktiv", () -> f.enabled, v -> f.enabled = v));
            addRenderableWidget(new StyledToggle(cx + half + 4, y, half, h, "Eigene Totems", () -> c.totemIncludeSelf, v -> c.totemIncludeSelf = v));
        } else {
            addRenderableWidget(new StyledToggle(cx, y, cw, h, "Effekt aktiv", () -> f.enabled, v -> f.enabled = v));
        }
        y += step + 4;

        // ---- Farbe: schnelle Auswahl + Feineinstellung
        headers.add(new Object[]{"FARBE", y});
        swatchY = y;
        y += 12;
        int sw = 27, sg = 4;
        int sx = cx + (cw - (PRESETS.length * sw + (PRESETS.length - 1) * sg)) / 2;
        for (int i = 0; i < PRESETS.length; i++) {
            final int rgb = PRESETS[i];
            addRenderableWidget(new ColorSwatch(sx + i * (sw + sg), y, sw, 14, rgb, () -> f.rgb(),
                    b -> { f.r = (rgb >> 16) & 255; f.g = (rgb >> 8) & 255; f.b = rgb & 255; rebuildWidgets(); }));
        }
        y += 18;
        int cwid = (cw - 10) / 3;
        addRenderableWidget(new StyledSlider(cx, y, cwid, h, "R", 0, 255, "%.0f", 0xFFFF7B7B, () -> (float) f.r, v -> f.r = Math.round(v)));
        addRenderableWidget(new StyledSlider(cx + cwid + 5, y, cwid, h, "G", 0, 255, "%.0f", 0xFF7BFFA6, () -> (float) f.g, v -> f.g = Math.round(v)));
        addRenderableWidget(new StyledSlider(cx + (cwid + 5) * 2, y, cwid, h, "B", 0, 255, "%.0f", 0xFF7BB8FF, () -> (float) f.b, v -> f.b = Math.round(v)));
        y += step + 6;

        // ---- Aussehen
        headers.add(new Object[]{"AUSSEHEN", y});
        y += 12;
        addRenderableWidget(new StyledSlider(cx, y, cw, h, "Helligkeit", 0.2f, 1.5f, "%.2f", acc, () -> f.strength, v -> f.strength = v));
        y += step;
        addRenderableWidget(new StyledSlider(cx, y, cw, h, "Dicke", 0.2f, 3f, "%.1f", acc, () -> f.width, v -> f.width = v));
        y += step + 4;

        // ---- Groesse und Zeit
        headers.add(new Object[]{"GRÖSSE & ZEIT", y});
        y += 12;
        boolean waveTab = tab == 0 || tab == 3 || tab == 4;
        String sizeLabel = waveTab ? "Wellen-Reichweite (Blöcke)"
                : tab == 2 ? "Größe (Blöcke)" : "Ring-Radius (Blöcke)";
        float sizeMin = waveTab ? 0.2f : tab == 2 ? 0.3f : 0.5f;
        float sizeMax = tab == 1 ? 8f : 3f;
        addRenderableWidget(new StyledSlider(cx, y, cw, h, sizeLabel, sizeMin, sizeMax, "%.1f", acc, () -> f.size, v -> f.size = v));
        y += step;
        addRenderableWidget(new StyledSlider(cx, y, cw, h, "Dauer (Sekunden)", 0.1f, 2f, "%.2f", acc, () -> f.seconds, v -> f.seconds = v));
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
                int argb = (ALPHA[i] << 24) | col;
                if (th.particleShape == 1) {
                    String[] sprite = SIZE[i] == 2 ? FLAKE3 : (i % 7 == 0 ? FLAKE7 : FLAKE5);
                    drawFlake(g, sprite, xi, yi, argb);
                } else {
                    g.fill(xi, yi, xi + SIZE[i], yi + SIZE[i], argb);
                }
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
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        GlowThemes.Theme th = GlowThemes.current();
        drawThemeBackground(g, th);
        super.render(g, mouseX, mouseY, partialTick);

        g.drawString(this.font, "GLOW EFFECTS", cx, panelY + 9, th.title);

        for (Object[] hd : headers) {
            g.drawString(this.font, (String) hd[0], cx, (Integer) hd[1], th.muted);
        }

        // aktuelle Farbe rechts neben der Ueberschrift "FARBE"
        if (swatchY >= 0 && tab != DESIGN_TAB) {
            int rgb = fx().rgb();
            int bw = 30;
            int bx = cx + cw - bw;
            g.fill(bx - 1, swatchY - 1, bx + bw + 1, swatchY + 10, th.accent);
            g.fill(bx, swatchY, bx + bw, swatchY + 9, 0xFF000000 | rgb);
            String hex = String.format("#%06X", rgb);
            g.drawString(this.font, hex, bx - 6 - this.font.width(hex), swatchY, th.muted);
        }

        if (tab == CLEANER_TAB) {
            int ty = 50 + 12 + 22 * 3 + 18 + 12;
            String[] info = {
                    "Ändert nur, wie deine Hand beim Schlagen aussieht.",
                    "Keine Auswirkung auf Treffer, Reichweite, Schaden.",
                    "Gilt für jedes Item: Hand, Totem, Waffe ...",
                    "Bedrock-Look: Item schwingt zur Mitte nach vorn."
            };
            for (int i = 0; i < info.length; i++) {
                g.drawString(this.font, info[i], cx, ty + i * 11, th.muted);
            }
            int sy = ty + info.length * 11 + 8;
            boolean handOk = CleanerStatus.handSeen;
            boolean armOk = CleanerStatus.armSeen || CleanerStatus.swingSeen;
            g.drawString(this.font, "Status Hand-Absenken: " + (handOk ? "aktiv" : "nicht erkannt"),
                    cx, sy, handOk ? 0xFF7BFFA6 : 0xFFFF7B7B);
            g.drawString(this.font, "Status Schwung: " + (armOk ? "aktiv" : "nicht erkannt"),
                    cx, sy + 11, armOk ? 0xFF7BFFA6 : 0xFFFF7B7B);
            boolean leanOk = CleanerStatus.leanInstalled;
            g.drawString(this.font, "Status Bedrock-Schwung: " + (leanOk ? "aktiv" : "nicht erkannt"),
                    cx, sy + 22, leanOk ? 0xFF7BFFA6 : 0xFFFF7B7B);
            g.drawString(this.font, "(Prüfen, während du in einer Welt bist)", cx, sy + 33, th.muted);
        }

        g.drawCenteredString(this.font, "K  Menü öffnen      J  Effekte testen",
                this.width / 2, panelY + panelH - 11, th.muted);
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

    /** Kleines Farbfeld zum schnellen Auswaehlen. */
    private static class ColorSwatch extends Button {
        private final int rgb;
        private final Supplier<Integer> current;

        ColorSwatch(int x, int y, int w, int h, int rgb, Supplier<Integer> current, Button.OnPress press) {
            super(x, y, w, h, Component.empty(), press, DEFAULT_NARRATION);
            this.rgb = rgb;
            this.current = current;
        }

        @Override
        public void renderContents(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            GlowThemes.Theme th = GlowThemes.current();
            boolean sel = current.get() == rgb;
            boolean hov = this.isHoveredOrFocused();
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            int border = sel || hov ? th.accent : th.border;
            g.fill(x, y, x + w, y + h, border);
            int in = sel ? 2 : 1;
            g.fill(x + in, y + in, x + w - in, y + h - in, 0xFF000000 | rgb);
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

            g.drawString(font, label, x + 6, y + 2, th.text);
            String v = String.format(fmt, current());
            g.drawString(font, v, x + w - 6 - font.width(v), y + 2, accent);

            int tx = x + 6, tw = w - 12, ty = y + h - 6;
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
