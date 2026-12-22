package de.dungeoncrawler.structure.designs;

import de.dungeoncrawler.structure.Build;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

/**
 * Sumpfwacht: ein Moorlager hinter einer Palisade aus Mangrovenstämmen, mit Tümpeln,
 * Wurzelwerk, einem Wachturm auf Stelzen und einem Bohlensteg als Startpunkt.
 */
public final class Pfahlwacht extends Base {
    private static final int H = 18;
    /** Halbe Kantenlänge mit den neuen Bereichen rund um den Kern. */
    private static final int OUT = 28;

    @Override public String id() { return "pfahlwacht"; }
    @Override public String name() { return "Pfahlwacht"; }
    @Override public int half() { return OUT; }
    @Override public int version() { return 2; }
    @Override public int height() { return 16; }
    @Override public BlockData foundation() { return Build.data(Material.MUD); }
    @Override public BlockData skirt() { return Build.data(Material.MUD); }

    @Override
    public Layout build(Build b) {
        Build.Pal ground = b.mix(6, Material.MUD, 4, Material.MOSS_BLOCK, 3, Material.PACKED_MUD, 3, Material.GRASS_BLOCK,
                2, Material.ROOTED_DIRT, 1, Material.CLAY);
        b.fill(-OUT, 0, -OUT, OUT, 0, OUT, ground);
        Layout core = core(b);

        // Tore in der Palisade (West, Ost, Nord)
        carve(b, -H, -2, -H + 1, 2, 1, 7);
        carve(b, H - 1, -2, H, 2, 1, 7);
        carve(b, -2, -H, 2, -H + 1, 1, 7);
        for (int[] g : new int[][]{{-H, -3}, {-H, 3}, {H, -3}, {H, 3}, {-3, -H}, {3, -H}}) {
            b.set(g[0], 7, g[1], "lantern[hanging=false]");
        }

        // Moor vor der Palisade: Tümpel und Mangroven
        int[][] pools = {{-23, 18, 3}, {22, 20, 3}, {-20, -22, 2}, {12, -24, 2}, {-8, 24, 2}};
        for (int[] p : pools) {
            b.disc(p[0], p[1], -1, p[2], Build.of("clay"));
            b.disc(p[0], p[1], 0, p[2], Build.of("water"));
            b.setIfAir(p[0], 1, p[1], "lily_pad");
        }
        int[][] trees = {{-25, -12}, {-14, 25}, {25, -21}, {14, 25}, {-26, 25}, {25, 25}, {-25, -25}};
        for (int[] t : trees) {
            for (int[] r : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) b.set(t[0] + r[0], 1, t[1] + r[1], "mangrove_roots");
            tree(b, t[0], t[1], 7, "mangrove_log[axis=y]", "mangrove_leaves[persistent=true]");
        }

        // ---- West: Räucherhütte auf Stelzen mit Rampe
        int px1 = -OUT + 1, px2 = -H - 3;
        for (int x = px1; x <= px2; x += 3)
            for (int z : new int[]{-5, 0, 5}) b.fill(x, 1, z, x, 2, z, "mangrove_log[axis=y]");
        b.fill(px1, 3, -5, px2, 3, 5, "dark_oak_planks");
        b.walls(px1, -4, px2 - 1, 4, 4, 6, b.mix(3, Material.MANGROVE_PLANKS, 1, Material.STRIPPED_MANGROVE_LOG));
        carve(b, px2 - 1, -1, px2 - 1, 1, 4, 5); // Tür
        b.fill(px1 - 1, 7, -5, px2, 7, 5, "spruce_slab[type=bottom]");
        b.set(-24, 4, 0, "campfire[lit=true,facing=east]");
        b.set(-26, 4, -3, "smoker[facing=east]");
        b.set(-26, 4, 3, "barrel[facing=up]");
        b.set(-23, 4, -3, "barrel[facing=up]");
        b.fill(px1, 4, 5, px2, 4, 5, "mangrove_fence");
        b.fill(px1, 4, -5, px2, 4, -5, "mangrove_fence");
        b.set(px2 + 1, 2, 0, "mangrove_stairs[facing=west]");
        b.set(px2 + 2, 1, 0, "mangrove_stairs[facing=west]");
        b.set(px2 + 1, 1, 0, "mangrove_planks");

        // ---- Ost: Sumpfsee mit Bohlensteg und Insel
        for (int x = H + 2; x <= OUT - 1; x++)
            for (int z = -14; z <= 14; z++) {
                b.set(x, -1, z, "clay");
                b.set(x, 0, z, "water");
            }
        b.fill(H + 1, 0, -1, OUT - 5, 0, 1, "mangrove_planks");
        for (int x = H + 2; x <= OUT - 5; x += 3) b.set(x, 1, -2, "mangrove_fence");
        b.disc(24, 0, 0, 3.2, Build.of("mud"));
        b.disc(24, 0, 0, 2.2, Build.of("moss_block"));
        for (int y = 1; y <= 5; y++) b.set(25, y, 2, "mangrove_log[axis=y]");
        b.set(26, 5, 2, "mangrove_log[axis=x]");
        b.set(25, 6, 3, "mangrove_log[axis=z]");
        b.set(23, 1, -1, "lantern[hanging=false]");
        b.fill(24, 0, -14, 24, 0, -4, "mangrove_planks");
        b.fill(24, 0, 4, 24, 0, 14, "mangrove_planks");
        for (int z = -14; z <= 14; z += 4) if (Math.abs(z) > 3) b.set(23, 1, z, "mangrove_fence");
        b.disc(24, -14, 0, 2.6, Build.of("mud"));
        b.disc(24, 14, 0, 2.6, Build.of("mud"));
        lanternPost(b, 25, -14, 2, "mangrove_fence", "lantern");
        lanternPost(b, 25, 14, 2, "mangrove_fence", "lantern");

        // ---- Nord: überwucherte Kapellenruine
        int rz1 = -OUT + 1, rz2 = -H - 3;
        b.fill(-9, 0, rz1, 9, 0, rz2, b.mix(5, Material.MOSSY_STONE_BRICKS, 3, Material.CRACKED_STONE_BRICKS, 2, Material.MOSS_BLOCK));
        for (int x = -9; x <= 9; x++)
            for (int z = rz1; z <= rz2; z++) {
                if (x != -9 && x != 9 && z != rz1) continue;
                int h = 1 + Math.floorMod(x * 5 + z * 3, 5);
                for (int y = 1; y <= h; y++) b.set(x, y, z, b.rnd.nextInt(3) == 0 ? "mossy_cobblestone" : "mossy_stone_bricks");
            }
        for (int x : new int[]{-5, 5}) {
            for (int y = 1; y <= 5; y++) b.set(x, y, rz1 + 2, "stone_brick_wall");
            b.set(x, 6, rz1 + 2, "mossy_stone_bricks");
        }
        b.fill(-5, 6, rz1 + 2, 5, 6, rz1 + 2, "mossy_stone_brick_slab[type=bottom]");
        b.fill(-1, 1, rz1 + 1, 1, 1, rz1 + 1, "chiseled_stone_bricks");
        b.set(0, 2, rz1 + 1, "candle[candles=4,lit=true]");
        b.set(-1, 2, rz1 + 1, "moss_carpet");
        for (int z = rz1 + 4; z <= rz2 - 1; z += 2) {
            b.set(-4, 1, z, "spruce_stairs[facing=north]");
            b.set(4, 1, z, "spruce_stairs[facing=north]");
        }

        scatter(b, H, OUT - 1, 120, "short_grass", "fern", "brown_mushroom", "moss_carpet", "short_grass", "dead_bush");
        b.lightGrid(3, 4, 12, OUT - 1);
        b.lightGrid(5, 4, 12, OUT - 1);
        return more(core, spawns(b, -24, 8, -22, -8, 25, 1, 24, -13, 24, 13, 0, -23, -6, -21, -12, 23, 10, 23, 22, 25));
    }

    /** Der ursprüngliche Kern (bis 1.5.x die ganze Struktur). */
    private Layout core(Build b) {
        Build.Pal ground = b.mix(6, Material.MUD, 4, Material.MOSS_BLOCK, 3, Material.PACKED_MUD, 3, Material.GRASS_BLOCK,
                2, Material.ROOTED_DIRT, 1, Material.CLAY);
        b.fill(-H, 0, -H, H, 0, H, ground);

        // Tümpel (1 tief, mit Lehm darunter), Seerosen und Tropfblätter
        int[][] pools = {{-10, -4, 3}, {9, 1, 3}, {-3, 7, 2}, {4, -10, 2}};
        for (int[] p : pools) {
            b.disc(p[0], p[1], -1, p[2], Build.of("clay"));
            b.disc(p[0], p[1], 0, p[2], Build.of("water"));
            for (int i = 0; i < p[2] + 1; i++) {
                int x = p[0] + b.rnd.nextInt(-p[2] + 1, p[2]), z = p[1] + b.rnd.nextInt(-p[2] + 1, p[2]);
                if (b.type(x, 0, z) == Material.WATER) b.setIfAir(x, 1, z, "lily_pad");
            }
            b.set(p[0], 0, p[1], "water");
            b.set(p[0] + 1, 1, p[1], "big_dripleaf[facing=north,tilt=none,waterlogged=false]");
            b.set(p[0] + 1, 0, p[1], "clay");
        }

        // Palisade: Mangrovenstämme unterschiedlicher Höhe, angespitzt, mit Wurzeln am Fuß
        for (int t = -H; t <= H; t++) {
            int[][] posts = {{t, -H}, {t, H}, {-H, t}, {H, t}};
            for (int[] p : posts) {
                int h = 5 + Math.floorMod(t * 7 + p[0] * 3 + p[1], 3);
                for (int y = 1; y <= h; y++) b.set(p[0], y, p[1], "mangrove_log[axis=y]");
                b.set(p[0], h + 1, p[1], "mangrove_fence");
            }
        }
        // Innen am Fuß der Palisade: Wurzelwerk und Moos
        for (int t = -H + 1; t <= H - 1; t++) {
            for (int[] p : new int[][]{{t, -H + 1}, {t, H - 1}, {-H + 1, t}, {H - 1, t}}) {
                int r = b.rnd.nextInt(6);
                if (r == 0) b.set(p[0], 1, p[1], "mangrove_roots");
                else if (r == 1) b.set(p[0], 1, p[1], "moss_carpet");
                else if (r == 2) b.set(p[0], 1, p[1], "fern");
            }
        }
        // Wehrgang an der Palisade: Laternenpfosten in den Ecken
        for (int[] c : new int[][]{{-H + 2, -H + 2}, {H - 2, -H + 2}, {-H + 2, H - 2}, {H - 2, H - 2}}) {
            lanternPost(b, c[0], c[1], 3, "mangrove_log[axis=y]", "lantern");
        }

        // Wachturm auf Stelzen im Norden
        int tz = -12;
        for (int[] s : new int[][]{{-3, tz - 3}, {3, tz - 3}, {-3, tz + 3}, {3, tz + 3}}) {
            for (int y = 1; y <= 6; y++) b.set(s[0], y, s[1], "mangrove_log[axis=y]");
            b.set(s[0], 1, s[1], "mangrove_roots");
        }
        b.fill(-3, 7, tz - 3, 3, 7, tz + 3, "dark_oak_planks");
        b.walls(-3, tz - 3, 3, tz + 3, 8, 8, Build.of("dark_oak_fence"));
        b.set(0, 8, tz + 3, "air"); // Durchstieg der Leiter
        for (int[] s : new int[][]{{-3, tz - 3}, {3, tz - 3}, {-3, tz + 3}, {3, tz + 3}}) {
            for (int y = 8; y <= 10; y++) b.set(s[0], y, s[1], "mangrove_log[axis=y]");
        }
        // Spitzdach aus Treppen
        for (int i = 0; i <= 3; i++) {
            int y = 11 + i, r = 4 - i;
            for (int x = -r; x <= r; x++) {
                b.set(x, y, tz - r, "dark_oak_stairs[facing=south]");
                b.set(x, y, tz + r, "dark_oak_stairs[facing=north]");
            }
            for (int z = -r + 1; z <= r - 1; z++) {
                b.set(-r, y, tz + z, "dark_oak_stairs[facing=east]");
                b.set(r, y, tz + z, "dark_oak_stairs[facing=west]");
            }
        }
        b.set(0, 15, tz, "dark_oak_planks");
        b.set(0, 10, tz, "lantern[hanging=true]");
        b.set(-2, 8, tz - 2, "barrel[facing=up]");
        // Leiter an einem eigenen Holm
        for (int y = 1; y <= 7; y++) b.set(0, y, tz + 4, "stripped_mangrove_log[axis=y]");
        for (int y = 1; y <= 8; y++) b.set(0, y, tz + 5, "ladder[facing=south]");
        b.set(0, 8, tz + 4, "dark_oak_planks");

        // Umgestürzter Baumstamm als Deckung
        for (int x = 6; x <= 12; x++) b.set(x, 1, 8, "mangrove_log[axis=x]");
        b.set(9, 2, 8, "moss_carpet");
        b.set(12, 2, 8, "red_mushroom");
        b.set(6, 1, 9, "mangrove_roots");

        // Pfähle mit Laternen und hängenden Wurzeln im Lager
        for (int[] p : new int[][]{{-12, 6}, {12, -6}, {-6, -6}, {7, 12}}) lanternPost(b, p[0], p[1], 3, "mangrove_fence", "lantern");
        // Streuung: Farne, Pilze, tote Büsche
        for (int i = 0; i < 60; i++) {
            int x = b.rnd.nextInt(-H + 2, H - 1), z = b.rnd.nextInt(-H + 2, H - 1);
            Material top = b.type(x, 0, z);
            if (top == Material.WATER || !b.isAir(x, 1, z)) continue;
            String[] deco = {"short_grass", "fern", "brown_mushroom", "dead_bush", "moss_carpet", "short_grass"};
            String d = deco[b.rnd.nextInt(deco.length)];
            if (d.equals("dead_bush") && top != Material.MUD && top != Material.PACKED_MUD) b.set(x, 0, z, "packed_mud");
            if ((d.equals("short_grass") || d.equals("fern")) && top != Material.GRASS_BLOCK && top != Material.MOSS_BLOCK) b.set(x, 0, z, "moss_block");
            b.set(x, 1, z, d);
        }

        // Bohlensteg im Süden – hier startet die Gruppe
        b.fill(-4, 1, 11, 4, 1, 15, "mangrove_planks");
        b.fill(-4, 1, 10, 4, 1, 10, "mangrove_slab[type=bottom]");
        for (int x = -4; x <= 4; x += 4) {
            b.set(x, 2, 15, "mangrove_fence");
            b.set(x, 3, 15, "lantern[hanging=false]");
        }
        b.fill(-3, 2, 15, -1, 2, 15, "mangrove_fence");
        b.fill(1, 2, 15, 3, 2, 15, "mangrove_fence");
        b.set(-4, 2, 12, "barrel[facing=up]");
        b.set(4, 2, 12, "composter");

        b.lightGrid(3, 4, 12, H - 2);
        return new Layout(b.loc(0, 2, 13, 180f),
                spawns(b, -12, -12, 12, -12, -14, 0, 14, -2, -7, 2, 6, 4, 0, -2, -12, 11, 12, 13, 6, -5));
    }
}
