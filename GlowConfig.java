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
        public float size = 3.0f;     // Ring-Radius in Bloecken
        public float width = 1.0f;    // Partikelgroesse ("Breite")
        public float seconds = 0.5f;  // Dauer
        public float density = 1.0f;  // Partikeldichte

        public Fx() {}
        public Fx(int r, int g, int b, float size, float width, float seconds) {
            this.r = r; this.g = g; this.b = b;
            this.size = size; this.width = width; this.seconds = seconds;
        }
        public int rgb() { return (r << 16) | (g << 8) | b; }
    }

    public Fx aura = new Fx(0, 255, 255, 0, 0, 0);
    public Fx block = new Fx(255, 255, 255, 0, 0.6f, 0.3f);
    public Fx totem = new Fx(255, 215, 0, 3.0f, 1.0f, 0.5f);
    public Fx mace = new Fx(255, 60, 60, 3.0f, 1.0f, 0.5f);

    public float auraRadius = 32f;
    public float auraPulseSpeed = 1.0f;     // Pulse pro Sekunde
    public float auraIntensity = 0.5f;      // Pulstiefe (0 = konstant, 1 = voll an/aus)
    public float auraBrightness = 1.0f;     // Gesamthelligkeit ("Transparenz")
    public boolean auraOnlyVisible = true;  // nur Spieler mit Sichtlinie
    public boolean totemIncludeSelf = false;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static GlowConfig instance;

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("glowmod.json");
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
