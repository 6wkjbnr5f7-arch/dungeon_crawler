package de.dungeoncrawler.mission.mechanic;

import de.dungeoncrawler.boss.Fx;
import de.dungeoncrawler.mission.MissionRun;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.List;

/** Gezeitentempel: Der Saal läuft voll und wieder leer. Nur Luftblöcke werden zu Wasser und danach wieder zu Luft. */
final class Flut extends Mechanic {
    private static final Color PEARL = Color.fromRGB(190, 240, 255);
    private static final int WARN = 80, HIGH = 280;
    /** Halbe Kantenlänge des Tempelsaals im Bauplan Flutsaal. */
    private static final int HALL = 15;

    private final BlockData water = Material.WATER.createBlockData();
    private final BlockData air = Material.AIR.createBlockData();
    private final boolean hall;
    private final List<Block> wet = new ArrayList<>();
    private int next;
    private int high;
    /** Radius, bis zu dem das Wasser gerade steht. */
    private int level;
    private Location pearl;
    private BlockDisplay shell;

    Flut(Mechanics m, MissionRun run, Location center) {
        super(m, run, center);
        var p = plugin.structures().placed(run.def.id());
        hall = p != null && plugin.structures().uses(run.def) && p.design().equals("flutsaal");
        if (hall) dryOut();
    }

    /** Nach einem Absturz mitten in der Flut kann noch Wasser im Saal stehen. */
    private void dryOut() {
        for (int x = -HALL; x <= HALL; x++)
            for (int z = -HALL; z <= HALL; z++)
                for (int y = 0; y <= 1; y++) {
                    if (altar(x, z)) continue;
                    Block b = center.getBlock().getRelative(x, y, z);
                    if (b.getType() == Material.WATER) b.setBlockData(air, false);
                }
    }

    /** Das Becken auf dem Altar gehört zum Bauplan. */
    private static boolean altar(int x, int z) {
        return Math.abs(x) <= 3 && z <= -13;
    }

    boolean contains(Block b) {
        if (!hall || !b.getWorld().equals(center.getWorld())) return false;
        int dy = b.getY() - center.getBlockY();
        return Math.abs(b.getX() - center.getBlockX()) <= HALL + 1 && Math.abs(b.getZ() - center.getBlockZ()) <= HALL + 1 && dy >= 0 && dy <= 2;
    }

    @Override
    void begin() {
        next = delay(14);
        high = 0;
    }

    @Override
    void tick() {
        if (high <= 0) {
            next -= STEP;
            boolean soon = next <= WARN;
            if (next == WARN || next == WARN - 1) {
                say("<aqua>Das Meer kommt zurück!");
                sound(Sound.AMBIENT_UNDERWATER_ENTER, 1f, 0.6f);
            }
            if (soon && next % 8 == 0) for (Player p : players()) p.spawnParticle(Particle.DRIPPING_WATER, p.getLocation().add(0, 3, 0), 20, 4, 0.5, 4, 0);
            bar(soon ? "<aqua>Die Flut kommt!" : "<gray>Gezeiten <dark_gray>· noch ist Ebbe", 1 - next / (double) delay(26),
                    soon ? BossBar.Color.BLUE : BossBar.Color.WHITE);
            if (next <= 0) {
                high = HIGH;
                level = 0;
                pearl = randomSpot(4, 11).add(0, 0.6, 0);
                shell = prop(pearl, Material.PEARLESCENT_FROGLIGHT, 0.6f, 0.6f, 0.6f);
                sound(Sound.ENTITY_GENERIC_SPLASH, 1f, 0.5f);
            }
            return;
        }
        high -= STEP;
        bar("<aqua>Flut! <gray>Gegner sind im Wasser gefährlicher", high / (double) HIGH, BossBar.Color.BLUE);
        if (hall && level <= HALL * 2 + 2) rise();
        if (high % 20 == 0) for (Player p : players()) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, 60, 0, false, false));
            if (!hall) p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 0, false, false));
        }
        if (pearl != null) {
            if (high % 10 == 0) {
                circle(pearl, 1.3, PEARL);
                for (int y = 1; y <= 6; y++) Fx.dust(pearl.clone().add(0, y * 0.8, 0), PEARL, 1.2f, 1, 0.05);
            }
            for (Player p : players()) {
                if (!near(p, pearl, 1.7)) continue;
                mechanics.empower(p, 240);
                p.addPotionEffect(new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 240, 0));
                p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 240, 1));
                say("<aqua>" + p.getName() + " hat die Perle! <gray>schneller und +25 % Schaden");
                sound(pearl, Sound.BLOCK_CONDUIT_ACTIVATE, 1f, 1.4f);
                remove(shell);
                shell = null;
                pearl = null;
                break;
            }
        }
        if (high <= 0) ebb();
    }

    /** Das Wasser breitet sich von der Mitte aus, erst die untere, dann die obere Schicht. */
    private void rise() {
        for (int y = 0; y <= 1; y++) {
            int r = y == 0 ? level : level - HALL / 2;
            if (r < 0 || r > HALL) continue;
            for (int x = -r; x <= r; x++)
                for (int z = -r; z <= r; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != r || altar(x, z)) continue;
                    Block b = center.getBlock().getRelative(x, y, z);
                    if (b.getType() != Material.AIR) continue;
                    b.setBlockData(water, false);
                    wet.add(b);
                }
        }
        level++;
    }

    private void ebb() {
        drain();
        remove(shell);
        shell = null;
        pearl = null;
        next = delay(26);
        say("<gold>Ebbe! <gray>Gestrandete Gegner sind kurz geschwächt");
        sound(Sound.ITEM_BUCKET_FILL, 1f, 0.5f);
        for (LivingEntity e : mobs()) {
            mechanics.weaken(e, 120);
            e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 120, boss(e) ? 0 : 1));
        }
    }

    private void drain() {
        for (Block b : wet) if (b.getType() == Material.WATER) b.setBlockData(air, false);
        wet.clear();
    }

    @Override
    double incoming(Player p) {
        return high > 0 && (!hall || p.isInWater()) ? 1.2 : 1;
    }

    @Override
    void pause() {
        drain();
        high = 0;
        pearl = null;
        shell = null;
    }
}
