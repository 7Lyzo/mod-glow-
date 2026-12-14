package de.glowmod;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Zeichnet die Effekte als saubere, weiche Geometrie (kein Partikelsystem):
 * Ringe/Wellen mit Alpha-Verlauf, additiv gemischt, daher unabhaengig von der Partikel-Einstellung.
 */
public class GlowRenderer {

    private static final double TWO_PI = Math.PI * 2.0;

    public static void render(WorldRenderContext ctx) {
        if (!GlowEffects.hasEffects()) return;
        PoseStack ps = ctx.matrices();
        MultiBufferSource buffers = ctx.consumers();
        if (ps == null || buffers == null) return;

        Vec3 cam = ctx.worldState().cameraRenderState.pos;
        float pt = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        long now = System.nanoTime();

        VertexConsumer vc = buffers.getBuffer(RenderTypes.lightning());
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = ps.last().pose();

        for (GlowEffects.Ring r : GlowEffects.rings()) drawRing(vc, m, r, now);
        for (GlowEffects.Box b : GlowEffects.boxes()) drawBox(vc, m, b, now);
        for (GlowEffects.Wave w : GlowEffects.waves()) drawWave(vc, m, w, now, pt);

        ps.popPose();
    }

    // ---------------------------------------------------------------- Hilfen

    private static double envelope(double p) {
        double s = Math.min(1.0, p / 0.08);
        return s * s * (3.0 - 2.0 * s) * Math.pow(1.0 - p, 1.3);
    }

    private static double easeOut(double p) {
        double q = 1.0 - p;
        return 1.0 - q * q * q;
    }

    private static int clampInt(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static int alpha(double v) {
        return clampInt((int) Math.round(v), 0, 255);
    }

    private static void vert(VertexConsumer vc, Matrix4f m, double x, double y, double z,
                             int r, int g, int b, int a) {
        vc.addVertex(m, (float) x, (float) y, (float) z).setColor(r, g, b, a);
    }

    /** Ein Viereck mit Alpha pro Ecke, von beiden Seiten sichtbar. */
    private static void quad(VertexConsumer vc, Matrix4f m, int r, int g, int b,
                             double x0, double y0, double z0, int a0,
                             double x1, double y1, double z1, int a1,
                             double x2, double y2, double z2, int a2,
                             double x3, double y3, double z3, int a3) {
        vert(vc, m, x0, y0, z0, r, g, b, a0);
        vert(vc, m, x1, y1, z1, r, g, b, a1);
        vert(vc, m, x2, y2, z2, r, g, b, a2);
        vert(vc, m, x3, y3, z3, r, g, b, a3);
        vert(vc, m, x3, y3, z3, r, g, b, a3);
        vert(vc, m, x2, y2, z2, r, g, b, a2);
        vert(vc, m, x1, y1, z1, r, g, b, a1);
        vert(vc, m, x0, y0, z0, r, g, b, a0);
    }

    // ---------------------------------------------------------------- Ring (Mace, Totem)

    private static void drawRing(VertexConsumer vc, Matrix4f m, GlowEffects.Ring ring, long now) {
        GlowConfig.Fx fx = ring.fx;
        double p = GlowEffects.progress(ring.start, fx, now);
        if (p >= 1.0) return;
        double env = envelope(p);
        int peak = alpha(255 * env * 0.9);
        if (peak <= 1) return;

        double radius = Math.max(0.3, fx.size) * easeOut(p);
        double bw = (0.18 + radius * 0.10) * fx.width;
        double inner = Math.max(0.0, radius - bw);
        double outer = radius + bw * 0.35;
        double h = 0.25 + 0.2 * fx.width;
        int n = clampInt(Math.round(72 * fx.density), 36, 180);

        double cx = ring.center.x, cy = ring.center.y + 0.02, cz = ring.center.z;
        int r = fx.r, g = fx.g, b = fx.b;

        for (int i = 0; i < n; i++) {
            double a0 = TWO_PI * i / n, a1 = TWO_PI * (i + 1) / n;
            double c0 = Math.cos(a0), s0 = Math.sin(a0), c1 = Math.cos(a1), s1 = Math.sin(a1);

            // flaches Band: innen transparent -> Kante hell -> aussen transparent
            quad(vc, m, r, g, b,
                    cx + c0 * inner, cy, cz + s0 * inner, 0,
                    cx + c0 * radius, cy, cz + s0 * radius, peak,
                    cx + c1 * radius, cy, cz + s1 * radius, peak,
                    cx + c1 * inner, cy, cz + s1 * inner, 0);
            quad(vc, m, r, g, b,
                    cx + c0 * radius, cy, cz + s0 * radius, peak,
                    cx + c0 * outer, cy, cz + s0 * outer, 0,
                    cx + c1 * outer, cy, cz + s1 * outer, 0,
                    cx + c1 * radius, cy, cz + s1 * radius, peak);

            // senkrechter Schleier an der Kante: unten hell, oben transparent
            quad(vc, m, r, g, b,
                    cx + c0 * radius, cy, cz + s0 * radius, peak,
                    cx + c1 * radius, cy, cz + s1 * radius, peak,
                    cx + c1 * radius, cy + h, cz + s1 * radius, 0,
                    cx + c0 * radius, cy + h, cz + s0 * radius, 0);
        }
    }

    // ---------------------------------------------------------------- Block-Aufleuchten

    private static void solidBox(VertexConsumer vc, Matrix4f m, int r, int g, int b, int a,
                                 double x0, double y0, double z0, double x1, double y1, double z1) {
        // unten, oben
        quad(vc, m, r, g, b, x0, y0, z0, a, x1, y0, z0, a, x1, y0, z1, a, x0, y0, z1, a);
        quad(vc, m, r, g, b, x0, y1, z0, a, x1, y1, z0, a, x1, y1, z1, a, x0, y1, z1, a);
        // vorne, hinten (z)
        quad(vc, m, r, g, b, x0, y0, z0, a, x1, y0, z0, a, x1, y1, z0, a, x0, y1, z0, a);
        quad(vc, m, r, g, b, x0, y0, z1, a, x1, y0, z1, a, x1, y1, z1, a, x0, y1, z1, a);
        // links, rechts (x)
        quad(vc, m, r, g, b, x0, y0, z0, a, x0, y0, z1, a, x0, y1, z1, a, x0, y1, z0, a);
        quad(vc, m, r, g, b, x1, y0, z0, a, x1, y0, z1, a, x1, y1, z1, a, x1, y1, z0, a);
    }

    private static void drawBox(VertexConsumer vc, Matrix4f m, GlowEffects.Box box, long now) {
        GlowConfig.Fx fx = box.fx;
        double p = GlowEffects.progress(box.start, fx, now);
        if (p >= 1.0) return;
        double env = envelope(p);
        int edgeA = alpha(255 * env * 0.95);
        int faceA = alpha(255 * env * 0.14);
        if (edgeA <= 1) return;

        double x0 = box.pos.getX(), y0 = box.pos.getY(), z0 = box.pos.getZ();
        double x1 = x0 + 1, y1 = y0 + 1, z1 = z0 + 1;
        int r = fx.r, g = fx.g, b = fx.b;
        double e = 0.004;
        double t = 0.010 + 0.012 * fx.width;

        // weiches Leuchten ueber den Flaechen
        solidBox(vc, m, r, g, b, faceA, x0 - e, y0 - e, z0 - e, x1 + e, y1 + e, z1 + e);

        // klare Kanten
        double[] ys = {y0, y1};
        double[] xs = {x0, x1};
        double[] zs = {z0, z1};
        for (double yy : ys) for (double zz : zs)
            solidBox(vc, m, r, g, b, edgeA, x0 - t, yy - t, zz - t, x1 + t, yy + t, zz + t);
        for (double xx : xs) for (double zz : zs)
            solidBox(vc, m, r, g, b, edgeA, xx - t, y0 - t, zz - t, xx + t, y1 + t, zz + t);
        for (double xx : xs) for (double yy : ys)
            solidBox(vc, m, r, g, b, edgeA, xx - t, yy - t, z0 - t, xx + t, yy + t, z1 + t);
    }

    // ---------------------------------------------------------------- Treffer-Welle

    private static final double[] KEY_FRAC = {0.00, 0.38, 0.46, 0.78, 0.84, 0.94, 1.00};
    private static final double[] KEY_A =    {0.27, 0.30, 0.54, 0.54, 0.34, 0.33, 0.20};
    private static final double[] KEY_B =    {0.21, 0.23, 0.28, 0.28, 0.33, 0.33, 0.20};

    private static double interp(double[] keys, double frac) {
        for (int i = 1; i < KEY_FRAC.length; i++) {
            if (frac <= KEY_FRAC[i]) {
                double t = (frac - KEY_FRAC[i - 1]) / (KEY_FRAC[i] - KEY_FRAC[i - 1]);
                return keys[i - 1] + (keys[i] - keys[i - 1]) * t;
            }
        }
        return keys[keys.length - 1];
    }

    private static void drawWave(VertexConsumer vc, Matrix4f m, GlowEffects.Wave w, long now, float pt) {
        GlowConfig.Fx fx = w.fx;
        double p = GlowEffects.progress(w.start, fx, now);
        if (p >= 1.0 || w.target.isRemoved()) return;
        double env = envelope(p);
        double peak = 255 * env * 0.85;
        if (peak <= 1) return;

        Vec3 base = w.target.getPosition(pt);
        Vec3 hit = base.add(w.offset);
        double reach = Math.max(0.3, fx.size);
        double r = reach * easeOut(p);
        double band = (0.22 + reach * 0.08) * fx.width;
        double height = w.target.getBbHeight();
        boolean human = w.target instanceof Player;
        double yaw = Math.toRadians(w.target.getYRot());
        double sideX = Math.cos(yaw), sideZ = Math.sin(yaw);
        double fwdX = -Math.sin(yaw), fwdZ = Math.cos(yaw);
        double pad = fx.offset;
        double generic = w.target.getBbWidth() / 2.0 + 0.12;

        int cols = clampInt(Math.round(56 * fx.density), 28, 120);
        int rows = clampInt(Math.round(34 * fx.density), 18, 70);

        double[][][] pos = new double[rows + 1][cols + 1][3];
        int[][] al = new int[rows + 1][cols + 1];

        for (int u = 0; u <= rows; u++) {
            double frac = (double) u / rows;
            double y = base.y + height * frac;
            double a = (human ? interp(KEY_A, frac) : generic) + pad;
            double b = (human ? interp(KEY_B, frac) : generic) + pad;
            for (int i = 0; i <= cols; i++) {
                double ang = TWO_PI * (i % cols) / cols;
                double lx = Math.cos(ang) * a, lz = Math.sin(ang) * b;
                double px = base.x + sideX * lx + fwdX * lz;
                double pz = base.z + sideZ * lx + fwdZ * lz;
                pos[u][i][0] = px; pos[u][i][1] = y; pos[u][i][2] = pz;

                double dx = px - hit.x, dy = y - hit.y, dz = pz - hit.z;
                double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                double x = 1.0 - Math.abs(d - r) / band;
                al[u][i] = x <= 0 ? 0 : alpha(x * x * peak);
            }
        }

        int cr = fx.r, cg = fx.g, cb = fx.b;
        for (int u = 0; u < rows; u++) {
            for (int i = 0; i < cols; i++) {
                int a00 = al[u][i], a01 = al[u][i + 1], a11 = al[u + 1][i + 1], a10 = al[u + 1][i];
                if (Math.max(Math.max(a00, a01), Math.max(a11, a10)) <= 1) continue;
                quad(vc, m, cr, cg, cb,
                        pos[u][i][0], pos[u][i][1], pos[u][i][2], a00,
                        pos[u][i + 1][0], pos[u][i + 1][1], pos[u][i + 1][2], a01,
                        pos[u + 1][i + 1][0], pos[u + 1][i + 1][1], pos[u + 1][i + 1][2], a11,
                        pos[u + 1][i][0], pos[u + 1][i][1], pos[u + 1][i][2], a10);
            }
        }
    }
}
