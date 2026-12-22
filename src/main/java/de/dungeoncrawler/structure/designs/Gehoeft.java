package de.dungeoncrawler.structure.designs;

import de.dungeoncrawler.structure.Build;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

/**
 * Verlassener Hof: umzäunter Bauernhof mit Scheune, Feldern, Brunnen, Heuhaufen und Vogelscheuche.
 * Die Gruppe startet am Hoftor im Süden.
 */
public final class Gehoeft extends Base {
    private static final int H = 17;
    /** Halbe Kantenlänge mit den neuen Bereichen rund um den Kern. */
    private static final int OUT = 27;

    @Override public String id() { return "gehoeft"; }
    @Override public String name() { return "Gehöft"; }
    @Override public int half() { return OUT; }
    @Override public int version() { return 2; }
    @Override public int height() { return 12; }
    @Override public BlockData foundation() { return Build.data(Material.DIRT); }
    @Override public BlockData skirt() { return Build.data(Material.GRASS_BLOCK); }

    @Override
    public Layout build(Build b) {
        Build.Pal ground = b.mix(10, Material.GRASS_BLOCK, 3, Material.COARSE_DIRT, 2, Material.DIRT, 1, Material.ROOTED_DIRT);
        b.fill(-OUT, 0, -OUT, OUT, 0, OUT, ground);
        Layout core = core(b);
        b.fill(11, 1, -H + 1, 12, 1, -H + 1, "air"); // Lücke im Nordzaun

        // Hecke als äußere Grenze
        b.walls(-OUT, -OUT, OUT, OUT, 1, 2, Build.of("oak_leaves[persistent=true]"));

        // ---- West: Obstgarten mit Bienenstöcken
        for (int x = -25; x <= -20; x += 5)
            for (int z = -14; z <= 14; z += 7) {
                if (z == 0 && x == -20) continue;
                tree(b, x, z, 4, "oak_log[axis=y]", "flowering_azalea_leaves[persistent=true]");
            }
        for (int z : new int[]{-10, 4, 10}) {
            b.set(-22, 1, z, "oak_fence");
            b.set(-22, 2, z, "beehive[facing=east,honey_level=3]");
        }
        b.fill(-OUT + 1, 1, 20, -20, 1, 20, "oak_fence");
        b.fill(-26, 1, 23, -24, 1, 24, "spruce_planks");
        b.set(-23, 1, 23, "spruce_trapdoor[facing=east,half=bottom,open=true]");
        b.set(-26, 2, 23, "barrel[facing=up]");
        b.set(-25, 2, 24, "hay_block[axis=x]");

        // ---- Ost: Weide mit Stall und Tränke
        b.walls(H + 2, -14, OUT - 1, 4, 1, 1, Build.of("oak_fence"));
        carve(b, H + 2, -6, H + 2, -4, 1, 1);
        int sx1 = H + 3, sz1 = -13;
        b.walls(sx1, sz1, OUT - 2, sz1 + 6, 1, 3, b.mix(3, Material.OAK_PLANKS, 1, Material.STRIPPED_OAK_LOG));
        carve(b, sx1 + 1, sz1 + 6, OUT - 3, sz1 + 6, 1, 2);
        for (int x = sx1 + 2; x <= OUT - 3; x += 2) b.set(x, 1, sz1 + 3, "oak_fence");
        b.fill(sx1, 4, sz1, OUT - 2, 4, sz1 + 6, "spruce_slab[type=bottom]");
        b.fill(sx1 + 1, 1, sz1 + 1, OUT - 3, 1, sz1 + 1, "hay_block[axis=x]");
        b.fill(21, 0, 1, 24, 0, 1, "water");
        b.fill(20, 1, 1, 25, 1, 1, "oak_slab[type=bottom]");
        b.fill(21, 1, 1, 24, 1, 1, "air");
        b.set(22, 2, -1, "lantern[hanging=false]");
        b.set(22, 1, -1, "oak_fence");
        for (int[] h : new int[][]{{24, 10}, {20, 13}}) {
            b.fill(h[0], 1, h[1], h[0] + 1, 1, h[1] + 1, "hay_block[axis=y]");
            b.set(h[0], 2, h[1], "hay_block[axis=y]");
        }

        // ---- Nord: Teich mit Steg und Windmühle
        b.disc(-8, -22, 0, 3.6, Build.of("water"));
        b.disc(-8, -22, -1, 3.6, Build.of("clay"));
        b.fill(-8, 0, -18, -8, 0, -21, "oak_planks");
        b.set(-8, 1, -21, "oak_fence");
        b.set(-7, 1, -23, "lily_pad");
        int mx = 9, mz = -23;
        for (int y = 1; y <= 9; y++) b.ring(mx, mz, y, 1.6 - (y > 6 ? 0.6 : 0), 2.6 - (y > 6 ? 0.6 : 0), Build.of(y % 3 == 0 ? "stripped_spruce_log[axis=y]" : "white_terracotta"));
        carve(b, mx, mz + 2, mx, mz + 2, 1, 2);
        b.disc(mx, mz, 10, 1.6, Build.of("dark_oak_planks"));
        b.set(mx, 11, mz, "dark_oak_slab[type=bottom]");
        b.set(mx, 8, mz + 3, "oak_fence");
        for (int k = 1; k <= 4; k++) {
            b.set(mx + k, 8, mz + 3, "white_wool");
            b.set(mx - k, 8, mz + 3, "white_wool");
            b.set(mx, 8 + k, mz + 3, "white_wool");
            if (8 - k >= 4) b.set(mx, 8 - k, mz + 3, "white_wool");
        }
        b.set(mx, 1, mz, "barrel[facing=up]");
        b.set(mx - 1, 1, mz, "hay_block[axis=y]");

        // Felder im Süden vor dem Tor
        b.fill(-14, 0, 20, -4, 0, 24, "farmland[moisture=7]");
        b.fill(-14, 0, 22, -4, 0, 22, "water");
        for (int x = -14; x <= -4; x++)
            for (int z = 20; z <= 24; z++) if (z != 22 && b.rnd.nextInt(6) > 0) b.set(x, 1, z, "potatoes[age=7]");
        b.fill(6, 0, 20, 16, 0, 24, "farmland[moisture=7]");
        for (int x = 6; x <= 16; x++)
            for (int z = 20; z <= 24; z++) if (b.rnd.nextInt(6) > 0) b.set(x, 1, z, x % 4 == 0 ? "pumpkin" : "beetroots[age=3]");

        scatter(b, H, OUT - 1, 80, "short_grass", "short_grass", "dandelion", "poppy", "cornflower", "fern");
        b.lightGrid(3, 4, 13, OUT - 1);
        return more(core, spawns(b, -23, -3, -18, 10, -24, 17, 23, -5, 20, -2, 24, 8, -3, -22, 5, -20, 0, 22, 14, 18));
    }

    /** Der ursprüngliche Kern (bis 1.5.x die ganze Struktur). */
    private Layout core(Build b) {
        Build.Pal ground = b.mix(10, Material.GRASS_BLOCK, 3, Material.COARSE_DIRT, 2, Material.DIRT, 1, Material.ROOTED_DIRT);
        b.fill(-H, 0, -H, H, 0, H, ground);
        // Wege: vom Tor zur Scheune und quer zum Brunnen
        b.fill(-1, 0, -7, 1, 0, H, "dirt_path");
        b.fill(-13, 0, 2, 2, 0, 3, "dirt_path");

        // Zaun rundherum mit Tor im Süden und Laternenpfosten an den Ecken
        Build.Pal fence = Build.of("oak_fence");
        b.walls(-H + 1, -H + 1, H - 1, H - 1, 1, 1, fence);
        b.fill(-2, 1, H - 1, 2, 1, H - 1, "air");
        b.set(-3, 1, H - 1, "oak_log[axis=y]");
        b.set(3, 1, H - 1, "oak_log[axis=y]");
        b.set(-3, 2, H - 1, "lantern[hanging=false]");
        b.set(3, 2, H - 1, "lantern[hanging=false]");
        for (int sx : new int[]{-H + 1, H - 1}) {
            for (int sz : new int[]{-H + 1, H - 1}) lanternPost(b, sx, sz, 2, "oak_log[axis=y]", "lantern");
        }
        // Ein paar Lücken im Zaun, die Latten liegen daneben
        b.fill(-H + 1, 1, -4, -H + 1, 1, -3, "air");
        b.set(-H + 2, 1, -5, "oak_slab[type=bottom]");
        b.fill(H - 1, 1, 6, H - 1, 1, 7, "air");

        // Scheune im Norden: Holzwände, Eckbalken, offenes Tor, Satteldach aus Stufen
        int z1 = -16, z2 = -7;
        b.walls(-8, z1, 8, z2, 1, 5, b.mix(6, Material.SPRUCE_PLANKS, 2, Material.STRIPPED_SPRUCE_WOOD, 1, Material.OAK_PLANKS));
        for (int[] c : new int[][]{{-8, z1}, {8, z1}, {-8, z2}, {8, z2}, {-3, z2}, {3, z2}}) {
            b.fill(c[0], 1, c[1], c[0], 5, c[1], "spruce_log[axis=y]");
        }
        b.fill(-2, 1, z2, 2, 4, z2, "air"); // Scheunentor
        b.fill(-2, 5, z2, 2, 5, z2, "stripped_spruce_log[axis=x]");
        b.fill(-7, 0, z1 + 1, 7, 0, z2 - 1, b.mix(3, Material.SPRUCE_PLANKS, 1, Material.COARSE_DIRT));
        for (int k = 0; k <= 4; k++) {
            b.fill(-9, 6 + k, z1 - 1 + k, 9, 6 + k, z1 - 1 + k, "dark_oak_stairs[facing=south]");
            b.fill(-9, 6 + k, z2 + 1 - k, 9, 6 + k, z2 + 1 - k, "dark_oak_stairs[facing=north]");
            // Giebel
            if (z1 + k <= z2 - k) {
                b.fill(-8, 6 + k, z1 + k, -8, 6 + k, z2 - k, "spruce_planks");
                b.fill(8, 6 + k, z1 + k, 8, 6 + k, z2 - k, "spruce_planks");
            }
        }
        b.fill(-9, 10, z1 + 4, 9, 10, z2 - 4, "dark_oak_slab[type=bottom]");
        b.set(0, 8, z2 - 1, "spruce_trapdoor[facing=south,half=top,open=true]");
        // In der Scheune: Heuballen, Fässer, Futtertrog
        b.fill(-7, 1, z1 + 1, -5, 2, z1 + 3, "hay_block[axis=y]");
        b.set(-7, 3, z1 + 1, "hay_block[axis=y]");
        b.fill(5, 1, z1 + 1, 7, 1, z1 + 2, "hay_block[axis=x]");
        b.set(7, 1, z2 - 1, "barrel[facing=up]");
        b.set(6, 1, z2 - 1, "barrel[facing=up]");
        b.fill(-7, 1, z2 - 3, -7, 1, z2 - 1, "composter[level=4]");
        for (int x = -2; x <= 2; x += 4) hangLantern(b, x, 9, -12, 3, "lantern");

        // Felder im Osten: Weizen und Karotten mit Wassergraben
        b.fill(4, 0, -5, 14, 0, 11, "farmland[moisture=7]");
        b.fill(4, 0, 3, 14, 0, 3, "water");
        for (int x = 4; x <= 14; x++) {
            for (int z = -5; z <= 11; z++) {
                if (z == 3) continue;
                if (b.rnd.nextInt(9) == 0) continue; // zertrampelte Stellen
                b.set(x, 1, z, z < 3 ? "wheat[age=" + (5 + b.rnd.nextInt(3)) + "]" : "carrots[age=" + (4 + b.rnd.nextInt(4)) + "]");
            }
        }
        b.fill(3, 1, -6, 15, 1, -6, "oak_fence");
        b.fill(3, 1, 12, 15, 1, 12, "oak_fence");
        b.fill(3, 1, -5, 3, 1, 11, "oak_fence");
        b.fill(3, 1, 1, 3, 1, 4, "air"); // Durchgang zum Weg
        b.set(4, 1, 3, "oak_slab[type=bottom]"); // Steg über den Graben
        b.set(4, 0, 3, "oak_planks");
        // Vogelscheuche mitten im Weizen
        b.set(10, 1, -1, "oak_fence");
        b.set(10, 2, -1, "hay_block[axis=y]");
        b.set(10, 3, -1, "carved_pumpkin[facing=south]");
        b.set(9, 2, -1, "oak_fence");
        b.set(11, 2, -1, "oak_fence");

        // Brunnen im Westen mit kleinem Dach
        b.fill(-12, 0, 1, -8, 0, 5, "cobblestone");
        b.walls(-12, 1, -8, 5, 1, 1, b.mix(3, Material.COBBLESTONE, 1, Material.MOSSY_COBBLESTONE));
        b.fill(-11, 1, 2, -9, 1, 4, "water");
        b.fill(-11, 0, 2, -9, 0, 4, "water");
        for (int[] c : new int[][]{{-12, 1}, {-8, 1}, {-12, 5}, {-8, 5}}) b.fill(c[0], 2, c[1], c[0], 3, c[1], "oak_fence");
        b.fill(-12, 4, 1, -8, 4, 5, "spruce_slab[type=bottom]");
        b.set(-10, 3, 3, CHAIN);
        b.set(-10, 2, 3, "lantern[hanging=true]");

        // Heuhaufen, Holzstapel und ein umgekippter Karren als Deckung
        for (int[] h : new int[][]{{-14, -4}, {-7, 8}, {-5, -4}}) {
            b.fill(h[0], 1, h[1], h[0] + 1, 1, h[1] + 1, "hay_block[axis=y]");
            b.set(h[0], 2, h[1], "hay_block[axis=y]");
        }
        b.fill(-14, 1, -12, -14, 2, -9, "oak_log[axis=z]");
        b.fill(-13, 1, -12, -13, 1, -9, "oak_log[axis=z]");
        b.fill(6, 1, 14, 8, 1, 14, "spruce_planks");
        b.set(6, 2, 14, "spruce_trapdoor[facing=north,half=bottom,open=false]");
        b.set(9, 1, 14, "spruce_trapdoor[facing=west,half=bottom,open=true]");
        b.set(5, 1, 13, "barrel[facing=up]");
        // Hühnerstall-Ecke im Südwesten
        b.walls(-15, 11, -11, 15, 1, 1, Build.of("spruce_fence"));
        b.fill(-15, 1, 13, -15, 1, 13, "air");
        b.fill(-14, 1, 14, -13, 1, 14, "hay_block[axis=x]");
        // Blumen und Gras als Streu
        String[] deco = {"short_grass", "short_grass", "dandelion", "poppy", "short_grass", "fern"};
        for (int i = 0; i < 70; i++) {
            int x = b.rnd.nextInt(-H + 2, H - 1), z = b.rnd.nextInt(-H + 2, H - 1);
            if (!b.isAir(x, 1, z) || b.type(x, 0, z) != Material.GRASS_BLOCK) continue;
            b.set(x, 1, z, deco[b.rnd.nextInt(deco.length)]);
        }

        b.lightGrid(3, 4, 13, H - 2);
        b.lightGrid(4, 4, 13, 8); // auch unter dem Scheunendach
        return new Layout(b.loc(0, 1, 13, 180f),
                spawns(b, 0, -12, -5, -11, 5, -11, -12, -6, -10, 8, -4, -1, 8, -3, 12, 8, 6, 1, -5, 11));
    }
}
