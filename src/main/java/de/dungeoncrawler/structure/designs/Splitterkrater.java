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
    /** Halbe Kantenlänge mit den neuen Bereichen rund um den Kern. */
    private static final int OUT = 27;

    @Override public String id() { return "splitterkrater"; }
    @Override public String name() { return "Splitterkrater"; }
    @Override public int half() { return OUT; }
    @Override public int version() { return 2; }
    @Override public int height() { return 16; }
    @Override public BlockData foundation() { return Build.data(Material.DEEPSLATE); }
    @Override public BlockData skirt() { return Build.data(Material.SMOOTH_BASALT); }

    @Override
    public Layout build(Build b) {
        Build.Pal floor = b.mix(6, Material.DEEPSLATE, 3, Material.CALCITE, 2, Material.TUFF, 1, Material.AMETHYST_BLOCK);
        Build.Pal rock = b.mix(6, Material.SMOOTH_BASALT, 3, Material.DEEPSLATE, 2, Material.TUFF, 1, Material.CALCITE);
        b.fill(-OUT, 0, -OUT, OUT, 0, OUT, floor);
        // Fels rund um den Geoden, außen niedriger
        for (int x = -OUT; x <= OUT; x++)
            for (int z = -OUT; z <= OUT; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d < 15.5) continue;
                int e = OUT - Math.max(Math.abs(x), Math.abs(z));
                int top = Math.min(11, 3 + e) + b.rnd.nextInt(2);
                for (int y = 1; y <= top; y++) b.set(x, y, z, rock);
            }
        Layout core = core(b);
        String[] buds = {"amethyst_cluster", "large_amethyst_bud", "medium_amethyst_bud"};

        // Stollen durch die Geodenwand: West, Ost, Nord
        carve(b, -OUT + 1, -4, -12, -2, 1, 4);
        carve(b, 12, 1, OUT - 1, 3, 1, 4);
        carve(b, -4, -OUT + 1, -2, -12, 1, 4);

        // ---- West: Kristallstollen, eine Höhle voller Amethyst
        for (int x = -26; x <= -18; x++)
            for (int z = -10; z <= 7; z++)
                for (int y = 1; y <= 7; y++) {
                    double dx = (x + 22) / 4.5, dz = (z + 1.5) / 8.5, dy = (y - 2.5) / 5.0;
                    if (dx * dx + dz * dz + dy * dy <= 1) b.set(x, y, z, "air");
                }
        for (int i = 0; i < 26; i++) {
            int x = b.rnd.nextInt(-26, -17), z = b.rnd.nextInt(-10, 8), y = b.rnd.nextInt(1, 7);
            if (!b.isAir(x, y, z)) continue;
            if (!b.isAir(x, y + 1, z)) b.set(x, y, z, buds[b.rnd.nextInt(3)] + "[facing=down]");
            else if (y == 1) b.set(x, y, z, buds[b.rnd.nextInt(3)] + "[facing=up]");
        }
        for (int[] c : new int[][]{{-24, -6, 4}, {-21, 4, 3}, {-25, 2, 2}}) {
            for (int y = 1; y <= c[2]; y++) b.set(c[0], y, c[1], "amethyst_block");
            b.set(c[0], c[2] + 1, c[1], "amethyst_cluster[facing=up]");
        }
        b.set(-22, 1, -1, "budding_amethyst");

        // ---- Ost: Lager der Kristallsucher (unter freiem Himmel)
        carve(b, 18, -11, OUT - 1, 11, 1, 12);
        b.fill(18, 0, -11, OUT - 1, 0, 11, b.mix(3, Material.GRAVEL, 2, Material.TUFF, 1, Material.CALCITE));
        for (int y = 1; y <= 3; y++) {
            int w = 4 - y;
            b.fill(21, y, -7 - w, 25, y, -7 - w, "purple_wool");
            b.fill(21, y, -7 + w, 25, y, -7 + w, "purple_wool");
        }
        b.fill(21, 4, -7, 25, 4, -7, "white_wool");
        b.set(23, 1, -7, "barrel[facing=up]");
        for (int x = 19; x <= OUT - 2; x++) b.set(x, 1, 6, "rail[shape=east_west]");
        b.fill(OUT - 2, 1, 4, OUT - 1, 2, 8, "calcite");
        b.set(20, 1, 8, "barrel[facing=up]");
        b.set(21, 1, 8, "barrel[facing=up]");
        b.set(20, 2, 8, "amethyst_cluster[facing=up]");
        b.set(24, 1, 0, "campfire[lit=true]");
        b.set(22, 1, 1, "stripped_spruce_log[axis=x]");
        b.set(26, 1, 1, "stripped_spruce_log[axis=x]");
        for (int z : new int[]{-2, 10}) lanternPost(b, 19, z, 2, "spruce_fence", "lantern");

        // ---- Nord: kleiner, geschlossener Geode
        int gx = 0, gz = -22;
        for (int x = -6; x <= 6; x++)
            for (int z = -5; z <= 5; z++)
                for (int y = 0; y <= 10; y++) {
                    int dy = Math.max(0, y - 3); // unten zylindrisch, damit der Boden breit bleibt
                    double d = Math.sqrt(x * x + z * z + dy * dy * 1.4);
                    if (d > 6.3) continue;
                    String m = d > 5.5 ? "smooth_basalt" : d > 4.7 ? "calcite" : d > 4.0 ? "amethyst_block" : y == 0 ? "amethyst_block" : "air";
                    b.set(gx + x, y, gz + z, m);
                }
        b.set(gx, 0, gz, "budding_amethyst");
        b.set(gx, 1, gz, "amethyst_cluster[facing=up]");
        b.set(gx + 2, 1, gz - 2, "large_amethyst_bud[facing=up]");
        carve(b, -4, -18, -2, -16, 1, 3);
        b.fill(-4, 0, -18, -2, 0, -16, "calcite");

        b.lightGrid(3, 4, 13, OUT - 1);
        return more(core, spawns(b, -22, -6, -22, 3, -20, 0, 21, -2, 24, 3, 23, 9, -3, -22, 3, -21, -2, -24));
    }

    /** Der ursprüngliche Kern (bis 1.5.x die ganze Struktur). */
    private Layout core(Build b) {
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
