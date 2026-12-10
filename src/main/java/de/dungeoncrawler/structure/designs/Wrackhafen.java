package de.dungeoncrawler.structure.designs;

import de.dungeoncrawler.structure.Build;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

/**
 * Nebelhafen: ein verlassener Hafen im Nebel. Ein großer Holzsteg über dunklem Wasser, Kisten und
 * Fässer, Laternenpfähle mit Seelenlicht, im Norden das gestrandete Wrack eines Geisterschiffs mit
 * gebrochenem Mast und zerrissenem Segel. Start am Ende des Südstegs.
 */
public final class Wrackhafen extends Base {
    private static final int H = 18;

    @Override public String id() { return "wrackhafen"; }
    @Override public String name() { return "Wrackhafen"; }
    @Override public int half() { return H; }
    @Override public int height() { return 18; }
    @Override public BlockData foundation() { return Build.data(Material.MUD); }
    @Override public BlockData skirt() { return Build.data(Material.GRAVEL); }

    @Override
    public Layout build(Build b) {
        // Wasser rundherum (1 tief), darunter Schlamm
        b.fill(-H, -1, -H, H, -1, H, "mud");
        b.fill(-H, 0, -H, H, 0, H, "water");
        // Ufermauer aus Steinziegeln außen
        b.walls(-H, -H, H, H, 0, 2, Build.of("mossy_stone_bricks"));

        // Hauptsteg (Planken) mit Pfählen
        Build.Pal deck = b.mix(6, Material.SPRUCE_PLANKS, 2, Material.DARK_OAK_PLANKS, 1, Material.STRIPPED_SPRUCE_WOOD);
        b.fill(-13, 0, -5, 13, 0, 11, deck);
        b.fill(-3, 0, 11, 3, 0, H - 1, deck);
        for (int x = -13; x <= 13; x += 4) {
            for (int z : new int[]{-5, 11}) {
                b.set(x, 1, z, "spruce_fence");
                b.set(x, -1, z, "stripped_spruce_log");
            }
        }
        // Seitenstege nach Osten und Westen
        b.fill(-H + 1, 0, 2, -14, 0, 4, deck);
        b.fill(14, 0, 2, H - 1, 0, 4, deck);

        // Laternenpfähle mit Seelenlicht
        for (int[] p : new int[][]{{-12, -4}, {12, -4}, {-12, 10}, {12, 10}, {-3, 16}, {3, 16}}) {
            lanternPost(b, p[0], p[1], 3, "spruce_fence", "soul_lantern");
        }
        // Kisten und Fässer als Deckung
        for (int[] c : new int[][]{{-8, 6}, {-7, 6}, {-8, 7}, {7, -1}, {8, -1}, {8, 0}, {-2, 2}, {9, 8}}) {
            b.set(c[0], 1, c[1], b.rnd.nextBoolean() ? "barrel[facing=up]" : "spruce_planks");
        }
        b.set(-8, 2, 6, "barrel[facing=up]");
        b.set(8, 2, -1, "chest[facing=south]");
        // Taurollen
        b.set(4, 1, 8, "brown_wool");
        b.set(-5, 1, -2, "brown_wool");

        // Wrack im Norden: schräger Rumpf aus dunkler Eiche
        int z0 = -15;
        for (int x = -10; x <= 10; x++) {
            int w = (int) Math.round(3 - Math.abs(x) / 4.0);
            for (int dz = -w; dz <= w; dz++) {
                int z = z0 + dz;
                b.set(x, 0, z, "dark_oak_planks");
                int side = Math.abs(dz) == w ? 4 : 0;
                for (int y = 1; y <= side; y++) {
                    if (x > 4 && y > 2) continue; // gebrochenes Heck
                    b.set(x, y, z, (x + y) % 3 == 0 ? "stripped_dark_oak_wood" : "dark_oak_planks");
                }
            }
        }
        b.fill(-9, 1, z0 - 1, 3, 1, z0 + 1, "dark_oak_slab[type=bottom]");
        // Mast mit Segel und gebrochener Rah
        for (int y = 1; y <= 13; y++) b.set(-3, y, z0, "stripped_dark_oak_log");
        b.fill(-7, 11, z0, 1, 11, z0, "dark_oak_fence");
        for (int x = -6; x <= 0; x++) {
            for (int y = 6; y <= 10; y++) {
                if ((x * 7 + y * 3) % 5 == 0) continue; // Risse im Segel
                b.set(x, y, z0 + 1, "white_wool");
            }
        }
        b.set(-3, 14, z0, "soul_lantern[hanging=false]");
        // zweiter, umgeknickter Mast quer über dem Steg
        for (int x = 2; x <= 9; x++) b.set(x, 1 + (9 - x) / 3, -8, "stripped_dark_oak_log[axis=x]");
        // Schiffsglocke
        b.set(6, 3, z0, "dark_oak_fence");
        b.set(6, 2, z0, "bell[attachment=ceiling,facing=north]");

        // Startsteg im Süden
        b.set(-3, 1, H - 2, "spruce_fence");
        b.set(3, 1, H - 2, "spruce_fence");

        b.lightGrid(3, 4, 13, H - 2);
        return new Layout(b.loc(0, 1, H - 3, 180f),
                spawns(b, 0, -2, -6, -3, 6, -3, -11, 3, 11, 3, -5, 8, 5, 8, -10, -1, 10, 5, 0, 5));
    }
}
