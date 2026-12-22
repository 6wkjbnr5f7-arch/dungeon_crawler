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
    /** Halbe Kantenlänge mit den neuen Bereichen rund um den Kern. */
    private static final int OUT = 27;

    @Override public String id() { return "sonnenhof"; }
    @Override public String name() { return "Sonnenhof"; }
    @Override public int half() { return OUT; }
    @Override public int version() { return 2; }
    @Override public int height() { return 16; }
    @Override public BlockData foundation() { return Build.data(Material.SANDSTONE); }
    @Override public BlockData skirt() { return Build.data(Material.SAND); }

    @Override
    public Layout build(Build b) {
        Build.Pal sand = b.mix(8, Material.SAND, 2, Material.SANDSTONE, 1, Material.RED_SAND);
        b.fill(-OUT, 0, -OUT, OUT, 0, OUT, sand);
        // Dünen am Rand
        for (int x = -OUT; x <= OUT; x++)
            for (int z = -OUT; z <= OUT; z++) {
                int e = OUT - Math.max(Math.abs(x), Math.abs(z));
                if (e > 2) continue;
                int h = 3 - e + (int) Math.round(Math.sin(x * 0.4) + Math.cos(z * 0.35));
                for (int y = 1; y <= h; y++) b.set(x, y, z, "sand");
            }
        Layout core = core(b);

        // Tore in der Hofmauer (West, Ost)
        for (int s : new int[]{-1, 1}) {
            carve(b, s < 0 ? -H : H - 1, -1, s < 0 ? -H + 1 : H, 1, 1, 4);
            b.fill(s * H, 5, -2, s * H, 5, 2, "chiseled_sandstone");
        }

        // ---- Nord: echte Grabkammer unter einer Stufenpyramide, hinter dem dunklen Eingang
        int gz = -H + 1;
        carve(b, -2, gz - 1, 2, gz + 1, 1, 4);
        b.fill(-2, 0, gz - 1, 2, 0, gz + 1, "cut_sandstone");
        for (int k = 0; k <= 4; k++) {
            int r = 11 - k * 2;
            b.fill(-r, 1 + k * 2, -OUT + 1 + k, r, 2 + k * 2, -H - 1 - k, k % 2 == 0 ? "smooth_sandstone" : "cut_sandstone");
        }
        b.set(0, 11, -22, "gold_block");
        int tz1 = -OUT + 3, tz2 = -H - 1;
        carve(b, -6, tz1, 6, tz2, 1, 4);
        b.fill(-6, 0, tz1, 6, 0, tz2, "cut_red_sandstone");
        b.fill(-1, 0, tz1, 1, 0, tz2, "orange_terracotta");
        for (int x : new int[]{-5, 5})
            for (int z = tz1 + 1; z <= tz2 - 2; z += 3) {
                for (int y = 1; y <= 4; y++) b.set(x, y, z, y == 3 ? "chiseled_red_sandstone" : "cut_sandstone");
                b.set(x + (x < 0 ? -1 : 1), 1, z, "lantern[hanging=false]");
            }
        b.fill(-2, 1, tz1, 2, 1, tz1 + 1, "chiseled_sandstone");
        b.fill(-2, 2, tz1, 2, 2, tz1 + 1, "gold_block");
        b.fill(-1, 3, tz1, 1, 3, tz1, "smooth_sandstone_slab[type=bottom]");
        b.set(0, 3, tz1 + 1, "decorated_pot");
        for (int x : new int[]{-4, 4}) {
            b.set(x, 1, tz1 + 1, "decorated_pot");
            b.set(x, 1, tz1 + 4, "decorated_pot");
        }

        // ---- West: Karawanserei mit Sonnensegeln
        int wx1 = -OUT + 2, wx2 = -H - 2;
        b.fill(wx1, 0, -11, wx2, 0, 11, "smooth_sandstone");
        for (int x = wx1; x <= wx2; x += 3)
            for (int z : new int[]{-11, 11}) for (int y = 1; y <= 4; y++) b.set(x, y, z, "cut_sandstone");
        String[] cloth = {"red_wool", "white_wool", "orange_wool"};
        for (int z = -10; z <= 10; z++) b.fill(wx1, 5, z, wx2, 5, z, cloth[Math.floorMod(z, 3)]);
        carve(b, wx1 + 2, -4, wx2 - 1, 4, 5, 5); // offene Mitte
        b.ring(-23, 0, 1, 0.9, 1.9, Build.of("sandstone_wall"));
        b.set(-23, 0, 0, "water");
        for (int[] p : new int[][]{{-26, -8}, {-26, -7}, {-25, -8}, {-26, 8}, {-20, 9}, {-20, -9}}) b.set(p[0], 1, p[1], p[0] == -20 ? "barrel[facing=up]" : "decorated_pot");
        b.fill(-26, 1, 2, -26, 1, 5, "red_carpet");
        b.fill(-25, 1, 2, -25, 1, 5, "orange_carpet");

        // ---- Ost: Oase mit Palmen
        b.disc(23, 0, 0, 5.2, Build.of("grass_block"));
        b.disc(23, 0, -1, 3.6, Build.of("sand"));
        b.disc(23, 0, 0, 3.6, Build.of("water"));
        b.disc(23, 0, 0, 1.2, Build.of("water"));
        for (int[] p : new int[][]{{19, -4}, {27, 3}, {20, 5}, {26, -5}}) {
            for (int y = 1; y <= 6; y++) b.set(p[0] + (y > 4 ? 1 : 0), y, p[1], "jungle_log[axis=y]");
            int tx = p[0] + 1;
            b.set(tx, 7, p[1], "jungle_leaves[persistent=true]");
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {2, 0}, {-2, 0}, {0, 2}, {0, -2}}) b.set(tx + d[0], 7 - (Math.abs(d[0] + d[1]) == 2 ? 1 : 0), p[1] + d[1], "jungle_leaves[persistent=true]");
        }
        for (int z = -3; z <= 3; z += 2) {
            b.set(23 - 4, 1, z, "sugar_cane");
            b.set(23 - 4, 2, z, "sugar_cane");
        }
        b.set(21, 1, 6, "barrel[facing=up]");

        // Krüge und Knochen in den Dünen
        scatter(b, H, OUT - 3, 40, "dead_bush", "dead_bush", "decorated_pot");
        b.lightGrid(3, 4, 13, OUT - 1);
        return more(core, spawns(b, -23, -5, -23, 5, -20, 0, 20, 8, 26, -1, 18, -7, -4, -22, 4, -22, 0, -20, 0, 22));
    }

    /** Der ursprüngliche Kern (bis 1.5.x die ganze Struktur). */
    private Layout core(Build b) {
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
