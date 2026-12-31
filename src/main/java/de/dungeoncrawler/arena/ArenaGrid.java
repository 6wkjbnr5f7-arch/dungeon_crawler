package de.dungeoncrawler.arena;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.util.Vector;

import java.util.ArrayDeque;
import java.util.Arrays;

/** Begehbare Felder des Kampfplatzes, damit ein NPC um die Deckung herumfindet. Die Arena ist eben, zwei Dimensionen genügen. */
final class ArenaGrid {
    /** Halbe Breite eines Kämpfers mit etwas Luft zur Wand. */
    private static final double BODY = 0.36;
    private static final int[][] STEPS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    private final int minX, minZ, size;
    private final boolean[] free;

    /** Liest die Umgebung der Mitte einmal ein; {@code floor} ist die Höhe, auf der gelaufen wird. */
    ArenaGrid(World w, int centerX, int floor, int centerZ, int half) {
        size = 2 * half + 1;
        minX = centerX - half;
        minZ = centerZ - half;
        free = new boolean[size * size];
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                free[x * size + z] = w.getBlockAt(minX + x, floor, minZ + z).isPassable()
                        && w.getBlockAt(minX + x, floor + 1, minZ + z).isPassable();
            }
        }
    }

    private boolean free(int x, int z) {
        return x >= 0 && z >= 0 && x < size && z < size && free[x * size + z];
    }

    boolean freeAt(double x, double z) {
        return free((int) Math.floor(x) - minX, (int) Math.floor(z) - minZ);
    }

    /** Passt ein Kämpfer auf der geraden Linie überall durch? */
    boolean clear(double x1, double z1, double x2, double z2) {
        double d = Math.hypot(x2 - x1, z2 - z1);
        int n = Math.max(1, (int) Math.ceil(d / 0.25));
        for (int i = 1; i <= n; i++) {
            double x = x1 + (x2 - x1) * i / n, z = z1 + (z2 - z1) * i / n;
            if (!freeAt(x - BODY, z - BODY) || !freeAt(x + BODY, z - BODY) || !freeAt(x - BODY, z + BODY) || !freeAt(x + BODY, z + BODY)) return false;
        }
        return true;
    }

    /** Richtung (waagerecht, Länge 1), in die man gehen muss, um von {@code from} nach {@code to} zu kommen. */
    Vector towards(Location from, Location to) {
        double tx = to.getX(), tz = to.getZ();
        if (!clear(from.getX(), from.getZ(), tx, tz)) {
            int[] dist = distances((int) Math.floor(tx) - minX, (int) Math.floor(tz) - minZ);
            int x = (int) Math.floor(from.getX()) - minX, z = (int) Math.floor(from.getZ()) - minZ;
            // Dem Weg folgen, solange der Wegpunkt noch geradeaus erreichbar ist
            for (int i = 0; i < size * 2; i++) {
                int[] best = null;
                int here = free(x, z) ? dist[x * size + z] : Integer.MAX_VALUE;
                for (int[] s : STEPS) {
                    int nx = x + s[0], nz = z + s[1];
                    if (!open(x, z, s) || dist[nx * size + nz] >= here) continue;
                    here = dist[nx * size + nz];
                    best = new int[]{nx, nz};
                }
                if (best == null) break;
                double cx = minX + best[0] + 0.5, cz = minZ + best[1] + 0.5;
                if (i > 0 && !clear(from.getX(), from.getZ(), cx, cz)) break;
                x = best[0];
                z = best[1];
                tx = cx;
                tz = cz;
            }
        }
        Vector v = new Vector(tx - from.getX(), 0, tz - from.getZ());
        return v.lengthSquared() < 1e-4 ? new Vector() : v.normalize();
    }

    /** Nachbarfeld frei, schräg nur, wenn keine Ecke im Weg ist. */
    private boolean open(int x, int z, int[] s) {
        return free(x + s[0], z + s[1]) && (s[0] == 0 || s[1] == 0 || free(x + s[0], z) && free(x, z + s[1]));
    }

    /** Wegkosten aller Felder bis zum Ziel (gerade 2, schräg 3). */
    private int[] distances(int tx, int tz) {
        int[] dist = new int[size * size];
        Arrays.fill(dist, Integer.MAX_VALUE);
        if (!free(tx, tz)) return dist;
        dist[tx * size + tz] = 0;
        ArrayDeque<int[]> open = new ArrayDeque<>();
        open.add(new int[]{tx, tz});
        while (!open.isEmpty()) {
            int[] c = open.poll();
            int d = dist[c[0] * size + c[1]];
            for (int[] s : STEPS) {
                if (!open(c[0], c[1], s)) continue;
                int i = (c[0] + s[0]) * size + c[1] + s[1], nd = d + (s[0] == 0 || s[1] == 0 ? 2 : 3);
                if (nd >= dist[i]) continue;
                dist[i] = nd;
                open.add(new int[]{c[0] + s[0], c[1] + s[1]});
            }
        }
        return dist;
    }
}
