package de.glowmod;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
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
        if (!GlowConfig.get().modEnabled || !GlowEffects.hasEffects()) return;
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
        for (GlowEffects.Burst bu : GlowEffects.bursts()) drawBurst(vc, m, bu, now);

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
        if (p < 0.0 || p >= 1.0) return;
        double env = envelope(p) * fx.strength;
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

    private static double[] faceCorner(int axis, int side, double u, double v,
                                       double bx, double by, double bz, double e) {
        double off = side == 0 ? -e : 1.0 + e;
        switch (axis) {
            case 0: return new double[]{bx + off, by + u, bz + v};
            case 1: return new double[]{bx + u, by + off, bz + v};
            default: return new double[]{bx + u, by + v, bz + off};
        }
    }

    /** Kleine Druckwelle auf den Flaechen des Blocks, startet am Klickpunkt und bleibt im Block. */
    private static void drawBox(VertexConsumer vc, Matrix4f m, GlowEffects.Box box, long now) {
        GlowConfig.Fx fx = box.fx;
        double p = GlowEffects.progress(box.start, fx, now);
        if (p >= 1.0) return;
        double env = envelope(p) * fx.strength;
        double peak = 255 * env * 0.9;
        double glow = 255 * env * 0.10;
        if (peak <= 1) return;

        double reach = Math.max(0.2, fx.size);
        double r = reach * easeOut(p);
        double band = (0.18 + reach * 0.10) * fx.width;
        int n = clampInt(Math.round(10 * fx.density), 6, 24);
        double bx = box.pos.getX(), by = box.pos.getY(), bz = box.pos.getZ();
        double e = 0.004;
        Vec3 o = box.origin;
        int cr = fx.r, cg = fx.g, cb = fx.b;

        for (int axis = 0; axis < 3; axis++) {
            for (int side = 0; side < 2; side++) {
                for (int i = 0; i < n; i++) {
                    for (int j = 0; j < n; j++) {
                        double[] us = {(double) i / n, (double) (i + 1) / n, (double) (i + 1) / n, (double) i / n};
                        double[] vs = {(double) j / n, (double) j / n, (double) (j + 1) / n, (double) (j + 1) / n};
                        double[][] pt = new double[4][];
                        int[] al = new int[4];
                        int max = 0;
                        for (int k = 0; k < 4; k++) {
                            double[] c = faceCorner(axis, side, us[k], vs[k], bx, by, bz, e);
                            pt[k] = c;
                            double dx = c[0] - o.x, dy = c[1] - o.y, dz = c[2] - o.z;
                            double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                            double x = 1.0 - Math.abs(d - r) / band;
                            al[k] = alpha(glow + (x <= 0 ? 0 : x * x * peak));
                            max = Math.max(max, al[k]);
                        }
                        if (max <= 1) continue;
                        quad(vc, m, cr, cg, cb,
                                pt[0][0], pt[0][1], pt[0][2], al[0],
                                pt[1][0], pt[1][1], pt[1][2], al[1],
                                pt[2][0], pt[2][1], pt[2][2], al[2],
                                pt[3][0], pt[3][1], pt[3][2], al[3]);
                    }
                }
            }
        }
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

    /** Huellenradius fuer Nicht-Spieler; ein End-Crystal ist kleiner als seine Hitbox und wird zu den Enden hin schmaler. */
    private static double hullGeneric(Entity e, double frac, double generic) {
        if (e instanceof EndCrystal) {
            return 0.70 * (0.45 + 0.55 * Math.sin(Math.PI * frac));
        }
        return generic;
    }

    private static double clampD(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    /** Kleine Druckwelle, die genau am Treffpunkt startet und sich ueber die Huelle des Gegners ausbreitet. */
    private static void drawWave(VertexConsumer vc, Matrix4f m, GlowEffects.Wave w, long now, float pt) {
        GlowConfig.Fx fx = w.fx;
        double p = GlowEffects.progress(w.start, fx, now);
        if (p >= 1.0) return;
        double env = envelope(p) * fx.strength;
        double peak = 255 * env;
        if (peak <= 1) return;

        Vec3 base;
        if (w.target.isRemoved()) {
            base = w.lastPos;                  // z.B. Crystal ist schon explodiert: Welle laeuft trotzdem zu Ende
        } else {
            base = w.target.getPosition(pt);
            w.lastPos = base;
        }
        double reach = Math.max(0.15, fx.size);
        double r = reach * easeOut(p);
        double band = (0.14 + reach * 0.12) * fx.width;
        double height = w.target.getBbHeight();
        boolean human = w.target instanceof Player;
        double yaw = Math.toRadians(w.target.getYRot());
        double sideX = Math.cos(yaw), sideZ = Math.sin(yaw);
        double fwdX = -Math.sin(yaw), fwdZ = Math.cos(yaw);
        double pad = fx.offset;
        double generic = w.target.getBbWidth() / 2.0 + 0.12;

        // Treffpunkt (Fadenkreuz) auf die Huelle projizieren, damit die Welle genau dort startet
        double fracH = clampD(w.offset.y / height, 0.0, 1.0);
        double aH = (human ? interp(KEY_A, fracH) : hullGeneric(w.target, fracH, generic)) + pad;
        double bH = (human ? interp(KEY_B, fracH) : hullGeneric(w.target, fracH, generic)) + pad;
        double lxh = w.offset.x * sideX + w.offset.z * sideZ;
        double lzh = w.offset.x * fwdX + w.offset.z * fwdZ;
        double th = Math.atan2(lzh / bH, lxh / aH);
        double sx = Math.cos(th) * aH, sz = Math.sin(th) * bH;
        double hx = base.x + sideX * sx + fwdX * sz;
        double hy = base.y + height * fracH;
        double hz = base.z + sideZ * sx + fwdZ * sz;

        // Druckwellen-Ring: steht senkrecht zur Koerperoberflaeche, startet am Treffpunkt und breitet sich aus
        double nx = sideX * sx + fwdX * sz, nz = sideZ * sx + fwdZ * sz;
        double nl = Math.sqrt(nx * nx + nz * nz);
        if (nl > 1.0e-6) { nx /= nl; nz /= nl; } else { nx = fwdX; nz = fwdZ; }
        // kleiner "Knall" direkt auf dem Koerper, nur am Anfang; danach zieht die Welle ueber den Koerper
        double pr = Math.min(1.0, p / 0.6);
        double ringR = reach * 0.38 * easeOut(pr);
        double ringBw = (0.05 + ringR * 0.20) * fx.width;
        int ringA = alpha(255 * envelope(pr) * fx.strength);
        int ringN = clampInt(Math.round(40 * fx.density), 24, 100);
        if (ringA > 1) {
            discRing(vc, m, fx.r, fx.g, fx.b, ringA,
                    hx + nx * 0.04, hy, hz + nz * 0.04,
                    -nz, 0.0, nx,
                    0.0, 1.0, 0.0,
                    ringR, ringBw, ringN);
        }

        int cols = clampInt(Math.round(56 * fx.density), 28, 120);
        int rows = clampInt(Math.round(34 * fx.density), 18, 70);

        double[][][] pos = new double[rows + 1][cols + 1][3];
        int[][] al = new int[rows + 1][cols + 1];

        for (int u = 0; u <= rows; u++) {
            double frac = (double) u / rows;
            double y = base.y + height * frac;
            double a = (human ? interp(KEY_A, frac) : hullGeneric(w.target, frac, generic)) + pad;
            double b = (human ? interp(KEY_B, frac) : hullGeneric(w.target, frac, generic)) + pad;
            for (int i = 0; i <= cols; i++) {
                double ang = TWO_PI * (i % cols) / cols;
                double lx = Math.cos(ang) * a, lz = Math.sin(ang) * b;
                double px = base.x + sideX * lx + fwdX * lz;
                double pz = base.z + sideZ * lx + fwdZ * lz;
                pos[u][i][0] = px; pos[u][i][1] = y; pos[u][i][2] = pz;

                double dx = px - hx, dy = y - hy, dz = pz - hz;
                double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                double dd = d - r;
                double bandX = dd < 0 ? band * 1.6 : band * 0.7;   // Schweif hinter der Front, scharfe Front
                double x = 1.0 - Math.abs(dd) / bandX;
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

    // ---------------------------------------------------------------- Totem: kleine Druckwelle

    /** Kugelschale mit weichen Polen. */
    private static void sphere(VertexConsumer vc, Matrix4f m, int r, int g, int b, int a,
                               double cx, double cy, double cz, double rad, int stacks, int slices) {
        for (int i = 0; i < stacks; i++) {
            double v0 = Math.PI * i / stacks - Math.PI / 2.0;
            double v1 = Math.PI * (i + 1) / stacks - Math.PI / 2.0;
            double y0 = Math.sin(v0) * rad, y1 = Math.sin(v1) * rad;
            double r0 = Math.cos(v0) * rad, r1 = Math.cos(v1) * rad;
            int aa0 = alpha(a * (0.45 + 0.55 * Math.cos(v0)));
            int aa1 = alpha(a * (0.45 + 0.55 * Math.cos(v1)));
            for (int j = 0; j < slices; j++) {
                double u0 = TWO_PI * j / slices, u1 = TWO_PI * (j + 1) / slices;
                quad(vc, m, r, g, b,
                        cx + Math.cos(u0) * r0, cy + y0, cz + Math.sin(u0) * r0, aa0,
                        cx + Math.cos(u1) * r0, cy + y0, cz + Math.sin(u1) * r0, aa0,
                        cx + Math.cos(u1) * r1, cy + y1, cz + Math.sin(u1) * r1, aa1,
                        cx + Math.cos(u0) * r1, cy + y1, cz + Math.sin(u0) * r1, aa1);
            }
        }
    }

    private static void flatRing(VertexConsumer vc, Matrix4f m, int r, int g, int b, int peak,
                                 double cx, double cy, double cz, double radius, double bw, int n) {
        double inner = Math.max(0.0, radius - bw);
        double outer = radius + bw * 0.5;
        for (int i = 0; i < n; i++) {
            double a0 = TWO_PI * i / n, a1 = TWO_PI * (i + 1) / n;
            double c0 = Math.cos(a0), s0 = Math.sin(a0), c1 = Math.cos(a1), s1 = Math.sin(a1);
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
        }
    }

    /** Ring, der in einer beliebigen Ebene (Richtungen u, v) liegt. */
    private static void discRing(VertexConsumer vc, Matrix4f m, int r, int g, int b, int peak,
                                 double cx, double cy, double cz,
                                 double ux, double uy, double uz,
                                 double vx, double vy, double vz,
                                 double radius, double bw, int n) {
        double inner = Math.max(0.0, radius - bw);
        double outer = radius + bw * 0.5;
        for (int i = 0; i < n; i++) {
            double a0 = TWO_PI * i / n, a1 = TWO_PI * (i + 1) / n;
            double c0 = Math.cos(a0), s0 = Math.sin(a0), c1 = Math.cos(a1), s1 = Math.sin(a1);
            double d0x = c0 * ux + s0 * vx, d0y = c0 * uy + s0 * vy, d0z = c0 * uz + s0 * vz;
            double d1x = c1 * ux + s1 * vx, d1y = c1 * uy + s1 * vy, d1z = c1 * uz + s1 * vz;
            quad(vc, m, r, g, b,
                    cx + d0x * inner, cy + d0y * inner, cz + d0z * inner, 0,
                    cx + d0x * radius, cy + d0y * radius, cz + d0z * radius, peak,
                    cx + d1x * radius, cy + d1y * radius, cz + d1z * radius, peak,
                    cx + d1x * inner, cy + d1y * inner, cz + d1z * inner, 0);
            quad(vc, m, r, g, b,
                    cx + d0x * radius, cy + d0y * radius, cz + d0z * radius, peak,
                    cx + d0x * outer, cy + d0y * outer, cz + d0z * outer, 0,
                    cx + d1x * outer, cy + d1y * outer, cz + d1z * outer, 0,
                    cx + d1x * radius, cy + d1y * radius, cz + d1z * radius, peak);
        }
    }

    /** Senkrechte Wand um die Mitte: in der Mitte hell, oben und unten transparent. */
    private static void shockCylinder(VertexConsumer vc, Matrix4f m, int r, int g, int b, int peak,
                                      double cx, double cy, double cz, double radius, double halfH, int n) {
        for (int i = 0; i < n; i++) {
            double a0 = TWO_PI * i / n, a1 = TWO_PI * (i + 1) / n;
            double x0 = cx + Math.cos(a0) * radius, z0 = cz + Math.sin(a0) * radius;
            double x1 = cx + Math.cos(a1) * radius, z1 = cz + Math.sin(a1) * radius;
            quad(vc, m, r, g, b,
                    x0, cy - halfH, z0, 0, x1, cy - halfH, z1, 0,
                    x1, cy, z1, peak, x0, cy, z0, peak);
            quad(vc, m, r, g, b,
                    x0, cy, z0, peak, x1, cy, z1, peak,
                    x1, cy + halfH, z1, 0, x0, cy + halfH, z0, 0);
        }
    }

    /** Totem-Pop: zwei kurz aufeinanderfolgende Druckwellen (Wand + Bodenring), klein und nah am Gegner. */
    private static void drawBurst(VertexConsumer vc, Matrix4f m, GlowEffects.Burst bu, long now) {
        GlowConfig.Fx fx = bu.fx;
        double p = GlowEffects.progress(bu.start, fx, now);
        if (p >= 1.0) return;

        double size = Math.max(0.2, fx.size);
        int n = clampInt(Math.round(56 * fx.density), 28, 120);
        double cx = bu.center.x, cy = bu.center.y, cz = bu.center.z;

        for (int k = 0; k < 2; k++) {
            double delay = k * 0.22;
            double pk = (p - delay) / (1.0 - delay);
            if (pk <= 0.0 || pk >= 1.0) continue;
            double env = envelope(pk) * fx.strength * (k == 0 ? 1.0 : 0.65);
            int peak = alpha(255 * env * 0.85);
            if (peak <= 1) continue;
            double radius = size * (0.35 + 0.65 * easeOut(pk));
            double bw = (0.10 + radius * 0.14) * fx.width;
            double halfH = (0.18 + 0.22 * size) * fx.width;
            shockCylinder(vc, m, fx.r, fx.g, fx.b, peak, cx, cy, cz, radius, halfH, n);
            flatRing(vc, m, fx.r, fx.g, fx.b, peak, cx, cy, cz, radius, bw, n);
        }
    }
}
