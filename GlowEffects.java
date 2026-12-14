package de.glowmod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class GlowEffects {

    private static class Ring {
        Vec3 center; int age; int max; GlowConfig.Fx fx;
    }
    private static class Box {
        BlockPos pos; int age; int max; GlowConfig.Fx fx;
    }
    private static class Wave {
        Entity target; Vec3 offset; int age; int max; GlowConfig.Fx fx;
    }

    private static final List<Ring> RINGS = new ArrayList<>();
    private static final List<Box> BOXES = new ArrayList<>();
    private static final List<Wave> WAVES = new ArrayList<>();

    private static int ticks(GlowConfig.Fx fx) {
        return Math.max(1, Math.round(fx.seconds * 20f));
    }

    /** Spawnt direkt ueber die Partikel-Engine, damit die Video-Einstellung "Partikel: Minimal" nichts verschluckt. */
    private static void spawn(DustParticleOptions opt, double x, double y, double z,
                              double vx, double vy, double vz) {
        Minecraft.getInstance().particleEngine.createParticle(opt, x, y, z, vx, vy, vz);
    }

    private static float clampScale(float s) {
        return Math.max(0.1f, Math.min(4.0f, s));
    }

    public static void addRing(Vec3 center, GlowConfig.Fx fx) {
        if (!fx.enabled) return;
        Ring r = new Ring();
        r.center = center; r.fx = fx; r.max = ticks(fx);
        RINGS.add(r);
    }

    public static void addBlockFlash(BlockPos pos) {
        GlowConfig.Fx fx = GlowConfig.get().block;
        if (!fx.enabled) return;
        Box b = new Box();
        b.pos = pos.immutable(); b.fx = fx; b.max = ticks(fx);
        BOXES.add(b);
    }

    /** Impulswelle, die vom Treffpunkt aus ueber den Koerper des Gegners laeuft. */
    public static void addHitWave(Entity target, Vec3 hitPoint, GlowConfig.Fx fx) {
        if (!fx.enabled) return;
        Wave w = new Wave();
        w.target = target;
        w.offset = hitPoint.subtract(target.position());
        w.fx = fx;
        w.max = ticks(fx);
        WAVES.add(w);
    }

    /** Pro Client-Tick aufrufen. */
    public static void tick() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            RINGS.clear(); BOXES.clear(); WAVES.clear();
            return;
        }

        // Ringe (Totem, Mace): Welle von der Mitte nach aussen
        Iterator<Ring> ri = RINGS.iterator();
        while (ri.hasNext()) {
            Ring r = ri.next();
            GlowConfig.Fx fx = r.fx;
            double radius = Math.max(0.3, fx.size) * (r.age + 1) / r.max;
            DustParticleOptions opt = new DustParticleOptions(0xFF000000 | fx.rgb(), clampScale(fx.width));
            for (int pass = 0; pass < 2; pass++) {
                double rad = pass == 0 ? radius : radius * 0.82;
                int n = Math.max(10, (int) (rad * 10 * fx.density));
                for (int i = 0; i < n; i++) {
                    double a = (Math.PI * 2 * i) / n;
                    spawn(opt,
                            r.center.x + Math.cos(a) * rad, r.center.y, r.center.z + Math.sin(a) * rad,
                            0, 0, 0);
                }
            }
            if (++r.age >= r.max) ri.remove();
        }

        // Block-Rand
        Iterator<Box> bi = BOXES.iterator();
        while (bi.hasNext()) {
            Box b = bi.next();
            GlowConfig.Fx fx = b.fx;
            int steps = Math.max(2, Math.round(4 * fx.density));
            DustParticleOptions opt = new DustParticleOptions(0xFF000000 | fx.rgb(), clampScale(fx.width));
            for (int axis = 0; axis < 3; axis++) {
                int a1 = (axis + 1) % 3, a2 = (axis + 2) % 3;
                for (int e = 0; e < 4; e++) {
                    double va = e & 1, vb = (e >> 1) & 1;
                    for (int s = 0; s <= steps; s++) {
                        double[] p = new double[3];
                        p[axis] = (double) s / steps;
                        p[a1] = va;
                        p[a2] = vb;
                        spawn(opt, b.pos.getX() + p[0], b.pos.getY() + p[1], b.pos.getZ() + p[2], 0, 0, 0);
                    }
                }
            }
            if (++b.age >= b.max) bi.remove();
        }

        // Treffer-Welle: Band aus Partikeln auf der Koerperoberflaeche, das sich vom Treffpunkt ausbreitet
        Iterator<Wave> wi = WAVES.iterator();
        while (wi.hasNext()) {
            Wave w = wi.next();
            if (w.target.isRemoved()) { wi.remove(); continue; }
            GlowConfig.Fx fx = w.fx;
            Vec3 base = w.target.position();
            Vec3 hit = base.add(w.offset);
            double reach = Math.max(0.3, fx.size);
            double r = reach * (w.age + 1) / w.max;
            double band = 0.2 + reach * 0.04;
            double height = w.target.getBbHeight();
            double rad = w.target.getBbWidth() / 2.0 + 0.1;
            int around = Math.max(8, Math.round(18 * fx.density));
            int up = Math.max(6, Math.round(14 * fx.density));
            DustParticleOptions opt = new DustParticleOptions(0xFF000000 | fx.rgb(), clampScale(fx.width));
            for (int a = 0; a < around; a++) {
                double ang = (Math.PI * 2 * a) / around;
                double px = base.x + Math.cos(ang) * rad;
                double pz = base.z + Math.sin(ang) * rad;
                for (int u = 0; u <= up; u++) {
                    double py = base.y + height * u / up;
                    double dx = px - hit.x, dy = py - hit.y, dz = pz - hit.z;
                    double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (Math.abs(d - r) <= band) {
                        spawn(opt, px, py, pz, 0, 0, 0);
                    }
                }
            }
            if (++w.age >= w.max) wi.remove();
        }
    }

    // Die dauerhafte Spieler-Kontur ist entfernt; diese Methoden bleiben nur,
    // damit der (jetzt wirkungslose) EntityMixin weiter kompiliert.
    public static boolean shouldGlow(Entity e) {
        return false;
    }

    public static int auraColor() {
        return 0xFFFFFF;
    }
}
