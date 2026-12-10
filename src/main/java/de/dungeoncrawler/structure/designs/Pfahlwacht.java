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

    @Override public String id() { return "pfahlwacht"; }
    @Override public String name() { return "Pfahlwacht"; }
    @Override public int half() { return H; }
    @Override public int height() { return 16; }
    @Override public BlockData foundation() { return Build.data(Material.MUD); }
    @Override public BlockData skirt() { return Build.data(Material.MUD); }

    @Override
    public Layout build(Build b) {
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
                if (b.block(x, 0, z).getType() == Material.WATER) b.setIfAir(x, 1, z, "lily_pad");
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
            Material top = b.block(x, 0, z).getType();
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
