Glow Effects - Fabric, Minecraft 1.21.11 (Mojang-Mappings, Java 21)

JAR bauen ohne lokale Installation (GitHub Actions):
  1. Auf github.com ein neues Repository anlegen.
  2. Den Inhalt dieses Ordners hochladen (inkl. des Ordners .github).
  3. Reiter "Actions" -> Workflow "build" -> nach dem Lauf unter "Artifacts" glowmod-jar herunterladen.
  4. Die JAR zusammen mit Fabric API (1.21.11) in den mods-Ordner legen.

Lokal bauen: JDK 21 und Gradle 9.2.1 installieren, dann im Ordner "gradle build" ausfuehren.
JAR liegt danach in build/libs/glowmod-1.0.0.jar.

Im Spiel: Taste K oeffnet das Menue (unter Steuerung aenderbar).
