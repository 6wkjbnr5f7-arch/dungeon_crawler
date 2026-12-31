package de.dungeoncrawler.mission.mechanic;

import de.dungeoncrawler.boss.Fx;
import de.dungeoncrawler.combat.CombatListener;
import de.dungeoncrawler.mission.MissionRun;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Verfallene Mine: Steinschlag an markierten Stellen, trifft Spieler und Gegner. */
final class Einsturz extends Mechanic {
    private static final double R = 2.4;

    private int next;

    Einsturz(Mechanics m, MissionRun run, Location center) {
        super(m, run, center);
    }

    @Override
    void begin() {
        next = delay(10);
    }

    @Override
    void tick() {
        next -= STEP;
        bar(next < 60 ? "<red>Die Decke knirscht ..." : "<gold>Einsturzgefahr <gray>· Brocken treffen auch Gegner",
                1 - next / (double) delay(16), next < 60 ? BossBar.Color.RED : BossBar.Color.WHITE);
        if (next < 60 && next % 10 == 0) {
            for (Player p : players()) {
                Location l = p.getLocation().add(rnd().nextDouble(-3, 3), 4, rnd().nextDouble(-3, 3));
                l.getWorld().spawnParticle(Particle.FALLING_DUST, l, 6, 1, 0.3, 1, 0, Material.GRAVEL.createBlockData());
            }
            sound(Sound.BLOCK_GRAVEL_BREAK, 0.7f, 0.5f);
        }
        if (next > 0) return;
        next = delay(16);
        List<Location> hits = new ArrayList<>();
        for (Player p : players()) hits.add(p.getLocation());
        List<LivingEntity> mobs = mobs();
        Collections.shuffle(mobs);
        for (int i = 0; i < Math.min(2, mobs.size()); i++) hits.add(mobs.get(i).getLocation());
        for (int i = 0; i < 3; i++) hits.add(randomSpot(2, 13));
        for (Location l : hits) fall(l);
        sound(Sound.ENTITY_IRON_GOLEM_DAMAGE, 0.8f, 0.5f);
    }

    private void fall(Location l) {
        Material rock = rnd().nextBoolean() ? Material.STONE : Material.DEEPSLATE_TILES;
        Fx.telegraphCircle(plugin, l, R, 34, Fx.ORANGE, () -> active, () -> {});
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!active) return;
            Fx.lob(plugin, l.clone().add(0, 7, 0), l, rock, 10, 0, () -> active, () -> impact(l, rock));
        }, 24L);
    }

    private void impact(Location l, Material rock) {
        l.getWorld().spawnParticle(Particle.BLOCK, l.clone().add(0, 0.4, 0), 40, 1.1, 0.4, 1.1, 0, rock.createBlockData());
        sound(l, Sound.ENTITY_GENERIC_EXPLODE, 0.5f, 0.7f);
        for (Player p : players()) if (near(p, l, R)) hurt(p, 4);
        for (LivingEntity e : mobs()) {
            if (!near(e, l, R)) continue;
            hurt(e, 0.35);
            mechanics.stun(e, 30);
        }
        if (rnd().nextInt(4) == 0) {
            CombatListener.dropCrystals(l.clone().add(0, 0.5, 0), 1); // im Brocken steckte Erz
        }
    }
}
