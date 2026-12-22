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
                if (!b.passable(x, y, z)) b.set(x, y, z, "air");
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

    /** Kern-Layout um weitere Spawnpunkte ergänzen (Startpunkt bleibt). */
    static Layout more(Layout core, List<Location> extra) {
        List<Location> all = new ArrayList<>(core.spawns());
        all.addAll(extra);
        return new Layout(core.start(), all);
    }

    /** Raum mit Boden (y = 0), Wänden (1..top) und Decke (top + 1); innen Luft. */
    static void room(Build b, int x1, int z1, int x2, int z2, int top, Build.Pal wall, Build.Pal floor, Build.Pal roof) {
        b.fill(x1, 0, z1, x2, 0, z2, floor);
        b.walls(x1, z1, x2, z2, 1, top, wall);
        b.fill(x1 + 1, 1, z1 + 1, x2 - 1, top, z2 - 1, "air");
        if (roof != null) b.fill(x1, top + 1, z1, x2, top + 1, z2, roof);
    }

    /** Luft in einem Quader (Durchgänge, ausgehöhlte Kammern). */
    static void carve(Build b, int x1, int z1, int x2, int z2, int y1, int y2) {
        b.fill(x1, y1, z1, x2, y2, z2, "air");
    }

    /** Fels- oder Erdmasse rund um den Kern (außerhalb von |x|,|z| <= inner), zum Rand hin etwas niedriger. */
    static void mass(Build b, int inner, int out, int top, Build.Pal rock) {
        for (int x = -out; x <= out; x++) {
            for (int z = -out; z <= out; z++) {
                if (Math.abs(x) <= inner && Math.abs(z) <= inner) continue;
                int e = out - Math.max(Math.abs(x), Math.abs(z));
                int h = e == 0 ? top - 3 : e == 1 ? top - 1 : top + b.rnd.nextInt(3);
                for (int y = 1; y <= h; y++) b.set(x, y, z, rock);
            }
        }
    }

    /** Zufällige Kleinteile auf dem Boden im Ring außerhalb von {@code inner}, nur auf festem Boden und wo Luft ist. */
    static void scatter(Build b, int inner, int out, int count, String... deco) {
        for (int i = 0; i < count; i++) {
            int x = b.rnd.nextInt(-out + 1, out), z = b.rnd.nextInt(-out + 1, out);
            if (Math.abs(x) <= inner && Math.abs(z) <= inner) continue;
            if (!b.isAir(x, 1, z) || !b.solid(x, 0, z)) continue;
            b.set(x, 1, z, deco[b.rnd.nextInt(deco.length)]);
        }
    }

    /** Erznester auf einer Wandfläche (x fest) zwischen z1..z2 und y1..y2. */
    static void oreWallX(Build b, int x, int z1, int z2, int y1, int y2, int count, String... ores) {
        for (int i = 0; i < count; i++) {
            int z = b.rnd.nextInt(z1, z2 + 1), y = b.rnd.nextInt(y1, y2 + 1);
            String o = ores[b.rnd.nextInt(ores.length)];
            for (int k = 0; k < 3; k++) b.set(x, Math.max(y1, Math.min(y2, y + b.rnd.nextInt(-1, 2))), Math.max(z1, Math.min(z2, z + b.rnd.nextInt(-1, 2))), o);
        }
    }

    /** Erznester auf einer Wandfläche (z fest). */
    static void oreWallZ(Build b, int z, int x1, int x2, int y1, int y2, int count, String... ores) {
        for (int i = 0; i < count; i++) {
            int x = b.rnd.nextInt(x1, x2 + 1), y = b.rnd.nextInt(y1, y2 + 1);
            String o = ores[b.rnd.nextInt(ores.length)];
            for (int k = 0; k < 3; k++) b.set(Math.max(x1, Math.min(x2, x + b.rnd.nextInt(-1, 2))), Math.max(y1, Math.min(y2, y + b.rnd.nextInt(-1, 2))), z, o);
        }
    }

    /** Einfacher Baum: Stamm und kugelige Krone. */
    static void tree(Build b, int x, int z, int h, String log, String leaves) {
        for (int y = 1; y <= h; y++) b.set(x, y, z, log);
        for (int y = h - 2; y <= h + 1; y++) {
            double r = y == h + 1 ? 1.3 : 2.4;
            for (int dx = -3; dx <= 3; dx++)
                for (int dz = -3; dz <= 3; dz++)
                    if (dx * dx + dz * dz <= r * r + 0.5 && b.isAir(x + dx, y, z + dz)) b.set(x + dx, y, z + dz, leaves);
        }
    }

    /** Pfosten mit stehender Laterne oben drauf. */
    static void lanternPost(Build b, int x, int z, int h, String post, String lantern) {
        for (int y = 1; y <= h; y++) b.set(x, y, z, post);
        b.set(x, h + 1, z, lantern + "[hanging=false]");
    }
}
