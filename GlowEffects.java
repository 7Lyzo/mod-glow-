package de.glowmod;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Verwaltet die laufenden Effekte. Gezeichnet werden sie in {@link GlowRenderer}. */
public class GlowEffects {

    private static final Logger LOG = LoggerFactory.getLogger("glowmod");

    public static void debug(String msg) {
        LOG.info("[glowmod] {}", msg);
    }

    public static class Ring {
        public Vec3 center; public long start; public GlowConfig.Fx fx;
    }
    public static class Box {
        public BlockPos pos; public Vec3 origin; public long start; public GlowConfig.Fx fx;
    }
    public static class Burst {
        public Vec3 center; public long start; public GlowConfig.Fx fx;
    }
    public static class Wave {
        public Entity target; public Vec3 offset; public Vec3 lastPos; public long start; public GlowConfig.Fx fx;
    }

    private static final List<Ring> RINGS = new CopyOnWriteArrayList<>();
    private static final List<Box> BOXES = new CopyOnWriteArrayList<>();
    private static final List<Wave> WAVES = new CopyOnWriteArrayList<>();
    private static final List<Burst> BURSTS = new CopyOnWriteArrayList<>();

    public static List<Ring> rings() { return RINGS; }
    public static List<Box> boxes() { return BOXES; }
    public static List<Wave> waves() { return WAVES; }
    public static List<Burst> bursts() { return BURSTS; }

    public static boolean hasEffects() {
        return !RINGS.isEmpty() || !BOXES.isEmpty() || !WAVES.isEmpty() || !BURSTS.isEmpty();
    }

    public static void addRing(Vec3 center, GlowConfig.Fx fx) {
        if (!fx.enabled || !GlowConfig.get().modEnabled) return;
        Ring r = new Ring();
        r.center = center; r.fx = fx; r.start = System.nanoTime();
        RINGS.add(r);
    }

    /** Ring, der erst nach einer kurzen Verzoegerung startet (zweite Welle des Finishers). */
    public static void addRingDelayed(Vec3 center, GlowConfig.Fx fx, double delaySeconds) {
        if (!fx.enabled || !GlowConfig.get().modEnabled) return;
        Ring r = new Ring();
        r.center = center; r.fx = fx; r.start = System.nanoTime() + (long) (delaySeconds * 1.0e9);
        RINGS.add(r);
    }

    // ---------------------------------------------------------------- Kill-Finisher

    private static Entity lastTarget = null;
    private static long lastHitTime = 0;
    private static boolean finisherDone = false;

    /** Merkt sich, wen man zuletzt geschlagen hat. */
    public static void noteHit(Entity target) {
        lastTarget = target;
        lastHitTime = System.nanoTime();
        finisherDone = false;
    }

    private static boolean recentHit(Entity e) {
        return e != null && e == lastTarget && !finisherDone
                && System.nanoTime() - lastHitTime < 3_000_000_000L;
    }

    /** Wird aufgerufen, wenn der Server meldet, dass ein Lebewesen stirbt. */
    public static void onDeathEvent(Entity e) {
        if (recentHit(e)) triggerFinisher(e, false);
    }

    /** Pro Tick: ist das zuletzt geschlagene Ziel gestorben? */
    private static void checkKill() {
        if (lastTarget == null || finisherDone) return;
        if (System.nanoTime() - lastHitTime > 3_000_000_000L) {
            lastTarget = null;
            return;
        }
        if (lastTarget instanceof LivingEntity le && le.isDeadOrDying()) {
            triggerFinisher(le, false);
        }
    }

    /** Zwei grosse Impulswellen um das Ziel. */
    public static void triggerFinisher(Entity e, boolean test) {
        finisherDone = true;
        GlowConfig c = GlowConfig.get();
        if (!test && c.finisherPlayersOnly && !(e instanceof Player)) return;
        Vec3 center = e.position().add(0, 0.15, 0);
        debug("Kill-Finisher");
        addRing(center, c.finisher);
        addRingDelayed(center, c.finisher, 0.2);
    }

    /** Kleine Druckwelle mit Aufblitzen (Totem-Pop). */
    public static void addBurst(Vec3 center, GlowConfig.Fx fx) {
        if (!fx.enabled || !GlowConfig.get().modEnabled) return;
        Burst b = new Burst();
        b.center = center; b.fx = fx; b.start = System.nanoTime();
        BURSTS.add(b);
    }

    /** Druckwelle auf dem platzierten Block, startet dort, wo man geklickt hat. */
    public static void addBlockFlash(BlockPos pos, Vec3 origin) {
        GlowConfig.Fx fx = GlowConfig.get().block;
        if (!fx.enabled || !GlowConfig.get().modEnabled) return;
        Box b = new Box();
        b.pos = pos.immutable(); b.origin = origin; b.fx = fx; b.start = System.nanoTime();
        BOXES.add(b);
    }

    /** Impulswelle, die vom Treffpunkt aus ueber den Koerper (und die Ruestung) des Gegners laeuft. */
    public static void addHitWave(Entity target, Vec3 hitPoint, GlowConfig.Fx fx) {
        if (!fx.enabled || !GlowConfig.get().modEnabled) return;
        Wave w = new Wave();
        w.target = target;
        w.offset = hitPoint.subtract(target.position());
        w.lastPos = target.position();
        w.fx = fx;
        w.start = System.nanoTime();
        WAVES.add(w);
    }

    public static double progress(long start, GlowConfig.Fx fx, long now) {
        double dur = Math.max(0.05, fx.seconds) * 1.0e9;
        return (now - start) / dur;
    }

    /** Pro Client-Tick: abgelaufene Effekte entfernen. */
    public static void tick() {
        if (Minecraft.getInstance().level == null) {
            RINGS.clear(); BOXES.clear(); WAVES.clear(); BURSTS.clear();
            return;
        }
        checkKill();
        long now = System.nanoTime();
        RINGS.removeIf(r -> progress(r.start, r.fx, now) >= 1.0);
        BOXES.removeIf(b -> progress(b.start, b.fx, now) >= 1.0);
        BURSTS.removeIf(b -> progress(b.start, b.fx, now) >= 1.0);
        WAVES.removeIf(w -> progress(w.start, w.fx, now) >= 1.0);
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
