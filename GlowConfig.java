package de.glowmod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

public class GlowConfig {

    /** Einstellungen eines Effekts. */
    public static class Fx {
        public boolean enabled = true;
        public int r = 255, g = 255, b = 255;
        public float size = 3.0f;     // Reichweite / Ring-Radius in Bloecken
        public float width = 1.0f;    // Partikelgroesse ("Breite")
        public float seconds = 0.5f;  // Dauer
        public float density = 1.0f;  // Partikeldichte
        public float strength = 1.0f; // Helligkeit des Effekts
        public float offset = 0.05f;  // Abstand der Treffer-Welle zum Koerper/zur Ruestung

        public Fx() {}
        public Fx(int r, int g, int b, float size, float width, float seconds) {
            this.r = r; this.g = g; this.b = b;
            this.size = size; this.width = width; this.seconds = seconds;
        }
        public int rgb() { return (r << 16) | (g << 8) | b; }
    }

    public Fx hit = new Fx(120, 220, 255, 1.0f, 1.0f, 0.4f);
    public Fx block = new Fx(255, 255, 255, 1.4f, 1.0f, 0.4f);
    public Fx totem = new Fx(255, 215, 0, 1.1f, 1.0f, 0.35f);
    public Fx crystal = new Fx(255, 140, 255, 0.6f, 0.8f, 0.3f);
    public Fx finisher = new Fx(255, 70, 70, 5.5f, 1.2f, 0.7f);   // Kill-Finisher: zwei grosse Wellen
    public boolean finisherPlayersOnly = true;
    public Fx mace = new Fx(170, 230, 255, 4.0f, 1.0f, 0.6f);
    public boolean totemIncludeSelf = false;
    public String theme = "winter";   // Menue-Design
    public boolean modEnabled = true;        // Hauptschalter: Mod komplett an/aus
    public boolean cleanerHit = false;       // "Cleaner Hit": Bedrock-aehnliche Handanimation (nur Optik)
    public boolean cleanerKeepHand = true;   // Hand sinkt beim Schlagen nicht ab
    public float cleanerSpeed = 1.8f;
    public float cleanerPush = 1.0f;         // wie weit das Item zur Mitte/nach vorn geht
    public float cleanerTilt = 1.0f;         // wie stark das Item schraeg kippt (0 = gar nicht)
    public float saturation = 100f;          // Farbsaettigung des Spielbilds in Prozent (100 = normal)        // Schwung-Tempo
    public int version = 0;

    { hit.offset = 0.10f; }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static GlowConfig instance;

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("glowmod2.json");
    }

    public static GlowConfig get() {
        if (instance == null) load();
        return instance;
    }

    public static void load() {
        try {
            Path p = path();
            if (Files.exists(p)) instance = GSON.fromJson(Files.readString(p), GlowConfig.class);
        } catch (Exception ignored) {}
        if (instance == null) {
            instance = new GlowConfig();
            instance.version = 5;
        } else {
            if (instance.version < 2) {
                // kleinere Treffer-Welle und Totem-Druckwelle, Farben bleiben erhalten
                instance.hit.size = 0.8f; instance.hit.seconds = 0.35f; instance.hit.width = 0.8f;
                instance.totem.size = 1.2f; instance.totem.seconds = 0.3f; instance.totem.width = 0.8f;
                instance.version = 2;
            }
            if (instance.version < 3) {
                // Block-Effekt ist jetzt eine Druckwelle auf dem Block
                instance.block.size = 1.4f; instance.block.seconds = 0.4f; instance.block.width = 1.0f;
                instance.version = 3;
            }
            if (instance.version < 4) {
                // Treffer-Welle besser sichtbar, Totem-Flash leichter
                instance.hit.size = 1.0f; instance.hit.seconds = 0.4f; instance.hit.width = 1.0f; instance.hit.offset = 0.10f;
                instance.totem.size = 1.0f; instance.totem.seconds = 0.22f;
                instance.version = 4;
            }
            if (instance.version < 5) {
                // Totem als doppelte Druckwelle, Treffer als echte Druckwelle (andere Standardwerte)
                instance.hit.size = 1.0f; instance.hit.width = 1.0f; instance.hit.seconds = 0.4f;
                instance.totem.size = 1.1f; instance.totem.width = 1.0f; instance.totem.seconds = 0.35f;
                instance.version = 5;
            }
        }
    }

    public static void save() {
        try {
            Files.writeString(path(), GSON.toJson(get()));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
