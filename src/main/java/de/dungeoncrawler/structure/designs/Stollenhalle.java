package de.dungeoncrawler.structure.designs;

import de.dungeoncrawler.structure.Build;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

/**
 * Verfallene Mine: eine eingestürzte Abbauhalle mit Stützbalken, Erzadern in den Wänden,
 * Gleisen, Geröllhaufen und einem hölzernen Förderkorb als Startplattform.
 */
public final class Stollenhalle extends Base {
    private static final int H = 18, TOP = 10;
    /** Halbe Kantenlänge mit den neuen Bereichen rund um den Kern. */
    private static final int OUT = 28;

    @Override public String id() { return "stollenhalle"; }
    @Override public String name() { return "Stollenhalle"; }
    @Override public int half() { return OUT; }
    @Override public int version() { return 2; }
    @Override public int height() { return TOP + 2; }
    @Override public BlockData foundation() { return Build.data(Material.STONE); }
    @Override public BlockData skirt() { return Build.data(Material.COARSE_DIRT); }

    @Override
    public Layout build(Build b) {
        Build.Pal rock = b.mix(10, Material.STONE, 4, Material.ANDESITE, 4, Material.COBBLESTONE, 3, Material.TUFF,
                2, Material.DEEPSLATE, 1, Material.COAL_ORE, 1, Material.IRON_ORE);
        Build.Pal floor = b.mix(8, Material.STONE, 4, Material.GRAVEL, 4, Material.COARSE_DIRT, 3, Material.ANDESITE, 2, Material.TUFF);
        // Der Berg rund um die Halle: festes Gestein, darin neue Stollen und Kammern
        b.fill(-OUT, 0, -OUT, OUT, 0, OUT, floor);
        mass(b, H, OUT, TOP + 1, rock);
        Layout core = core(b);
        String[] ores = {"iron_ore", "coal_ore", "copper_ore", "gold_ore", "redstone_ore", "lapis_ore", "deepslate_iron_ore"};

        // ---- West: Erzkammer, erreichbar über den bisher verschütteten Seitenstollen
        carve(b, -H - 2, -2, -H - 1, 2, 1, 4);
        b.set(-H, 1, 1, "air");
        b.set(-H, 2, 1, "air");
        carve(b, -OUT + 1, -11, -H - 3, 11, 1, 8);
        b.fill(-OUT + 1, 0, -11, -H - 3, 0, 11, floor);
        oreWallX(b, -OUT, -11, 11, 1, 8, 14, ores);
        oreWallZ(b, -12, -OUT + 1, -H - 3, 1, 7, 6, ores);
        oreWallZ(b, 12, -OUT + 1, -H - 3, 1, 7, 6, ores);
        for (int z = -8; z <= 8; z += 8) {
            b.fill(-OUT + 1, 8, z, -H - 3, 8, z, "stripped_spruce_log[axis=x]");
            for (int x : new int[]{-OUT + 1, -H - 3}) b.fill(x, 1, z, x, 7, z, "spruce_log[axis=y]");
            hangLantern(b, -24, 7, z == 0 ? 4 : z, 1, "lantern");
        }
        for (int x = -OUT + 3; x <= -H - 1; x++) b.set(x, 1, 0, "rail[shape=east_west]");
        b.set(-OUT + 2, 1, 0, "spruce_fence");
        b.fill(-26, 1, -10, -25, 2, -9, "raw_iron_block");
        b.set(-26, 3, -10, "iron_ore");
        b.fill(-23, 1, 9, -22, 1, 10, "raw_gold_block");
        b.fill(-26, 1, 8, -26, 2, 10, "coal_block");
        b.set(-25, 1, 3, "barrel[facing=up]");
        b.set(-25, 1, 4, "barrel[facing=up]");
        // ein Haufen Geröll mitten in der Kammer als Deckung
        for (int x = -25; x <= -22; x++)
            for (int z = -5; z <= -2; z++)
                for (int y = 1; y <= 2 - (Math.abs(x + 23) + Math.abs(z + 3)) / 3; y++) b.set(x, y, z, b.rnd.nextBoolean() ? "gravel" : "cobblestone");

        // ---- Nord: geflutete Pumpenkammer mit Schacht nach oben
        carve(b, -5, -H - 2, -3, -H + 1, 1, 4);
        carve(b, -12, -OUT + 1, 8, -H - 3, 1, 9);
        b.fill(-12, 0, -OUT + 1, 8, 0, -H - 3, floor);
        b.fill(-8, -1, -26, 2, -1, -22, "stone");
        b.fill(-8, 0, -26, 2, 0, -22, "water");
        b.fill(-3, 1, -26, -3, 1, -22, "spruce_slab[type=bottom]"); // Steg über das Becken
        for (int z = -26; z <= -22; z += 2) b.set(-3, 0, z, "spruce_log[axis=y]");
        // Schacht: Loch in der Decke, oben vergittert, Kette mit Kessel
        carve(b, -1, -25, 1, -23, 10, TOP + 3);
        b.fill(-1, TOP + 3, -25, 1, TOP + 3, -23, "iron_bars");
        for (int y = 5; y <= TOP + 2; y++) b.set(0, y, -24, CHAIN);
        b.set(0, 4, -24, "cauldron");
        // Gerüst und Pumpe
        for (int y = 1; y <= 8; y++) {
            b.set(6, y, -26, "scaffolding[distance=0,bottom=false]");
            b.set(7, y, -26, "scaffolding[distance=0,bottom=false]");
        }
        b.fill(4, 1, -21, 7, 1, -21, "piston[facing=up]");
        b.fill(4, 2, -21, 7, 2, -21, "copper_block");
        b.fill(-11, 1, -21, -11, 1, -26, "barrel[facing=up]");
        oreWallZ(b, -OUT, -12, 8, 1, 8, 8, ores);
        hangLantern(b, -9, 9, -20, 2, "lantern");
        hangLantern(b, 5, 9, -24, 2, "lantern");

        // ---- Ost: Lager des Sprengmeisters
        carve(b, H - 1, 9, H + 2, 11, 1, 4);
        carve(b, H + 3, -2, OUT - 1, 16, 1, 7);
        b.fill(H + 3, 0, -2, OUT - 1, 0, 16, "spruce_planks");
        b.fill(OUT - 2, 1, 12, OUT - 1, 2, 15, "tnt");
        b.fill(OUT - 3, 1, 11, OUT - 3, 1, 16, "spruce_fence");
        b.fill(OUT - 2, 1, 11, OUT - 1, 1, 11, "spruce_fence");
        b.fill(H + 3, 1, -2, H + 3, 1, 3, "barrel[facing=up]");
        b.fill(H + 3, 2, -2, H + 3, 2, 0, "barrel[facing=up]");
        b.set(24, 1, 2, "crafting_table");
        b.set(25, 1, 2, "smithing_table");
        b.set(26, 1, 2, "grindstone[face=floor,facing=north]");
        b.fill(23, 1, 6, 25, 1, 7, "spruce_planks");
        b.set(24, 2, 6, "lantern[hanging=false]");
        b.fill(OUT - 1, 1, -2, OUT - 1, 3, 4, "bookshelf");
        for (int z = 0; z <= 14; z += 7) hangLantern(b, 23, 7, z, 2, "lantern");
        b.fill(H + 3, 7, -2, OUT - 1, 7, -2, "stripped_spruce_log[axis=x]");
        b.fill(H + 3, 7, 16, OUT - 1, 7, 16, "stripped_spruce_log[axis=x]");

        // ---- Süd-West: alter Erkundungsstollen, der in einer Spinnenhöhle endet
        carve(b, -14, H - 1, -12, H + 2, 1, 4);
        carve(b, -16, H + 3, -6, OUT - 2, 1, 5);
        b.fill(-16, 0, H + 3, -6, 0, OUT - 2, "gravel");
        for (int i = 0; i < 18; i++) b.setIfAir(b.rnd.nextInt(-16, -5), b.rnd.nextInt(2, 6), b.rnd.nextInt(H + 3, OUT - 1), "cobweb");
        b.set(-10, 1, 24, "bone_block[axis=y]");
        b.set(-9, 1, 24, "skeleton_skull[rotation=4]");
        hangLantern(b, -11, 5, 22, 1, "lantern");

        b.lightGrid(4, 4, 13, OUT - 1);
        return more(core, spawns(b, -24, -7, -24, 6, -21, 0, -10, -24, 5, -23, 23, 3, 23, 13, -11, 25));
    }

    /** Der ursprüngliche Kern (bis 1.5.x die ganze Struktur). */
    private Layout core(Build b) {
        Build.Pal rock = b.mix(10, Material.STONE, 4, Material.ANDESITE, 4, Material.COBBLESTONE, 3, Material.TUFF,
                2, Material.DEEPSLATE, 1, Material.COAL_ORE, 1, Material.IRON_ORE, 1, Material.COPPER_ORE);
        Build.Pal floor = b.mix(8, Material.STONE, 4, Material.GRAVEL, 4, Material.COARSE_DIRT, 3, Material.ANDESITE,
                2, Material.TUFF, 1, Material.COBBLESTONE);
        Build.Pal roof = b.mix(8, Material.STONE, 4, Material.COBBLESTONE, 3, Material.DEEPSLATE, 2, Material.TUFF);

        // Boden, Außenwände (2 dick) und Decke
        b.fill(-H, 0, -H, H, 0, H, floor);
        b.walls(-H, -H, H, H, 1, TOP, rock);
        b.walls(-H + 1, -H + 1, H - 1, H - 1, 1, TOP, rock);
        b.fill(-H, TOP + 1, -H, H, TOP + 1, H, roof);
        // Lichtschächte in der Decke (gegittert)
        for (int[] s : new int[][]{{-6, -6}, {6, 5}, {-2, 9}}) {
            b.fill(s[0] - 1, TOP + 1, s[1] - 1, s[0] + 1, TOP + 1, s[1] + 1, "iron_bars");
        }
        // Erzadern: ein paar dichte Nester in den Innenwänden
        String[] ores = {"iron_ore", "coal_ore", "copper_ore", "gold_ore", "redstone_ore"};
        for (int i = 0; i < 14; i++) {
            String ore = ores[b.rnd.nextInt(ores.length)];
            int side = b.rnd.nextInt(4), t = b.rnd.nextInt(-13, 14), y = b.rnd.nextInt(2, 8);
            for (int k = 0; k < 4; k++) {
                int dy = y + b.rnd.nextInt(-1, 2), dt = t + b.rnd.nextInt(-1, 2);
                switch (side) {
                    case 0 -> b.set(dt, dy, -H + 1, ore);
                    case 1 -> b.set(dt, dy, H - 1, ore);
                    case 2 -> b.set(-H + 1, dy, dt, ore);
                    default -> b.set(H - 1, dy, dt, ore);
                }
            }
        }

        // Stützrahmen entlang der Wände: Pfosten + Längsbalken unter der Decke
        for (int t = -14; t <= 14; t += 7) {
            for (int y = 1; y <= TOP - 1; y++) {
                b.set(t, y, -H + 2, "spruce_log[axis=y]");
                b.set(t, y, H - 2, "spruce_log[axis=y]");
                b.set(-H + 2, y, t, "spruce_log[axis=y]");
                b.set(H - 2, y, t, "spruce_log[axis=y]");
            }
        }
        b.fill(-H + 2, TOP, -H + 2, H - 2, TOP, -H + 2, "stripped_spruce_log[axis=x]");
        b.fill(-H + 2, TOP, H - 2, H - 2, TOP, H - 2, "stripped_spruce_log[axis=x]");
        b.fill(-H + 2, TOP, -H + 3, -H + 2, TOP, H - 3, "stripped_spruce_log[axis=z]");
        b.fill(H - 2, TOP, -H + 3, H - 2, TOP, H - 3, "stripped_spruce_log[axis=z]");
        // Querbalken quer durch die Halle
        for (int z = -7; z <= 7; z += 14) b.fill(-H + 2, TOP, z, H - 2, TOP, z, "stripped_spruce_log[axis=x]");

        // Vier freistehende Stütztürme (2×2) mit Laternen
        for (int sx : new int[]{-8, 7}) {
            for (int sz : new int[]{-8, 7}) {
                b.fill(sx, 1, sz, sx + 1, TOP, sz + 1, "spruce_log[axis=y]");
                b.fill(sx - 1, TOP - 1, sz - 1, sx + 2, TOP - 1, sz + 2, "spruce_planks");
                b.fill(sx, TOP - 1, sz, sx + 1, TOP - 1, sz + 1, "spruce_log[axis=y]");
                b.set(sx - 1, TOP - 2, sz - 1, "lantern[hanging=true]");
                b.set(sx + 2, TOP - 2, sz + 2, "lantern[hanging=true]");
                b.set(sx - 1, 1, sz + 1, "barrel[facing=up]");
            }
        }
        for (int[] l : new int[][]{{0, 0}, {-12, 0}, {12, 0}, {0, -12}, {-4, 6}, {4, -5}}) hangLantern(b, l[0], TOP, l[1], 2, "lantern");

        // Gleis quer durch die Halle mit Prellbock, Lore aus Blöcken am Ende
        for (int x = -H + 2; x <= H - 3; x++) b.set(x, 1, 3, "rail[shape=east_west]");
        b.set(H - 2, 1, 3, "spruce_fence");
        b.set(-H + 3, 1, 4, "barrel[facing=up]");
        b.fill(-H + 3, 1, 2, -H + 4, 1, 2, "raw_iron_block");
        b.set(-H + 3, 2, 2, "iron_ore");

        // Eingestürzte Ecke im Nordosten: Geröllhaufen
        for (int x = 8; x <= H - 2; x++) {
            for (int z = -H + 2; z <= -9; z++) {
                int dist = (H - 2 - x) + (z + H - 2);
                int h = Math.max(0, 6 - dist / 2 + b.rnd.nextInt(-1, 2));
                for (int y = 1; y <= h; y++) b.set(x, y, z, b.rnd.nextInt(3) == 0 ? "gravel" : b.rnd.nextBoolean() ? "cobblestone" : "andesite");
            }
        }
        b.fill(H - 4, TOP + 1, -H + 2, H - 2, TOP + 1, -H + 4, "air"); // Loch in der Decke über dem Einsturz
        // Kleine Erzhaufen
        b.fill(-14, 1, -14, -12, 1, -12, "coal_block");
        b.set(-13, 2, -13, "coal_ore");
        b.fill(12, 1, 11, 13, 1, 12, "raw_copper_block");

        // Verschütteter Seitenstollen im Westen (Bogen mit Spinnweben)
        b.fill(-H, 1, -2, -H + 1, 4, 2, "air");
        b.fill(-H - 1, 0, -2, -H - 1, 5, 2, rock);
        b.fill(-H, 5, -2, -H + 1, 5, 2, "stripped_spruce_log[axis=z]");
        b.fill(-H, 1, -2, -H, 4, -2, "spruce_log[axis=y]");
        b.fill(-H, 1, 2, -H, 4, 2, "spruce_log[axis=y]");
        b.set(-H, 4, -1, "cobweb");
        b.set(-H, 1, 1, "gravel");
        b.set(-H, 2, 1, "gravel");

        // Förderkorb im Süden: Holzplattform mit Gerüst, Kette und Treppe – hier startet die Gruppe
        b.fill(-3, 1, 12, 3, 1, 15, "spruce_planks");
        b.fill(-3, 2, 15, 3, 2, 15, "spruce_fence");
        b.fill(-3, 2, 12, -3, 2, 14, "spruce_fence");
        b.fill(3, 2, 12, 3, 2, 14, "spruce_fence");
        b.fill(-1, 1, 11, 1, 1, 11, "spruce_stairs[facing=south]");
        for (int y = 2; y <= TOP; y++) {
            b.set(-3, y, 15, y < 3 ? "spruce_fence" : "scaffolding[distance=0,bottom=false]");
            b.set(3, y, 15, y < 3 ? "spruce_fence" : "scaffolding[distance=0,bottom=false]");
        }
        for (int y = 5; y <= TOP; y++) b.set(0, y, 14, CHAIN);
        b.set(0, 4, 14, "lantern[hanging=true]");
        b.set(2, 2, 13, "barrel[facing=up]");

        b.lightGrid(4, 4, 13, H - 2);
        return new Layout(b.loc(0, 2, 13, 180f),
                spawns(b, -11, -11, 0, -13, 11, -6, -13, -4, 13, 6, -11, 9, -6, -2, 6, -1, 0, -6, -12, 3));
    }
}
