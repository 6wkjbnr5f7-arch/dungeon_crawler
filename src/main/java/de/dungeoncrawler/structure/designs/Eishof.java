package de.dungeoncrawler.structure.designs;

import de.dungeoncrawler.structure.Build;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

/**
 * Frostzitadelle: ein Burghof aus Packeis mit Zinnen, vier runden Ecktürmen mit Eisspitzen,
 * einem gefrorenen Brunnen mit schwebendem Kristall in der Mitte und einem Torhaus als Start.
 */
public final class Eishof extends Base {
    private static final int H = 18, WALL = 8;

    @Override public String id() { return "eishof"; }
    @Override public String name() { return "Eishof"; }
    @Override public int half() { return H; }
    @Override public int height() { return 20; }
    @Override public BlockData foundation() { return Build.data(Material.PACKED_ICE); }
    @Override public BlockData skirt() { return Build.data(Material.SNOW_BLOCK); }

    @Override
    public Layout build(Build b) {
        Build.Pal floor = b.mix(6, Material.SNOW_BLOCK, 4, Material.CALCITE, 3, Material.POLISHED_DIORITE, 1, Material.DIORITE);
        Build.Pal wall = b.mix(8, Material.PACKED_ICE, 2, Material.BLUE_ICE, 1, Material.SNOW_BLOCK);
        b.fill(-H, 0, -H, H, 0, H, floor);
        // Wege aus Steinziegeln kreuzförmig zum Brunnen
        b.fill(-1, 0, -H + 2, 1, 0, H - 2, "polished_diorite");
        b.fill(-H + 2, 0, -1, H - 2, 0, 1, "polished_diorite");

        // Ringmauer (2 dick), Sockel innen aus Diorit, Zinnen oben
        b.walls(-H, -H, H, H, 1, WALL, wall);
        b.walls(-H + 1, -H + 1, H - 1, H - 1, 1, WALL, wall);
        b.walls(-H + 1, -H + 1, H - 1, H - 1, 1, 1, Build.of("polished_diorite"));
        for (int t = -H; t <= H; t += 2) {
            b.set(t, WALL + 1, -H, "snow_block");
            b.set(t, WALL + 1, H, "snow_block");
            b.set(-H, WALL + 1, t, "snow_block");
            b.set(H, WALL + 1, t, "snow_block");
        }
        // Blaue Eisbänder und Leuchten in der Mauer
        b.walls(-H + 1, -H + 1, H - 1, H - 1, 5, 5, Build.of("blue_ice"));
        for (int t = -12; t <= 12; t += 6) {
            if (t == 0) continue;
            b.set(t, 3, -H + 1, "sea_lantern");
            b.set(t, 3, H - 1, "sea_lantern");
            b.set(-H + 1, 3, t, "sea_lantern");
            b.set(H - 1, 3, t, "sea_lantern");
        }

        // Runde Ecktürme mit Kegeldach und Eisspitze
        for (int cx : new int[]{-H + 3, H - 3}) {
            for (int cz : new int[]{-H + 3, H - 3}) {
                for (int y = 0; y <= 13; y++) {
                    b.disc(cx, cz, y, 3.2, y == 0 ? Build.of("polished_diorite") : wall);
                }
                b.ring(cx, cz, 9, 2.4, 3.2, Build.of("blue_ice"));
                for (int y = 14; y <= 17; y++) b.disc(cx, cz, y, 3.2 - (y - 13) * 0.8, Build.of("packed_ice"));
                for (int y = 18; y <= 20; y++) b.set(cx, y, cz, y == 20 ? "blue_ice" : "packed_ice");
                b.ring(cx, cz, 14, 3.0, 3.6, Build.of("snow_block"));
                // Fenster
                b.set(cx + (cx < 0 ? 3 : -3), 11, cz, "light_blue_stained_glass");
                b.set(cx, 11, cz + (cz < 0 ? 3 : -3), "light_blue_stained_glass");
            }
        }

        // Torhaus im Süden: Bogen mit Fallgitter (geschlossen), innen eine Nische mit Bänken
        b.fill(-3, 1, H - 1, 3, 5, H, "packed_ice");
        b.fill(-2, 1, H - 1, 2, 4, H - 1, "air");
        b.fill(-2, 1, H, 2, 4, H, "iron_bars");
        b.fill(-3, 6, H - 1, 3, 6, H, "blue_ice");
        b.set(-3, 4, H - 2, "soul_lantern[hanging=false]");
        b.set(3, 4, H - 2, "soul_lantern[hanging=false]");
        b.fill(-3, 1, H - 2, -3, 3, H - 2, "polished_diorite");
        b.fill(3, 1, H - 2, 3, 3, H - 2, "polished_diorite");
        b.set(-2, 1, H - 3, "polished_diorite_stairs[facing=east]");
        b.set(2, 1, H - 3, "polished_diorite_stairs[facing=west]");

        // Gefrorener Brunnen mit Säule und schwebendem Eiskristall
        b.ring(0, 0, 1, 3.4, 4.4, Build.of("polished_diorite_slab[type=bottom]"));
        b.disc(0, 0, 0, 3.4, Build.of("blue_ice"));
        for (int y = 1; y <= 4; y++) b.set(0, y, 0, "packed_ice");
        b.set(0, 5, 0, "chiseled_quartz_block");
        // Kristall (schwebt über der Säule): Doppelpyramide aus blauem Eis mit Leuchtkern
        b.set(0, 8, 0, "sea_lantern");
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) b.set(d[0], 8, d[1], "blue_ice");
        b.set(0, 7, 0, "blue_ice");
        b.set(0, 9, 0, "blue_ice");
        b.set(0, 10, 0, "packed_ice");
        b.set(0, 6, 0, "packed_ice");

        // Eisspitzen-Gruppen im Hof als Deckung
        for (int[] s : new int[][]{{-9, -9, 4}, {10, -8, 3}, {-10, 8, 3}, {9, 9, 4}}) {
            for (int y = 1; y <= s[2]; y++) b.set(s[0], y, s[1], "packed_ice");
            b.set(s[0] + 1, 1, s[1], "packed_ice");
            b.set(s[0] + 1, 2, s[1], "packed_ice");
            b.set(s[0], 1, s[1] + 1, "packed_ice");
        }
        // Fahnenmasten mit hellblauen Bannern an der Nordmauer
        for (int x : new int[]{-6, 6}) {
            for (int y = 1; y <= 6; y++) b.set(x, y, -H + 2, "spruce_fence");
            b.set(x, 7, -H + 2, "spruce_planks");
            b.set(x, 6, -H + 3, "light_blue_wall_banner[facing=south]");
        }
        // Waffenständer-Ecke: Fässer und Schnee
        b.set(-13, 1, -6, "barrel[facing=up]");
        b.set(-13, 1, -5, "barrel[facing=up]");
        b.set(13, 1, 5, "barrel[facing=up]");
        // Schneeschichten verstreut
        for (int i = 0; i < 70; i++) {
            int x = b.rnd.nextInt(-H + 2, H - 1), z = b.rnd.nextInt(-H + 2, H - 1);
            if (b.isAir(x, 1, z) && b.block(x, 0, z).getType().isSolid()) b.set(x, 1, z, "snow[layers=1]");
        }

        b.lightGrid(4, 4, 12, H - 2);
        return new Layout(b.loc(0, 1, H - 4, 180f),
                spawns(b, -12, -12, 12, -12, 0, -12, -13, 0, 13, 0, -7, 4, 7, -4, -12, 12, 12, 12, 0, -7));
    }
}
