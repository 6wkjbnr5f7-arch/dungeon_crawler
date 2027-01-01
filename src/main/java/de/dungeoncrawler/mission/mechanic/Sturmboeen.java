package de.dungeoncrawler.mission.mechanic;

import de.dungeoncrawler.boss.Fx;
import de.dungeoncrawler.mission.MissionRun;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/** Sturmspitze: Böen schieben alle vor sich her, danach schlagen Blitze ein. */
final class Sturmboeen extends Mechanic {
    private static final Color WIND = Color.fromRGB(225, 240, 250);
    private static final Color BOLT = Color.fromRGB(150, 210, 255);
    private static final int WARN = 60, GUST = 80;
    private static final String[] NAMES = {"Osten", "Südosten", "Süden", "Südwesten", "Westen", "Nordwesten", "Norden", "Nordosten"};

    private int next;
    private int gust;
    private Vector dir;
    private String to;

    Sturmboeen(Mechanics m, MissionRun run, Location center) {
        super(m, run, center);
    }

    @Override
    void begin() {
        next = delay(10);
        gust = 0;
        dir = null;
    }

    @Override
    void tick() {
        if (gust <= 0) {
            next -= STEP;
            if (next <= WARN && dir == null) {
                int i = rnd().nextInt(8);
                dir = new Vector(Math.cos(i * Math.PI / 4), 0, Math.sin(i * Math.PI / 4));
                to = NAMES[i];
                say("<white>Eine Böe weht gleich nach " + to + "! <gray>Such Windschatten");
                sound(Sound.ITEM_ELYTRA_FLYING, 0.3f, 1.4f);
            }
            if (dir != null && next % 6 == 0) streaks(4);
            bar(dir != null ? "<white>Böe nach " + to + " <gray>· such Windschatten" : "<gray>Sturmböen <dark_gray>· der Wind dreht",
                    1 - next / (double) delay(15), dir != null ? BossBar.Color.YELLOW : BossBar.Color.WHITE);
            if (next <= 0 && dir != null) {
                gust = GUST;
                sound(Sound.ENTITY_BREEZE_WIND_BURST, 1f, 0.6f);
                bolts();
            }
            return;
        }
        gust -= STEP;
        bar("<white>Sturmböe nach " + to + "!", gust / (double) GUST, BossBar.Color.BLUE);
        if (gust % 4 == 0) {
            streaks(10);
            for (Player p : players()) if (!sheltered(p)) p.setVelocity(p.getVelocity().add(dir.clone().multiply(0.3)));
            for (LivingEntity e : mobs()) if (!boss(e) && !sheltered(e)) e.setVelocity(e.getVelocity().add(dir.clone().multiply(0.22)));
        }
        if (gust <= 0) {
            dir = null;
            next = delay(15);
        }
    }

    /** Steht auf der Windseite dicht davor etwas Festes? */
    private boolean sheltered(LivingEntity e) {
        Location l = e.getLocation().add(0, 1, 0);
        for (double d = 0.8; d <= 3.2; d += 0.6) {
            if (!l.clone().subtract(dir.clone().multiply(d)).getBlock().isPassable()) return true;
        }
        return false;
    }

    private void streaks(int n) {
        for (Player p : players()) {
            for (int i = 0; i < n; i++) {
                Location l = p.getLocation().add(rnd().nextDouble(-6, 6), rnd().nextDouble(0.3, 3), rnd().nextDouble(-6, 6));
                p.spawnParticle(Particle.CLOUD, l, 0, dir.getX(), 0, dir.getZ(), 0.5);
                Fx.dust(l, WIND, 0.8f, 1, 0);
            }
        }
    }

    /** Blitze dort, wohin der Wind die Spieler trägt, dazu bei einem Gegner. */
    private void bolts() {
        List<Location> hits = new ArrayList<>();
        for (Player p : players()) {
            Location l = p.getLocation();
            for (int i = 0; i < 6; i++) { // vor dem ersten Hindernis bleiben
                Location n = l.clone().add(dir);
                if (!n.clone().add(0, 0.6, 0).getBlock().isPassable()) break;
                l = n;
            }
            hits.add(l);
        }
        List<LivingEntity> mobs = mobs();
        for (int i = 0; i < Math.min(2, mobs.size()); i++) hits.add(mobs.get(rnd().nextInt(mobs.size())).getLocation());
        for (Location l : hits) {
            Fx.telegraphCircle(plugin, l, 2.5, GUST - 4, BOLT, () -> active, () -> {
                l.getWorld().strikeLightningEffect(l);
                for (Player p : players()) if (near(p, l, 2.5)) hurt(p, 4);
                for (LivingEntity e : mobs()) {
                    if (!near(e, l, 2.5)) continue;
                    hurt(e, 0.35);
                    mechanics.stun(e, 30);
                }
            });
        }
    }
}
