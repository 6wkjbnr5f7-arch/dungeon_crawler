package de.dungeoncrawler.structure.designs;

import de.dungeoncrawler.structure.Build;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

/**
 * Sonnengrab: ein Grabhof aus Sandstein unter freiem Himmel. Im Boden eine große Sonnenscheibe aus
 * Gold und Terrakotta, vier Obelisken mit Goldspitzen, Säulengänge an den Seiten und im Norden der
 * Eingang zur Grabkammer mit Wächterstatuen. Start am Südtor.
 */
public final class Sonnenhof extends Base {
    private static final int H = 17, WALL = 7;

    @Override public String id() { return "sonnenhof"; }
    @Override public String name() { return "Sonnenhof"; }
    @Override public int half() { return H; }
    @Override public int height() { return 16; }
    @Override public BlockData foundation() { return Build.data(Material.SANDSTONE); }
    @Override public BlockData skirt() { return Build.data(Material.SAND); }

    @Override
    public Layout build(Build b) {
        Build.Pal floor = b.mix(6, Material.SMOOTH_SANDSTONE, 3, Material.CUT_SANDSTONE, 1, Material.SAND);
        b.fill(-H, 0, -H, H, 0, H, floor);
        // Sonnenscheibe mit Strahlen
        b.disc(0, 0, 0, 6.5, Build.of("orange_terracotta"));
        b.disc(0, 0, 0, 4.5, Build.of("yellow_terracotta"));
        b.disc(0, 0, 0, 2.2, Build.of("gold_block"));
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * 2 * i / 16;
            int len = i % 2 == 0 ? 11 : 9;
            for (int k = 7; k <= len; k++) b.set((int) Math.round(Math.cos(a) * k), 0, (int) Math.round(Math.sin(a) * k), "yellow_terracotta");
        }

        // Mauer mit Zierband
        Build.Pal wall = (x, y, z) -> Build.data(y == WALL ? "chiseled_sandstone" : y == 4 ? "cut_red_sandstone" : "cut_sandstone");
        b.walls(-H, -H, H, H, 1, WALL, wall);
        b.walls(-H + 1, -H + 1, H - 1, H - 1, 1, WALL - 1, Build.of("sandstone"));
        for (int t = -H; t <= H; t += 2) {
            b.set(t, WALL + 1, -H, "sandstone_wall");
            b.set(t, WALL + 1, H, "sandstone_wall");
            b.set(-H, WALL + 1, t, "sandstone_wall");
            b.set(H, WALL + 1, t, "sandstone_wall");
        }

        // Obelisken
        for (int[] o : new int[][]{{-9, -9}, {9, -9}, {-9, 9}, {9, 9}}) {
            b.fill(o[0] - 1, 1, o[1] - 1, o[0] + 1, 1, o[1] + 1, "chiseled_sandstone");
            for (int y = 2; y <= 9; y++) b.set(o[0], y, o[1], y == 5 ? "chiseled_red_sandstone" : "smooth_sandstone");
            b.set(o[0], 10, o[1], "gold_block");
            b.set(o[0], 11, o[1], "end_rod[facing=up]");
        }
        // Säulengänge Ost und West
        for (int sx : new int[]{-14, 14}) {
            for (int z = -10; z <= 10; z += 4) {
                for (int y = 1; y <= 5; y++) b.set(sx, y, z, y == 1 || y == 5 ? "chiseled_sandstone" : "cut_sandstone");
            }
            int wx = sx + (sx < 0 ? -2 : 2);
            b.fill(Math.min(sx, wx), 6, -11, Math.max(sx, wx), 6, 11, "smooth_sandstone_slab[type=bottom]");
            for (int z = -8; z <= 8; z += 8) b.set(sx, 4, z + 2, "lantern[hanging=false]");
        }

        // Grabkammer im Norden: Eingang mit zwei Wächterstatuen
        int gz = -H + 1;
        b.fill(-5, 1, gz, 5, 8, gz + 4, "cut_sandstone");
        b.fill(-2, 1, gz + 1, 2, 4, gz + 4, "air");
        b.fill(-2, 1, gz + 1, 2, 1, gz + 1, "black_concrete");
        b.fill(-6, 9, gz, 6, 9, gz + 5, "smooth_sandstone_slab[type=bottom]");
        b.set(0, 6, gz + 4, "chiseled_red_sandstone");
        b.set(0, 7, gz + 4, "gold_block");
        for (int sx : new int[]{-4, 4}) {
            b.set(sx, 1, gz + 5, "chiseled_sandstone");
            b.set(sx, 2, gz + 5, "cut_sandstone");
            b.set(sx, 3, gz + 5, "chiseled_red_sandstone");
            b.set(sx, 4, gz + 5, "lapis_block");
        }
        // Sandverwehungen und zerbrochene Krüge
        for (int k = 0; k < 18; k++) {
            int x = b.rnd.nextInt(2 * H - 3) - H + 2, z = b.rnd.nextInt(2 * H - 3) - H + 2;
            if (Math.abs(x) < 8 && Math.abs(z) < 8) continue;
            b.setIfAir(x, 1, z, k % 3 == 0 ? "decorated_pot" : "sand");
        }

        // Südtor (Start)
        b.fill(-2, 1, H - 1, 2, 5, H, "air");
        b.fill(-3, 6, H - 1, 3, 6, H, "chiseled_sandstone");
        b.set(-3, 1, H - 2, "chiseled_sandstone");
        b.set(3, 1, H - 2, "chiseled_sandstone");

        b.lightGrid(3, 4, 13, H - 2);
        return new Layout(b.loc(0, 1, 13, 180f),
                spawns(b, 0, -9, -6, -11, 6, -11, -11, -2, 11, -2, -6, 5, 6, 5, -11, 7, 11, 7, 0, -4));
    }
}
