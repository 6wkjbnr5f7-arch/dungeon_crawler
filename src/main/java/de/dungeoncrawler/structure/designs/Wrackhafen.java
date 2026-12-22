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
    /** Halbe Kantenlänge mit den neuen Bereichen rund um den Kern. */
    private static final int OUT = 28;

    @Override public String id() { return "wrackhafen"; }
    @Override public String name() { return "Wrackhafen"; }
    @Override public int half() { return OUT; }
    @Override public int version() { return 2; }
    @Override public int height() { return 18; }
    @Override public BlockData foundation() { return Build.data(Material.MUD); }
    @Override public BlockData skirt() { return Build.data(Material.GRAVEL); }

    @Override
    public Layout build(Build b) {
        b.fill(-OUT, -1, -OUT, OUT, -1, OUT, "mud");
        b.fill(-OUT, 0, -OUT, OUT, 0, OUT, "water");
        Build.Pal beach = b.mix(5, Material.GRAVEL, 3, Material.SAND, 2, Material.STONE, 1, Material.MOSSY_COBBLESTONE);
        Build.Pal cliff = b.mix(5, Material.STONE, 3, Material.ANDESITE, 2, Material.MOSSY_COBBLESTONE, 1, Material.GRAVEL);
        Build.Pal deck = b.mix(6, Material.SPRUCE_PLANKS, 2, Material.DARK_OAK_PLANKS, 1, Material.STRIPPED_SPRUCE_WOOD);
        // Land im Westen und Norden (L-förmig), Steilküste ganz im Norden
        b.fill(-OUT, 0, -OUT, -H - 2, 0, OUT - 4, beach);
        b.fill(-OUT, 0, -OUT, OUT - 6, 0, -H - 2, beach);
        b.fill(-OUT, 1, -OUT, OUT - 6, 6, -OUT + 3, cliff);
        Layout core = core(b);

        // Weststeg durch die Ufermauer ins Fischerdorf
        b.fill(-H, 0, 2, -H - 1, 0, 4, deck);
        carve(b, -H, 2, -H, 4, 1, 2);

        // ---- West: Fischerdorf mit zwei Hütten, Trockengestellen und Booten
        for (int[] h : new int[][]{{-27, -12}, {-27, 8}}) {
            int x1 = h[0], z1 = h[1];
            b.walls(x1, z1, x1 + 5, z1 + 6, 1, 3, b.mix(3, Material.SPRUCE_PLANKS, 1, Material.STRIPPED_SPRUCE_LOG));
            carve(b, x1 + 5, z1 + 2, x1 + 5, z1 + 3, 1, 2);
            b.fill(x1 - 1, 4, z1 - 1, x1 + 6, 4, z1 + 7, "dark_oak_slab[type=bottom]");
            b.fill(x1 + 1, 4, z1 + 1, x1 + 4, 4, z1 + 5, "dark_oak_planks");
            b.set(x1 + 1, 1, z1 + 1, "barrel[facing=up]");
            b.set(x1 + 1, 1, z1 + 5, "barrel[facing=up]");
            b.set(x1 + 3, 3, z1 + 3, "lantern[hanging=true]");
        }
        for (int z = -3; z <= 5; z += 4) {
            b.set(-24, 1, z, "spruce_fence");
            b.set(-24, 2, z, "spruce_fence");
            b.set(-22, 1, z, "spruce_fence");
            b.set(-22, 2, z, "spruce_fence");
            b.set(-23, 2, z, "cobweb");
        }
        b.fill(-26, 1, -1, -26, 1, 1, "barrel[facing=up]");
        b.set(-20, 1, -8, "composter");
        // umgedrehtes Boot am Strand
        b.fill(-25, 1, 21, -21, 1, 22, "dark_oak_slab[type=top]");
        b.fill(-25, 0, 21, -21, 0, 22, "dark_oak_planks");
        lanternPost(b, -20, -1, 2, "spruce_fence", "soul_lantern");
        lanternPost(b, -20, 6, 2, "spruce_fence", "soul_lantern");

        // ---- Nord: Schmugglerhöhle in der Steilküste
        carve(b, -10, -OUT + 1, 4, -OUT + 3, 1, 4);
        b.fill(-10, 0, -OUT + 1, 4, 0, -OUT + 3, "gravel");
        for (int[] c : new int[][]{{-9, -26}, {-8, -26}, {-9, -25}, {3, -26}, {2, -26}}) b.set(c[0], 1, c[1], "barrel[facing=up]");
        b.set(-8, 2, -26, "barrel[facing=up]");
        b.set(-3, 1, -26, "chest[facing=south]");
        b.set(0, 4, -26, "soul_lantern[hanging=true]");
        b.set(-6, 4, -26, "soul_lantern[hanging=true]");
        // Wrackteil am Fuß der Klippe
        for (int x = 8; x <= 15; x++) {
            b.set(x, 1, -22, "dark_oak_planks");
            if (x % 2 == 0) b.set(x, 2, -22, "stripped_dark_oak_wood");
        }
        b.fill(9, 0, -23, 14, 0, -21, "dark_oak_planks");

        // ---- Ost: Leuchtturm auf einer Felsinsel, Steg vom Hafen
        b.fill(H + 1, 0, 2, 20, 0, 4, deck);
        carve(b, H, 2, H, 4, 1, 2);
        b.fill(H, 0, 2, H, 0, 4, deck);
        for (int x = H + 2; x <= 20; x += 2) b.set(x, -1, 2, "stripped_spruce_log");
        b.disc(24, 3, 0, 4.6, cliff);
        b.disc(24, 3, -1, 4.6, Build.of("stone"));
        for (int y = 1; y <= 12; y++) b.ring(24, 3, y, 1.6, 2.6, Build.of(y % 4 == 0 ? "red_terracotta" : "white_terracotta"));
        carve(b, 21, 2, 22, 4, 1, 2);
        b.disc(24, 3, 13, 3.2, Build.of("stone_brick_slab[type=bottom]"));
        b.set(24, 13, 3, "glowstone");
        b.set(24, 14, 3, "glowstone");
        b.set(24, 15, 3, "lightning_rod[facing=up]");
        b.set(24, 1, 3, "lantern[hanging=false]");
        b.set(25, 1, 4, "barrel[facing=up]");
        b.set(26, 1, -1, "iron_block");
        for (int z = -6; z <= 12; z += 6) b.set(OUT - 2, 1, z, "spruce_fence");

        // Bojen im Süden
        for (int[] p : new int[][]{{-10, 23}, {10, 23}, {20, 20}}) {
            b.set(p[0], 0, p[1], "red_wool");
            b.set(p[0], 1, p[1], "lantern[hanging=false]");
        }
        scatter(b, H, OUT - 1, 40, "dead_bush", "short_grass");

        b.lightGrid(3, 4, 13, OUT - 1);
        return more(core, spawns(b, -23, -3, -21, 3, -24, 16, -2, -25, -7, -24, 2, -24, 25, 1, 23, 6, -14, -22, 18, -22));
    }

    /** Der ursprüngliche Kern (bis 1.5.x die ganze Struktur). */
    private Layout core(Build b) {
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
