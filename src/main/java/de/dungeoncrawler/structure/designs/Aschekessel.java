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

    @Override public String id() { return "aschekessel"; }
    @Override public String name() { return "Aschekessel"; }
    @Override public int half() { return H; }
    @Override public int height() { return 14; }
    @Override public BlockData foundation() { return Build.data(Material.BASALT); }
    @Override public BlockData skirt() { return Build.data(Material.BLACKSTONE); }

    @Override
    public Layout build(Build b) {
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
