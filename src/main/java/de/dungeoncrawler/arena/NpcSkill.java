package de.dungeoncrawler.arena;

import net.kyori.adventure.key.Key;

/** Können eines Arena-NPCs: wie schnell, genau und überlegt er kämpft. Seine Ausrüstung ist davon unabhängig. */
public enum NpcSkill {
    ANFAENGER("Lutz", "Anfänger", "<green>", "steve", 12, 0.50, 9, 9.0, 160, 0.20, 0.0, 0.80, 14, 0.0, 0.30,
            "Reagiert langsam und schlägt oft daneben."),
    GEUEBT("Mira", "Geübt", "<yellow>", "noor", 8, 0.65, 14, 6.0, 110, 0.30, 0.3, 0.90, 8, 0.1, 0.50,
            "Kennt die Grundlagen, macht aber Fehler."),
    ERFAHREN("Falk", "Erfahren", "<gold>", "kai", 5, 0.80, 22, 3.5, 70, 0.40, 0.6, 1.0, 4, 0.25, 0.80,
            "Weicht seitlich aus und trinkt rechtzeitig."),
    MEISTER("Runa", "Meister", "<red>", "zuri", 3, 0.90, 35, 1.8, 45, 0.45, 0.9, 1.0, 1, 0.45, 1.10,
            "Zielt voraus und setzt Artefakte gezielt ein."),
    LEGENDE("Varo", "Legende", "<#c58cff>", "ari", 1, 1.0, 60, 0.7, 25, 0.50, 1.0, 1.0, 0, 0.70, 1.40,
            "Kaum ein Fehler, kaum eine Atempause.");

    /** Name des Kämpfers und Bezeichnung der Stufe. */
    public final String fighter, label;
    public final String color;
    public final String description;
    /** Aussehen: eine der Standard-Spielerfiguren von Minecraft. */
    final Key skin;
    /** Verzögerung, mit der er Bewegungen des Gegners wahrnimmt (Ticks). */
    final int reaction;
    /** Anteil der Hiebe in Reichweite, die treffen. */
    final double accuracy;
    /** Drehtempo (Grad pro Tick) und Streuung beim Zielen (Grad). */
    final double turn, spread;
    /** Mittlerer Abstand zwischen zwei Artefakten (Ticks). */
    final int artifactGap;
    /** Unter diesem Lebensanteil greift er zum Heiltrank. */
    final double healBelow;
    /** Wie stark er seitlich ausweicht (0-1) und Faktor auf sein Lauftempo. */
    final double strafe, speed;
    /** Zusätzliche Pause zwischen zwei Hieben (Ticks). */
    final int attackPause;
    /** Anteil der Hiebe, die er als Sprungtreffer versucht. */
    final double crit;
    /** Faktor auf die Belohnung für einen Sieg gegen ihn. */
    public final double reward;

    NpcSkill(String fighter, String label, String color, String skin, int reaction, double accuracy, double turn, double spread,
             int artifactGap, double healBelow, double strafe, double speed, int attackPause, double crit, double reward, String description) {
        this.fighter = fighter;
        this.label = label;
        this.color = color;
        this.skin = Key.key("entity/player/wide/" + skin);
        this.reaction = reaction;
        this.accuracy = accuracy;
        this.turn = turn;
        this.spread = spread;
        this.artifactGap = artifactGap;
        this.healBelow = healBelow;
        this.strafe = strafe;
        this.speed = speed;
        this.attackPause = attackPause;
        this.crit = crit;
        this.reward = reward;
        this.description = description;
    }

    public static NpcSkill at(int i) {
        return values()[Math.clamp(i, 0, values().length - 1)];
    }
}
