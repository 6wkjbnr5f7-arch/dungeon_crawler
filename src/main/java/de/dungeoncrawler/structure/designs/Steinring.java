package de.dungeoncrawler.structure.designs;

import de.dungeoncrawler.structure.Build;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

/** Schlichte Kampfarena für eigene Missionen: runder Hof mit Mauer, Fackelsäulen und Startpodest. */
public final class Steinring extends Base {
    private static final int H = 16;

    @Override public String id() { return "steinring"; }
    @Override public String name() { return "Steinring"; }
    @Override public int half() { return H; }
    @Override public int height() { return 10; }
    @Override public BlockData foundation() { return Build.data(Material.STONE); }
    @Override public BlockData skirt() { return Build.data(Material.GRAVEL); }

    @Override
    public Layout build(Build b) {
        b.fill(-H, 0, -H, H, 0, H, b.mix(5, Material.STONE_BRICKS, 2, Material.CRACKED_STONE_BRICKS, 2, Material.MOSSY_STONE_BRICKS, 1, Material.ANDESITE));
        b.disc(0, 0, 0, 4, Build.of("polished_andesite"));
        for (int y = 1; y <= 5; y++) b.ring(0, 0, y, 14.5, 16.2, y == 5 ? Build.of("stone_brick_wall") : b.mix(6, Material.STONE_BRICKS, 2, Material.MOSSY_STONE_BRICKS, 1, Material.CRACKED_STONE_BRICKS));
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2 * i / 8 + Math.PI / 8;
            int x = (int) Math.round(Math.cos(a) * 13), z = (int) Math.round(Math.sin(a) * 13);
            for (int y = 1; y <= 3; y++) b.set(x, y, z, "stone_bricks");
            b.set(x, 4, z, "lantern[hanging=false]");
        }
        b.fill(-2, 1, 10, 2, 1, 13, "polished_andesite");
        b.fill(-2, 1, 9, 2, 1, 9, "polished_andesite_stairs[facing=south]");
        b.lightGrid(3, 4, 12, 13);
        return new Layout(b.loc(0, 2, 11, 180f),
                spawns(b, -9, -6, 9, -6, 0, -10, -10, 3, 10, 3, -5, 0, 5, 0, 0, -4));
    }
}
