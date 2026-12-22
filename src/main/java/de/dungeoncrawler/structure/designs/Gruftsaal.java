package de.dungeoncrawler.structure.designs;

import de.dungeoncrawler.structure.Build;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

/**
 * Vergessene Gruft: ein überwölbter Totensaal aus Tiefenschiefer mit Pfeilerreihen,
 * Grabnischen, Sarkophagen, einem Altarpodest im Norden und einer vergitterten Treppe
 * im Süden, an deren Fuß die Gruppe startet.
 */
public final class Gruftsaal extends Base {
    private static final int H = 18, TOP = 9;
    /** Halbe Kantenlänge mit den neuen Bereichen rund um den Kern. */
    private static final int OUT = 28;

    @Override public String id() { return "gruftsaal"; }
    @Override public String name() { return "Gruftsaal"; }
    @Override public int half() { return OUT; }
    @Override public int version() { return 2; }
    @Override public int height() { return TOP + 6; }
    @Override public BlockData foundation() { return Build.data(Material.DEEPSLATE); }
    @Override public BlockData skirt() { return Build.data(Material.COARSE_DIRT); }

    @Override
    public Layout build(Build b) {
        Build.Pal floor = b.mix(6, Material.DEEPSLATE_TILES, 3, Material.CRACKED_DEEPSLATE_TILES, 3, Material.POLISHED_DEEPSLATE);
        Build.Pal wall = b.mix(7, Material.DEEPSLATE_BRICKS, 2, Material.CRACKED_DEEPSLATE_BRICKS, 1, Material.POLISHED_DEEPSLATE);
        Build.Pal earth = b.mix(6, Material.DEEPSLATE, 3, Material.TUFF, 2, Material.COARSE_DIRT, 1, Material.COBBLED_DEEPSLATE);
        b.fill(-OUT, 0, -OUT, OUT, 0, OUT, floor);
        mass(b, H, OUT, TOP + 2, earth);
        Layout core = core(b);

        // ---- West: Beinhaus
        carve(b, -H, -1, -H + 1, 1, 1, 3);
        carve(b, -H - 2, -1, -H - 1, 1, 1, 3);
        int wx1 = -OUT + 1, wx2 = -H - 3;
        room(b, wx1 - 1, -10, wx2 + 1, 10, 6, Build.of("bone_block[axis=y]"), floor, Build.of("deepslate_tiles"));
        carve(b, wx2 + 1, -1, wx2 + 1, 1, 1, 3);
        for (int z = -8; z <= 8; z += 2) {
            for (int y = 2; y <= 5; y += 3) {
                b.set(wx1 - 1, y, z, "skeleton_skull[rotation=4]");
                b.set(wx1 - 1, y + 1, z, "deepslate_brick_slab[type=bottom]");
            }
        }
        for (int x = wx1 + 1; x <= wx2 - 1; x++)
            for (int z = -3; z <= 3; z++) {
                int h = 3 - (Math.abs(x + 24) + Math.abs(z)) / 2;
                for (int y = 1; y <= h; y++) b.set(x, y, z, b.rnd.nextInt(3) == 0 ? "skeleton_skull[rotation=" + b.rnd.nextInt(16) + "]" : "bone_block[axis=y]");
            }
        for (int[] c : new int[][]{{-26, -8}, {-26, 8}, {-22, -8}, {-22, 8}}) b.set(c[0], 1, c[1], "candle[candles=4,lit=true]");
        hangLantern(b, -24, 6, -6, 2, "soul_lantern");
        hangLantern(b, -24, 6, 6, 2, "soul_lantern");

        // ---- Ost: Katakombengang mit Grabnischen
        carve(b, H - 1, -1, H + 2, 1, 1, 3);
        int cx1 = H + 3, cx2 = H + 5;
        b.fill(cx1 - 1, 0, -OUT + 2, cx2 + 1, 0, OUT - 2, floor);
        carve(b, cx1, -OUT + 3, cx2, OUT - 3, 1, 4);
        for (int z = -OUT + 4; z <= OUT - 4; z += 3) {
            for (int x : new int[]{cx1 - 1, cx2 + 1}) {
                carve(b, x, z, x, z, 2, 3);
                int k = Math.floorMod(z, 4);
                b.set(x, 2, z, k == 0 ? "skeleton_skull[rotation=" + (x < cx1 ? 12 : 4) + "]" : k == 1 ? "bone_block[axis=z]" : k == 2 ? "candle[candles=3,lit=true]" : "cobweb");
            }
        }
        for (int z = -20; z <= 20; z += 8) hangLantern(b, cx1 + 1, 4, z, 1, "soul_lantern");
        // Grabkammer am Südende
        room(b, H + 1, OUT - 8, OUT - 1, OUT - 1, 5, wall, floor, Build.of("deepslate_tiles"));
        carve(b, cx1, OUT - 8, cx2, OUT - 8, 1, 4);
        b.fill(22, 1, OUT - 4, 24, 1, OUT - 3, "polished_deepslate");
        b.fill(22, 2, OUT - 4, 24, 2, OUT - 3, "deepslate_tile_slab[type=bottom]");
        b.set(23, 3, OUT - 4, "candle[candles=3,lit=true]");
        b.set(OUT - 2, 1, OUT - 2, "soul_lantern[hanging=false]");

        // ---- Nord: vergitterte Schatzkammer, über die Katakomben erreichbar
        carve(b, 11, -25, cx1 - 1, -23, 1, 4);
        b.fill(11, 0, -25, cx1 - 1, 0, -23, floor);
        room(b, -11, -OUT + 1, 11, -H - 3, 6, wall, b.mix(4, Material.POLISHED_BLACKSTONE_BRICKS, 1, Material.GILDED_BLACKSTONE),
                Build.of("deepslate_tiles"));
        b.fill(11, 1, -25, 11, 4, -23, "iron_bars");
        carve(b, 11, -24, 11, -24, 1, 2); // aufgebrochenes Gitter
        b.fill(-10, 1, -OUT + 2, -8, 2, -OUT + 3, "gold_block");
        b.fill(8, 1, -OUT + 2, 10, 1, -OUT + 3, "raw_gold_block");
        for (int x = -6; x <= 6; x += 3) {
            b.set(x, 1, -OUT + 2, "chest[facing=south]");
            b.set(x, 2, -OUT + 2, "candle[candles=2,lit=true]");
        }
        for (int x = -8; x <= 8; x += 4) {
            b.fill(x, 1, -22, x, 6, -22, "polished_blackstone_bricks");
            b.set(x, 5, -23, "soul_lantern[hanging=false]");
            b.set(x, 4, -23, "polished_blackstone_bricks");
        }
        b.set(0, 1, -24, "chiseled_polished_blackstone");
        b.set(0, 2, -24, "wither_skeleton_skull[rotation=8]");

        b.lightGrid(3, 4, 8, OUT - 1);
        return more(core, spawns(b, -24, -7, -24, 7, -20, 0, 22, -14, 22, 0, 22, 14, 23, 24, -4, -24, 5, -24, 14, -24));
    }

    /** Der ursprüngliche Kern (bis 1.5.x die ganze Struktur). */
    private Layout core(Build b) {
        Build.Pal floor = b.mix(6, Material.DEEPSLATE_TILES, 3, Material.CRACKED_DEEPSLATE_TILES, 3, Material.POLISHED_DEEPSLATE);
        Build.Pal wall = b.mix(7, Material.DEEPSLATE_BRICKS, 2, Material.CRACKED_DEEPSLATE_BRICKS, 1, Material.POLISHED_DEEPSLATE);
        b.fill(-H, 0, -H, H, 0, H, floor);
        // Mittelgang
        b.fill(-2, 0, -H + 2, 2, 0, H - 2, "polished_blackstone_bricks");
        b.fill(-1, 0, -H + 2, 1, 0, H - 2, "polished_blackstone");

        // Außenmauern (2 dick) mit Tuffband, Gewölbedecke
        b.walls(-H, -H, H, H, 1, TOP, wall);
        b.walls(-H + 1, -H + 1, H - 1, H - 1, 1, TOP, wall);
        b.walls(-H + 1, -H + 1, H - 1, H - 1, 4, 4, Build.of("tuff_bricks"));
        b.fill(-H, TOP + 1, -H, H, TOP + 1, H, wall);
        b.fill(-H, TOP + 2, -H, H, TOP + 2, H, "deepslate_tiles");
        // Grabnischen in den Seitenwänden (Ost/West): 1 tief, mit Schädeln, Knochen oder Kerzen
        for (int z = -14; z <= 14; z += 4) {
            for (int side : new int[]{-1, 1}) {
                int x = side * (H - 1);
                b.fill(x, 2, z, x, 3, z, "air");
                String content = switch (Math.floorMod(z, 3)) {
                    case 0 -> "skeleton_skull[rotation=" + (side < 0 ? 12 : 4) + "]";
                    case 1 -> "candle[candles=3,lit=true]";
                    default -> "bone_block[axis=x]";
                };
                b.set(x, 2, z, content);
                b.set(x, 1, z, "chiseled_deepslate");
            }
        }

        // Zwei Pfeilerreihen mit Gurtbögen unter der Decke
        for (int z = -12; z <= 12; z += 6) {
            for (int px : new int[]{-8, 8}) {
                b.fill(px, 1, z, px, TOP, z, "polished_blackstone_bricks");
                b.set(px, 1, z, "chiseled_polished_blackstone");
                b.set(px, TOP, z, "chiseled_polished_blackstone");
                b.set(px, 6, z, "polished_blackstone_brick_wall");
            }
            // Bögen quer: von Pfeiler zu Wand und über den Mittelgang
            b.fill(-H + 2, TOP, z, H - 2, TOP, z, "polished_deepslate");
            b.fill(-7, TOP - 1, z, -6, TOP - 1, z, "polished_deepslate_stairs[facing=west,half=top]");
            b.fill(6, TOP - 1, z, 7, TOP - 1, z, "polished_deepslate_stairs[facing=east,half=top]");
            b.set(-9, TOP - 1, z, "polished_deepslate_stairs[facing=east,half=top]");
            b.set(9, TOP - 1, z, "polished_deepslate_stairs[facing=west,half=top]");
            hangLantern(b, 0, TOP, z, 2, "soul_lantern");
        }

        // Sarkophage zwischen den Pfeilern und der Wand
        for (int z : new int[]{-9, -3, 3, 9}) {
            for (int sx : new int[]{-13, 12}) {
                b.fill(sx, 1, z, sx + 1, 1, z, "polished_deepslate");
                b.set(sx - 1, 1, z, "chiseled_deepslate");
                b.set(sx + 2, 1, z, "chiseled_deepslate");
                b.fill(sx - 1, 2, z, sx + 2, 2, z, "deepslate_tile_slab[type=bottom]");
                b.set(sx, 3, z, "candle[candles=1,lit=true]");
            }
        }

        // Altarpodest im Norden mit Obelisk, Kerzen und Seelenlaternen
        b.fill(-6, 1, -H + 2, 6, 1, -12, "polished_blackstone_bricks");
        b.fill(-4, 2, -H + 2, 4, 2, -14, "polished_blackstone_bricks");
        b.fill(-6, 1, -11, 6, 1, -11, "polished_blackstone_brick_stairs[facing=south]");
        b.fill(-4, 2, -13, 4, 2, -13, "polished_blackstone_brick_stairs[facing=south]");
        b.fill(-1, 3, -15, 1, 3, -15, "chiseled_deepslate");
        b.fill(-1, 4, -15, 1, 4, -15, "polished_deepslate_slab[type=bottom]");
        for (int y = 3; y <= 8; y++) b.set(0, y, -16, y == 8 ? "crying_obsidian" : "obsidian");
        b.set(-1, 5, -15, "candle[candles=4,lit=true]");
        b.set(1, 5, -15, "candle[candles=2,lit=true]");
        b.set(0, 5, -15, "wither_skeleton_skull[rotation=8]");
        b.set(-4, 3, -14, "soul_lantern[hanging=false]");
        b.set(4, 3, -14, "soul_lantern[hanging=false]");
        // Ketten mit Gittern: Zellen in den Nordecken
        for (int sx : new int[]{-H + 2, H - 4}) {
            b.fill(sx, 1, -H + 2, sx + 2, 4, -H + 4, "air");
            b.fill(sx, 1, -H + 5, sx + 2, 4, -H + 5, "iron_bars");
            b.set(sx + 1, 1, -H + 2, "bone_block[axis=y]");
            b.set(sx + 1, 4, -H + 3, CHAIN);
        }

        // Spinnweben in den oberen Ecken
        for (int i = 0; i < 40; i++) {
            int x = b.rnd.nextInt(-H + 2, H - 1), z = b.rnd.nextInt(-H + 2, H - 1);
            int y = TOP - b.rnd.nextInt(2);
            if (Math.abs(x) > 10 || Math.abs(z) > 13) b.setIfAir(x, y, z, "cobweb");
        }
        // Verstreute Knochen und Kerzen auf dem Boden
        for (int i = 0; i < 20; i++) {
            int x = b.rnd.nextInt(-H + 3, H - 2), z = b.rnd.nextInt(-10, 14);
            if (Math.abs(x) <= 2 || !b.isAir(x, 1, z)) continue;
            b.set(x, 1, z, b.rnd.nextInt(3) == 0 ? "candle[candles=2,lit=true]" : b.rnd.nextBoolean() ? "bone_block[axis=x]" : "skeleton_skull[rotation=" + b.rnd.nextInt(16) + "]");
        }

        // Treppe im Süden: führt nach oben ins Freie, oben vergittert. Am Fuß startet die Gruppe.
        b.fill(-2, 1, H - 1, 2, TOP + 3, H + 1, "air");
        b.fill(-3, 0, H - 1, -3, TOP + 3, H + 1, wall);
        b.fill(3, 0, H - 1, 3, TOP + 3, H + 1, wall);
        for (int i = 0; i < 3; i++) b.fill(-2, 1 + i, H - 1 + i, 2, 1 + i, H - 1 + i, "deepslate_tile_stairs[facing=north]");
        b.fill(-2, 4, H + 1, 2, TOP + 2, H + 1, "iron_bars");
        b.fill(-2, TOP + 3, H - 1, 2, TOP + 3, H + 1, wall);
        b.set(-2, 3, H - 2, "soul_lantern[hanging=false]");
        b.set(2, 3, H - 2, "soul_lantern[hanging=false]");

        b.lightGrid(4, 4, 8, H - 2);
        return new Layout(b.loc(0, 1, H - 3, 180f),
                spawns(b, -5, -6, 5, -6, -5, 6, 5, 6, -11, 0, 11, 0, 0, -8, -4, 0, 4, 0, 0, 6));
    }
}
