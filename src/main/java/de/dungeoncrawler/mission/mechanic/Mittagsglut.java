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
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

/** Sonnengrab: Zur Mittagszeit verbrennt die Sonne alles unter freiem Himmel. */
final class Mittagsglut extends Mechanic {
    private static final Color SUN = Color.fromRGB(255, 200, 50);
    private static final int WARN = 110, NOON = 170;

    private int next;
    private int noon;

    Mittagsglut(Mechanics m, MissionRun run, Location center) {
        super(m, run, center);
    }

    @Override
    void begin() {
        next = delay(14);
        noon = 0;
    }

    @Override
    void tick() {
        if (noon <= 0) {
            next -= STEP;
            boolean soon = next <= WARN;
            if (next == WARN || next == WARN - 1) {
                say("<gold>Gleich ist Mittag! <gray>Such Schatten unter einem Dach");
                sound(Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.4f);
            }
            if (soon && next % 10 == 0) for (Player p : players()) hint(p);
            bar(soon ? "<gold>Die Sonne steigt! <gray>Ab in den Schatten" : "<gray>Mittagsglut <dark_gray>· noch ist es mild",
                    1 - next / (double) delay(24), soon ? BossBar.Color.YELLOW : BossBar.Color.WHITE);
            if (next <= 0) {
                noon = NOON;
                sound(Sound.ITEM_FIRECHARGE_USE, 1f, 0.5f);
            }
            return;
        }
        noon -= STEP;
        for (Player p : players()) {
            boolean sunny = sunny(p);
            bar(p, sunny ? "<red>Mittagsglut! <gray>Du stehst in der Sonne" : "<gold>Mittagsglut <green>· du bist im Schatten",
                    noon / (double) NOON, sunny ? BossBar.Color.RED : BossBar.Color.GREEN);
            if (noon % 10 == 0) hint(p);
            if (sunny && noon % 20 == 0) {
                hurt(p, 2);
                sound(p.getLocation(), Sound.ENTITY_PLAYER_HURT_ON_FIRE, 0.5f, 1.2f);
            }
        }
        if (noon % 20 == 0) for (LivingEntity e : mobs()) {
            if (!sunny(e)) continue;
            e.getWorld().spawnParticle(Particle.FLAME, e.getLocation().add(0, 1, 0), 8, 0.3, 0.6, 0.3, 0.02);
            hurt(e, 0.06);
        }
        if (noon <= 0) {
            next = delay(24);
            say("<gray>Die Sonne zieht weiter.");
        }
    }

    /** Strahl über dem Kopf, solange man in der Sonne steht. */
    private void hint(Player p) {
        if (!sunny(p)) return;
        for (double y = 2.4; y <= 6; y += 0.6) Fx.dust(p.getLocation().add(0, y, 0), SUN, 1.2f, 1, 0.1);
    }

    private static boolean sunny(LivingEntity e) {
        Block b = e.getLocation().getBlock();
        for (int y = 1; y <= 16; y++) {
            Block o = b.getRelative(0, y, 0);
            if (!o.isPassable() && o.getType() != Material.BARRIER && o.getType() != Material.LIGHT) return false;
        }
        return true;
    }
}
