package de.dungeoncrawler.structure.designs;

import de.dungeoncrawler.structure.Build;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

/**
 * Frostzitadelle: ein Burghof aus Packeis mit Zinnen, vier runden Ecktürmen mit Eisspitzen,
 * einem gefrorenen Brunnen mit schwebendem Kristall in der Mitte und einem Torhaus als Start.
 */
public final class Eishof extends Base {
    private static final int H = 18, WALL = 8;
    /** Halbe Kantenlänge mit den neuen Bereichen rund um den Kern. */
    private static final int OUT = 28;

    @Override public String id() { return "eishof"; }
    @Override public String name() { return "Eishof"; }
    @Override public int half() { return OUT; }
    @Override public int version() { return 2; }
    @Override public int height() { return 20; }
    @Override public BlockData foundation() { return Build.data(Material.PACKED_ICE); }
    @Override public BlockData skirt() { return Build.data(Material.SNOW_BLOCK); }

    @Override
    public Layout build(Build b) {
        Build.Pal snow = b.mix(8, Material.SNOW_BLOCK,
                2, Material.CALCITE, 1, Material.PACKED_ICE);
        Build.Pal wall = b.mix(8, Material.PACKED_ICE, 2, Material.BLUE_ICE, 1, Material.SNOW_BLOCK);
        b.fill(-OUT, 0, -OUT, OUT, 0, OUT, snow);
        Layout core = core(b);

        // Vorburg: niedrige Außenmauer aus Schnee und Eis mit Zinnen
        b.walls(-OUT, -OUT, OUT, OUT, 1, 4, wall);
        for (int t = -OUT; t <= OUT; t += 2) {
            b.set(t, 5, -OUT, "snow_block");
            b.set(t, 5, OUT, "snow_block");
            b.set(-OUT, 5, t, "snow_block");
            b.set(OUT, 5, t, "snow_block");
        }
        // Tore in der Ringmauer: West, Ost, Nord
        carve(b, -H, -2, -H + 1, 2, 1, 4);
        carve(b, H - 1, -2, H, 2, 1, 4);
        carve(b, -2, -H, 2, -H + 1, 1, 4);
        for (int s : new int[]{-1, 1}) {
            b.fill(s * H, 5, -2, s * H, 5, 2, "blue_ice");
            b.fill(s * (H - 1), 5, -2, s * (H - 1), 5, 2, "blue_ice");
        }
        b.fill(-2, 5, -H, 2, 5, -H + 1, "blue_ice");
        b.fill(-OUT, 1, 22, -OUT, 3, 24, "air"); // Lücke in der Außenmauer (eingestürzt)

        // ---- West: Kaserne
        int kx1 = -OUT + 2, kx2 = -H - 2;
        room(b, kx1, -10, kx2, 10, 6, wall, Build.of("spruce_planks"), Build.of("spruce_planks"));
        carve(b, kx2, -1, kx2, 1, 1, 3);
        for (int z = -8; z <= 8; z += 4) {
            if (z == 0) continue;
            b.fill(kx1 + 1, 1, z, kx1 + 2, 1, z, "spruce_slab[type=top]");
            b.fill(kx1 + 1, 3, z, kx1 + 2, 3, z, "spruce_slab[type=top]");
            b.set(kx1 + 1, 2, z, "white_carpet");
            b.set(kx1 + 1, 4, z, "light_blue_carpet");
            b.set(kx1 + 3, 1, z, "spruce_fence");
            b.set(kx1 + 3, 2, z, "spruce_fence");
        }
        b.set(-22, 1, 0, "soul_campfire[lit=true]");
        b.fill(-23, 1, -9, -21, 1, -9, "barrel[facing=up]");
        b.fill(-23, 1, 9, -21, 1, 9, "spruce_fence");
        b.fill(-23, 2, 9, -21, 2, 9, "spruce_slab[type=bottom]");
        hangLantern(b, -23, 6, -5, 1, "soul_lantern");
        hangLantern(b, -23, 6, 5, 1, "soul_lantern");

        // ---- Ost: offene Schmiede und gefrorener Teich mit Eisfiguren
        int ex1 = H + 2, ex2 = OUT - 2;
        b.fill(ex1, 0, -10, ex2, 0, -3, "polished_diorite");
        for (int[] p : new int[][]{{ex1, -10}, {ex2, -10}, {ex1, -3}, {ex2, -3}}) b.fill(p[0], 1, p[1], p[0], 4, p[1], "spruce_log[axis=y]");
        b.fill(ex1, 5, -10, ex2, 5, -3, "spruce_slab[type=bottom]");
        b.set(ex2 - 1, 1, -8, "blast_furnace[facing=west,lit=true]");
        b.set(ex2 - 1, 1, -7, "blast_furnace[facing=west,lit=true]");
        b.set(23, 1, -6, "anvil[facing=north]");
        b.set(ex2 - 1, 1, -5, "grindstone[face=floor,facing=west]");
        b.set(ex2 - 1, 1, -4, "iron_block");
        b.set(ex2 - 1, 2, -9, "soul_lantern[hanging=false]");
        b.fill(ex1, 0, 2, ex2, 0, 12, "ice");
        b.walls(ex1 - 1, 1, ex2, 13, 1, 1, Build.of("snow_block"));
        carve(b, ex1 - 1, 5, ex1 - 1, 7, 1, 1);
        for (int[] f : new int[][]{{22, 5}, {25, 9}, {22, 10}}) {
            b.set(f[0], 1, f[1], "packed_ice");
            b.set(f[0], 2, f[1], "packed_ice");
            b.set(f[0], 3, f[1], "blue_ice");
            b.set(f[0] + 1, 2, f[1], "packed_ice");
        }

        // ---- Nord: Thronsaal
        int tz1 = -OUT + 2, tz2 = -H - 2;
        room(b, -10, tz1, 10, tz2, 8, wall, Build.of("polished_diorite"), Build.of("packed_ice"));
        carve(b, -2, tz2, 2, tz2, 1, 4);
        b.fill(-1, 0, tz1 + 1, 1, 0, tz2 - 1, "light_blue_wool");
        for (int x : new int[]{-7, 7}) {
            for (int z = tz1 + 1; z <= tz2 - 1; z += 3) {
                b.fill(x, 1, z, x, 8, z, "blue_ice");
                b.set(x, 9, z, "sea_lantern");
            }
        }
        b.fill(-2, 1, tz1 + 1, 2, 1, tz1 + 2, "quartz_block");
        b.set(0, 2, tz1 + 1, "quartz_stairs[facing=south]");
        b.set(-1, 2, tz1 + 1, "quartz_slab[type=bottom]");
        b.set(1, 2, tz1 + 1, "quartz_slab[type=bottom]");
        b.fill(-2, 1, tz1 + 3, 2, 1, tz1 + 3, "quartz_stairs[facing=south]");
        b.set(0, 3, tz1 + 1, "blue_ice");
        for (int x : new int[]{-4, 4}) b.set(x, 5, tz1 + 1, "light_blue_wall_banner[facing=south]");

        // Verschneite Fichten in der Vorburg
        for (int[] t : new int[][]{{-24, 21}, {-14, 24}, {13, 23}, {23, 21}, {23, -22}, {-23, -22}, {-14, -24}, {14, -24}}) {
            tree(b, t[0], t[1], 5, "spruce_log[axis=y]", "spruce_leaves[persistent=true]");
            b.setIfAir(t[0], 8, t[1], "snow_block");
        }
        scatter(b, H, OUT - 1, 90, "snow[layers=1]", "snow[layers=2]", "snow[layers=1]");
        b.lightGrid(4, 4, 12, OUT - 1);
        return more(core, spawns(b, -23, -6, -23, 6, 21, -7, 23, 7, 0, -22, -5, -22, 5, -24, -20, 22, 20, 24, 0, 23));
    }

    /** Der ursprüngliche Kern (bis 1.5.x die ganze Struktur). */
    private Layout core(Build b) {
        Build.Pal floor = b.mix(6, Material.SNOW_BLOCK, 4, Material.CALCITE, 3, Material.POLISHED_DIORITE, 1, Material.DIORITE);
        Build.Pal wall = b.mix(8, Material.PACKED_ICE, 2, Material.BLUE_ICE, 1, Material.SNOW_BLOCK);
        b.fill(-H, 0, -H, H, 0, H, floor);
        // Wege aus Steinziegeln kreuzförmig zum Brunnen
        b.fill(-1, 0, -H + 2, 1, 0, H - 2, "polished_diorite");
        b.fill(-H + 2, 0, -1, H - 2, 0, 1, "polished_diorite");

        // Ringmauer (2 dick), Sockel innen aus Diorit, Zinnen oben
        b.walls(-H, -H, H, H, 1, WALL, wall);
        b.walls(-H + 1, -H + 1, H - 1, H - 1, 1, WALL, wall);
        b.walls(-H + 1, -H + 1, H - 1, H - 1, 1, 1, Build.of("polished_diorite"));
        for (int t = -H; t <= H; t += 2) {
            b.set(t, WALL + 1, -H, "snow_block");
            b.set(t, WALL + 1, H, "snow_block");
            b.set(-H, WALL + 1, t, "snow_block");
            b.set(H, WALL + 1, t, "snow_block");
        }
        // Blaue Eisbänder und Leuchten in der Mauer
        b.walls(-H + 1, -H + 1, H - 1, H - 1, 5, 5, Build.of("blue_ice"));
        for (int t = -12; t <= 12; t += 6) {
            if (t == 0) continue;
            b.set(t, 3, -H + 1, "sea_lantern");
            b.set(t, 3, H - 1, "sea_lantern");
            b.set(-H + 1, 3, t, "sea_lantern");
            b.set(H - 1, 3, t, "sea_lantern");
        }

        // Runde Ecktürme mit Kegeldach und Eisspitze
        for (int cx : new int[]{-H + 3, H - 3}) {
            for (int cz : new int[]{-H + 3, H - 3}) {
                for (int y = 0; y <= 13; y++) {
                    b.disc(cx, cz, y, 3.2, y == 0 ? Build.of("polished_diorite") : wall);
                }
                b.ring(cx, cz, 9, 2.4, 3.2, Build.of("blue_ice"));
                for (int y = 14; y <= 17; y++) b.disc(cx, cz, y, 3.2 - (y - 13) * 0.8, Build.of("packed_ice"));
                for (int y = 18; y <= 20; y++) b.set(cx, y, cz, y == 20 ? "blue_ice" : "packed_ice");
                b.ring(cx, cz, 14, 3.0, 3.6, Build.of("snow_block"));
                // Fenster
                b.set(cx + (cx < 0 ? 3 : -3), 11, cz, "light_blue_stained_glass");
                b.set(cx, 11, cz + (cz < 0 ? 3 : -3), "light_blue_stained_glass");
            }
        }

        // Torhaus im Süden: Bogen mit Fallgitter (geschlossen), innen eine Nische mit Bänken
        b.fill(-3, 1, H - 1, 3, 5, H, "packed_ice");
        b.fill(-2, 1, H - 1, 2, 4, H - 1, "air");
        b.fill(-2, 1, H, 2, 4, H, "iron_bars");
        b.fill(-3, 6, H - 1, 3, 6, H, "blue_ice");
        b.set(-3, 4, H - 2, "soul_lantern[hanging=false]");
        b.set(3, 4, H - 2, "soul_lantern[hanging=false]");
        b.fill(-3, 1, H - 2, -3, 3, H - 2, "polished_diorite");
        b.fill(3, 1, H - 2, 3, 3, H - 2, "polished_diorite");
        b.set(-2, 1, H - 3, "polished_diorite_stairs[facing=east]");
        b.set(2, 1, H - 3, "polished_diorite_stairs[facing=west]");

        // Gefrorener Brunnen mit Säule und schwebendem Eiskristall
        b.ring(0, 0, 1, 3.4, 4.4, Build.of("polished_diorite_slab[type=bottom]"));
        b.disc(0, 0, 0, 3.4, Build.of("blue_ice"));
        for (int y = 1; y <= 4; y++) b.set(0, y, 0, "packed_ice");
        b.set(0, 5, 0, "chiseled_quartz_block");
        // Kristall (schwebt über der Säule): Doppelpyramide aus blauem Eis mit Leuchtkern
        b.set(0, 8, 0, "sea_lantern");
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) b.set(d[0], 8, d[1], "blue_ice");
        b.set(0, 7, 0, "blue_ice");
        b.set(0, 9, 0, "blue_ice");
        b.set(0, 10, 0, "packed_ice");
        b.set(0, 6, 0, "packed_ice");

        // Eisspitzen-Gruppen im Hof als Deckung
        for (int[] s : new int[][]{{-9, -9, 4}, {10, -8, 3}, {-10, 8, 3}, {9, 9, 4}}) {
            for (int y = 1; y <= s[2]; y++) b.set(s[0], y, s[1], "packed_ice");
            b.set(s[0] + 1, 1, s[1], "packed_ice");
            b.set(s[0] + 1, 2, s[1], "packed_ice");
            b.set(s[0], 1, s[1] + 1, "packed_ice");
        }
        // Fahnenmasten mit hellblauen Bannern an der Nordmauer
        for (int x : new int[]{-6, 6}) {
            for (int y = 1; y <= 6; y++) b.set(x, y, -H + 2, "spruce_fence");
            b.set(x, 7, -H + 2, "spruce_planks");
            b.set(x, 6, -H + 3, "light_blue_wall_banner[facing=south]");
        }
        // Waffenständer-Ecke: Fässer und Schnee
        b.set(-13, 1, -6, "barrel[facing=up]");
        b.set(-13, 1, -5, "barrel[facing=up]");
        b.set(13, 1, 5, "barrel[facing=up]");
        // Schneeschichten verstreut
        for (int i = 0; i < 70; i++) {
            int x = b.rnd.nextInt(-H + 2, H - 1), z = b.rnd.nextInt(-H + 2, H - 1);
            if (b.isAir(x, 1, z) && b.solid(x, 0, z)) b.set(x, 1, z, "snow[layers=1]");
        }

        b.lightGrid(4, 4, 12, H - 2);
        return new Layout(b.loc(0, 1, H - 4, 180f),
                spawns(b, -12, -12, 12, -12, 0, -12, -13, 0, 13, 0, -7, 4, 7, -4, -12, 12, 12, 12, 0, -7));
    }
}
