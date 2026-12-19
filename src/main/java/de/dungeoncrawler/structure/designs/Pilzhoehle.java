package de.dungeoncrawler.structure.designs;

import de.dungeoncrawler.structure.Build;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

/**
 * Pilzgrotte: niedrige Höhle mit Moosboden, Riesenpilzen (rote Hüte und flache braune Schirme),
 * Tropfsteinen an der Decke, einem Sporentümpel und einer Holzrampe im Süden als Startpunkt.
 */
public final class Pilzhoehle extends Base {
    private static final int H = 16, TOP = 10;

    @Override public String id() { return "pilzhoehle"; }
    @Override public String name() { return "Pilzhöhle"; }
    @Override public int half() { return H; }
    @Override public int height() { return TOP + 2; }
    @Override public BlockData foundation() { return Build.data(Material.STONE); }
    @Override public BlockData skirt() { return Build.data(Material.MOSS_BLOCK); }

    @Override
    public Layout build(Build b) {
        Build.Pal rock = b.mix(8, Material.STONE, 3, Material.TUFF, 3, Material.ANDESITE, 2, Material.MOSSY_COBBLESTONE,
                1, Material.DRIPSTONE_BLOCK);
        Build.Pal floor = b.mix(6, Material.MOSS_BLOCK, 4, Material.MYCELIUM, 3, Material.ROOTED_DIRT, 2, Material.STONE,
                1, Material.CLAY);

        b.fill(-H, 0, -H, H, 0, H, floor);
        b.walls(-H, -H, H, H, 1, TOP, rock);
        b.walls(-H + 1, -H + 1, H - 1, H - 1, 1, TOP, rock);
        b.fill(-H, TOP + 1, -H, H, TOP + 1, H, rock);
        // Unregelmäßige Felsbuckel an den Innenwänden, damit die Höhle nicht kastenförmig wirkt
        for (int i = 0; i < 26; i++) {
            int side = b.rnd.nextInt(4), t = b.rnd.nextInt(-H + 3, H - 2), depth = 1 + b.rnd.nextInt(2), h = 3 + b.rnd.nextInt(TOP - 2);
            for (int d = 0; d < depth; d++) {
                for (int y = 1; y <= TOP; y++) {
                    if (y < TOP - h && d > 0) continue;
                    switch (side) {
                        case 0 -> b.set(t, y, -H + 2 + d, rock);
                        case 1 -> b.set(t, y, H - 2 - d, rock);
                        case 2 -> b.set(-H + 2 + d, y, t, rock);
                        default -> b.set(H - 2 - d, y, t, rock);
                    }
                }
            }
        }
        // Decke: abgesenkte Stellen und Tropfsteine
        for (int i = 0; i < 40; i++) {
            int x = b.rnd.nextInt(-H + 3, H - 2), z = b.rnd.nextInt(-H + 3, H - 2);
            if (b.rnd.nextInt(3) == 0) {
                b.fill(x - 1, TOP, z - 1, x + 1, TOP, z + 1, rock);
            } else {
                int len = 1 + b.rnd.nextInt(3);
                for (int k = 0; k < len; k++) {
                    String tip = k == len - 1 ? "tip" : k == len - 2 ? "frustum" : "middle";
                    b.setIfAir(x, TOP - k, z, "pointed_dripstone[vertical_direction=down,thickness=" + tip + "]");
                }
            }
        }
        // Moosdecke mit Leuchtflecken
        for (int i = 0; i < 14; i++) {
            int x = b.rnd.nextInt(-H + 3, H - 2), z = b.rnd.nextInt(-H + 3, H - 2);
            b.set(x, TOP + 1, z, b.rnd.nextBoolean() ? "shroomlight" : "ochre_froglight[axis=y]");
        }

        // Riesenpilze: rote mit Kuppelhut, braune mit flachem Schirm
        int[][] red = {{-9, -8, 6}, {8, -2, 7}, {-4, 6, 5}};
        for (int[] p : red) redMushroom(b, p[0], p[1], p[2]);
        int[][] brown = {{6, -10, 7}, {-10, 2, 7}, {10, 8, 6}};
        for (int[] p : brown) brownMushroom(b, p[0], p[1], p[2]);

        // Sporentümpel im Nordwesten mit Lehmrand und Seerosen
        b.disc(-6, -1, 0, 2.6, Build.of("clay"));
        b.disc(-6, -1, 0, 1.8, Build.of("water"));
        b.set(-6, 1, -1, "lily_pad");
        b.set(-7, 1, 0, "big_dripleaf[facing=north]");
        b.set(-5, 1, -2, "small_dripleaf[facing=west,half=lower]");
        b.set(-5, 2, -2, "small_dripleaf[facing=west,half=upper]");

        // Kleine Pilze, Moosteppiche und Wurzeln als Streu
        String[] deco = {"red_mushroom", "brown_mushroom", "moss_carpet", "moss_carpet", "short_grass", "brown_mushroom"};
        for (int i = 0; i < 90; i++) {
            int x = b.rnd.nextInt(-H + 3, H - 2), z = b.rnd.nextInt(-H + 3, H - 2);
            if (!b.isAir(x, 1, z)) continue;
            Material under = b.type(x, 0, z);
            if (under == Material.WATER || under == Material.CLAY) continue;
            String d = deco[b.rnd.nextInt(deco.length)];
            if (d.equals("short_grass") && under != Material.MOSS_BLOCK) d = "moss_carpet";
            b.set(x, 1, z, d);
        }
        for (int i = 0; i < 12; i++) {
            int x = b.rnd.nextInt(-H + 3, H - 2), z = b.rnd.nextInt(-H + 3, H - 2);
            b.setIfAir(x, TOP, z, "hanging_roots");
        }

        // Holzrampe im Süden mit Laternenpfählen – hier startet die Gruppe
        b.fill(-3, 1, 11, 3, 1, 14, "spruce_planks");
        b.fill(-3, 1, 10, 3, 1, 10, "spruce_stairs[facing=south]");
        lanternPost(b, -4, 11, 2, "spruce_fence", "lantern");
        lanternPost(b, 4, 11, 2, "spruce_fence", "lantern");
        b.fill(-3, 2, 14, 3, 2, 14, "spruce_fence");
        b.set(2, 2, 13, "barrel[facing=up]");
        b.set(-2, 2, 13, "barrel[facing=up]");
        for (int[] l : new int[][]{{0, 0}, {0, -10}, {-11, -11}, {11, -11}, {12, 2}}) hangLantern(b, l[0], TOP, l[1], 2, "lantern");

        b.lightGrid(3, 4, 13, H - 2);
        return new Layout(b.loc(0, 2, 12, 180f),
                spawns(b, -11, -4, 0, -6, 11, -6, -2, -12, 12, 4, -12, 8, 2, 3, 6, 7, -8, 11, 7, 12));
    }

    /** Roter Riesenpilz: Stiel, Kuppelhut mit Pilzunterseite. */
    private static void redMushroom(Build b, int x, int z, int h) {
        for (int y = 1; y <= h; y++) b.set(x, y, z, "mushroom_stem");
        b.disc(x, z, h + 1, 2.3, Build.of("red_mushroom_block"));
        b.disc(x, z, h + 2, 1.4, Build.of("red_mushroom_block"));
        b.ring(x, z, h, 2.0, 2.9, Build.of("red_mushroom_block"));
        b.ring(x, z, h - 1, 2.6, 2.9, Build.of("red_mushroom_block"));
        b.set(x, h, z, "shroomlight");
    }

    /** Brauner Riesenpilz: hoher Stiel, breiter flacher Schirm. */
    private static void brownMushroom(Build b, int x, int z, int h) {
        for (int y = 1; y <= h; y++) b.set(x, y, z, "mushroom_stem");
        b.disc(x, z, h + 1, 3.4, Build.of("brown_mushroom_block"));
        b.set(x, h + 1, z, "brown_mushroom_block");
    }
}
