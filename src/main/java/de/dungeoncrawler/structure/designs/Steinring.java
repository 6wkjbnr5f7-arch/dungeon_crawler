package de.dungeoncrawler.structure.designs;

import de.dungeoncrawler.structure.Build;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

/** Schlichte Kampfarena für eigene Missionen: runder Hof mit Mauer, Fackelsäulen und Startpodest. */
public final class Steinring extends Base {
    private static final int H = 16;
    /** Halbe Kantenlänge mit den neuen Bereichen rund um den Kern. */
    private static final int OUT = 26;

    @Override public String id() { return "steinring"; }
    @Override public String name() { return "Steinring"; }
    @Override public int half() { return OUT; }
    @Override public int version() { return 2; }
    @Override public int height() { return 10; }
    @Override public BlockData foundation() { return Build.data(Material.STONE); }
    @Override public BlockData skirt() { return Build.data(Material.GRAVEL); }

    @Override
    public Layout build(Build b) {
        b.fill(-OUT, 0, -OUT, OUT, 0, OUT, b.mix(5, Material.GRAVEL, 3, Material.STONE, 2, Material.ANDESITE, 1, Material.MOSSY_COBBLESTONE));
        Layout core = core(b);
        // Tore im Ring (West, Ost, Nord)
        carve(b, -17, -1, -13, 1, 1, 5);
        carve(b, 13, -1, 17, 1, 1, 5);
        carve(b, -1, -17, 1, -13, 1, 5);
        // Äußerer Ring mit niedriger Mauer und vier Wachhäuschen
        for (int y = 1; y <= 3; y++) b.ring(0, 0, y, OUT - 1.5, OUT - 0.3, b.mix(6, Material.STONE_BRICKS, 2, Material.MOSSY_STONE_BRICKS, 1, Material.CRACKED_STONE_BRICKS));
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 4 + Math.PI / 2 * i;
            int x = (int) Math.round(Math.cos(a) * 21), z = (int) Math.round(Math.sin(a) * 21);
            b.walls(x - 2, z - 2, x + 2, z + 2, 1, 4, Build.of("stone_bricks"));
            carve(b, x - (x > 0 ? 2 : -2), z, x - (x > 0 ? 2 : -2), z, 1, 2);
            b.fill(x - 2, 5, z - 2, x + 2, 5, z + 2, "stone_brick_slab[type=bottom]");
            b.set(x, 1, z, "barrel[facing=up]");
            b.set(x, 4, z, "lantern[hanging=true]");
        }
        // Drei Schreine vor den Toren
        for (int[] s : new int[][]{{-22, 0}, {22, 0}, {0, -22}}) {
            b.fill(s[0] - 1, 1, s[1] - 1, s[0] + 1, 1, s[1] + 1, "chiseled_stone_bricks");
            b.set(s[0], 2, s[1], "stone_bricks");
            b.set(s[0], 3, s[1], "lantern[hanging=false]");
        }
        scatter(b, 16, OUT - 2, 50, "short_grass", "cobblestone", "andesite_slab[type=bottom]", "short_grass");
        b.lightGrid(3, 4, 12, OUT - 1);
        return more(core, spawns(b, -20, -6, -20, 6, 20, -6, 20, 6, -6, -20, 6, -20, 0, 21));
    }

    /** Der ursprüngliche Kern (bis 1.5.x die ganze Struktur). */
    private Layout core(Build b) {
        b.fill(-H, 0, -H, H, 0, H, b.mix(5, Material.STONE_BRICKS, 2, Material.CRACKED_STONE_BRICKS, 2, Material.MOSSY_STONE_BRICKS, 1, Material.ANDESITE));
        b.disc(0, 0, 0, 4, Build.of("polished_andesite"));
        for (int y = 1; y <= 5; y++) b.ring(0, 0, y, 14.5, 16.2, y == 5 ? Build.of("stone_brick_wall") : b.mix(6, Material.STONE_BRICKS, 2, Material.MOSSY_STONE_BRICKS, 1, Material.CRACKED_STONE_BRICKS));
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2 * i / 8 + Math.PI / 8;
            int x = (int) Math.round(Math.cos(a) * 13), z = (int) Math.round(Math.sin(a) * 13);
            for (int y = 1; y <= 3; y++) b.set(x, y, z, "stone_bricks");
            b.set(x, 4, z, "lantern[hanging=false]");
        }
        b.fill(-2, 1, 10, 2, 1, 13, "polished_andesite");
        b.fill(-2, 1, 9, 2, 1, 9, "polished_andesite_stairs[facing=south]");
        b.lightGrid(3, 4, 12, 13);
        return new Layout(b.loc(0, 2, 11, 180f),
                spawns(b, -9, -6, 9, -6, 0, -10, -10, 3, 10, 3, -5, 0, 5, 0, 0, -4));
    }
}
