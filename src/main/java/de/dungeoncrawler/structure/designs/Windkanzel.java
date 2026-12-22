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
    /** Halbe Kantenlänge mit den neuen Bereichen rund um den Kern. */
    private static final int OUT = 27;

    @Override public String id() { return "windkanzel"; }
    @Override public String name() { return "Windkanzel"; }
    @Override public int half() { return OUT; }
    @Override public int version() { return 2; }
    @Override public int height() { return 16; }
    @Override public BlockData foundation() { return Build.data(Material.STONE); }
    @Override public BlockData skirt() { return Build.data(Material.ANDESITE); }

    @Override
    public Layout build(Build b) {
        Build.Pal rock = b.mix(5, Material.STONE, 3, Material.ANDESITE, 2, Material.COBBLESTONE, 1, Material.TUFF);
        Build.Pal floor = b.mix(6, Material.POLISHED_ANDESITE, 3, Material.STONE_BRICKS, 2, Material.CRACKED_STONE_BRICKS, 1, Material.MOSSY_STONE_BRICKS);
        b.fill(-OUT, 0, -OUT, OUT, 0, OUT, rock);
        // Bergflanken außerhalb der Kanzel
        for (int x = -OUT; x <= OUT; x++)
            for (int z = -OUT; z <= OUT; z++) {
                if (Math.abs(x) <= H && Math.abs(z) <= H) continue;
                double d = Math.sqrt(x * x + z * z);
                int top = 2 + b.rnd.nextInt(3) + Math.min(6, (int) ((d - 16) * 0.6));
                for (int y = 1; y <= top; y++) b.set(x, y, z, rock);
                if (b.rnd.nextInt(3) == 0) b.setIfAir(x, top + 1, z, "snow[layers=2]");
            }
        Layout core = core(b);

        // Bergpfade von den Lücken der Brüstung (West, Ost) und eine neue Lücke im Norden
        for (int s = -1; s <= 1; s++) b.set(s, 1, -15, "air");
        carve(b, -OUT + 1, -1, -16, 1, 1, 12);
        carve(b, 16, -1, OUT - 1, 1, 1, 12);
        carve(b, -1, -OUT + 1, 1, -16, 1, 12);
        b.fill(-OUT + 1, 0, -1, -16, 0, 1, floor);
        b.fill(16, 0, -1, OUT - 1, 0, 1, floor);
        b.fill(-1, 0, -OUT + 1, 1, 0, -16, floor);

        // ---- West: Wetterwarte (runder Turm mit Windfahne) auf einer Felsterrasse
        int wx = -22;
        carve(b, -OUT + 1, -8, -17, 8, 1, 12);
        b.fill(-OUT + 1, 0, -8, -17, 0, 8, floor);
        for (int y = 1; y <= 8; y++) b.ring(wx, -4, y, 1.6, 2.7, Build.of(y == 4 || y == 8 ? "chiseled_stone_bricks" : "stone_bricks"));
        carve(b, wx + 2, -5, wx + 2, -3, 1, 2);
        b.disc(wx, -4, 9, 2.7, Build.of("stone_brick_slab[type=bottom]"));
        for (int y = 10; y <= 12; y++) b.set(wx, y, -4, "spruce_fence");
        b.set(wx + 1, 12, -4, "white_wool");
        b.set(wx + 2, 12, -4, "light_blue_wool");
        b.set(wx, 1, -4, "lantern[hanging=false]");
        b.set(wx - 1, 1, -4, "barrel[facing=up]");
        b.set(wx, 6, -4, "lantern[hanging=false]");
        // Messgeräte: Windräder aus Zäunen und Wolle
        for (int[] m : new int[][]{{-20, 4}, {-25, 5}}) {
            for (int y = 1; y <= 4; y++) b.set(m[0], y, m[1], "spruce_fence");
            b.set(m[0] - 1, 5, m[1], "white_wool");
            b.set(m[0] + 1, 5, m[1], "white_wool");
            b.set(m[0], 5, m[1], "lightning_rod[facing=up]");
        }

        // ---- Ost: Adlerhorst auf einem Felsvorsprung mit Rampe
        carve(b, 17, -10, OUT - 1, 10, 1, 12);
        b.fill(17, 0, -10, OUT - 1, 0, 10, rock);
        b.fill(21, 1, -8, OUT - 1, 2, 2, rock);
        for (int i = 0; i < 3; i++) b.fill(18 + i, 1, -2, 18 + i, i == 2 ? 2 : 1, 0, i == 2 ? "andesite" : "andesite_slab[type=bottom]");
        b.set(19, 1, -2, "andesite");
        b.set(19, 1, -1, "andesite");
        b.set(19, 1, 0, "andesite");
        b.set(20, 2, -2, "andesite_slab[type=bottom]");
        b.set(20, 2, -1, "andesite_slab[type=bottom]");
        b.set(20, 2, 0, "andesite_slab[type=bottom]");
        b.ring(24, -4, 3, 1.8, 3.1, Build.of("hay_block[axis=y]"));
        b.ring(24, -4, 4, 2.3, 3.4, b.mix(2, "stripped_dark_oak_log[axis=x]", 1, "dark_oak_fence"));
        b.disc(24, -4, 3, 1.8, Build.of("brown_wool"));
        b.set(24, 4, -4, "sniffer_egg");
        b.set(23, 4, -3, "sniffer_egg");
        for (int i = 0; i < 6; i++) b.setIfAir(b.rnd.nextInt(19, 27), 1, b.rnd.nextInt(3, 10), b.rnd.nextBoolean() ? "bone_block[axis=x]" : "dead_bush");

        // ---- Nord: Signalfeuer unter einem Felsbogen
        carve(b, -8, -OUT + 1, 8, -17, 1, 12);
        b.fill(-8, 0, -OUT + 1, 8, 0, -17, floor);
        b.fill(-2, 1, -25, 2, 1, -21, "stone_bricks");
        b.fill(-1, 2, -24, 1, 2, -22, "chiseled_stone_bricks");
        b.set(0, 3, -23, "campfire[lit=true]");
        for (int x : new int[]{-6, 6}) b.fill(x, 1, -23, x, 8, -23, rock);
        b.fill(-6, 9, -23, 6, 9, -23, rock);
        b.fill(-5, 8, -23, 5, 8, -23, "stone_brick_stairs[facing=south,half=top]");
        b.set(-7, 1, -19, "barrel[facing=up]");
        b.set(7, 1, -19, "barrel[facing=up]");

        b.lightGrid(3, 4, 13, OUT - 1);
        return more(core, spawns(b, -19, -6, -24, 2, -19, 7, 19, 6, 23, 8, 26, -9, -4, -20, 4, -20, 0, -26));
    }

    /** Der ursprüngliche Kern (bis 1.5.x die ganze Struktur). */
    private Layout core(Build b) {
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
