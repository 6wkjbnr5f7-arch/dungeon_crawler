package de.dungeoncrawler.mission.mechanic;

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
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** Sumpfwacht: Das Wachfeuer muss am Brennen gehalten werden. */
final class Wachfeuer extends Mechanic {
    private static final Color WARM = Color.fromRGB(255, 160, 60);
    private static final Color DARK = Color.fromRGB(70, 90, 80);
    private static final double FEED = 3.2, GLOW = 8;

    private double fuel = 100;
    private boolean out;
    private int t;
    private Location at;
    private BlockDisplay flame;

    Wachfeuer(Mechanics m, MissionRun run, Location center) {
        super(m, run, center);
    }

    @Override
    void begin() {
        at = spot(0, 1);
        fuel = Math.max(fuel, 70);
        out = false;
        prop(at, Material.BLACKSTONE, 1.8f, 0.2f, 1.8f);
        prop(at.clone().add(0, 0.2, 0), Material.DARK_OAK_LOG, 1.5f, 0.3f, 0.35f);
        prop(at.clone().add(0, 0.2, 0), Material.OAK_LOG, 0.35f, 0.3f, 1.5f);
        flame = prop(at.clone().add(0, 0.4, 0), Material.CAMPFIRE, 1.6f, 1.6f, 1.6f);
    }

    @Override
    void tick() {
        t += STEP;
        int near = 0;
        for (Player p : players()) if (near(p, at, FEED)) near++;
        fuel += near > 0 ? STEP * 0.55 * Math.min(2, near) : -STEP * 100 / (double) delay(45);
        fuel = Math.max(0, Math.min(100, fuel));
        if (!out && fuel <= 0) {
            out = true;
            remove(flame);
            flame = null;
            say("<red>Das Wachfeuer ist erloschen! <gray>Stell dich daneben, um es zu entfachen");
            sound(Sound.BLOCK_FIRE_EXTINGUISH, 1f, 0.5f);
            sound(Sound.ENTITY_WARDEN_NEARBY_CLOSE, 1f, 0.8f);
        } else if (out && fuel >= 35) {
            out = false;
            flame = prop(at.clone().add(0, 0.4, 0), Material.CAMPFIRE, 1.6f, 1.6f, 1.6f);
            say("<gold>Das Wachfeuer brennt wieder!");
            sound(Sound.ITEM_FIRECHARGE_USE, 1f, 0.8f);
        }
        boolean bright = !out && fuel >= 50;
        if (t % 10 == 0) {
            circle(at, FEED, out ? DARK : WARM);
            if (bright) circle(at, GLOW, WARM);
            if (!out) at.getWorld().spawnParticle(Particle.FLAME, at.clone().add(0, 1, 0), (int) (fuel / 8), 0.3, 0.5, 0.3, 0.01);
            else at.getWorld().spawnParticle(Particle.SMOKE, at.clone().add(0, 0.6, 0), 8, 0.3, 0.3, 0.3, 0.01);
            if (flame != null) {
                float s = (float) (0.7 + fuel / 100);
                resize(flame, s, s, s, 8);
            }
        }
        if (t % 20 == 0) {
            for (Player p : players()) {
                if (bright && near(p, at, GLOW)) heal(p, 0.01);
                if (out) p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 60, 0, false, false));
            }
            if (out) for (LivingEntity e : mobs()) e.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 40, 0, false, false));
        }
        bar(out ? "<red>Wachfeuer erloschen <gray>· Gegner sind schneller und stärker"
                        : bright ? "<gold>Wachfeuer <gray>· heilt und stärkt in seinem Licht" : "<yellow>Das Wachfeuer wird schwach",
                fuel / 100, out ? BossBar.Color.RED : bright ? BossBar.Color.GREEN : BossBar.Color.YELLOW);
    }

    @Override
    double outgoing(Player p, LivingEntity target) {
        return !out && fuel >= 50 && near(p, at, GLOW) ? 1.15 : 1;
    }

    @Override
    double incoming(Player p) {
        return out ? 1.3 : 1;
    }
}
