package de.dungeoncrawler.structure.designs;

import de.dungeoncrawler.structure.Build;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

/**
 * Gezeitentempel: ein überfluteter Tempelsaal aus Prismarin. Flache Wasserbecken mit Seetang und
 * Seegurken im Boden, Säulen mit Meereslaternen, Oberlichter aus Glas und ein Gezeitenaltar im Norden.
 * Start am Südportal.
 */
public final class Flutsaal extends Base {
    private static final int H = 17, TOP = 10;
    /** Halbe Kantenlänge mit den neuen Bereichen rund um den Kern. */
    private static final int OUT = 27;

    @Override public String id() { return "flutsaal"; }
    @Override public String name() { return "Flutsaal"; }
    @Override public int half() { return OUT; }
    @Override public int version() { return 2; }
    @Override public int height() { return TOP + 3; }
    @Override public BlockData foundation() { return Build.data(Material.PRISMARINE_BRICKS); }
    @Override public BlockData skirt() { return Build.data(Material.SAND); }

    @Override
    public Layout build(Build b) {
        Build.Pal sand = b.mix(6, Material.SAND, 2, Material.SANDSTONE, 1, Material.GRAVEL, 1, Material.PRISMARINE);
        Build.Pal floor = b.mix(6, Material.PRISMARINE_BRICKS, 3, Material.PRISMARINE, 1, Material.DARK_PRISMARINE);
        Build.Pal wall = (x, y, z) -> Build.data(y == 1 ? "dark_prismarine" : y % 4 == 0 ? "sea_lantern" : "prismarine_bricks");
        b.fill(-OUT, 0, -OUT, OUT, 0, OUT, sand);
        b.fill(-OUT, -1, -OUT, OUT, -1, OUT, "sand");
        Layout core = core(b);

        // Strand rundherum: Pfützen mit Seegras, umgestürzte Säulen
        for (int i = 0; i < 9; i++) {
            int x = b.rnd.nextInt(-OUT + 3, OUT - 2), z = b.rnd.nextInt(-OUT + 3, OUT - 2);
            if (Math.abs(x) <= H + 3 && Math.abs(z) <= H + 3) continue;
            b.disc(x, z, 0, 1.8 + b.rnd.nextInt(2), Build.of("water"));
            b.setIfAir(x, 1, z, "seagrass");
        }
        for (int[] c : new int[][]{{-22, 22, 1}, {22, 23, 0}, {-24, -23, 0}, {10, 24, 1}}) {
            for (int k = 0; k < 5; k++) b.set(c[0] + (c[2] == 1 ? k : 0), 1, c[1] + (c[2] == 0 ? k : 0), "prismarine_bricks");
            b.set(c[0], 2, c[1], "prismarine_brick_slab[type=bottom]");
        }

        // Türen im West- und Ostflügel, Nordtür neben dem Altar
        carve(b, -H, -3, -H + 1, -1, 1, 3);
        carve(b, H - 1, -3, H, -1, 1, 3);
        carve(b, 8, -H, 10, -H + 1, 1, 3);

        // ---- West: Muschelgarten
        int wx1 = -OUT + 1, wx2 = -H - 2;
        room(b, wx1, -11, wx2, 9, 7, wall, floor, Build.of("dark_prismarine"));
        carve(b, wx2, -3, wx2, -1, 1, 3);
        carve(b, wx2 + 1, -3, -H - 1, -1, 1, 3);
        b.fill(wx2 + 1, 0, -3, -H - 1, 0, -1, "dark_prismarine");
        String[] coral = {"brain_coral_block", "tube_coral_block", "bubble_coral_block", "fire_coral_block", "horn_coral_block"};
        String[] fans = {"brain_coral_fan", "tube_coral_fan", "bubble_coral_fan", "fire_coral_fan", "horn_coral_fan"};
        for (int i = 0; i < 9; i++) {
            int x = b.rnd.nextInt(wx1 + 1, wx2), z = b.rnd.nextInt(-10, 9);
            if (z >= -4 && z <= 0) continue;
            int k = b.rnd.nextInt(coral.length), h = 1 + b.rnd.nextInt(3);
            for (int y = 1; y <= h; y++) b.set(x, y, z, coral[k]);
            b.set(x, h + 1, z, fans[k] + "[waterlogged=false]");
        }
        b.fill(wx1 + 1, 0, -2, wx2 - 1, 0, -2, "water");
        b.fill(wx1 + 1, -1, -2, wx2 - 1, -1, -2, "sea_lantern");
        b.set(wx1 + 1, 1, 6, "sea_pickle[pickles=4,waterlogged=false]");

        // ---- Ost: versunkenes Archiv
        int ex1 = H + 2, ex2 = OUT - 1;
        room(b, ex1, -11, ex2, 9, 7, wall, floor, Build.of("dark_prismarine"));
        carve(b, ex1, -3, ex1, -1, 1, 3);
        carve(b, H + 1, -3, ex1 - 1, -1, 1, 3);
        b.fill(H + 1, 0, -3, ex1 - 1, 0, -1, "dark_prismarine");
        for (int z : new int[]{-9, -6, 3, 6}) b.fill(ex1 + 2, 1, z, ex2 - 2, 4, z, b.mix(3, Material.BOOKSHELF, 1, Material.CHISELED_BOOKSHELF, 1, Material.PRISMARINE_BRICKS));
        b.set(24, 1, 0, "lectern[facing=west]");
        b.fill(ex2 - 1, 1, -2, ex2 - 1, 1, 0, "prismarine_brick_stairs[facing=west]");
        b.fill(ex1 + 2, 0, 7, ex1 + 4, 0, 8, "water");
        hangLantern(b, 23, 7, -2, 2, "lantern");

        // ---- Nord: offener Gezeitenhof mit tiefem Becken und Säulengang
        int nz1 = -OUT + 1, nz2 = -H - 2;
        b.fill(-13, 0, nz1, 13, 0, nz2, floor);
        b.fill(8, 0, nz2 + 1, 10, 0, -H - 1, "dark_prismarine");
        for (int x = -12; x <= 12; x += 4) {
            for (int z : new int[]{nz1, nz2}) {
                for (int y = 1; y <= 6; y++) b.set(x, y, z, y == 6 ? "sea_lantern" : "prismarine_bricks");
            }
        }
        b.fill(-12, 7, nz1, 12, 7, nz1, "dark_prismarine_slab[type=bottom]");
        b.fill(-6, -2, -25, 6, -2, -21, "prismarine");
        b.fill(-6, -1, -25, 6, 0, -21, "water");
        b.walls(-7, -26, 7, -20, 1, 1, Build.of("prismarine_brick_slab[type=bottom]"));
        b.set(0, 1, -23, "prismarine_bricks");
        b.set(0, 2, -23, "dark_prismarine");
        b.set(0, 3, -23, "prismarine_wall");
        b.set(0, 4, -23, "sea_lantern");
        for (int x : new int[]{-3, 3}) b.set(x, -1, -23, "sea_lantern");

        b.lightGrid(4, 4, 13, OUT - 1);
        return more(core, spawns(b, -24, -7, -21, 5, -24, 3, 22, -9, 22, 0, 25, 5, -10, -22, 10, -22, 0, 23, -20, 20));
    }

    /** Der ursprüngliche Kern (bis 1.5.x die ganze Struktur). */
    private Layout core(Build b) {
        Build.Pal floor = b.mix(6, Material.PRISMARINE_BRICKS, 3, Material.PRISMARINE, 1, Material.DARK_PRISMARINE);
        b.fill(-H, 0, -H, H, 0, H, floor);
        b.fill(-H, -1, -H, H, -1, H, "prismarine");

        // Wasserbecken (1 tief) mit Rand, Seetang-Ersatz und Seegurken
        for (int[] p : new int[][]{{-9, -6}, {9, -6}, {-9, 6}, {9, 6}}) {
            b.fill(p[0] - 3, 0, p[1] - 2, p[0] + 3, 0, p[1] + 2, "water");
            b.fill(p[0] - 3, -1, p[1] - 2, p[0] + 3, -1, p[1] + 2, "sand");
            for (int k = 0; k < 4; k++) {
                int x = p[0] - 2 + b.rnd.nextInt(5), z = p[1] - 1 + b.rnd.nextInt(3);
                b.set(x, -1, z, "sea_lantern");
            }
            b.set(p[0], 0, p[1], "sea_pickle[pickles=3,waterlogged=true]");
        }
        // Mittelgang aus dunklem Prismarin
        b.fill(-2, 0, -H + 2, 2, 0, H - 2, "dark_prismarine");
        b.disc(0, 0, 0, 4.5, Build.of("dark_prismarine"));
        b.ring(0, 0, 0, 3.6, 4.5, Build.of("sea_lantern"));

        // Wände, Fensterbänder, Decke mit Oberlichtern
        Build.Pal wall = (x, y, z) -> Build.data(y == 1 ? "dark_prismarine" : y == 5 ? "sea_lantern" : y >= TOP - 1 ? "dark_prismarine" : "prismarine_bricks");
        b.walls(-H, -H, H, H, 1, TOP, wall);
        b.walls(-H + 1, -H + 1, H - 1, H - 1, 1, TOP, Build.of("prismarine"));
        for (int t = -12; t <= 12; t += 6) {
            for (int y = 3; y <= 7; y++) {
                if (y == 5) continue;
                b.set(t, y, -H, "light_blue_stained_glass");
                b.set(t, y, -H + 1, "light_blue_stained_glass");
                b.set(-H, y, t, "light_blue_stained_glass");
                b.set(-H + 1, y, t, "light_blue_stained_glass");
                b.set(H, y, t, "light_blue_stained_glass");
                b.set(H - 1, y, t, "light_blue_stained_glass");
            }
        }
        b.fill(-H, TOP + 1, -H, H, TOP + 1, H, "dark_prismarine");
        for (int x = -10; x <= 10; x += 10) b.fill(x - 1, TOP + 1, -9, x + 1, TOP + 1, 9, "light_blue_stained_glass");

        // Säulen mit Meereslaternen
        for (int sx : new int[]{-13, -5, 5, 13}) {
            for (int sz : new int[]{-12, 0, 12}) {
                if (Math.abs(sx) == 5 && sz == 0) continue;
                for (int y = 1; y <= TOP; y++) b.set(sx, y, sz, y % 4 == 0 ? "sea_lantern" : "prismarine_bricks");
                b.set(sx, 1, sz, "dark_prismarine");
            }
        }

        // Gezeitenaltar im Norden: Stufen, Becken, Leuchtstein
        b.fill(-5, 1, -H + 2, 5, 1, -12, "prismarine_brick_slab[type=bottom]");
        b.fill(-3, 1, -H + 2, 3, 2, -13, "dark_prismarine");
        b.fill(-2, 2, -H + 3, 2, 2, -14, "water");
        b.set(0, 3, -H + 3, "sea_lantern");
        b.set(0, 4, -H + 3, "prismarine_wall");
        b.set(0, 5, -H + 3, "sea_lantern");
        for (int sx : new int[]{-4, 4}) {
            for (int y = 2; y <= 6; y++) b.set(sx, y, -14, "prismarine_wall");
            b.set(sx, 7, -14, "sea_lantern");
        }

        // Südportal (Start)
        b.fill(-2, 1, H - 1, 2, 4, H, "air");
        b.fill(-3, 5, H - 1, 3, 5, H, "dark_prismarine");
        b.fill(-2, 1, 12, 2, 1, 14, "prismarine_brick_slab[type=bottom]");

        b.lightGrid(5, 4, 13, H - 2);
        return new Layout(b.loc(0, 1.5, 13, 180f),
                spawns(b, 0, -8, -6, -10, 6, -10, -12, -3, 12, -3, -6, 3, 6, 3, -12, 10, 12, 10, 0, 4));
    }
}
