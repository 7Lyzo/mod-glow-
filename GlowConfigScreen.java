package de.glowmod;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;
import java.util.function.Supplier;

public class GlowConfigScreen extends Screen {

    private static final String[] TABS = {"Aura", "Block", "Totem", "Mace"};
    private final Screen parent;
    private int tab = 0;

    public GlowConfigScreen(Screen parent) {
        super(Component.literal("Glow Effects"));
        this.parent = parent;
    }

    private GlowConfig.Fx fx() {
        GlowConfig c = GlowConfig.get();
        return switch (tab) {
            case 0 -> c.aura;
            case 1 -> c.block;
            case 2 -> c.totem;
            default -> c.mace;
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
                    .bounds(tx + i * (tw + 4), 20, tw, 20).build());
        }

        int lx = this.width / 2 - 205, rx = this.width / 2 + 5;
        int y = 52, w = 200, h = 20, step = 24;

        // linke Spalte: An/Aus + Farbe
        addRenderableWidget(toggle(lx, y, w, h, "Aktiv", () -> f.enabled, v -> f.enabled = v));
        addRenderableWidget(new FloatSlider(lx, y + step, w, h, "Rot", 0, 255, "%.0f", () -> (float) f.r, v -> f.r = Math.round(v)));
        addRenderableWidget(new FloatSlider(lx, y + step * 2, w, h, "Gruen", 0, 255, "%.0f", () -> (float) f.g, v -> f.g = Math.round(v)));
        addRenderableWidget(new FloatSlider(lx, y + step * 3, w, h, "Blau", 0, 255, "%.0f", () -> (float) f.b, v -> f.b = Math.round(v)));

        // rechte Spalte: effektspezifisch
        int ry = y;
        if (tab == 0) {
            addRenderableWidget(new FloatSlider(rx, ry, w, h, "Reichweite", 4, 64, "%.0f", () -> c.auraRadius, v -> c.auraRadius = v));
            addRenderableWidget(new FloatSlider(rx, ry + step, w, h, "Pulsgeschw.", 0, 4, "%.2f", () -> c.auraPulseSpeed, v -> c.auraPulseSpeed = v));
            addRenderableWidget(new FloatSlider(rx, ry + step * 2, w, h, "Pulsstaerke", 0, 1, "%.2f", () -> c.auraIntensity, v -> c.auraIntensity = v));
            addRenderableWidget(new FloatSlider(rx, ry + step * 3, w, h, "Deckkraft", 0.1f, 1, "%.2f", () -> c.auraBrightness, v -> c.auraBrightness = v));
            addRenderableWidget(toggle(rx, ry + step * 4, w, h, "Nur sichtbare Spieler", () -> c.auraOnlyVisible, v -> c.auraOnlyVisible = v));
        } else {
            if (tab != 1) {
                addRenderableWidget(new FloatSlider(rx, ry, w, h, "Ring-Radius", 0.5f, 8, "%.1f", () -> f.size, v -> f.size = v));
                ry += step;
            }
            addRenderableWidget(new FloatSlider(rx, ry, w, h, "Breite", 0.2f, 3, "%.2f", () -> f.width, v -> f.width = v));
            addRenderableWidget(new FloatSlider(rx, ry + step, w, h, "Dauer (s)", 0.1f, 2, "%.2f", () -> f.seconds, v -> f.seconds = v));
            addRenderableWidget(new FloatSlider(rx, ry + step * 2, w, h, "Dichte", 0.3f, 3, "%.2f", () -> f.density, v -> f.density = v));
            if (tab == 2) {
                addRenderableWidget(toggle(rx, ry + step * 3, w, h, "Auch eigene Totems", () -> c.totemIncludeSelf, v -> c.totemIncludeSelf = v));
            }
        }

        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(this.width / 2 - 100, this.height - 28, 200, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(this.font, this.title, this.width / 2, 6, 0xFFFFFFFF);
        int lx = this.width / 2 - 205;
        int py = 52 + 4 * 24;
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
