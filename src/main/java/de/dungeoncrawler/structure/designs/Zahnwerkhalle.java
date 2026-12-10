package de.dungeoncrawler.structure.designs;

import de.dungeoncrawler.structure.Build;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

/**
 * Uhrwerkhallen: eine Maschinenhalle aus gewachstem Kupfer und Tuff. Im Boden liegt ein
 * riesiges Zifferblatt mit Zeigern, an den Seitenwänden drehen sich (still) mächtige
 * Zahnräder, unter der Decke laufen Rohre. Start auf einer Wartungsbühne im Süden.
 */
public final class Zahnwerkhalle extends Base {
    private static final int H = 18, TOP = 11;

    @Override public String id() { return "zahnwerkhalle"; }
    @Override public String name() { return "Zahnwerkhalle"; }
    @Override public int half() { return H; }
    @Override public int height() { return TOP + 3; }
    @Override public BlockData foundation() { return Build.data(Material.TUFF); }
    @Override public BlockData skirt() { return Build.data(Material.TUFF); }

    @Override
    public Layout build(Build b) {
        String cut = "waxed_cut_copper", cutExp = "waxed_exposed_cut_copper", cutWea = "waxed_weathered_cut_copper",
                cutOx = "waxed_oxidized_cut_copper", copper = "waxed_copper_block", exposed = "waxed_exposed_copper";
        BlockData grate = Build.first("waxed_copper_grate", "iron_bars");
        BlockData grateOx = Build.first("waxed_oxidized_copper_grate", "iron_bars");
        BlockData bulb = Build.first("waxed_copper_bulb[lit=true]", "redstone_lamp[lit=true]");

        // Boden: Schachbrett aus Kupferplatten verschiedener Patina
        b.fill(-H, 0, -H, H, 0, H, (x, y, z) -> Build.data(((x + z) & 1) == 0 ? cut : cutExp));
        // Zifferblatt: Ring, Stundenmarken, Nabe und zwei Zeiger
        b.ring(0, 0, 0, 9.4, 10.6, Build.of(cutOx));
        b.disc(0, 0, 0, 9.3, (x, y, z) -> Build.data("polished_tuff"));
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * i / 12;
            int x = (int) Math.round(Math.cos(a) * 8), z = (int) Math.round(Math.sin(a) * 8);
            b.set(x, 0, z, i % 3 == 0 ? "gold_block" : copper);
        }
        for (int k = 1; k <= 7; k++) b.set(0, 0, -k, cutWea);   // langer Zeiger (12 Uhr)
        for (int k = 1; k <= 4; k++) b.set(k, 0, 0, cutWea);    // kurzer Zeiger (3 Uhr)
        b.disc(0, 0, 0, 1, Build.of(copper));
        b.set(0, 0, 0, "gold_block");
        b.set(0, 1, 0, "lightning_rod[facing=up]");

        // Wände: Tuffsockel, Kupferpaneele, leuchtende Gitterfenster
        Build.Pal wall = (x, y, z) -> Build.data(y <= 2 ? "tuff_bricks" : y == 3 ? "chiseled_tuff_bricks" : y >= TOP - 1 ? "polished_tuff" : copper);
        b.walls(-H, -H, H, H, 1, TOP, Build.of("tuff_bricks"));
        b.walls(-H + 1, -H + 1, H - 1, H - 1, 1, TOP, wall);
        for (int t = -15; t <= 15; t += 5) {
            for (int y = 5; y <= 7; y++) {
                b.set(t, y, -H + 1, grate);
                b.set(t, y, -H, "ochre_froglight");
                b.set(t, y, H - 1, grate);
                b.set(t, y, H, "ochre_froglight");
            }
        }
        // Decke mit Oberlichtern aus Gittern
        b.fill(-H, TOP + 1, -H, H, TOP + 1, H, "polished_tuff");
        for (int z = -12; z <= 12; z += 8) b.fill(-10, TOP + 1, z - 1, 10, TOP + 1, z + 1, grateOx);
        b.fill(-H, TOP + 2, -H, H, TOP + 2, H, exposed);

        // Riesige Zahnräder an Ost- und Westwand (in der Wandebene)
        for (int side : new int[]{-1, 1}) {
            int x = side * (H - 2);
            gear(b, x, 6, 0, 3.8, side);
            gear(b, x, 5, -11, 2.4, side);
            gear(b, x, 5, 11, 2.4, side);
        }

        // Rohrleitungen unter der Decke: Blitzableiter waagerecht, Ventile aus Kupferbirnen
        for (int x : new int[]{-12, 12}) {
            for (int z = -H + 2; z <= H - 2; z++) b.set(x, TOP, z, "lightning_rod[facing=north]");
            for (int z = -12; z <= 12; z += 8) b.set(x, TOP, z, bulb);
        }
        // Vier Säulen mit Ketten und Laternen
        for (int sx : new int[]{-8, 8}) {
            for (int sz : new int[]{-8, 8}) {
                b.fill(sx, 1, sz, sx, TOP, sz, cut);
                b.set(sx, 1, sz, "chiseled_tuff");
                b.set(sx, 4, sz, bulb);
                b.set(sx, TOP - 1, sz, Build.first("waxed_chiseled_copper", cut));
                b.set(sx + (sx < 0 ? 1 : -1), TOP, sz, "chain[axis=y]");
                b.set(sx + (sx < 0 ? 1 : -1), TOP - 1, sz, "chain[axis=y]");
                b.set(sx + (sx < 0 ? 1 : -1), TOP - 2, sz, "lantern[hanging=true]");
            }
        }
        // Maschinenblöcke als Deckung: Kolbenbänke und Werkbänke
        for (int[] m : new int[][]{{-13, -4}, {12, 4}}) {
            b.fill(m[0], 1, m[1], m[0] + 1, 1, m[1] + 2, "piston[facing=up]");
            b.fill(m[0], 2, m[1], m[0] + 1, 2, m[1] + 2, "waxed_cut_copper_slab[type=bottom]");
        }
        b.set(-13, 1, 8, "smithing_table");
        b.set(-13, 1, 9, "anvil[facing=north]");
        b.set(13, 1, -9, "blast_furnace[facing=west]");
        b.set(13, 2, -9, grate);

        // Wartungsbühne im Süden – hier startet die Gruppe
        b.fill(-4, 1, 12, 4, 1, 15, cut);
        b.fill(-4, 1, 11, 4, 1, 11, "waxed_cut_copper_stairs[facing=south]");
        b.fill(-4, 2, 15, 4, 2, 15, grate);
        b.fill(-4, 2, 12, -4, 2, 14, grate);
        b.fill(4, 2, 12, 4, 2, 14, grate);
        b.set(-3, 2, 14, "lever[face=floor,facing=north,powered=false]");
        b.set(3, 2, 14, bulb);

        b.lightGrid(5, 4, 13, H - 2);
        return new Layout(b.loc(0, 2, 13, 180f),
                spawns(b, -12, -12, 12, -12, 0, -13, -14, 0, 14, 0, -5, -4, 5, -5, -11, 10, 11, 10, 0, -6));
    }

    /** Zahnrad in der Wandebene (y/z) bei x, Zähne zeigen nach außen, Nabe mit Achse zur Halle. */
    private static void gear(Build b, int x, int cy, int cz, double r, int side) {
        String rim = "waxed_exposed_cut_copper", spoke = "waxed_weathered_cut_copper";
        int ir = (int) Math.ceil(r + 1);
        for (int dy = -ir; dy <= ir; dy++) {
            for (int dz = -ir; dz <= ir; dz++) {
                double d = Math.sqrt(dy * dy + dz * dz);
                double ang = Math.atan2(dy, dz);
                boolean tooth = d > r && d <= r + 1.1 && Math.floorMod((int) Math.round(ang / (Math.PI / 8)), 2) == 0;
                if ((d <= r && d >= r - 1.1) || tooth) b.set(x, cy + dy, cz + dz, rim);
                else if (d < r - 1.1 && (dy == 0 || dz == 0)) b.set(x, cy + dy, cz + dz, spoke);
            }
        }
        b.set(x, cy, cz, "waxed_copper_block");
        b.set(x - side, cy, cz, "lightning_rod[facing=" + (side < 0 ? "east" : "west") + "]");
    }
}
