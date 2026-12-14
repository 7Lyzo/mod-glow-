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
 * Einstellungsmenue mit einheitlichem Aufbau:
 * jede Einstellung ist eine Zeile gleicher Hoehe - links die Beschriftung, rechts ein gleich breites Feld.
 */
public class GlowConfigScreen extends Screen {

    private static final String[] TABS = {"Treffer", "Mace", "Totem", "Block", "Crystal", "Cleaner"};
    private static final int CLEANER_TAB = 5;
    private static final int OPTIK_TAB = 6;

    private static final int LABEL_W = 112;
    private static final int ROW_H = 18;
    private static final int ROW_STEP = 21;

    // Farben zum schnellen Auswaehlen
    private static final int[] PRESETS = {
            0xFFFFFF, 0x8CDCFF, 0x00E6FF, 0x5AFF8C, 0xFFD700, 0xFF8C28, 0xFF4646, 0xFF78C8, 0xAA6EFF
    };

    // Hintergrund-Partikel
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

    private int panelX, panelY, panelW = 320, panelH;
    private int cx, cw, ctrlX, ctrlW;
    private final List<Object[]> headers = new ArrayList<>(); // Abschnitts-Ueberschriften {Text, y}
    private final List<Object[]> labels = new ArrayList<>();  // Zeilen-Beschriftungen {Text, y}
    private int colorRowY = -1;
    private int infoY = -1;
    private int statusY = -1;
    private int hintY = -1;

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

    private int row(int y, String label) {
        labels.add(new Object[]{label, y + (ROW_H - 8) / 2});
        return y;
    }

    @Override
    protected void init() {
        GlowConfig c = GlowConfig.get();
        GlowThemes.Theme th = GlowThemes.current();

        headers.clear();
        labels.clear();
        colorRowY = -1;
        infoY = -1;
        statusY = -1;
        hintY = -1;

        panelW = 320;
        panelX = this.width / 2 - panelW / 2;
        panelY = 4;
        panelH = this.height - 8;
        cx = panelX + 12;
        cw = panelW - 24;
        ctrlX = cx + LABEL_W;
        ctrlW = cw - LABEL_W;

        // Kopfzeile: rechts Mod an/aus, Optik, Fertig
        int bx = panelX + panelW - 12 - 50;
        addRenderableWidget(new StyledButton(bx, panelY + 5, 50, 14,
                Component.literal("Fertig"), b -> onClose(), false));
        bx -= 4 + 46;
        addRenderableWidget(new StyledButton(bx, panelY + 5, 46, 14,
                Component.literal("Optik"), b -> { tab = OPTIK_TAB; rebuildWidgets(); }, tab == OPTIK_TAB));
        bx -= 4 + 58;
        addRenderableWidget(new StyledButton(bx, panelY + 5, 58, 14,
                Component.literal(c.modEnabled ? "Mod: AN" : "Mod: AUS"),
                b -> { c.modEnabled = !c.modEnabled; GlowConfig.save(); rebuildWidgets(); }, c.modEnabled));

        // Reiter: alle gleich breit
        int n = TABS.length, gap = 4;
        int tabW = (cw - (n - 1) * gap) / n;
        for (int i = 0; i < n; i++) {
            final int idx = i;
            addRenderableWidget(new StyledButton(cx + i * (tabW + gap), 24, tabW, 18,
                    Component.literal(TABS[i]), b -> { tab = idx; rebuildWidgets(); }, i == tab));
        }

        int y = 50;
        if (tab == OPTIK_TAB) {
            initOptik(c, th, y);
        } else if (tab == CLEANER_TAB) {
            initCleaner(c, th, y);
        } else {
            initEffect(c, fx(), th, y);
        }
    }

    private void initEffect(GlowConfig c, GlowConfig.Fx f, GlowThemes.Theme th, int y) {
        int acc = th.accent;

        row(y, "Effekt aktiv");
        addRenderableWidget(new StyledToggle(ctrlX, y, ctrlW, ROW_H, () -> f.enabled, v -> f.enabled = v));
        y += ROW_STEP;

        if (tab == 2) {
            row(y, "Eigene Totems");
            addRenderableWidget(new StyledToggle(ctrlX, y, ctrlW, ROW_H, () -> c.totemIncludeSelf, v -> c.totemIncludeSelf = v));
            y += ROW_STEP;
        }

        row(y, "Farbe");
        colorRowY = y;
        int sg = 3;
        int sw = (ctrlW - (PRESETS.length - 1) * sg) / PRESETS.length;
        for (int i = 0; i < PRESETS.length; i++) {
            final int rgb = PRESETS[i];
            addRenderableWidget(new ColorSwatch(ctrlX + i * (sw + sg), y, sw, ROW_H, rgb, () -> f.rgb(),
                    b -> { f.r = (rgb >> 16) & 255; f.g = (rgb >> 8) & 255; f.b = rgb & 255; rebuildWidgets(); }));
        }
        y += ROW_STEP;

        row(y, "Rot");
        addRenderableWidget(new StyledSlider(ctrlX, y, ctrlW, ROW_H, 0, 255, 1, "%.0f", 0xFFFF7B7B, () -> (float) f.r, v -> f.r = Math.round(v)));
        y += ROW_STEP;
        row(y, "Grün");
        addRenderableWidget(new StyledSlider(ctrlX, y, ctrlW, ROW_H, 0, 255, 1, "%.0f", 0xFF7BFFA6, () -> (float) f.g, v -> f.g = Math.round(v)));
        y += ROW_STEP;
        row(y, "Blau");
        addRenderableWidget(new StyledSlider(ctrlX, y, ctrlW, ROW_H, 0, 255, 1, "%.0f", 0xFF7BB8FF, () -> (float) f.b, v -> f.b = Math.round(v)));
        y += ROW_STEP;

        row(y, "Helligkeit");
        addRenderableWidget(new StyledSlider(ctrlX, y, ctrlW, ROW_H, 0.2f, 1.5f, 0, "%.2f", acc, () -> f.strength, v -> f.strength = v));
        y += ROW_STEP;
        row(y, "Dicke");
        addRenderableWidget(new StyledSlider(ctrlX, y, ctrlW, ROW_H, 0.2f, 3f, 0, "%.1f", acc, () -> f.width, v -> f.width = v));
        y += ROW_STEP;

        boolean waveTab = tab == 0 || tab == 3 || tab == 4;
        String sizeLabel = waveTab ? "Reichweite (Blöcke)" : tab == 2 ? "Größe (Blöcke)" : "Radius (Blöcke)";
        float sizeMin = waveTab ? 0.2f : tab == 2 ? 0.3f : 0.5f;
        float sizeMax = tab == 1 ? 8f : 3f;
        row(y, sizeLabel);
        addRenderableWidget(new StyledSlider(ctrlX, y, ctrlW, ROW_H, sizeMin, sizeMax, 0, "%.1f", acc, () -> f.size, v -> f.size = v));
        y += ROW_STEP;
        row(y, "Dauer (Sek.)");
        addRenderableWidget(new StyledSlider(ctrlX, y, ctrlW, ROW_H, 0.1f, 2f, 0, "%.2f", acc, () -> f.seconds, v -> f.seconds = v));
    }

    private void initCleaner(GlowConfig c, GlowThemes.Theme th, int y) {
        int acc = th.accent;
        row(y, "Cleaner Hit");
        addRenderableWidget(new StyledToggle(ctrlX, y, ctrlW, ROW_H, () -> c.cleanerHit, v -> c.cleanerHit = v));
        y += ROW_STEP;
        row(y, "Hand bleibt oben");
        addRenderableWidget(new StyledToggle(ctrlX, y, ctrlW, ROW_H, () -> c.cleanerKeepHand, v -> c.cleanerKeepHand = v));
        y += ROW_STEP;
        row(y, "Tempo");
        addRenderableWidget(new StyledSlider(ctrlX, y, ctrlW, ROW_H, 1.0f, 3.0f, 0, "%.2f", acc, () -> c.cleanerSpeed, v -> c.cleanerSpeed = v));
        y += ROW_STEP;
        row(y, "Zur Mitte");
        addRenderableWidget(new StyledSlider(ctrlX, y, ctrlW, ROW_H, 0.3f, 2.0f, 0, "%.2f", acc, () -> c.cleanerPush, v -> c.cleanerPush = v));
        y += ROW_STEP;
        row(y, "Schräg kippen");
        addRenderableWidget(new StyledSlider(ctrlX, y, ctrlW, ROW_H, 0.0f, 2.0f, 0, "%.2f", acc, () -> c.cleanerTilt, v -> c.cleanerTilt = v));
        y += ROW_STEP;
        infoY = y + 6;
    }

    private void initOptik(GlowConfig c, GlowThemes.Theme th, int y) {
        headers.add(new Object[]{"SPIELBILD", y});
        y += 12;
        row(y, "Farbsättigung");
        addRenderableWidget(new StyledSlider(ctrlX, y, ctrlW, ROW_H, 0f, 200f, 25f, "%.0f %%", th.accent,
                () -> c.saturation, v -> c.saturation = v));
        y += ROW_STEP;
        statusY = y + 1;
        y += 16;

        headers.add(new Object[]{"MENÜ-DESIGN", y});
        y += 12;
        int cardGap = 6;
        int cardW = (cw - cardGap) / 2;
        for (int i = 0; i < GlowThemes.ALL.size(); i++) {
            final GlowThemes.Theme t = GlowThemes.ALL.get(i);
            int col = i % 2, rowIdx = i / 2;
            addRenderableWidget(new ThemeCard(cx + col * (cardW + cardGap), y + rowIdx * 22, cardW, 20,
                    t, t.id.equals(th.id),
                    b -> { c.theme = t.id; GlowConfig.save(); rebuildWidgets(); }));
        }
        int rows = (GlowThemes.ALL.size() + 1) / 2;
        hintY = y + rows * 22 + 8;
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
        // Trennlinie unter den Reitern
        g.fill(cx, 45, cx + cw, 46, GlowThemes.withAlpha(th.border, 0x88));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        GlowThemes.Theme th = GlowThemes.current();
        drawThemeBackground(g, th);
        super.render(g, mouseX, mouseY, partialTick);

        g.drawString(this.font, "GLOW EFFECTS", cx, panelY + 8, th.title);

        for (Object[] hd : headers) {
            g.drawString(this.font, (String) hd[0], cx, (Integer) hd[1], th.muted);
        }
        for (Object[] lb : labels) {
            g.drawString(this.font, (String) lb[0], cx, (Integer) lb[1], th.text);
        }

        // aktuelle Farbe neben der Beschriftung "Farbe"
        if (colorRowY >= 0) {
            int bx = cx + this.font.width("Farbe") + 8;
            int by = colorRowY + 4;
            g.fill(bx - 1, by - 1, bx + 11, by + 11, th.border);
            g.fill(bx, by, bx + 10, by + 10, 0xFF000000 | fx().rgb());
        }

        if (tab == CLEANER_TAB && infoY >= 0) {
            String[] info = {
                    "Nur Optik deiner Hand: kein Einfluss auf",
                    "Treffer, Reichweite oder Schaden.",
                    "Wie Bedrock: Item geht zur Mitte statt nach unten."
            };
            for (int i = 0; i < info.length; i++) {
                g.drawString(this.font, info[i], cx, infoY + i * 11, th.muted);
            }
            int sy = infoY + info.length * 11 + 8;
            boolean handOk = CleanerStatus.handSeen;
            boolean leanOk = CleanerStatus.leanInstalled;
            g.drawString(this.font, "Hand oben: " + (handOk ? "aktiv" : "nicht erkannt"),
                    cx, sy, handOk ? 0xFF7BFFA6 : 0xFFFF7B7B);
            g.drawString(this.font, "Bedrock-Schwung: " + (leanOk ? "aktiv" : "nicht erkannt"),
                    cx, sy + 11, leanOk ? 0xFF7BFFA6 : 0xFFFF7B7B);
        }

        if (tab == OPTIK_TAB) {
            if (statusY >= 0) {
                String st = SaturationControl.state;
                boolean ok = st.startsWith("aktiv") || st.startsWith("aus");
                g.drawString(this.font, "Filter: " + st, ctrlX, statusY, ok ? th.muted : 0xFFFF7B7B);
            }
            if (hintY >= 0) {
                g.drawString(this.font, "Tasten: K = Menü   J = Effekte testen", cx, hintY, th.muted);
            }
        }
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

    private static void field(GuiGraphics g, GlowThemes.Theme th, int x, int y, int w, int h, boolean hov) {
        glass(g, x, y, w, h,
                GlowThemes.mix(th.base, 0xFF000000, hov ? 0.05f : 0.18f),
                GlowThemes.mix(th.base, 0xFF000000, 0.45f),
                GlowThemes.btnBorder(th, hov, false));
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

    /** Ein/Aus-Feld: links "AN"/"AUS", rechts ein Schalter. */
    private static class StyledToggle extends Button {
        private final Supplier<Boolean> state;

        StyledToggle(int x, int y, int w, int h, Supplier<Boolean> state, Consumer<Boolean> set) {
            super(x, y, w, h, Component.literal("AN/AUS"), b -> set.accept(!state.get()), DEFAULT_NARRATION);
            this.state = state;
        }

        @Override
        public void renderContents(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            GlowThemes.Theme th = GlowThemes.current();
            boolean on = state.get();
            boolean hov = this.isHoveredOrFocused();
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            field(g, th, x, y, w, h, hov);
            Font font = Minecraft.getInstance().font;
            g.drawString(font, on ? "AN" : "AUS", x + 8, y + (h - 8) / 2, on ? th.accent : th.muted);
            int pw = 26, ph = 10;
            int px = x + w - pw - 6, py = y + (h - ph) / 2;
            g.fill(px, py, px + pw, py + ph, on ? th.accent : GlowThemes.mix(th.base, 0xFF000000, 0.35f));
            int kx = on ? px + pw - ph + 1 : px + 1;
            g.fill(kx, py + 1, kx + ph - 2, py + ph - 1, 0xFFFFFFFF);
        }
    }

    /** Farbfeld zum schnellen Auswaehlen. */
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
            g.fill(x, y, x + w, y + h, sel || hov ? th.accent : th.border);
            int in = sel ? 2 : 1;
            g.fill(x + in, y + in, x + w - in, y + h - in, 0xFF000000 | rgb);
        }
    }

    /** Schieberegler-Feld: Leiste links, Wert rechts; optional in festen Schritten. */
    private static class StyledSlider extends AbstractSliderButton {
        private final String fmt;
        private final float min, max, step;
        private final int accent;
        private final Consumer<Float> set;

        StyledSlider(int x, int y, int w, int h, float min, float max, float step, String fmt, int accent,
                     Supplier<Float> get, Consumer<Float> set) {
            super(x, y, w, h, Component.empty(), Math.max(0f, Math.min(1f, (get.get() - min) / (max - min))));
            this.fmt = fmt; this.min = min; this.max = max; this.step = step;
            this.accent = accent; this.set = set;
            updateMessage();
        }

        private float current() {
            float v = min + (float) this.value * (max - min);
            if (step > 0) v = Math.round(v / step) * step;
            return v;
        }

        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            GlowThemes.Theme th = GlowThemes.current();
            boolean hov = this.isHoveredOrFocused();
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            field(g, th, x, y, w, h, hov);
            Font font = Minecraft.getInstance().font;

            String v = String.format(fmt, current());
            int valueW = 40;
            g.drawString(font, v, x + w - 6 - font.width(v), y + (h - 8) / 2, accent);

            int tx = x + 7, tw = w - 14 - valueW, ty = y + h / 2 - 1;
            g.fill(tx, ty, tx + tw, ty + 2, GlowThemes.sliderTrack(th));
            int fw = (int) (tw * this.value);
            g.fill(tx, ty, tx + fw, ty + 2, accent);
            int hx = tx + fw - 2;
            g.fill(hx, ty - 4, hx + 4, ty + 6, 0xFFFFFFFF);
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(String.format(fmt, current())));
        }

        @Override
        protected void applyValue() {
            set.accept(current());
        }
    }

    /** Karte fuer ein Menue-Design: kleine Block-Vorschau links, Name rechts. */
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

            int ox = x + 3, oy = y + (h - 16) / 2;
            if (theme.bgMode == GlowThemes.GRADIENT) {
                g.fillGradient(ox, oy, ox + 16, oy + 16, theme.gradTop, theme.gradBot);
                g.fill(ox + 3, oy + 3, ox + 5, oy + 5, 0xFFFFFFFF);
                g.fill(ox + 10, oy + 8, ox + 12, oy + 10, 0xFFFFFFFF);
            } else {
                GlowThemes.drawTile(g, theme, ox, oy, 1);
            }

            Font font = Minecraft.getInstance().font;
            g.drawString(font, theme.name, x + 24, y + (h - 8) / 2, selected ? cur.accent : cur.text);
        }
    }
}
