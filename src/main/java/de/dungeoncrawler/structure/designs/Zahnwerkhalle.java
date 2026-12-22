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
    /** Halbe Kantenlänge mit den neuen Bereichen rund um den Kern. */
    private static final int OUT = 28;

    @Override public String id() { return "zahnwerkhalle"; }
    @Override public String name() { return "Zahnwerkhalle"; }
    @Override public int half() { return OUT; }
    @Override public int version() { return 2; }
    @Override public int height() { return TOP + 3; }
    @Override public BlockData foundation() { return Build.data(Material.TUFF); }
    @Override public BlockData skirt() { return Build.data(Material.TUFF); }

    @Override
    public Layout build(Build b) {
        String cut = "waxed_cut_copper", copper = "waxed_copper_block", exposed = "waxed_exposed_copper";
        BlockData grate = Build.first("waxed_copper_grate", "iron_bars");
        BlockData bulb = Build.first("waxed_copper_bulb[lit=true]", "redstone_lamp[lit=true]");
        Build.Pal rock = b.mix(6, Material.TUFF, 3, Material.STONE, 2, Material.DEEPSLATE, 1, Material.COPPER_ORE);
        Build.Pal floor = b.mix(3, Material.POLISHED_TUFF, 1, Material.TUFF_BRICKS);
        Build.Pal wall = (x, y, z) -> Build.data(y <= 2 ? "tuff_bricks" : y % 4 == 3 ? "chiseled_tuff_bricks" : cut);
        b.fill(-OUT, 0, -OUT, OUT, 0, OUT, floor);
        mass(b, H, OUT, TOP + 2, rock);
        Layout core = core(b);

        // ---- West: Kesselhaus mit zwei Dampfkesseln
        carve(b, -H - 2, 6, -H + 1, 7, 1, 3);
        int wx1 = -OUT + 1, wx2 = -H - 3;
        room(b, wx1 - 1, -11, wx2 + 1, 13, 9, wall, floor, Build.of("polished_tuff"));
        carve(b, wx2 + 1, 6, wx2 + 1, 7, 1, 3);
        for (int cz : new int[]{-6, 1}) {
            for (int y = 1; y <= 7; y++) b.disc(-24, cz, y, 2.3, Build.of(y == 1 || y == 7 ? cut : exposed));
            b.disc(-24, cz, 8, 1.3, Build.of(copper));
            b.set(-24, 9, cz, "lightning_rod[facing=up]");
            b.set(-21, 4, cz, bulb);
            for (int x = -21; x <= wx2; x++) b.set(x, 6, cz, "lightning_rod[facing=east]");
        }
        b.fill(wx1, 1, 9, wx1, 1, 12, "blast_furnace[facing=east,lit=true]");
        b.fill(wx1, 2, 9, wx1, 2, 12, grate);
        for (int x = -25; x <= -23; x++)
            for (int z = 9; z <= 11; z++) b.set(x, 1, z, "coal_block");
        b.set(-24, 2, 10, "coal_block");
        hangLantern(b, -23, 9, 6, 3, "lantern");

        // ---- Ost: Förderhalle mit Schienenband und Kran
        carve(b, H - 1, 6, H + 2, 7, 1, 3);
        int ex1 = H + 3, ex2 = OUT - 1;
        room(b, ex1 - 1, -11, ex2 + 1, 13, 8, wall, floor, Build.of("polished_tuff"));
        carve(b, ex1 - 1, 6, ex1 - 1, 7, 1, 3);
        for (int z = -9; z <= 11; z++) b.set(ex2 - 1, 1, z, z % 3 == 0 ? "powered_rail[shape=north_south,powered=true]" : "rail[shape=north_south]");
        for (int x = ex1 + 1; x <= ex2 - 2; x++) b.set(x, 1, -9, "rail[shape=east_west]");
        for (int[] c : new int[][]{{22, -5}, {22, -4}, {23, -5}, {22, 10}, {23, 10}, {22, 11}}) b.set(c[0], 1, c[1], "barrel[facing=up]");
        b.set(22, 2, -5, "barrel[facing=up]");
        b.fill(24, 1, 2, 25, 2, 3, "waxed_copper_block");
        b.fill(ex1, 8, 1, ex2, 8, 1, "stripped_dark_oak_log[axis=x]");
        for (int y = 5; y <= 7; y++) b.set(24, y, 1, CHAIN);
        b.set(24, 4, 1, "heavy_core");
        b.set(ex1, 4, -2, bulb);
        b.set(ex1, 4, 9, bulb);

        // ---- Nord: Pendelkammer mit Wanduhr
        carve(b, -2, -H - 2, 2, -H + 1, 1, 4);
        int nz1 = -OUT + 1, nz2 = -H - 3;
        room(b, -11, nz1 - 1, 11, nz2 + 1, 10, wall, floor, Build.of("polished_tuff"));
        carve(b, -2, nz2 + 1, 2, nz2 + 1, 1, 4);
        for (int a = 0; a < 24; a++) {
            double ang = Math.PI * 2 * a / 24;
            b.set((int) Math.round(Math.cos(ang) * 5), 6 + (int) Math.round(Math.sin(ang) * 3.5), nz1 - 1, a % 2 == 0 ? copper : "waxed_oxidized_copper");
        }
        b.set(0, 6, nz1, bulb);
        for (int y = 5; y <= 10; y++) b.set(-3, y, nz1 + 3, CHAIN);
        b.fill(-4, 3, nz1 + 2, -2, 4, nz1 + 4, copper);
        b.set(-3, 2, nz1 + 3, "lightning_rod[facing=down]");
        for (int x : new int[]{-9, 9}) {
            b.fill(x, 1, nz1, x, 10, nz1, cut);
            gear(b, x, 4, nz1 + 3, 2.4, x < 0 ? -1 : 1);
        }
        hangLantern(b, 5, 10, -23, 3, "lantern");

        b.lightGrid(4, 4, 13, OUT - 1);
        return more(core, spawns(b, -24, -10, -21, 4, -24, 12, 24, -6, 24, 6, 26, -2, -6, -23, 6, -23, 0, -21));
    }

    /** Der ursprüngliche Kern (bis 1.5.x die ganze Struktur). */
    private Layout core(Build b) {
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
                b.set(sx + (sx < 0 ? 1 : -1), TOP, sz, CHAIN);
                b.set(sx + (sx < 0 ? 1 : -1), TOP - 1, sz, CHAIN);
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
