package de.dungeoncrawler.mission.mechanic;

import de.dungeoncrawler.boss.Fx;
import de.dungeoncrawler.mission.MissionRun;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** Verlassener Hof: goldene Garben wachsen, Spieler und Gegner laufen um die Wette. */
final class Erntegaben extends Mechanic {
    private static final Color GOLD = Color.fromRGB(255, 205, 60);
    private static final int LIFE = 300;

    private int next;
    private int left;
    private Location at;
    private BlockDisplay straw, band;
    private LivingEntity rival;

    Erntegaben(Mechanics m, MissionRun run, Location center) {
        super(m, run, center);
    }

    @Override
    void begin() {
        at = null;
        next = delay(8);
    }

    @Override
    void tick() {
        if (at == null) {
            next -= STEP;
            bar("<gold>Erntegaben <gray>· nächste Garbe wächst", 1 - next / (double) delay(18), BossBar.Color.WHITE);
            if (next <= 0) grow();
            return;
        }
        left -= STEP;
        bar("<gold>Goldene Garbe! <gray>Hol sie vor den Gegnern", left / (double) LIFE, BossBar.Color.YELLOW);
        if (left % 10 == 0) {
            circle(at, 1.4, GOLD);
            for (int y = 2; y <= 8; y++) Fx.dust(at.clone().add(0, y, 0), GOLD, 1.3f, 1, 0.05);
            chase();
        }
        for (Player p : players()) {
            if (!near(p, at, 1.5)) continue;
            for (Player o : players()) heal(o, o == p ? 0.2 : 0.1);
            mechanics.empower(p, 200);
            say("<gold>" + p.getName() + " hat die Garbe geerntet! <gray>+25 % Schaden für 10 s");
            sound(at, Sound.BLOCK_CROP_BREAK, 1f, 1f);
            sound(at, Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.6f);
            at.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, at.clone().add(0, 1, 0), 20, 0.6, 0.6, 0.6, 0);
            clear();
            return;
        }
        for (LivingEntity e : mobs()) {
            if (left > LIFE - 40 || !near(e, at, 1.5)) continue; // kurzer Vorsprung für die Spieler
            var max = e.getAttribute(Attribute.MAX_HEALTH);
            if (max != null) e.setHealth(Math.min(max.getValue(), e.getHealth() + max.getValue() * (boss(e) ? 0.05 : 1)));
            e.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 200, 1));
            e.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 200, 0));
            say("<red>Ein Gegner hat die Garbe gefressen!");
            sound(at, Sound.ENTITY_GENERIC_EAT, 1f, 0.6f);
            clear();
            return;
        }
        if (left <= 0) clear();
    }

    private void grow() {
        at = randomSpot(3, 12);
        left = LIFE;
        straw = prop(at, Material.YELLOW_WOOL, 0.8f, 0.05f, 0.8f);
        band = prop(at.clone().add(0, 0.45, 0), Material.RAW_GOLD_BLOCK, 0.9f, 0.05f, 0.9f);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (straw != null) resize(straw, 0.8f, 1.2f, 0.8f, 15);
            if (band != null) resize(band, 0.9f, 0.2f, 0.9f, 15);
        }, 2L);
        rival = null;
        for (LivingEntity e : mobs()) {
            if (boss(e) || !(e instanceof Mob)) continue;
            if (rival == null || e.getLocation().distanceSquared(at) < rival.getLocation().distanceSquared(at)) rival = e;
        }
        say("<gold>Eine goldene Garbe wächst!");
        sound(at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 2f, 1.2f);
    }

    /** Ein Gegner lässt vom Kampf ab und läuft zur Garbe. */
    private void chase() {
        if (rival instanceof Mob m && m.isValid()) m.getPathfinder().moveTo(at, 1.15);
    }

    private void clear() {
        remove(straw, band);
        straw = band = null;
        at = null;
        next = delay(18);
    }
}
