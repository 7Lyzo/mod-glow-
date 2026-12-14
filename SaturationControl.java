package de.glowmod;

import de.glowmod.mixin.GameRendererInvoker;
import de.glowmod.mixin.GameRendererPostAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * Farbsaettigung des Spielbilds ueber einen Bildfilter (Post-Effekt).
 * Es gibt feste Stufen von 0 % bis 200 % in 25er-Schritten; 100 % = kein Filter.
 * Nur Optik, rein auf dem eigenen Bildschirm.
 */
public class SaturationControl {

    public static volatile String state = "aus";
    private static String applied = null;
    private static int attempts = 0;
    private static String failedId = null;

    public static int snap(float pct) {
        int step = Math.round(pct / 25f) * 25;
        return Math.max(0, Math.min(200, step));
    }

    public static String fileFor(float pct) {
        int step = snap(pct);
        if (step == 100) return null;
        return String.format("saturation_%03d", step);
    }

    public static void tick(Minecraft mc) {
        Object gr = mc.gameRenderer;
        if (!(gr instanceof GameRendererInvoker inv)) {
            state = "nicht verfügbar";
            return;
        }
        GlowConfig c = GlowConfig.get();
        String want = c.modEnabled ? fileFor(c.saturation) : null;
        boolean canRead = gr instanceof GameRendererPostAccessor;
        Identifier current = canRead ? ((GameRendererPostAccessor) gr).glowmod$getPostEffectId() : null;

        if (want == null) {
            if (applied != null) {
                if (!canRead || (current != null && "glowmod".equals(current.getNamespace()))) {
                    inv.glowmod$clearPostEffect();
                }
                applied = null;
            }
            attempts = 0;
            state = "aus (100 %)";
            return;
        }
        if (mc.level == null) {
            applied = null;
            attempts = 0;
            return;
        }
        if (want.equals(failedId)) {
            state = "Fehler beim Laden";
            return;
        }
        Identifier id = Identifier.fromNamespaceAndPath("glowmod", want);

        if (canRead) {
            if (current != null && !"glowmod".equals(current.getNamespace())) {
                state = "pausiert (anderer Effekt aktiv)";
                return;
            }
            if (id.equals(current)) {
                applied = want;
                attempts = 0;
                state = "aktiv";
                return;
            }
            if (!want.equals(applied)) attempts = 0;
            if (attempts % 40 == 0) inv.glowmod$setPostEffect(id);
            applied = want;
            attempts++;
            if (attempts > 120) {
                failedId = want;
                state = "Fehler beim Laden";
            } else {
                state = "wird geladen";
            }
        } else {
            attempts++;
            if (!want.equals(applied) || attempts > 100) {
                inv.glowmod$setPostEffect(id);
                applied = want;
                attempts = 0;
            }
            state = "aktiv";
        }
    }
}
