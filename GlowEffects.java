package de.glowmod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class GlowEffects {

    private static final Logger LOG = LoggerFactory.getLogger("glowmod");
    private static int spawnedOk = 0, spawnedNull = 0;
    private static long lastLog = 0;

    /** Diagnose: Meldung ins Log und in die Aktionsleiste ueber der Hotbar. */
    public static void debug(String msg) {
        LOG.info("[glowmod] {}", msg);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.literal("Glow: " + msg), true);
        }
    }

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

    /** Spawnt direkt ueber die Partikel-Engine, damit "Partikel: Minimal" nichts verschluckt. */
    private static void spawn(DustParticleOptions opt, double x, double y, double z,
                              double vx, double vy, double vz) {
        Particle p = Minecraft.getInstance().particleEngine.createParticle(opt, x, y, z, vx, vy, vz);
        if (p != null) spawnedOk++; else spawnedNull++;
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

    /** Impulswelle, die vom Treffpunkt aus ueber den Koerper (und die Ruestung) des Gegners laeuft. */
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

        // Treffer-Welle: Partikelband auf einer Huelle um den Gegner (Ellipsen je Koerperteil,
        // damit die Welle ueber Ruestung und Arme laeuft), das sich vom Treffpunkt ausbreitet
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
            boolean human = w.target instanceof Player;
            double yaw = Math.toRadians(w.target.getYRot());
            double sideX = Math.cos(yaw), sideZ = Math.sin(yaw);
            double fwdX = -Math.sin(yaw), fwdZ = Math.cos(yaw);
            int around = Math.max(12, Math.round(24 * fx.density));
            int up = Math.max(8, Math.round(16 * fx.density));
            DustParticleOptions opt = new DustParticleOptions(0xFF000000 | fx.rgb(), clampScale(fx.width));
            for (int u = 0; u <= up; u++) {
                double frac = (double) u / up;
                double py = base.y + height * frac;
                double a, b;
                if (human) {
                    if (frac < 0.40) { a = 0.30; b = 0.22; }        // Beine
                    else if (frac < 0.80) { a = 0.55; b = 0.27; }   // Rumpf mit Armen
                    else { a = 0.34; b = 0.34; }                    // Kopf
                } else {
                    a = b = w.target.getBbWidth() / 2.0 + 0.12;
                }
                a += fx.offset;
                b += fx.offset;
                for (int i = 0; i < around; i++) {
                    double ang = (Math.PI * 2 * i) / around;
                    double lx = Math.cos(ang) * a, lz = Math.sin(ang) * b;
                    double px = base.x + sideX * lx + fwdX * lz;
                    double pz = base.z + sideZ * lx + fwdZ * lz;
                    double dx = px - hit.x, dy = py - hit.y, dz = pz - hit.z;
                    double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (Math.abs(d - r) <= band) {
                        spawn(opt, px, py, pz, 0, 0, 0);
                    }
                }
            }
            if (++w.age >= w.max) wi.remove();
        }

        if ((spawnedOk + spawnedNull) > 0 && System.currentTimeMillis() - lastLog > 400) {
            LOG.info("[glowmod] Partikel erzeugt: {} ok, {} abgelehnt", spawnedOk, spawnedNull);
            spawnedOk = 0; spawnedNull = 0;
            lastLog = System.currentTimeMillis();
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
