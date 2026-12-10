package de.dungeoncrawler.structure.designs;

import de.dungeoncrawler.structure.Build;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

/**
 * Kristallkluft: ein aufgebrochener Riesengeode. Die Wand zeigt die Schichten (glatter Basalt außen,
 * Kalzit, Amethyst innen), aus dem Boden wachsen Kristalltürme mit Amethyst-Knospen, in der Mitte
 * liegt eine Resonanzplatte. Start auf einem Felsvorsprung im Süden.
 */
public final class Splitterkrater extends Base {
    private static final int H = 17;

    @Override public String id() { return "splitterkrater"; }
    @Override public String name() { return "Splitterkrater"; }
    @Override public int half() { return H; }
    @Override public int height() { return 16; }
    @Override public BlockData foundation() { return Build.data(Material.DEEPSLATE); }
    @Override public BlockData skirt() { return Build.data(Material.SMOOTH_BASALT); }

    @Override
    public Layout build(Build b) {
        Build.Pal floor = b.mix(6, Material.DEEPSLATE, 3, Material.CALCITE, 2, Material.TUFF, 1, Material.AMETHYST_BLOCK);
        b.fill(-H, 0, -H, H, 0, H, floor);

        // Geodenwand: Schichten nach außen, oben offen und gezackt
        for (int x = -H; x <= H; x++) {
            for (int z = -H; z <= H; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d < 13.5) continue;
                String m = d < 14.5 ? "amethyst_block" : d < 15.5 ? "calcite" : "smooth_basalt";
                int top = 6 + (int) Math.round((d - 13.5) * 1.5) + b.rnd.nextInt(3);
                for (int y = 1; y <= Math.min(13, top); y++) b.set(x, y, z, m);
                if (d < 14.5 && b.rnd.nextInt(4) == 0) {
                    int y = 2 + b.rnd.nextInt(5);
                    double nx = -x / d, nz = -z / d;
                    String facing = Math.abs(nx) > Math.abs(nz) ? (nx > 0 ? "east" : "west") : (nz > 0 ? "south" : "north");
                    b.setIfAir((int) Math.round(x + nx), y, (int) Math.round(z + nz), "amethyst_cluster[facing=" + facing + "]");
                }
            }
        }

        // Resonanzplatte in der Mitte
        b.disc(0, 0, 0, 4.5, Build.of("polished_deepslate"));
        b.ring(0, 0, 0, 3.6, 4.5, Build.of("amethyst_block"));
        b.disc(0, 0, 0, 1.2, Build.of("budding_amethyst"));
        b.set(0, 1, 0, "amethyst_cluster[facing=up]");

        // Kristalltürme (schräg gestufte Säulen aus Amethyst mit Knospen)
        int[][] spires = {{-8, -8, 7}, {8, -7, 9}, {-9, 5, 6}, {9, 7, 8}, {0, -10, 10}, {-4, 9, 4}, {5, 2, 4}};
        for (int[] s : spires) {
            int h = s[2];
            for (int y = 1; y <= h; y++) {
                int off = y / 4;
                b.set(s[0] + off, y, s[1], y == h ? "budding_amethyst" : "amethyst_block");
                if (y <= h / 2) b.set(s[0] + off + 1, y, s[1], "amethyst_block");
            }
            b.setIfAir(s[0] + h / 4, h + 1, s[1], "amethyst_cluster[facing=up]");
            b.setIfAir(s[0] - 1, 1, s[1], "large_amethyst_bud[facing=up]");
            b.setIfAir(s[0], 1, s[1] + 1, "medium_amethyst_bud[facing=up]");
        }
        // Kalzitbrocken als Deckung
        for (int[] r : new int[][]{{-11, -1}, {11, -2}, {-3, -5}, {3, 6}}) {
            b.fill(r[0], 1, r[1], r[0] + 1, 2, r[1] + 1, "calcite");
            b.set(r[0], 3, r[1], "small_amethyst_bud[facing=up]");
        }

        // Felsvorsprung im Süden (Start)
        b.fill(-3, 1, 11, 3, 1, 14, "smooth_basalt");
        b.fill(-2, 1, 10, 2, 1, 10, "polished_deepslate_stairs[facing=south]");
        b.fill(-2, 1, 15, 2, 4, H, "air");
        b.set(-3, 2, 14, "amethyst_cluster[facing=up]");
        b.set(3, 2, 14, "amethyst_cluster[facing=up]");

        b.lightGrid(3, 4, 13, H - 3);
        return new Layout(b.loc(0, 2, 12, 180f),
                spawns(b, 0, -6, -6, -4, 6, -4, -10, 2, 10, 2, -6, 5, 7, 5, -3, -10, 3, -10, 0, 7));
    }
}
