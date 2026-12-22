package de.dungeoncrawler.structure.designs;

import de.dungeoncrawler.structure.Build;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

/**
 * Räuberlager: Lichtung hinter einer Palisade aus Fichtenstämmen, mit Stoffzelten, Lagerfeuer,
 * Holzbänken, Beutekisten, Zielscheiben und einem kleinen Wachturm. Start am Tor im Süden.
 */
public final class Zeltlager extends Base {
    private static final int H = 17;
    /** Halbe Kantenlänge mit den neuen Bereichen rund um den Kern. */
    private static final int OUT = 27;

    @Override public String id() { return "zeltlager"; }
    @Override public String name() { return "Zeltlager"; }
    @Override public int half() { return OUT; }
    @Override public int version() { return 2; }
    @Override public int height() { return 12; }
    @Override public BlockData foundation() { return Build.data(Material.DIRT); }
    @Override public BlockData skirt() { return Build.data(Material.PODZOL); }

    @Override
    public Layout build(Build b) {
        b.fill(-OUT, 0, -OUT, OUT, 0, OUT, b.mix(6, Material.GRASS_BLOCK, 4, Material.PODZOL, 3, Material.COARSE_DIRT, 1, Material.DIRT));
        Layout core = core(b);

        // Tore: West und Nord (Ost ist die umgestürzte Palisade)
        carve(b, -H + 1, -1, -H + 1, 1, 1, 5);
        carve(b, 5, -H + 1, 7, -H + 1, 1, 5);
        b.fill(-H + 1, 0, -1, -H + 1, 0, 1, "dirt_path");
        b.fill(5, 0, -H + 1, 7, 0, -H + 1, "dirt_path");

        // Waldrand rundherum
        for (int i = 0; i < 26; i++) {
            double a = Math.PI * 2 * i / 26 + 0.1;
            int x = (int) Math.round(Math.cos(a) * 24.5), z = (int) Math.round(Math.sin(a) * 24.5);
            if (Math.abs(x) > OUT - 2 || Math.abs(z) > OUT - 2) continue;
            if (Math.abs(z) < 4 && x < 0 || Math.abs(x - 6) < 4 && z < 0 || Math.abs(z + 5) < 4 && x > 0) continue;
            tree(b, x, z, 6 + i % 3, "spruce_log[axis=y]", "spruce_leaves[persistent=true]");
        }

        // ---- West: Übungsplatz mit Strohpuppen und Schießstand
        b.fill(-OUT + 3, 0, -10, -H - 2, 0, 10, b.mix(3, Material.COARSE_DIRT, 1, Material.DIRT_PATH));
        for (int z = -8; z <= 8; z += 4) {
            int x = -21;
            b.set(x, 1, z, "spruce_fence");
            b.set(x, 2, z, "hay_block[axis=y]");
            b.set(x, 3, z, "carved_pumpkin[facing=east]");
            b.set(x - 1, 2, z, "spruce_fence");
            b.set(x + 1, 2, z, "spruce_fence");
        }
        for (int z = -6; z <= 6; z += 6) {
            b.set(-25, 1, z, "hay_block[axis=y]");
            b.set(-25, 2, z, "target");
        }
        b.fill(-19, 1, -10, -19, 1, -8, "spruce_fence");
        b.fill(-19, 2, -10, -19, 2, -8, "spruce_slab[type=bottom]");
        b.set(-19, 1, 10, "barrel[facing=up]");
        b.set(-20, 1, 10, "barrel[facing=up]");

        // ---- Ost: Wagenburg mit zwei Planwagen und Koppel
        for (int[] w : new int[][]{{20, -10}, {20, 2}}) {
            int x1 = w[0], z1 = w[1];
            b.fill(x1, 1, z1, x1 + 5, 1, z1 + 2, "spruce_planks");
            for (int x : new int[]{x1, x1 + 4}) {
                b.set(x, 1, z1 - 1, "dark_oak_log[axis=z]");
                b.set(x, 1, z1 + 3, "dark_oak_log[axis=z]");
            }
            for (int x = x1; x <= x1 + 5; x++) {
                b.set(x, 2, z1, "white_wool");
                b.set(x, 2, z1 + 2, "white_wool");
                b.set(x, 3, z1 + 1, "white_wool");
            }
            b.set(x1 + 2, 2, z1 + 1, "barrel[facing=up]");
            b.set(x1 - 1, 1, z1 + 1, "spruce_fence");
        }
        b.walls(19, 8, OUT - 2, 16, 1, 1, Build.of("spruce_fence"));
        carve(b, 19, 11, 19, 12, 1, 1);
        b.fill(21, 1, 14, 22, 1, 15, "hay_block[axis=y]");
        b.fill(24, 0, 10, 25, 0, 10, "water");

        // ---- Nord: Zelt des Anführers mit Kartentisch
        int cx = 6, cz = -23;
        for (int y = 1; y <= 5; y++) {
            int w = 5 - y;
            for (int x = cx - 4; x <= cx + 4; x++) {
                b.set(x, y, cz - w, y == 5 ? "red_wool" : "brown_wool");
                b.set(x, y, cz + w, y == 5 ? "red_wool" : "brown_wool");
            }
        }
        for (int y = 1; y <= 4; y++) b.fill(cx - 4, y, cz - (4 - y), cx - 4, y, cz + (4 - y), "brown_wool");
        b.fill(cx - 3, 0, cz - 3, cx + 4, 0, cz + 3, "spruce_planks");
        b.fill(cx - 2, 1, cz - 1, cx, 1, cz + 1, "red_carpet");
        b.set(cx - 2, 1, cz, "cartography_table");
        b.set(cx - 3, 1, cz - 2, "chest[facing=east]");
        b.set(cx - 3, 1, cz + 2, "barrel[facing=up]");
        b.set(cx, 4, cz, "lantern[hanging=true]");
        for (int x : new int[]{cx + 5, cx + 5}) {
            for (int y = 1; y <= 4; y++) b.set(x, y, cz - 4, "spruce_fence");
            b.set(x, 5, cz - 4, "red_wool");
        }
        b.set(-6, 1, -22, "campfire[lit=true]");
        b.set(-8, 1, -22, "stripped_spruce_log[axis=z]");
        b.set(-4, 1, -22, "stripped_spruce_log[axis=z]");

        scatter(b, H, OUT - 1, 70, "short_grass", "fern", "sweet_berry_bush[age=2]", "short_grass", "dead_bush");
        b.lightGrid(3, 4, 13, OUT - 1);
        return more(core, spawns(b, -23, -3, -23, 4, -20, -6, 23, -3, 22, 12, 25, 6, 2, -22, 9, -21, -6, -20, 0, 22));
    }

    /** Der ursprüngliche Kern (bis 1.5.x die ganze Struktur). */
    private Layout core(Build b) {
        b.fill(-H, 0, -H, H, 0, H, b.mix(6, Material.COARSE_DIRT, 5, Material.PODZOL, 4, Material.GRASS_BLOCK,
                2, Material.DIRT, 1, Material.GRAVEL));
        // Ausgetretener Platz in der Mitte
        b.disc(0, 0, 0, 5.5, b.mix(4, Material.COARSE_DIRT, 2, Material.DIRT_PATH, 1, Material.GRAVEL));
        b.fill(-1, 0, 5, 1, 0, H, "dirt_path");

        // Palisade: Fichtenstämme unterschiedlicher Höhe, oben Zaunspitzen; Tor im Süden
        for (int x = -H + 1; x <= H - 1; x++) {
            for (int z = -H + 1; z <= H - 1; z++) {
                if (Math.abs(x) != H - 1 && Math.abs(z) != H - 1) continue;
                int h = 3 + b.rnd.nextInt(2);
                for (int y = 1; y <= h; y++) b.set(x, y, z, "spruce_log[axis=y]");
                b.set(x, h + 1, z, "spruce_fence");
            }
        }
        b.fill(-2, 1, H - 1, 2, 5, H - 1, "air");
        b.fill(-3, 1, H - 1, -3, 5, H - 1, "stripped_spruce_log[axis=y]");
        b.fill(3, 1, H - 1, 3, 5, H - 1, "stripped_spruce_log[axis=y]");
        b.fill(-3, 6, H - 1, 3, 6, H - 1, "stripped_spruce_log[axis=x]");
        b.set(-3, 7, H - 1, "lantern[hanging=false]");
        b.set(3, 7, H - 1, "lantern[hanging=false]");
        // Ein Stück Palisade ist umgestürzt
        b.fill(H - 1, 1, -6, H - 1, 6, -4, "air");
        b.fill(H - 4, 1, -6, H - 2, 1, -6, "spruce_log[axis=x]");
        b.fill(H - 5, 1, -4, H - 2, 1, -4, "spruce_log[axis=x]");

        // Lagerfeuer mit Bänken aus Stämmen
        b.set(0, 1, 0, "campfire[lit=true,facing=north]");
        b.ring(0, 0, 0, 0.9, 1.6, Build.of("cobblestone"));
        b.fill(-3, 1, -1, -3, 1, 1, "stripped_spruce_log[axis=z]");
        b.fill(3, 1, -1, 3, 1, 1, "stripped_spruce_log[axis=z]");
        b.fill(-1, 1, -3, 1, 1, -3, "stripped_spruce_log[axis=x]");
        // Bratspieß
        b.set(-1, 1, 1, "spruce_fence");
        b.set(1, 1, 1, "spruce_fence");
        b.set(-1, 2, 1, "spruce_fence");
        b.set(1, 2, 1, "spruce_fence");
        b.set(0, 2, 1, "iron_bars");

        // Drei Stoffzelte (Firstzelte, offen zur Lagermitte)
        tent(b, -10, -9, "white_wool", "brown_wool");
        tent(b, 0, -12, "brown_wool", "white_wool");
        tent(b, -10, 6, "green_wool", "brown_wool");

        // Wachturm im Nordosten: vier Pfosten, Plattform, Geländer, Leiter
        int tx = 10, tz = -10;
        for (int[] c : new int[][]{{tx - 1, tz - 1}, {tx + 1, tz - 1}, {tx - 1, tz + 1}, {tx + 1, tz + 1}}) {
            b.fill(c[0], 1, c[1], c[0], 7, c[1], "spruce_log[axis=y]");
        }
        b.fill(tx - 2, 6, tz - 2, tx + 2, 6, tz + 2, "spruce_planks");
        b.walls(tx - 2, tz - 2, tx + 2, tz + 2, 7, 7, Build.of("spruce_fence"));
        b.fill(tx - 2, 8, tz - 2, tx + 2, 8, tz + 2, "spruce_slab[type=bottom]");
        b.fill(tx - 1, 8, tz - 1, tx + 1, 8, tz + 1, "air");
        b.set(tx, 7, tz, "lantern[hanging=false]");
        b.fill(tx, 1, tz + 1, tx, 5, tz + 1, "spruce_log[axis=y]");
        b.fill(tx, 1, tz + 2, tx, 6, tz + 2, "ladder[facing=south]");
        b.set(tx, 7, tz + 2, "air");

        // Zielscheiben aus Heu im Osten
        for (int z : new int[]{2, 6}) {
            b.set(13, 1, z, "spruce_fence");
            b.set(13, 2, z, "hay_block[axis=y]");
            b.set(13, 3, z, "target");
        }
        // Beutestapel: Fässer, Kisten, Wollballen
        b.fill(6, 1, 9, 8, 1, 10, "barrel[facing=up]");
        b.set(7, 2, 10, "barrel[facing=up]");
        b.set(9, 1, 10, "chest[facing=north]");
        b.set(6, 2, 9, "red_wool");
        b.fill(-14, 1, -2, -13, 1, -1, "barrel[facing=up]");
        b.set(-14, 2, -2, "barrel[facing=up]");
        // Waffenständer: Zaun mit Stufen
        b.fill(5, 1, -6, 8, 1, -6, "spruce_fence");
        b.fill(5, 2, -6, 8, 2, -6, "spruce_slab[type=bottom]");
        // Laternenpfähle im Lager
        for (int[] p : new int[][]{{-6, 0}, {6, 0}, {0, -6}, {-5, 12}, {5, 12}}) lanternPost(b, p[0], p[1], 2, "spruce_fence", "lantern");
        // Streu: Gras, Farn, Sträucher
        String[] deco = {"short_grass", "fern", "short_grass", "sweet_berry_bush[age=2]", "dead_bush"};
        for (int i = 0; i < 60; i++) {
            int x = b.rnd.nextInt(-H + 2, H - 1), z = b.rnd.nextInt(-H + 2, H - 1);
            if (x * x + z * z < 40 || !b.isAir(x, 1, z)) continue;
            Material under = b.type(x, 0, z);
            if (under != Material.GRASS_BLOCK && under != Material.PODZOL) continue;
            b.set(x, 1, z, deco[b.rnd.nextInt(deco.length)]);
        }

        b.lightGrid(3, 4, 13, H - 2);
        return new Layout(b.loc(0, 1, 13, 180f),
                spawns(b, -6, -5, 6, -4, 0, -7, -12, 0, 11, 1, 10, -4, -5, 8, 4, 6, -13, -13, 6, -14));
    }

    /** Firstzelt längs der x-Achse (7 lang, 7 breit), Öffnung nach Süden bzw. Norden, je nach Lage. */
    private static void tent(Build b, int cx, int cz, String cloth, String trim) {
        for (int y = 1; y <= 4; y++) {
            int w = 4 - y;
            for (int x = cx - 3; x <= cx + 3; x++) {
                String m = (x == cx - 3 || x == cx + 3) ? trim : cloth;
                b.set(x, y, cz - w, m);
                b.set(x, y, cz + w, m);
            }
        }
        // Rückwand zu, Eingang offen
        int back = cx < 0 ? cx - 3 : cx + 3;
        for (int y = 1; y <= 3; y++) b.fill(back, y, cz - (3 - y), back, y, cz + (3 - y), cloth);
        b.fill(cx - 2, 0, cz - 2, cx + 2, 0, cz + 2, "spruce_planks");
        b.set(cx, 1, cz, "brown_carpet");
        b.set(cx + (cx < 0 ? -1 : 1), 1, cz, "barrel[facing=up]");
    }
}
