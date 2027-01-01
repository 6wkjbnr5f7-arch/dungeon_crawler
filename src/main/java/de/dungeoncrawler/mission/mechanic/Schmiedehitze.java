package de.dungeoncrawler.mission.mechanic;

import de.dungeoncrawler.mission.MissionRun;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Glutschlund: Hitze steigt, macht stark und verbrennt am Ende; Wasserbecken kühlen. */
final class Schmiedehitze extends Mechanic {
    private static final Color COOL = Color.fromRGB(90, 180, 255);
    private static final double R = 2.6, GLOWING = 60;

    private final Map<UUID, Double> heat = new HashMap<>();
    private final List<Location> basins = new ArrayList<>();
    private int t;

    Schmiedehitze(Mechanics m, MissionRun run, Location center) {
        super(m, run, center);
    }

    @Override
    void begin() {
        for (int[] xz : new int[][]{{-5, 0}, {0, -14}, {6, 12}}) {
            Location l = spot(xz[0], xz[1]);
            basins.add(l);
            prop(l, Material.POLISHED_BLACKSTONE_BRICKS, 1.7f, 0.35f, 1.7f);
            prop(l.clone().add(0, 0.3, 0), Material.BLUE_STAINED_GLASS, 1.4f, 0.12f, 1.4f);
        }
    }

    @Override
    void tick() {
        t += STEP;
        for (Location l : basins) {
            if (t % 10 != 0) break;
            circle(l, R, COOL);
            l.getWorld().spawnParticle(Particle.SPLASH, l.clone().add(0, 0.5, 0), 5, 0.4, 0.1, 0.4, 0);
        }
        for (Player p : players()) {
            double h = heat.getOrDefault(p.getUniqueId(), 0.0);
            boolean cooling = false;
            for (Location l : basins) if (near(p, l, R)) cooling = true;
            h += cooling ? -STEP * 1.6 : STEP * 100 / (double) delay(40);
            h = Math.max(0, Math.min(100, h));
            heat.put(p.getUniqueId(), h);
            if (cooling && h > 0 && t % 6 == 0) {
                p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation().add(0, 1, 0), 4, 0.3, 0.5, 0.3, 0.02);
                sound(p.getLocation(), Sound.BLOCK_FIRE_EXTINGUISH, 0.3f, 1.6f);
            }
            if (h >= GLOWING && t % 6 == 0) p.getWorld().spawnParticle(Particle.FLAME, p.getLocation().add(0, 0.8, 0), 2, 0.3, 0.5, 0.3, 0.01);
            if (h >= 100 && t % 20 == 0) {
                hurt(p, 1.8);
                p.getWorld().spawnParticle(Particle.LAVA, p.getLocation().add(0, 1, 0), 5, 0.3, 0.4, 0.3, 0);
                sound(p.getLocation(), Sound.ENTITY_PLAYER_HURT_ON_FIRE, 0.6f, 1f);
            }
            String pct = (int) h + " %";
            if (h >= 100) bar(p, "<red>Du verbrennst! <gray>Ab ins Becken", 1, BossBar.Color.RED);
            else if (h >= GLOWING) bar(p, "<gold>Weißglut <white>" + pct + " <gray>· +30 % Schaden, Treffer entzünden", h / 100, BossBar.Color.YELLOW);
            else bar(p, "<gray>Schmiedehitze <white>" + pct, h / 100, BossBar.Color.WHITE);
        }
    }

    @Override
    double outgoing(Player p, LivingEntity target) {
        if (heat.getOrDefault(p.getUniqueId(), 0.0) < GLOWING) return 1;
        target.setFireTicks(Math.max(target.getFireTicks(), 60));
        return 1.3;
    }

    @Override
    void pause() {
        basins.clear();
        heat.replaceAll((id, h) -> h / 2); // zwischen den Wellen kühlt es ab
    }

    @Override
    void leave(Player p) {
        heat.remove(p.getUniqueId());
    }
}
