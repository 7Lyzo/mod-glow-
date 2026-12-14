package de.glowmod;

import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Menue-Designs: Farbpaletten plus ein 16x16-Muster im Stil eines Minecraft-Blocks. */
public class GlowThemes {

    public static final int GRADIENT = 0, TILE = 1;
    public static final int P_NONE = 0, P_FALL = 1, P_RISE = 2, P_DRIFT = 3;

    public static class Theme {
        public final String id, name;
        public int bgMode = TILE;
        public int gradTop, gradBot;
        public int[] tile;
        public final List<int[]> rects = new ArrayList<>();
        public int base, accent, text, muted, title, panel, border;
        public int particleMode = P_NONE;
        public int particleShape = 0;                 // 0 = Quadrat, 1 = Schneeflocke
        public int[] particleColors = {0xFFFFFFFF};
        public int particleCount = 100;

        Theme(String id, String name) {
            this.id = id;
            this.name = name;
        }

        /** Fasst gleichfarbige Pixel einer Zeile zu Rechtecken zusammen (schnelleres Zeichnen). */
        void buildRects() {
            rects.clear();
            if (tile == null) return;
            for (int y = 0; y < 16; y++) {
                int x = 0;
                while (x < 16) {
                    int c = tile[y * 16 + x];
                    int run = 1;
                    while (x + run < 16 && tile[y * 16 + x + run] == c) run++;
                    rects.add(new int[]{x, y, run, c});
                    x += run;
                }
            }
        }
    }

    public static final List<Theme> ALL = new ArrayList<>();

    // ------------------------------------------------------------ Farbhilfen

    public static int mix(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        int r = (int) (ar + (br - ar) * t);
        int g = (int) (ag + (bg - ag) * t);
        int bl = (int) (ab + (bb - ab) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    public static int withAlpha(int rgb, int a) {
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    public static int btnTop(Theme t, boolean hover, boolean selected) {
        if (selected) return mix(t.base, t.accent, 0.45f);
        return hover ? mix(t.base, 0xFFFFFFFF, 0.22f) : mix(t.base, 0xFFFFFFFF, 0.10f);
    }

    public static int btnBottom(Theme t, boolean hover, boolean selected) {
        if (selected) return mix(t.base, t.accent, 0.20f);
        return hover ? mix(t.base, 0xFF000000, 0.10f) : mix(t.base, 0xFF000000, 0.30f);
    }

    public static int btnBorder(Theme t, boolean hover, boolean selected) {
        if (selected) return t.accent;
        return hover ? mix(t.accent, t.base, 0.30f) : mix(t.base, t.accent, 0.50f);
    }

    public static int sliderTrack(Theme t) {
        return mix(t.base, 0xFF000000, 0.55f);
    }

    // ------------------------------------------------------------ Zugriff

    public static Theme get(String id) {
        for (Theme t : ALL) if (t.id.equals(id)) return t;
        return ALL.get(0);
    }

    public static Theme current() {
        return get(GlowConfig.get().theme);
    }

    public static void drawTile(GuiGraphics g, Theme t, int x, int y, int px) {
        for (int[] r : t.rects) {
            g.fill(x + r[0] * px, y + r[1] * px, x + (r[0] + r[2]) * px, y + (r[1] + 1) * px, r[3]);
        }
    }

    // ------------------------------------------------------------ Designs

    static {
        // Winter (Eis + Schnee), kein Block-Muster
        Theme winter = new Theme("winter", "Winter");
        winter.bgMode = GRADIENT;
        winter.gradTop = 0xFF071226;
        winter.gradBot = 0xFF1D4F7A;
        winter.base = 0xFF1B4770; winter.accent = 0xFF7FD6FF;
        winter.text = 0xFFD6EEFF; winter.muted = 0xFF7FB8E0; winter.title = 0xFFEAF8FF;
        winter.panel = 0xB00A1B33; winter.border = 0xFF5FB4E6;
        winter.particleMode = P_FALL; winter.particleColors = new int[]{0xFFFFFFFF}; winter.particleCount = 90;
        winter.particleShape = 1;
        ALL.add(winter);

        // Holz (Eichenbretter)
        Theme wood = new Theme("wood", "Holz");
        wood.tile = new int[256];
        Random rw = new Random(1);
        for (int y = 0; y < 16; y++) {
            int row = y / 4;
            for (int x = 0; x < 16; x++) {
                int c = 0xFFB38A55;
                double r = rw.nextDouble();
                if (y % 4 == 3) c = 0xFF7A5630;
                else if (x == (row * 5 + 3) % 16) c = 0xFF7A5630;
                else if (r < 0.18) c = 0xFFA67C48;
                else if (r > 0.90) c = 0xFFC09A63;
                wood.tile[y * 16 + x] = c;
            }
        }
        wood.base = 0xFF6B4A2B; wood.accent = 0xFFE0B070;
        wood.text = 0xFFF3E3C8; wood.muted = 0xFFC8A878; wood.title = 0xFFFFF1D6;
        wood.panel = 0xC0261A0E; wood.border = 0xFFB8894A;
        ALL.add(wood);

        // Kaktus
        Theme cactus = new Theme("cactus", "Kaktus");
        cactus.tile = new int[256];
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                int c = 0xFF3C8A34;
                if (x == 0 || x == 15) c = 0xFF2A6A26;
                else if (x % 4 == 0) c = 0xFF2F7529;
                else if (x % 4 == 3) c = 0xFF4FA043;
                if (x % 8 == 2 && y % 4 == 1) c = 0xFFE6E39A;
                cactus.tile[y * 16 + x] = c;
            }
        }
        cactus.base = 0xFF2F6B30; cactus.accent = 0xFFB6F07A;
        cactus.text = 0xFFE4F5D4; cactus.muted = 0xFF9CCB84; cactus.title = 0xFFF2FFDF;
        cactus.panel = 0xC0102310; cactus.border = 0xFF5DAA45;
        ALL.add(cactus);

        // Sand (mit Wind)
        Theme sand = new Theme("sand", "Sand");
        sand.tile = new int[256];
        Random rs = new Random(3);
        for (int i = 0; i < 256; i++) {
            double r = rs.nextDouble();
            int c = 0xFFDCCD92;
            if (r < 0.15) c = 0xFFCDBB7C;
            else if (r > 0.88) c = 0xFFE8DBA6;
            sand.tile[i] = c;
        }
        sand.base = 0xFF9E8A4E; sand.accent = 0xFFFFE08A;
        sand.text = 0xFFFFF6D8; sand.muted = 0xFFE0CC8C; sand.title = 0xFFFFFBE8;
        sand.panel = 0xC03A3016; sand.border = 0xFFD9BF6E;
        sand.particleMode = P_DRIFT; sand.particleColors = new int[]{0xFFE8DBA6, 0xFFDCCD92, 0xFFFFF0B8};
        sand.particleCount = 90;
        ALL.add(sand);

        // Netherrack (Glut steigt auf)
        Theme nether = new Theme("nether", "Netherrack");
        nether.tile = new int[256];
        Random rn = new Random(5);
        for (int i = 0; i < 256; i++) {
            double r = rn.nextDouble();
            int c = 0xFF723030;
            if (r < 0.20) c = 0xFF5A2222;
            else if (r > 0.95) c = 0xFFA05050;
            else if (r > 0.82) c = 0xFF8E4040;
            nether.tile[i] = c;
        }
        nether.base = 0xFF6E2222; nether.accent = 0xFFFF8A3D;
        nether.text = 0xFFFFE0D0; nether.muted = 0xFFE09A80; nether.title = 0xFFFFEEDD;
        nether.panel = 0xC0260909; nether.border = 0xFFC24A2A;
        nether.particleMode = P_RISE; nether.particleColors = new int[]{0xFFFF8A3D, 0xFFFFC04D, 0xFFE0482A};
        nether.particleCount = 80;
        ALL.add(nether);

        // Obsidian (violette Funken)
        Theme obsidian = new Theme("obsidian", "Obsidian");
        obsidian.tile = new int[256];
        Random ro = new Random(7);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                double r = ro.nextDouble();
                int c = 0xFF150D26;
                if (r < 0.15) c = 0xFF0B0617;
                else if (r > 0.90) c = 0xFF2B1850;
                else if ((x + y) % 7 == 0 && r > 0.4) c = 0xFF2A1752;
                obsidian.tile[y * 16 + x] = c;
            }
        }
        obsidian.base = 0xFF2A1A4A; obsidian.accent = 0xFFC48CFF;
        obsidian.text = 0xFFEBDDFF; obsidian.muted = 0xFFAA8AD6; obsidian.title = 0xFFF6EEFF;
        obsidian.panel = 0xC00B0618; obsidian.border = 0xFF7A4CC2;
        obsidian.particleMode = P_RISE; obsidian.particleColors = new int[]{0xFFC48CFF, 0xFF8E5CE0, 0xFFE6CCFF};
        obsidian.particleCount = 70;
        ALL.add(obsidian);

        // Kirschblüte (Blütenblätter fallen)
        Theme cherry = new Theme("cherry", "Kirschblüte");
        cherry.tile = new int[256];
        Random rc = new Random(9);
        for (int i = 0; i < 256; i++) {
            double r = rc.nextDouble();
            int c = 0xFFE9A5C3;
            if (r < 0.20) c = 0xFFD98BB0;
            else if (r > 0.97) c = 0xFFFFE6F0;
            else if (r > 0.85) c = 0xFFF5C4DA;
            cherry.tile[i] = c;
        }
        cherry.base = 0xFF8A4A66; cherry.accent = 0xFFFFB6D4;
        cherry.text = 0xFFFFE8F2; cherry.muted = 0xFFE6A8C4; cherry.title = 0xFFFFF2F8;
        cherry.panel = 0xC02A1220; cherry.border = 0xFFE88AB4;
        cherry.particleMode = P_FALL; cherry.particleColors = new int[]{0xFFFFC8DE, 0xFFFFE0EC, 0xFFFFA8CC};
        cherry.particleCount = 70;
        ALL.add(cherry);

        // Stein
        Theme stone = new Theme("stone", "Stein");
        stone.tile = new int[256];
        Random rt = new Random(11);
        for (int i = 0; i < 256; i++) {
            double r = rt.nextDouble();
            int c = 0xFF808080;
            if (r < 0.20) c = 0xFF6F6F6F;
            else if (r > 0.85) c = 0xFF909090;
            stone.tile[i] = c;
        }
        stone.base = 0xFF4A4F57; stone.accent = 0xFFBFD0E0;
        stone.text = 0xFFEDEFF2; stone.muted = 0xFFA6AFBA; stone.title = 0xFFFFFFFF;
        stone.panel = 0xC0121418; stone.border = 0xFF8A96A3;
        ALL.add(stone);

        for (Theme t : ALL) t.buildRects();
    }
}
