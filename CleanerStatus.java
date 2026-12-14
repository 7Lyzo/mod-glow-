package de.glowmod;

/** Merkt sich, welche Teile von "Cleaner Hit" im Spiel tatsaechlich eingehaengt sind (fuer die Anzeige im Menue). */
public class CleanerStatus {
    public static volatile boolean handSeen = false;   // Hand-Hoehe (kein Absenken) ist eingehaengt
    public static volatile boolean armSeen = false;    // Schwung der Ego-Perspektive ist eingehaengt
    public static volatile boolean swingSeen = false;  // Ersatz-Hook (Angriffsanimation) hat gegriffen
    public static volatile boolean leanInstalled = false; // eigener Vorwaerts-Stoss ist eingehaengt

    // Werte fuer den aktuellen Aufruf des Hand-Renderers
    public static float cleanerSwing = 0.0f;
    public static boolean zeroed = false;

    /** Schwung schneller machen: Fortschritt 0..1 wird entsprechend hochskaliert. */
    public static float speedUp(float p) {
        if (p <= 0.0f) return p;
        float speed = Math.max(1.0f, GlowConfig.get().cleanerSpeed);
        return Math.min(1.0f, p * speed);
    }
}
