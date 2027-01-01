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
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Nebelhafen: Das Geisterschiff feuert Kanonensalven in Bahnen von Nord nach Süd. */
final class Breitseite extends Mechanic {
    private static final Color GHOST = Color.fromRGB(110, 230, 190);
    private static final int LANES = 5, WIDTH = 5, SALVOS = 3, AIM = 44, PAUSE = 70;
    private static final double FROM = -14, LENGTH = 28;

    private int next;
    private int salvo;
    private int safe;

    Breitseite(Mechanics m, MissionRun run, Location center) {
        super(m, run, center);
    }

    @Override
    void begin() {
        next = delay(12);
        salvo = 0;
    }

    @Override
    void tick() {
        next -= STEP;
        boolean soon = salvo > 0 || next < 60;
        bar(salvo > 0 ? "<aqua>Breitseite " + salvo + "/" + SALVOS + "! <gray>Raus aus den markierten Bahnen"
                        : soon ? "<aqua>Das Geisterschiff legt an!" : "<gray>Geisterschiff <dark_gray>· irgendwo im Nebel",
                salvo > 0 ? 1 : 1 - next / (double) delay(22), soon ? BossBar.Color.GREEN : BossBar.Color.WHITE);
        if (salvo == 0 && next == 58) {
            say("<aqua>Das Geisterschiff legt an! <gray>Achte auf die Bahnen");
            sound(Sound.BLOCK_BELL_USE, 1f, 0.6f);
        }
        if (next > 0) return;
        if (salvo >= SALVOS) {
            salvo = 0;
            next = delay(22);
            return;
        }
        salvo++;
        next = PAUSE;
        fire();
    }

    private void fire() {
        List<Player> ps = players();
        if (ps.isEmpty()) return;
        // Bahnen dort, wo die Spieler stehen: Mitte ist der erste, höchstens bis zum Rand der Anlage
        Location ref = ps.get(rnd().nextInt(ps.size())).getLocation();
        double cx = Math.max(-16, Math.min(16, ref.getX() - center.getX())), cz = Math.max(-12, Math.min(12, ref.getZ() - center.getZ()));
        int old = safe;
        while (safe == old) safe = rnd().nextInt(LANES);
        int safe2 = (safe + 2) % LANES; // zwei von fünf Bahnen bleiben frei
        sound(Sound.ENTITY_BREEZE_CHARGE, 1f, 0.6f);
        for (int i = 0; i < LANES; i++) {
            if (i == safe || i == safe2) continue;
            Location start = at(cx + (i - LANES / 2) * WIDTH, cz + FROM);
            aim(start);
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (active) shot(start);
            }, AIM);
        }
    }

    private void aim(Location start) {
        Vector south = new Vector(0, 0, 1);
        double half = WIDTH / 2.0 - 0.3;
        for (double side : new double[]{-half, half}) {
            Fx.telegraphLine(plugin, start.clone().add(side, 0, 0), south, LENGTH, AIM, GHOST, () -> active, () -> {});
        }
    }

    private void shot(Location start) {
        sound(start, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 0.6f);
        start.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, start.clone().add(0, 1.2, 0), 12, 0.6, 0.4, 0.3, 0.02);
        Set<UUID> hit = new HashSet<>();
        Fx.lob(plugin, start.clone().add(0, 0.9, 0), start.clone().add(0, 0.9, LENGTH), Material.COAL_BLOCK, 16, 0, () -> active, () -> {});
        for (int t = 2; t <= 16; t += 2) {
            double from = LENGTH * (t - 2) / 16, to = LENGTH * t / 16;
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (!active) return;
                Fx.dust(start.clone().add(0, 1.1, to), GHOST, 1.8f, 8, 0.3);
                for (Player p : players()) {
                    if (inside(p, start, from, to) && hit.add(p.getUniqueId())) {
                        hurt(p, 4.5);
                        p.setVelocity(new Vector(0, 0.35, 0.8));
                    }
                }
                for (LivingEntity e : mobs()) {
                    if (!inside(e, start, from, to) || !hit.add(e.getUniqueId())) continue;
                    hurt(e, 0.3);
                    if (!boss(e)) e.setVelocity(new Vector(0, 0.35, 0.8));
                }
            }, t);
        }
    }

    private static boolean inside(Entity e, Location start, double from, double to) {
        double dx = e.getLocation().getX() - start.getX(), dz = e.getLocation().getZ() - start.getZ();
        return Math.abs(dx) <= WIDTH / 2.0 - 0.3 && dz >= from - 1 && dz <= to + 1 && Math.abs(e.getLocation().getY() - start.getY()) < 3.5;
    }
}
