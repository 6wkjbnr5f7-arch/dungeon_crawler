package de.dungeoncrawler.mission.mechanic;

import de.dungeoncrawler.boss.Fx;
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
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Pilzgrotte: rote Pilze schleudern Spieler hoch, die Landung trifft Gegner; unbenutzt platzen sie. */
final class Sprungpilze extends Mechanic {
    private static final Color SPORE = Color.fromRGB(225, 80, 60);
    private static final int RIPE = 500, REGROW = 120;

    private static final class Pad {
        Location at;
        BlockDisplay stem, cap;
        int age = -1;
    }

    private final List<Pad> pads = new ArrayList<>();
    /** Spieler im Sprung -> Ticks seit dem Absprung. */
    private final Map<UUID, Integer> jumping = new HashMap<>();

    Sprungpilze(Mechanics m, MissionRun run, Location center) {
        super(m, run, center);
    }

    @Override
    void begin() {
        pads.clear();
        jumping.clear();
        for (int[] xz : new int[][]{{-2, -4}, {5, 2}, {-3, 8}, {-12, -4}}) {
            Pad pad = new Pad();
            pad.at = spot(xz[0], xz[1]);
            pads.add(pad);
            grow(pad, rnd().nextInt(0, 160));
        }
    }

    private void grow(Pad pad, int age) {
        remove(pad.stem, pad.cap);
        pad.stem = prop(pad.at, Material.WHITE_WOOL, 0.6f, 0.25f, 0.6f);
        pad.cap = prop(pad.at.clone().add(0, 0.25, 0), Material.RED_MUSHROOM_BLOCK, 1.4f, 0.25f, 1.4f);
        pad.age = age;
    }

    @Override
    void tick() {
        int oldest = 0;
        for (Pad pad : pads) {
            pad.age += STEP;
            if (pad.age < 0) continue;
            if (pad.stem == null) {
                grow(pad, 0);
                sound(pad.at, Sound.BLOCK_FUNGUS_PLACE, 1f, 0.8f);
            }
            oldest = Math.max(oldest, pad.age);
            boolean over = pad.age > RIPE - 80;
            if (over && pad.age % 10 == 0) {
                circle(pad.at, 3.5, SPORE);
                float s = pad.age % 20 == 0 ? 1.9f : 1.6f;
                resize(pad.cap, s, 0.4f, s, 8);
                sound(pad.at, Sound.ENTITY_CREEPER_PRIMED, 0.4f, 1.6f);
            }
            if (pad.age >= RIPE) {
                burst(pad);
                continue;
            }
            for (Player p : players()) {
                if (jumping.containsKey(p.getUniqueId()) || !near(p, pad.at, 0.95) || p.getLocation().getY() - pad.at.getY() > 1) continue;
                Vector v = p.getLocation().getDirection().setY(0);
                if (v.lengthSquared() > 0.01) v.normalize().multiply(0.55);
                p.setVelocity(v.setY(0.95));
                jumping.put(p.getUniqueId(), 0);
                sound(pad.at, Sound.ENTITY_SLIME_JUMP, 1f, 0.7f);
                pad.at.getWorld().spawnParticle(Particle.CLOUD, pad.at.clone().add(0, 0.4, 0), 12, 0.5, 0.1, 0.5, 0.03);
                wilt(pad);
                break;
            }
        }
        for (Player p : players()) {
            Integer t = jumping.get(p.getUniqueId());
            if (t == null) continue;
            t += STEP;
            jumping.put(p.getUniqueId(), t);
            p.setFallDistance(0);
            Fx.dust(p.getLocation(), SPORE, 1.2f, 2, 0.2);
            if (t >= 10 && grounded(p)) {
                jumping.remove(p.getUniqueId());
                slam(p);
            } else if (t > 80) jumping.remove(p.getUniqueId());
        }
        bar(oldest > RIPE - 80 ? "<red>Ein Pilz ist überreif und platzt gleich!" : "<red>Sprungpilze <gray>· hochspringen, auf Gegner krachen",
                1 - oldest / (double) RIPE, oldest > RIPE - 80 ? BossBar.Color.RED : BossBar.Color.PINK);
    }

    private static boolean grounded(Player p) {
        Location l = p.getLocation();
        return !l.clone().add(0, -0.15, 0).getBlock().isPassable();
    }

    private void slam(Player p) {
        Location l = p.getLocation();
        Fx.ring(l, 3.5, SPORE, 1.4f);
        l.getWorld().spawnParticle(Particle.EXPLOSION, l, 2, 0.5, 0.1, 0.5, 0);
        sound(l, Sound.ENTITY_GENERIC_EXPLODE, 0.6f, 1.4f);
        for (LivingEntity e : mobs()) {
            if (!near(e, l, 3.5)) continue;
            hurt(e, 0.35);
            if (!boss(e)) Fx.knock(e, l, 0.7, 0.35);
        }
    }

    private void burst(Pad pad) {
        Fx.ring(pad.at, 3.5, SPORE, 1.6f);
        pad.at.getWorld().spawnParticle(Particle.SPORE_BLOSSOM_AIR, pad.at.clone().add(0, 1, 0), 60, 1.5, 0.8, 1.5, 0);
        pad.at.getWorld().spawnParticle(Particle.POOF, pad.at.clone().add(0, 0.5, 0), 25, 1.2, 0.4, 1.2, 0.05);
        sound(pad.at, Sound.ENTITY_PUFFER_FISH_BLOW_UP, 1.2f, 0.6f);
        for (Player p : players()) {
            if (!near(p, pad.at, 3.5)) continue;
            hurt(p, 3);
            p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1));
        }
        wilt(pad);
    }

    private void wilt(Pad pad) {
        remove(pad.stem, pad.cap);
        pad.stem = pad.cap = null;
        pad.age = -(int) (REGROW * mechanics.interval());
    }

    @Override
    void pause() {
        jumping.clear();
        pads.clear();
    }

    @Override
    void leave(Player p) {
        jumping.remove(p.getUniqueId());
    }
}
