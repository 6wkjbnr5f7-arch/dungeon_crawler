package de.dungeoncrawler.structure.designs;

import de.dungeoncrawler.structure.Build;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

/**
 * Sturmspitze: eine runde Bergkanzel aus Andesit und Stein hoch über dem Gelände. Ein Ring aus
 * acht Säulen mit Blitzableitern, flatternde Wimpel an Masten, eine Glockenwarte im Norden und
 * ein erhöhter Windkreis in der Mitte. Start an der Treppe im Süden.
 */
public final class Windkanzel extends Base {
    private static final int H = 17;

    @Override public String id() { return "windkanzel"; }
    @Override public String name() { return "Windkanzel"; }
    @Override public int half() { return H; }
    @Override public int height() { return 16; }
    @Override public BlockData foundation() { return Build.data(Material.STONE); }
    @Override public BlockData skirt() { return Build.data(Material.ANDESITE); }

    @Override
    public Layout build(Build b) {
        Build.Pal floor = b.mix(6, Material.POLISHED_ANDESITE, 3, Material.STONE_BRICKS, 2, Material.CRACKED_STONE_BRICKS, 1, Material.MOSSY_STONE_BRICKS);
        Build.Pal rock = b.mix(5, Material.STONE, 3, Material.ANDESITE, 2, Material.COBBLESTONE, 1, Material.TUFF);
        b.fill(-H, 0, -H, H, 0, H, rock);
        b.disc(0, 0, 0, 15.5, floor);
        // Felsen außerhalb der Kanzel
        for (int x = -H; x <= H; x++) {
            for (int z = -H; z <= H; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d < 16.2) continue;
                int top = 1 + b.rnd.nextInt(3) + (int) ((d - 16) * 1.5);
                for (int y = 1; y <= top; y++) b.set(x, y, z, rock);
                if (b.rnd.nextInt(3) == 0) b.setIfAir(x, top + 1, z, "snow[layers=2]");
            }
        }
        // Brüstung mit Lücken
        b.ring(0, 0, 1, 15.0, 15.9, Build.of("stone_brick_wall"));
        for (int[] g : new int[][]{{0, 15}, {15, 0}, {-15, 0}}) {
            for (int s = -1; s <= 1; s++) b.set(g[0] + (g[1] != 0 ? s : 0), 1, g[1] + (g[0] != 0 ? s : 0), "air");
        }

        // Windkreis in der Mitte: erhöht, mit Windrose
        b.disc(0, 0, 1, 4.5, Build.of("smooth_stone_slab[type=bottom]"));
        b.disc(0, 0, 0, 4.5, Build.of("smooth_stone"));
        for (int k = -4; k <= 4; k++) {
            b.set(k, 1, 0, "cut_copper_slab[type=bottom]");
            b.set(0, 1, k, "cut_copper_slab[type=bottom]");
        }
        b.set(0, 1, 0, "lightning_rod[facing=up]");

        // Säulenring mit Blitzableitern
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2 * i / 8 + Math.PI / 8;
            int x = (int) Math.round(Math.cos(a) * 11), z = (int) Math.round(Math.sin(a) * 11);
            for (int y = 1; y <= 7; y++) b.set(x, y, z, y == 1 || y == 7 ? "chiseled_stone_bricks" : "stone_bricks");
            b.set(x, 8, z, "lightning_rod[facing=up]");
            b.set(x, 4, z, "sea_lantern");
        }
        // Wimpelmasten mit Wollfahnen
        int[][] masts = {{-8, 7}, {8, 7}, {-13, -5}, {13, -5}};
        String[] colors = {"white_wool", "light_blue_wool", "white_wool", "light_blue_wool"};
        for (int i = 0; i < masts.length; i++) {
            int x = masts[i][0], z = masts[i][1];
            for (int y = 1; y <= 9; y++) b.set(x, y, z, "spruce_fence");
            for (int k = 1; k <= 3; k++) {
                b.set(x + k, 9, z, colors[i]);
                if (k < 3) b.set(x + k, 8, z, colors[i]);
            }
        }

        // Glockenwarte im Norden
        int tz = -12;
        b.fill(-2, 1, tz - 2, 2, 1, tz + 2, "stone_bricks");
        for (int[] c : new int[][]{{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) {
            for (int y = 2; y <= 10; y++) b.set(c[0], y, tz + c[1], "stone_bricks");
        }
        b.fill(-2, 11, tz - 2, 2, 11, tz + 2, "stone_brick_slab[type=bottom]");
        b.fill(-1, 11, tz - 1, 1, 11, tz + 1, "stone_bricks");
        b.set(0, 12, tz, "lightning_rod[facing=up]");
        b.set(0, 10, tz, "spruce_planks");
        b.set(0, 9, tz, "bell[attachment=ceiling,facing=north]");
        b.fill(-1, 1, tz + 3, 1, 1, tz + 3, "stone_brick_stairs[facing=north]");

        // Treppe im Süden (Start)
        b.fill(-2, 1, 13, 2, 1, 15, "polished_andesite");
        b.set(-2, 2, 15, "lantern[hanging=false]");
        b.set(2, 2, 15, "lantern[hanging=false]");

        b.lightGrid(3, 4, 13, H - 3);
        return new Layout(b.loc(0, 2, 13, 180f),
                spawns(b, 0, -7, -6, -5, 6, -5, -9, 0, 9, 0, -6, 6, 6, 6, -3, -9, 3, -9, 0, 8));
    }
}
