package de.dungeoncrawler.structure.designs;

import de.dungeoncrawler.structure.Build;
import de.dungeoncrawler.structure.Design;
import org.bukkit.Location;

import java.util.ArrayList;
import java.util.List;

/** Gemeinsame Hilfen der Baupläne. */
abstract class Base implements Design {
    /** Kette (seit 1.21.9 heißt sie iron_chain). */
    static final org.bukkit.block.data.BlockData CHAIN = Build.first("iron_chain[axis=y]", "chain[axis=y]");

    /** Spawnpunkte (x, z Paare) auf Standhöhe y = 1, nur wo Platz ist. */
    static List<Location> spawns(Build b, int... xz) {
        List<Location> out = new ArrayList<>();
        for (int i = 0; i + 1 < xz.length; i += 2) {
            int x = xz[i], z = xz[i + 1];
            // Platz für zwei Blöcke hohe Gegner sicherstellen
            for (int y = 1; y <= 3; y++) {
                if (!b.block(x, y, z).isPassable()) b.set(x, y, z, "air");
            }
            out.add(b.loc(x, 1, z, 0f));
        }
        return out;
    }

    /** Hängende Laterne an einer Kette von der Decke (y = Deckenhöhe - 1 abwärts). */
    static void hangLantern(Build b, int x, int topY, int z, int chain, String lantern) {
        for (int i = 0; i < chain; i++) b.set(x, topY - i, z, CHAIN);
        b.set(x, topY - chain, z, lantern + "[hanging=true]");
    }

    /** Pfosten mit stehender Laterne oben drauf. */
    static void lanternPost(Build b, int x, int z, int h, String post, String lantern) {
        for (int y = 1; y <= h; y++) b.set(x, y, z, post);
        b.set(x, h + 1, z, lantern + "[hanging=false]");
    }
}
