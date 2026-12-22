package de.dungeoncrawler.structure;

import org.bukkit.Location;
import org.bukkit.block.data.BlockData;

import java.util.List;

/** Bauplan einer Missions-Struktur. Alles wird aus normalen Blöcken per Code erzeugt. */
public interface Design {
    /** Ergebnis des Baus: Startpunkt (mit Blickrichtung) und Spawnpunkte der Gegner. */
    record Layout(Location start, List<Location> spawns) {}

    String id();

    /** Anzeigename, z. B. für /dc mission liste. */
    String name();

    /** Halbe Kantenlänge der Grundfläche (Fläche = 2·half+1). */
    int half();

    /** Höhe über dem Boden, die frei geräumt wird. */
    int height();

    /** Fundament unter der Bodenplatte (füllt Senken bis zum Gelände auf). */
    BlockData foundation();

    /** Schmaler Rand rund um die Struktur, damit sie ins Gelände übergeht. */
    BlockData skirt();

    /** Fassung des Bauplans. Steigt sie, werden schon errichtete Strukturen beim nächsten Start neu gebaut. */
    default int version() {
        return 1;
    }

    Layout build(Build b);
}
