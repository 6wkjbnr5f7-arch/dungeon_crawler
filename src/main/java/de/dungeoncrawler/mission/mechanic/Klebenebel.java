package de.dungeoncrawler.mission.mechanic;

import de.dungeoncrawler.boss.Fx;
import de.dungeoncrawler.mission.MissionRun;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Nebelforst: Im Nebel klebt fest, wer stehen bleibt; Laternenlicht schützt. */
final class Klebenebel extends Mechanic {
    private static final Color LIGHT = Color.fromRGB(255, 215, 130);
    private static final Color FOG = Color.fromRGB(205, 210, 215);
    private static final int WARN = 70;
    private static final double R = 3.5;

    private int next;
    private int fog;
    private final List<Location> lamps = new ArrayList<>();
    private final Map<UUID, Location> last = new HashMap<>();
    private final Map<UUID, Integer> still = new HashMap<>();

    Klebenebel(Mechanics m, MissionRun run, Location center) {
        super(m, run, center);
    }

    @Override
    void begin() {
        next = delay(12);
        fog = 0;
        for (int[] xz : new int[][]{{-8, 2}, {8, 2}, {0, -10}}) {
            Location l = spot(xz[0], xz[1]);
            lamps.add(l);
            prop(l, Material.DARK_OAK_LOG, 0.2f, 1.6f, 0.2f);
            prop(l.clone().add(0, 1.6, 0), Material.LANTERN, 1.2f, 1.2f, 1.2f);
        }
    }

    @Override
    void tick() {
        if (fog <= 0) {
            next -= STEP;
            boolean soon = next < WARN;
            bar(soon ? "<yellow>Nebel zieht auf! <gray>Bleib in Bewegung" : "<gray>Klebriger Nebel <dark_gray>· noch ist die Sicht klar",
                    1 - next / (double) delay(24), soon ? BossBar.Color.YELLOW : BossBar.Color.WHITE);
            if (next == WARN - 2) sound(Sound.ENTITY_SPIDER_AMBIENT, 1f, 0.5f);
            if (next <= 0) {
                fog = 240;
                last.clear();
                still.clear();
                say("<white>Der Nebel ist da! <gray>Nicht stehen bleiben");
                sound(Sound.ENTITY_PHANTOM_AMBIENT, 1f, 0.5f);
            }
            return;
        }
        fog -= STEP;
        bar("<white>Klebriger Nebel <gray>· bleib in Bewegung oder am Licht", fog / 240.0, BossBar.Color.PURPLE);
        for (Location l : lamps) if (fog % 10 == 0) circle(l, R, LIGHT);
        for (Player p : players()) {
            if (fog % 6 == 0) p.spawnParticle(Particle.CLOUD, p.getLocation().add(0, 1, 0), 10, 5, 1, 5, 0.01);
            UUID id = p.getUniqueId();
            Location was = last.put(id, p.getLocation());
            if (lit(p)) {
                still.remove(id);
                continue;
            }
            if (fog % 20 == 0) p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 50, 0, false, false));
            double moved = was == null || !was.getWorld().equals(p.getWorld()) ? 1 : Math.hypot(was.getX() - p.getX(), was.getZ() - p.getZ());
            int s = Math.max(-40, still.getOrDefault(id, 0) + (moved < 0.12 ? STEP : -3 * STEP));
            if (s < 0 && moved >= 0.12) s = Math.max(s, 0);
            if (s >= 24) {
                web(p);
                s = -40; // kurz Ruhe nach dem Festkleben
            }
            still.put(id, s);
        }
        for (LivingEntity e : mobs()) {
            if (lit(e)) {
                mechanics.weaken(e, 10);
                if (fog % 10 == 0) Fx.dust(e.getLocation().add(0, 1, 0), LIGHT, 1.2f, 4, 0.3);
            }
        }
        if (fog <= 0) next = delay(24);
    }

    private boolean lit(Entity e) {
        for (Location l : lamps) if (near(e, l, R)) return true;
        return false;
    }

    private void web(Player p) {
        hurt(p, 1.5);
        p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 4));
        Fx.growBlock(plugin, p.getLocation(), Material.COBWEB, 1.4f, 1.4f, 1.4f, 40, false);
        Fx.dust(p.getLocation().add(0, 1, 0), FOG, 1.5f, 15, 0.4);
        sound(p.getLocation(), Sound.BLOCK_COBWEB_PLACE, 1f, 0.7f);
    }

    @Override
    void pause() {
        lamps.clear();
        last.clear();
        still.clear();
    }

    @Override
    void leave(Player p) {
        last.remove(p.getUniqueId());
        still.remove(p.getUniqueId());
    }
}
