package de.dungeoncrawler.mission.mechanic;

import de.dungeoncrawler.boss.Fx;
import de.dungeoncrawler.core.Keys;
import de.dungeoncrawler.mission.MissionRun;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Vergessene Gruft: Seelen einsammeln, sonst stehen sie wieder auf. */
final class RuheloseSeelen extends Mechanic {
    private static final Color SOUL = Color.fromRGB(90, 220, 230);
    private static final int NEED = 8, LIFE = 180, MAX_RISEN = 5;

    private static final class Soul {
        Location at;
        BlockDisplay lamp;
        int left = LIFE;
    }

    private final List<Soul> souls = new ArrayList<>();
    private final Set<UUID> risen = new HashSet<>();
    private int count;

    RuheloseSeelen(Mechanics m, MissionRun run, Location center) {
        super(m, run, center);
    }

    @Override
    void begin() {
        souls.clear();
        risen.clear();
    }

    @Override
    void onMobDeath(LivingEntity mob) {
        if (boss(mob) || risen.remove(mob.getUniqueId()) || Keys.str(mob, Keys.NOLOOT) != null) return;
        Soul s = new Soul();
        s.at = mob.getLocation();
        s.lamp = prop(s.at.clone().add(0, 0.6, 0), Material.SOUL_LANTERN, 1, 1, 1);
        souls.add(s);
        sound(s.at, Sound.PARTICLE_SOUL_ESCAPE, 1.5f, 1f);
    }

    @Override
    void tick() {
        for (Soul s : new ArrayList<>(souls)) {
            s.left -= STEP;
            if (s.left % 10 == 0) {
                s.at.getWorld().spawnParticle(Particle.SOUL, s.at.clone().add(0, 0.8, 0), 2, 0.2, 0.3, 0.2, 0.01);
                if (s.left < 60) circle(s.at, 1.3, Fx.RED);
                else circle(s.at, 1.3, SOUL);
                s.lamp.teleport(s.at.clone().add(0, 0.6 + 0.25 * Math.sin(s.left / 12.0), 0));
            }
            Player taker = null;
            for (Player p : players()) if (near(p, s.at, 1.6)) taker = p;
            if (taker != null) {
                remove(s.lamp);
                souls.remove(s);
                heal(taker, 0.03);
                sound(s.at, Sound.BLOCK_SOUL_SAND_BREAK, 1f, 1.4f);
                sound(s.at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 0.7f + count * 0.1f);
                if (++count >= NEED) storm();
            } else if (s.left <= 0) {
                remove(s.lamp);
                souls.remove(s);
                rise(s.at);
            }
        }
        bar("<aqua>Ruhelose Seelen <white>" + count + "/" + NEED + " <gray>· einsammeln, bevor sie aufstehen",
                count / (double) NEED, BossBar.Color.BLUE);
    }

    private void storm() {
        count = 0;
        say("<aqua>Seelensturm!");
        sound(Sound.ENTITY_WITHER_SHOOT, 0.8f, 0.6f);
        for (LivingEntity e : mobs()) {
            e.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, e.getLocation().add(0, 1, 0), 25, 0.4, 0.8, 0.4, 0.04);
            hurt(e, 0.4);
            mechanics.stun(e, 50);
        }
    }

    private void rise(Location l) {
        risen.removeIf(id -> !run.mobs.contains(id));
        if (risen.size() >= MAX_RISEN) return;
        LivingEntity e = plugin.missions().spawnExtra(run, "SKELETON", l, 0.5);
        if (e == null) return;
        risen.add(e.getUniqueId());
        sound(l, Sound.ENTITY_SKELETON_AMBIENT, 1f, 0.6f);
        l.getWorld().spawnParticle(Particle.SOUL, l.clone().add(0, 0.5, 0), 20, 0.4, 0.6, 0.4, 0.03);
    }

    @Override
    void pause() {
        souls.clear();
        risen.clear();
    }
}
