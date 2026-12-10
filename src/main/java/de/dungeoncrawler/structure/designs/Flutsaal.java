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

    @Override public String id() { return "flutsaal"; }
    @Override public String name() { return "Flutsaal"; }
    @Override public int half() { return H; }
    @Override public int height() { return TOP + 3; }
    @Override public BlockData foundation() { return Build.data(Material.PRISMARINE_BRICKS); }
    @Override public BlockData skirt() { return Build.data(Material.SAND); }

    @Override
    public Layout build(Build b) {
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
