package de.dungeoncrawler.structure.designs;

import de.dungeoncrawler.structure.Build;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

/**
 * Nebelforst: eine runde Lichtung, eingeschlossen von knorrigen Riesenbäumen, deren Kronen
 * mit Netzen verwoben sind. In der Mitte ein moosiger Steinkreis, an den Rändern Eikokons,
 * im Süden ein Jägerunterstand als Start.
 */
public final class Netzhain extends Base {
    private static final int H = 18;
    private static final double R = 15.5;

    @Override public String id() { return "netzhain"; }
    @Override public String name() { return "Netzhain"; }
    @Override public int half() { return H; }
    @Override public int height() { return 18; }
    @Override public BlockData foundation() { return Build.data(Material.DIRT); }
    @Override public BlockData skirt() { return Build.data(Material.PODZOL); }

    @Override
    public Layout build(Build b) {
        Build.Pal ground = b.mix(6, Material.PODZOL, 4, Material.COARSE_DIRT, 4, Material.MOSS_BLOCK, 2, Material.ROOTED_DIRT,
                2, Material.GRASS_BLOCK, 1, Material.MYCELIUM);
        b.fill(-H, 0, -H, H, 0, H, ground);

        // Dichter Ring aus Baumstämmen und Mauerresten (außerhalb der Lichtung)
        Build.Pal hedge = b.mix(5, "dark_oak_leaves[persistent=true]", 3, "spruce_leaves[persistent=true]", 2, "cobweb");
        for (int x = -H; x <= H; x++) {
            for (int z = -H; z <= H; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d <= R) continue;
                // niedrige, moosige Mauer als feste Grenze, darüber Laub und Netze
                b.set(x, 1, z, b.rnd.nextInt(3) == 0 ? "mossy_cobblestone" : "cobblestone");
                b.set(x, 2, z, b.rnd.nextInt(4) == 0 ? "mossy_cobblestone_wall" : "mossy_cobblestone");
                for (int y = 3; y <= 6; y++) b.set(x, y, z, hedge);
            }
        }
        // Riesenbäume auf dem Ring: 2×2-Stämme mit Ästen und verwobenen Kronen
        int trees = 14;
        for (int i = 0; i < trees; i++) {
            double a = Math.PI * 2 * i / trees + 0.2;
            int tx = (int) Math.round(Math.cos(a) * (R + 1.2)), tz = (int) Math.round(Math.sin(a) * (R + 1.2));
            int h = 10 + b.rnd.nextInt(4);
            String log = i % 3 == 0 ? "spruce_log[axis=y]" : "dark_oak_log[axis=y]";
            b.fill(tx, 1, tz, tx + 1, h, tz + 1, log);
            b.set(tx - 1, 1, tz, "mangrove_roots");
            b.set(tx + 2, 1, tz + 1, "mangrove_roots");
            // Äste nach innen
            int ix = tx > 0 ? -1 : 1, iz = tz > 0 ? -1 : 1;
            for (int k = 1; k <= 3; k++) b.set(tx + ix * k, h - 2 + k / 2, tz + iz * k, "dark_oak_log[axis=y]");
            // Krone
            for (int y = h - 2; y <= h + 2; y++) {
                double cr = y == h + 2 ? 1.6 : 3.2;
                b.disc(tx, tz, y, cr, Build.of("dark_oak_leaves[persistent=true]"));
            }
        }
        // Netzdach: Fäden zwischen den Kronen über dem Rand der Lichtung (hoch oben, außer Reichweite)
        for (int i = 0; i < 260; i++) {
            double a = b.rnd.nextDouble(Math.PI * 2), d = b.rnd.nextDouble(9, R + 2);
            int x = (int) Math.round(Math.cos(a) * d), z = (int) Math.round(Math.sin(a) * d);
            int y = 9 + b.rnd.nextInt(4);
            if (Math.abs(x) <= H && Math.abs(z) <= H) b.setIfAir(x, y, z, "cobweb");
        }
        // Hängende Netzbahnen von den Kronen herab (nur oberhalb von 4 Blöcken)
        for (int i = 0; i < 20; i++) {
            double a = b.rnd.nextDouble(Math.PI * 2), d = b.rnd.nextDouble(11, R - 1);
            int x = (int) Math.round(Math.cos(a) * d), z = (int) Math.round(Math.sin(a) * d);
            for (int y = 5 + b.rnd.nextInt(3); y <= 9; y++) b.setIfAir(x, y, z, "cobweb");
        }

        // Steinkreis in der Mitte: acht verwitterte Monolithen und ein Altar
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2 * i / 8;
            int x = (int) Math.round(Math.cos(a) * 7), z = (int) Math.round(Math.sin(a) * 7);
            int h = 2 + (i % 3 == 0 ? 1 : 0);
            for (int y = 1; y <= h; y++) b.set(x, y, z, y == h ? "chiseled_stone_bricks" : b.rnd.nextBoolean() ? "mossy_stone_bricks" : "cracked_stone_bricks");
            b.set(x, 0, z, "mossy_cobblestone");
        }
        b.disc(0, 0, 0, 2.5, Build.of("mossy_stone_bricks"));
        b.set(0, 1, 0, "mossy_stone_brick_wall");
        b.set(0, 2, 0, "chiseled_tuff");
        b.set(0, 3, 0, "soul_lantern[hanging=false]");
        for (int[] d : new int[][]{{1, 0, 3}, {-1, 0, 1}, {0, 1, 0}, {0, -1, 2}}) {
            String f = new String[]{"east", "west", "south", "north"}[d[2]];
            b.set(d[0], 1, d[1], "mossy_stone_brick_stairs[facing=" + f + "]");
        }

        // Eikokons am Rand: Klumpen aus Pilzstängeln, umsponnen
        for (int[] c : new int[][]{{-10, -9}, {11, -7}, {-12, 5}, {9, 10}}) {
            b.set(c[0], 1, c[1], "mushroom_stem");
            b.set(c[0] + 1, 1, c[1], "mushroom_stem");
            b.set(c[0], 2, c[1], "mushroom_stem");
            b.set(c[0], 1, c[1] + 1, "white_wool");
            b.setIfAir(c[0] + 1, 2, c[1], "cobweb");
            b.setIfAir(c[0] - 1, 1, c[1], "cobweb");
        }
        // Umgestürzter, hohler Stamm als Deckung
        for (int x = -4; x <= 2; x++) b.set(x, 1, -12, "dark_oak_log[axis=x]");
        b.set(-1, 2, -12, "moss_carpet");
        b.set(2, 2, -12, "brown_mushroom");
        // Streuung: Farne, Pilze, Moos, Knochen
        for (int i = 0; i < 70; i++) {
            int x = b.rnd.nextInt(-14, 15), z = b.rnd.nextInt(-14, 15);
            if (x * x + z * z > (R - 1) * (R - 1) || !b.isAir(x, 1, z)) continue;
            String[] deco = {"fern", "brown_mushroom", "red_mushroom", "moss_carpet", "short_grass", "dead_bush"};
            String d = deco[b.rnd.nextInt(deco.length)];
            if (d.equals("fern") || d.equals("short_grass")) b.set(x, 0, z, "moss_block");
            if (d.equals("dead_bush")) b.set(x, 0, z, "coarse_dirt");
            b.set(x, 1, z, d);
        }
        // Hängende Seelenlaternen an den Ästen
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * 2 * i / 6 + 0.5;
            int x = (int) Math.round(Math.cos(a) * 12), z = (int) Math.round(Math.sin(a) * 12);
            b.set(x, 9, z, "dark_oak_log[axis=y]");
            hangLantern(b, x, 8, z, 3, "soul_lantern");
        }

        // Jägerunterstand im Süden – hier startet die Gruppe
        int sz = 12;
        for (int[] p : new int[][]{{-3, sz - 1}, {3, sz - 1}, {-3, sz + 2}, {3, sz + 2}}) {
            for (int y = 1; y <= 4; y++) b.set(p[0], y, p[1], "spruce_log[axis=y]");
        }
        b.fill(-4, 5, sz - 2, 4, 5, sz - 2, "spruce_stairs[facing=south]");
        b.fill(-4, 5, sz - 1, 4, 5, sz + 2, "spruce_planks");
        b.fill(-4, 6, sz, 4, 6, sz + 2, "spruce_stairs[facing=south]");
        b.fill(-4, 6, sz - 1, 4, 6, sz - 1, "spruce_slab[type=bottom]");
        b.fill(-3, 1, sz - 1, 3, 1, sz + 2, "spruce_planks");
        b.fill(-2, 1, sz - 1, 2, 1, sz - 1, "spruce_slab[type=bottom]");
        b.set(-2, 2, sz + 2, "barrel[facing=up]");
        b.set(2, 2, sz + 2, "crafting_table");
        b.set(0, 4, sz, "lantern[hanging=true]");
        b.set(-3, 2, sz + 1, "spruce_fence");
        b.set(3, 2, sz + 1, "spruce_fence");

        b.lightGrid(3, 4, 10, 13);
        return new Layout(b.loc(0, 2, sz + 1, 180f),
                spawns(b, -11, -2, 11, 2, 0, -9, -6, -11, 6, -10, -9, 9, 10, 6, -4, 4, 4, -4, 0, 9));
    }
}
