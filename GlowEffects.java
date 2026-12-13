package de.glowmod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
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

    private static final List<Ring> RINGS = new ArrayList<>();
    private static final List<Box> BOXES = new ArrayList<>();

    private static int ticks(GlowConfig.Fx fx) {
        return Math.max(1, Math.round(fx.seconds * 20f));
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

    /** Pro Client-Tick aufrufen. */
    public static void tick() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            RINGS.clear(); BOXES.clear();
            return;
        }

        Iterator<Ring> ri = RINGS.iterator();
        while (ri.hasNext()) {
            Ring r = ri.next();
            GlowConfig.Fx fx = r.fx;
            double radius = Math.max(0.3, fx.size) * (r.age + 1) / r.max;
            int n = Math.max(10, (int) (radius * 10 * fx.density));
            DustParticleOptions opt = new DustParticleOptions(fx.rgb(), clampScale(fx.width));
            for (int i = 0; i < n; i++) {
                double a = (Math.PI * 2 * i) / n;
                level.addParticle(opt,
                        r.center.x + Math.cos(a) * radius, r.center.y, r.center.z + Math.sin(a) * radius,
                        0, 0, 0);
            }
            if (++r.age >= r.max) ri.remove();
        }

        Iterator<Box> bi = BOXES.iterator();
        while (bi.hasNext()) {
            Box b = bi.next();
            GlowConfig.Fx fx = b.fx;
            int steps = Math.max(2, Math.round(4 * fx.density));
            DustParticleOptions opt = new DustParticleOptions(fx.rgb(), clampScale(fx.width));
            for (int axis = 0; axis < 3; axis++) {
                int a1 = (axis + 1) % 3, a2 = (axis + 2) % 3;
                for (int e = 0; e < 4; e++) {
                    double va = e & 1, vb = (e >> 1) & 1;
                    for (int s = 0; s <= steps; s++) {
                        double[] p = new double[3];
                        p[axis] = (double) s / steps;
                        p[a1] = va;
                        p[a2] = vb;
                        level.addParticle(opt, b.pos.getX() + p[0], b.pos.getY() + p[1], b.pos.getZ() + p[2], 0, 0, 0);
                    }
                }
            }
            if (++b.age >= b.max) bi.remove();
        }
    }

    private static float clampScale(float s) {
        return Math.max(0.1f, Math.min(4.0f, s));
    }

    // ---------- Spieler-Aura (Vanilla-Glow-Kontur mit eigener Farbe) ----------

    public static boolean shouldGlow(Entity e) {
        if (!(e instanceof Player p)) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || p == mc.player || p.isSpectator()) return false;
        GlowConfig c = GlowConfig.get();
        if (!c.aura.enabled) return false;
        if (mc.player.distanceToSqr(p) > (double) c.auraRadius * c.auraRadius) return false;
        if (c.auraOnlyVisible && !mc.player.hasLineOfSight(p)) return false;
        return true;
    }

    public static int auraColor() {
        GlowConfig c = GlowConfig.get();
        double t = System.currentTimeMillis() / 1000.0;
        double pulse = 0.5 + 0.5 * Math.sin(t * c.auraPulseSpeed * Math.PI * 2);
        double f = (1.0 - c.auraIntensity * (1.0 - pulse)) * c.auraBrightness;
        f = Math.max(0.0, Math.min(1.0, f));
        int r = (int) (c.aura.r * f), g = (int) (c.aura.g * f), b = (int) (c.aura.b * f);
        return (r << 16) | (g << 8) | b;
    }
}
