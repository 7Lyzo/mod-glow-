package de.glowmod;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class GlowConfigScreen extends Screen {

    private static final String[] TABS = {"Treffer", "Mace", "Totem", "Block"};

    // Schneeflocken (viereckige weisse Punkte)
    private static final int FLAKES = 110;
    private static final float[] FX = new float[FLAKES];
    private static final float[] SPEED = new float[FLAKES];
    private static final float[] PHASE = new float[FLAKES];
    private static final float[] OFF = new float[FLAKES];
    private static final int[] SIZE = new int[FLAKES];
    private static final int[] ALPHA = new int[FLAKES];

    static {
        Random r = new Random(7);
        for (int i = 0; i < FLAKES; i++) {
            FX[i] = r.nextFloat();
            SPEED[i] = 18f + r.nextFloat() * 42f;
            PHASE[i] = r.nextFloat() * 6.28f;
            OFF[i] = r.nextFloat() * 1000f;
            SIZE[i] = r.nextInt(3) == 0 ? 3 : 2;
            ALPHA[i] = 140 + r.nextInt(100);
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

        int tw = 90;
        int tx = this.width / 2 - (TABS.length * (tw + 4)) / 2;
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            addRenderableWidget(Button.builder(
                    Component.literal((i == tab ? "> " : "") + TABS[i]),
                    b -> { tab = idx; rebuildWidgets(); })
                    .bounds(tx + i * (tw + 4), 24, tw, 20).build());
        }

        int lx = this.width / 2 - 205, rx = this.width / 2 + 5;
        int y = 56, w = 200, h = 20, step = 24;

        // links: An/Aus + Farbe
        addRenderableWidget(toggle(lx, y, w, h, "Aktiv", () -> f.enabled, v -> f.enabled = v));
        addRenderableWidget(new FloatSlider(lx, y + step, w, h, "Rot", 0, 255, "%.0f", () -> (float) f.r, v -> f.r = Math.round(v)));
        addRenderableWidget(new FloatSlider(lx, y + step * 2, w, h, "Grün", 0, 255, "%.0f", () -> (float) f.g, v -> f.g = Math.round(v)));
        addRenderableWidget(new FloatSlider(lx, y + step * 3, w, h, "Blau", 0, 255, "%.0f", () -> (float) f.b, v -> f.b = Math.round(v)));

        // rechts: Eigenschaften
        int ry = y;
        if (tab != 3) {
            String label = tab == 0 ? "Wellen-Reichweite" : "Ring-Radius";
            float max = tab == 0 ? 4f : 8f;
            addRenderableWidget(new FloatSlider(rx, ry, w, h, label, 0.5f, max, "%.1f", () -> f.size, v -> f.size = v));
            ry += step;
        }
        addRenderableWidget(new FloatSlider(rx, ry, w, h, "Breite", 0.2f, 3, "%.2f", () -> f.width, v -> f.width = v));
        addRenderableWidget(new FloatSlider(rx, ry + step, w, h, "Dauer (s)", 0.1f, 2, "%.2f", () -> f.seconds, v -> f.seconds = v));
        addRenderableWidget(new FloatSlider(rx, ry + step * 2, w, h, "Dichte", 0.3f, 3, "%.2f", () -> f.density, v -> f.density = v));
        if (tab == 2) {
            addRenderableWidget(toggle(rx, ry + step * 3, w, h, "Auch eigene Totems", () -> c.totemIncludeSelf, v -> c.totemIncludeSelf = v));
        }

        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(this.width / 2 - 100, this.height - 28, 200, 20).build());
    }

    /** Das normale Menue-Hintergrundbild samt Unschaerfe wird bewusst nicht gezeichnet. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
    }

    private void drawWinterBackground(GuiGraphics g) {
        g.fillGradient(0, 0, this.width, this.height, 0xFF08142B, 0xFF24557F);

        double t = System.currentTimeMillis() / 1000.0;
        for (int i = 0; i < FLAKES; i++) {
            double y = ((t * SPEED[i] + OFF[i]) % (this.height + 10)) - 5;
            double x = FX[i] * this.width + Math.sin(t * 0.8 + PHASE[i]) * 8;
            int xi = (int) x, yi = (int) y;
            g.fill(xi, yi, xi + SIZE[i], yi + SIZE[i], (ALPHA[i] << 24) | 0xFFFFFF);
        }

        // eisiges Panel
        int px = this.width / 2 - 215, py = 4, pw = 430, ph = this.height - 36;
        g.fill(px, py, px + pw, py + ph, 0x990A1F3D);
        int bc = 0xFF9FD8FF;
        g.fill(px, py, px + pw, py + 1, bc);
        g.fill(px, py + ph - 1, px + pw, py + ph, bc);
        g.fill(px, py, px + 1, py + ph, bc);
        g.fill(px + pw - 1, py, px + pw, py + ph, bc);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        drawWinterBackground(g);
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(this.font, this.title, this.width / 2, 10, 0xFFDDF3FF);
        int lx = this.width / 2 - 205;
        int py = 56 + 4 * 24;
        g.fill(lx - 1, py - 1, lx + 201, py + 17, 0xFF9FD8FF);
        g.fill(lx, py, lx + 200, py + 16, 0xFF000000 | fx().rgb()); // Farbvorschau
    }

    @Override
    public void onClose() {
        GlowConfig.save();
        this.minecraft.setScreen(parent);
    }

    private Button toggle(int x, int y, int w, int h, String label, Supplier<Boolean> get, Consumer<Boolean> set) {
        return Button.builder(Component.literal(label + ": " + (get.get() ? "AN" : "AUS")), b -> {
            set.accept(!get.get());
            b.setMessage(Component.literal(label + ": " + (get.get() ? "AN" : "AUS")));
        }).bounds(x, y, w, h).build();
    }

    private static class FloatSlider extends AbstractSliderButton {
        private final String label, fmt;
        private final float min, max;
        private final Consumer<Float> set;

        FloatSlider(int x, int y, int w, int h, String label, float min, float max, String fmt,
                    Supplier<Float> get, Consumer<Float> set) {
            super(x, y, w, h, Component.empty(), (get.get() - min) / (max - min));
            this.label = label; this.fmt = fmt; this.min = min; this.max = max; this.set = set;
            updateMessage();
        }

        private float current() {
            return min + (float) this.value * (max - min);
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
