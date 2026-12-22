package de.dungeoncrawler.structure.designs;

import de.dungeoncrawler.structure.Build;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

/**
 * Glutschlund: ein Vulkankessel aus Basalt und Schwarzstein. Ein Lavagraben (mit niedriger Brüstung)
 * umschließt die Schmiedeplattform in der Mitte, vier Brücken führen hinüber. Am Kraterrand stehen
 * Essen mit Ambossen, Ketten hängen an Galgen. Start auf der Südbrücke.
 */
public final class Aschekessel extends Base {
    private static final int H = 17;
    /** Halbe Kantenlänge mit den neuen Bereichen rund um den Kern. */
    private static final int OUT = 27;

    @Override public String id() { return "aschekessel"; }
    @Override public String name() { return "Aschekessel"; }
    @Override public int half() { return OUT; }
    @Override public int version() { return 2; }
    @Override public int height() { return 14; }
    @Override public BlockData foundation() { return Build.data(Material.BASALT); }
    @Override public BlockData skirt() { return Build.data(Material.BLACKSTONE); }

    @Override
    public Layout build(Build b) {
        Build.Pal floor = b.mix(6, Material.BLACKSTONE, 3, Material.BASALT, 2, Material.SMOOTH_BASALT, 1, Material.MAGMA_BLOCK);
        Build.Pal rim = b.mix(5, Material.BASALT, 3, Material.BLACKSTONE, 2, Material.SMOOTH_BASALT, 1, Material.GILDED_BLACKSTONE);
        b.fill(-OUT, 0, -OUT, OUT, 0, OUT, floor);
        // Außenhang des Vulkans: fällt vom Kraterrand nach außen ab
        for (int x = -OUT; x <= OUT; x++)
            for (int z = -OUT; z <= OUT; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d < H + 0.5 || (Math.abs(x) <= H && Math.abs(z) <= H && d < H + 1.5)) continue;
                int e = OUT - Math.max(Math.abs(x), Math.abs(z));
                int top = Math.min(10, 2 + e / 2 + b.rnd.nextInt(2));
                for (int y = 1; y <= top; y++) b.set(x, y, z, rim);
            }
        Layout core = core(b);

        // Pässe durch den Kraterrand: West, Ost, Nord
        carve(b, -OUT + 1, -2, -14, 2, 1, 7);
        carve(b, 14, -2, OUT - 1, 2, 1, 7);
        carve(b, -2, -OUT + 1, 2, -14, 1, 7);
        b.fill(-OUT + 1, 0, -2, -14, 0, 2, "polished_blackstone_bricks");
        b.fill(14, 0, -2, OUT - 1, 0, 2, "polished_blackstone_bricks");
        b.fill(-2, 0, -OUT + 1, 2, 0, -14, "polished_blackstone_bricks");

        // ---- West: Obsidianbruch mit Terrassen
        carve(b, -OUT + 1, -12, -18, 12, 1, 9);
        b.fill(-OUT + 1, 0, -12, -18, 0, 12, b.mix(4, Material.OBSIDIAN, 2, Material.BLACKSTONE, 1, Material.CRYING_OBSIDIAN));
        b.fill(-OUT + 1, 1, -12, -24, 1, 12, "obsidian");
        b.fill(-OUT + 1, 2, -12, -26, 2, 12, "obsidian");
        b.fill(-23, 1, -12, -23, 1, 12, "blackstone_stairs[facing=east]");
        b.fill(-25, 2, -12, -25, 2, 12, "blackstone_stairs[facing=east]");
        carve(b, -23, -2, -23, 2, 1, 1);
        b.fill(-23, 0, -2, -23, 0, 2, "polished_blackstone_bricks");
        for (int z = -10; z <= 10; z += 5) {
            b.set(-21, 1, z, "crying_obsidian");
            b.set(-21, 2, z, "obsidian");
        }
        b.set(-20, 1, -8, "stonecutter[facing=east]");
        b.set(-20, 1, -7, "barrel[facing=up]");
        b.set(-20, 1, 9, "barrel[facing=up]");
        for (int z : new int[]{-8, 8}) lanternPost(b, -19, z, 2, "polished_blackstone_brick_wall", "soul_lantern");

        // ---- Ost: Lavafall mit gemauertem Becken und Steg
        carve(b, 18, -12, OUT - 1, 12, 1, 9);
        b.fill(18, 0, -12, OUT - 1, 0, 12, floor);
        b.fill(OUT - 3, -1, -9, OUT - 1, -1, -4, "blackstone");
        b.fill(OUT - 3, 0, -9, OUT - 1, 0, -4, "lava");
        b.fill(OUT - 1, 1, -8, OUT - 1, 9, -6, "lava");
        b.walls(OUT - 4, -10, OUT, -3, 1, 1, Build.of("polished_blackstone_brick_wall"));
        b.fill(OUT - 3, -1, 4, OUT - 1, -1, 9, "blackstone");
        b.fill(OUT - 3, 0, 4, OUT - 1, 0, 9, "lava");
        b.walls(OUT - 4, 3, OUT, 10, 1, 1, Build.of("polished_blackstone_brick_wall"));
        for (int[] c : new int[][]{{20, -9}, {20, 9}, {23, 0}}) {
            for (int y = 1; y <= 5; y++) b.set(c[0], y, c[1], "basalt[axis=y]");
            b.set(c[0], 6, c[1], "magma_block");
        }

        // ---- Nord: verfallene Schmiedehalle auf der Schlackenhalde
        int nz1 = -OUT + 1, nz2 = -H - 3;
        carve(b, -11, nz1, 11, nz2 + 2, 1, 9);
        b.fill(-11, 0, nz1, 11, 0, nz2 + 2, b.mix(3, Material.POLISHED_BLACKSTONE_BRICKS, 1, Material.CRACKED_POLISHED_BLACKSTONE_BRICKS));
        for (int x = -10; x <= 10; x++)
            for (int z = nz1; z <= nz2; z++) {
                if (x != -10 && x != 10 && z != nz1) continue;
                int h = 2 + Math.floorMod(x * 7 + z * 5, 4);
                for (int y = 1; y <= h; y++) b.set(x, y, z, b.rnd.nextInt(4) == 0 ? "cracked_polished_blackstone_bricks" : "polished_blackstone_bricks");
            }
        // umgestürzter Riesenhammer
        b.fill(-6, 1, -24, -2, 2, -23, "iron_block");
        b.fill(-1, 1, -24, 6, 1, -24, "stripped_dark_oak_log[axis=x]");
        b.set(5, 1, -22, "anvil[facing=east]");
        b.set(-7, 1, -21, "damaged_anvil[facing=north]");
        for (int x : new int[]{-8, 8}) {
            for (int y = 1; y <= 7; y++) b.set(x, y, nz1 + 1, "polished_blackstone_brick_wall");
            b.set(x, 8, nz1 + 1, "magma_block");
            b.set(x, 9, nz1 + 1, "campfire[lit=true]");
        }
        b.set(0, 1, nz1 + 1, "blast_furnace[facing=south,lit=true]");
        b.set(1, 1, nz1 + 1, "blast_furnace[facing=south,lit=true]");

        b.lightGrid(3, 4, 13, OUT - 1);
        return more(core, spawns(b, -21, -4, -21, 5, -26, 10, 21, -5, 21, 5, 25, 0, -6, -21, 6, -22, 0, -25));
    }

    /** Der ursprüngliche Kern (bis 1.5.x die ganze Struktur). */
    private Layout core(Build b) {
        Build.Pal floor = b.mix(6, Material.BLACKSTONE, 3, Material.BASALT, 2, Material.SMOOTH_BASALT, 1, Material.MAGMA_BLOCK);
        Build.Pal rim = b.mix(5, Material.BASALT, 3, Material.BLACKSTONE, 2, Material.SMOOTH_BASALT, 1, Material.GILDED_BLACKSTONE);
        b.fill(-H, 0, -H, H, 0, H, floor);

        // Kraterrand: unregelmäßig hoher Ring aus Basalt
        for (int x = -H; x <= H; x++) {
            for (int z = -H; z <= H; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d < H - 2.5) continue;
                int top = 3 + (int) Math.round((d - (H - 2.5)) * 1.6) + b.rnd.nextInt(3);
                for (int y = 1; y <= Math.min(12, top); y++) b.set(x, y, z, rim);
            }
        }

        // Lavagraben mit Brüstung (Ring r 9.5 .. 11.5), vier Brücken
        b.ring(0, 0, 0, 9.6, 11.4, Build.of("lava"));
        b.ring(0, 0, -1, 9.6, 11.4, Build.of("blackstone"));
        b.ring(0, 0, 1, 8.6, 9.5, Build.of("polished_blackstone_brick_wall"));
        b.ring(0, 0, 1, 11.5, 12.4, Build.of("polished_blackstone_brick_wall"));
        for (int[] dir : new int[][]{{0, 1}, {0, -1}, {1, 0}, {-1, 0}}) {
            for (int k = 8; k <= 13; k++) {
                for (int s = -1; s <= 1; s++) {
                    int x = dir[0] * k + (dir[0] == 0 ? s : 0), z = dir[1] * k + (dir[1] == 0 ? s : 0);
                    b.set(x, 0, z, "polished_blackstone_bricks");
                    b.set(x, 1, z, "air");
                }
                int sx = dir[0] == 0 ? 2 : 0, sz = dir[1] == 0 ? 2 : 0;
                b.set(dir[0] * k + sx, 1, dir[1] * k + sz, "polished_blackstone_brick_wall");
                b.set(dir[0] * k - sx, 1, dir[1] * k - sz, "polished_blackstone_brick_wall");
            }
        }

        // Schmiedeplattform: Ring aus Ziegeln, Riesenamboss in der Mitte als Deckung
        b.disc(0, 0, 0, 8.5, Build.of("polished_blackstone_bricks"));
        b.ring(0, 0, 0, 3.5, 4.5, Build.of("gilded_blackstone"));
        b.disc(0, 0, 0, 1.5, Build.of("magma_block"));
        b.fill(-1, 1, -1, 1, 1, 1, "polished_blackstone");
        b.set(0, 2, 0, "anvil[facing=north]");
        b.set(-1, 2, 0, "chipped_anvil[facing=east]");
        b.set(1, 2, 0, "damaged_anvil[facing=west]");
        // Vier glühende Säulen mit Feuerschalen
        for (int[] p : new int[][]{{6, 6}, {-6, 6}, {6, -6}, {-6, -6}}) {
            for (int y = 1; y <= 4; y++) b.set(p[0], y, p[1], y == 4 ? "chiseled_polished_blackstone" : "polished_blackstone_bricks");
            b.set(p[0], 5, p[1], "magma_block");
            b.set(p[0], 6, p[1], "campfire[lit=true]");
        }

        // Essen am Kraterrand (Nordost, Nordwest) mit Ambossen und Lavabecken
        for (int sx : new int[]{-1, 1}) {
            int x = sx * 12, z = -12;
            b.fill(x - 1, 1, z - 1, x + 1, 1, z + 1, "polished_blackstone_bricks");
            b.fill(x - 1, 2, z - 1, x + 1, 4, z + 1, "blackstone");
            b.set(x, 2, z, "lava");
            b.set(x, 3, z + 1, "iron_bars");
            b.set(x, 2, z + 1, "iron_bars");
            b.set(x, 5, z, "blast_furnace[facing=south,lit=true]");
            b.set(x - sx * 2, 1, z + 2, "anvil[facing=east]");
            b.set(x + sx * 2, 1, z + 2, "smithing_table");
            b.set(x, 1, z + 3, "cauldron");
        }
        // Galgen mit hängenden Ketten (Ost, West)
        for (int sx : new int[]{-1, 1}) {
            int x = sx * 14;
            for (int y = 1; y <= 6; y++) b.set(x, y, 0, "polished_blackstone_brick_wall");
            for (int k = 0; k <= 2; k++) b.set(x - sx * k, 7, 0, "polished_blackstone_bricks");
            hangLantern(b, x - sx * 2, 6, 0, 2, "lantern");
        }

        b.lightGrid(3, 4, 13, H - 3);
        return new Layout(b.loc(0, 1, 13, 180f),
                spawns(b, 0, -6, -5, -3, 5, -3, -7, 2, 7, 2, -3, 6, 3, 6, 0, -14, -13, -6, 13, -6));
    }
}
