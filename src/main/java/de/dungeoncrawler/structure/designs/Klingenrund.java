package de.dungeoncrawler.structure.designs;

import de.dungeoncrawler.structure.Build;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

import java.util.List;

/**
 * Die PvP-Arena: runder Kampfplatz aus Tuff und Kupfer mit Zuschauerrängen. Der Kampfplatz ist punktsymmetrisch,
 * damit beide Seiten gleiche Bedingungen haben, und durch eine unsichtbare Barriere von den Rängen getrennt.
 */
public final class Klingenrund extends Base {
    private static final int OUT = 26;
    /** Radius des Kampfplatzes, dahinter beginnt die Mauer. */
    private static final double FLOOR = 16.5;
    /** Höhe der Mauer um den Kampfplatz. */
    private static final int WALL = 4;
    /** Unsichtbare Decke über dem Kampfplatz. */
    private static final int LID = 15;

    @Override public String id() { return "klingenrund"; }
    @Override public String name() { return "Arena Klingenrund"; }
    @Override public int half() { return OUT; }
    @Override public int height() { return 16; }
    @Override public BlockData foundation() { return Build.data(Material.TUFF); }
    @Override public BlockData skirt() { return Build.data(Material.GRAVEL); }

    @Override
    public Layout build(Build b) {
        b.fill(-OUT, 0, -OUT, OUT, 0, OUT, b.mix(4, Material.GRAVEL, 3, Material.TUFF, 2, Material.COBBLESTONE));
        floor(b);
        stands(b);
        cover(b);
        for (int side : new int[]{-1, 1}) gate(b, side);
        towers(b);

        // Kampfplatz unsichtbar abschließen, damit niemand auf die Ränge springt
        for (int y = WALL + 1; y < LID; y++) b.ring(0, 0, y, FLOOR + 0.6, FLOOR + 1.9, Build.of(Material.BARRIER));
        b.disc(0, 0, LID, FLOOR + 1.9, Build.of(Material.BARRIER));
        b.lightGrid(3, 4, 14, 16);
        b.lightGrid(9, 4, 14, OUT);
        return new Layout(b.loc(0, 1, 13, 180f), List.of(b.loc(0, 1, -13, 0f)));
    }

    /** Boden: helle Platte mit Kupferringen und gekreuzten Klingen in der Mitte. */
    private static void floor(Build b) {
        b.disc(0, 0, 0, FLOOR + 0.9, b.mix(6, Material.POLISHED_TUFF, 3, Material.TUFF_BRICKS, 1, Material.CHISELED_TUFF_BRICKS));
        b.ring(0, 0, 0, 14.6, 15.4, Build.of(Material.WAXED_OXIDIZED_CUT_COPPER));
        b.ring(0, 0, 0, 7.6, 8.4, Build.of(Material.WAXED_CUT_COPPER));
        b.disc(0, 0, 0, 5, Build.of(Material.SMOOTH_STONE));
        for (int i = -3; i <= 3; i++) {
            Material m = Math.abs(i) == 3 ? Material.GOLD_BLOCK : Material.IRON_BLOCK;
            b.set(i, 0, i, m);
            b.set(i, 0, -i, m);
        }
        // Seitenfarben an den Startplätzen
        for (int x = -1; x <= 1; x++) {
            for (int z = 12; z <= 14; z++) {
                b.set(x, 0, z, Material.ORANGE_TERRACOTTA);
                b.set(x, 0, -z, Material.CYAN_TERRACOTTA);
            }
        }
    }

    /** Mauer um den Kampfplatz, dahinter drei ansteigende Ränge und eine Außenbrüstung. */
    private static void stands(Build b) {
        for (int y = 1; y <= WALL; y++) {
            b.ring(0, 0, y, FLOOR + 0.6, FLOOR + 1.9, y == WALL ? Build.of(Material.WAXED_CUT_COPPER)
                    : b.mix(6, Material.TUFF_BRICKS, 2, Material.POLISHED_TUFF, 1, Material.CHISELED_TUFF));
        }
        double[] rows = {18.5, 20.5, 22.5, 24.5};
        for (int row = 0; row < 3; row++) {
            int top = WALL + row;
            for (int y = 1; y <= top; y++) {
                b.ring(0, 0, y, rows[row], rows[row + 1], Build.of(y == top ? Material.DARK_OAK_PLANKS : Material.TUFF_BRICKS));
            }
        }
        for (int y = 1; y <= 8; y++) b.ring(0, 0, y, 24.2, 25.4, Build.of(y == 8 ? Material.POLISHED_TUFF : Material.TUFF_BRICKS));
        // Laternen auf der Brüstung und Wimpel an der Mauer
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * 2 * i / 16 + Math.PI / 16;
            int x = (int) Math.round(Math.cos(a) * 25), z = (int) Math.round(Math.sin(a) * 25);
            if (b.solid(x, 8, z)) b.set(x, 9, z, "lantern[hanging=false]");
            Material cloth = Math.sin(a) > 0 ? Material.ORANGE_WOOL : Material.CYAN_WOOL;
            int wx = (int) Math.round(Math.cos(a) * 17.6), wz = (int) Math.round(Math.sin(a) * 17.6);
            for (int y = 2; y <= 3; y++) if (b.solid(wx, y, wz)) b.set(wx, y, wz, cloth);
        }
    }

    /** Deckung: vier Pfeiler und zwei halbhohe Mauern, zu jedem Block gibt es den gespiegelten gegenüber. */
    private static void cover(Build b) {
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                int x = 7 * sx, z = 6 * sz;
                for (int dx = 0; dx <= 1; dx++) {
                    for (int dz = 0; dz <= 1; dz++) {
                        for (int y = 1; y <= 4; y++) {
                            b.set(x + dx * sx, y, z + dz * sz, y == 4 ? Material.WAXED_CUT_COPPER : Material.CHISELED_TUFF_BRICKS);
                        }
                    }
                }
                b.set(x, 5, z, "lantern[hanging=false]");
            }
            for (int z = -2; z <= 2; z++) {
                b.set(12 * sx, 1, z, Material.TUFF_BRICKS);
                b.set(12 * sx, 2, z, Material.POLISHED_TUFF);
            }
        }
    }

    /** Tor hinter einem Startplatz, mit Gitter verschlossen. */
    private static void gate(Build b, int side) {
        Material cloth = side > 0 ? Material.ORANGE_WOOL : Material.CYAN_WOOL;
        for (int x = -3; x <= 3; x++) {
            for (int y = 1; y <= 7; y++) {
                boolean opening = Math.abs(x) <= 1 && y <= 3;
                b.set(x, y, 18 * side, opening ? Material.WAXED_COPPER_GRATE : y == 5 && Math.abs(x) <= 2 ? cloth : Material.TUFF_BRICKS);
            }
        }
        for (int x : new int[]{-3, 3}) b.set(x, 8, 18 * side, "lantern[hanging=false]");
    }

    /** Vier Ecktürme mit Feuerschale. */
    private static void towers(Build b) {
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                int x = 23 * sx, z = 23 * sz;
                b.fill(x - 2, 1, z - 2, x + 2, 9, z + 2, b.mix(6, Material.TUFF_BRICKS, 2, Material.POLISHED_TUFF));
                b.fill(x - 2, 10, z - 2, x + 2, 10, z + 2, Material.WAXED_CUT_COPPER);
                b.set(x, 11, z, "campfire[lit=true]");
            }
        }
    }
}
