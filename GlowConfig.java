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
        public float offset = 0.05f;  // Abstand der Treffer-Welle zum Koerper/zur Ruestung

        public Fx() {}
        public Fx(int r, int g, int b, float size, float width, float seconds) {
            this.r = r; this.g = g; this.b = b;
            this.size = size; this.width = width; this.seconds = seconds;
        }
        public int rgb() { return (r << 16) | (g << 8) | b; }
    }

    public Fx hit = new Fx(120, 220, 255, 1.8f, 0.8f, 0.45f);
    public Fx block = new Fx(255, 255, 255, 0f, 0.6f, 0.3f);
    public Fx totem = new Fx(255, 215, 0, 3.0f, 1.0f, 0.5f);
    public Fx mace = new Fx(170, 230, 255, 4.0f, 1.0f, 0.6f);
    public boolean totemIncludeSelf = false;
    public String theme = "winter";   // Menue-Design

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
        if (instance == null) instance = new GlowConfig();
    }

    public static void save() {
        try {
            Files.writeString(path(), GSON.toJson(get()));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
