package de.dungeoncrawler.mission.mechanic;

import de.dungeoncrawler.mission.MissionRun;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.List;

/** Frostzitadelle: Schneesturm, in dem nur Feuerschalen schützen, und die brennen herunter. */
final class Schneesturm extends Mechanic {
    private static final Color WARM = Color.fromRGB(255, 150, 60);
    private static final int WARN = 120, STORM = 200, BURN = 90;
    private static final double R = 3.4;

    private static final class Bowl {
        Location at;
        BlockDisplay flame;
        int left = BURN;
    }

    private final List<Bowl> bowls = new ArrayList<>();
    private int next;
    private int storm;

    Schneesturm(Mechanics m, MissionRun run, Location center) {
        super(m, run, center);
    }

    @Override
    void begin() {
        next = delay(16);
        storm = 0;
    }

    @Override
    void tick() {
        if (storm <= 0) {
            next -= STEP;
            if (next <= WARN && bowls.isEmpty()) prepare();
            bar(next <= WARN ? "<aqua>Ein Schneesturm zieht auf! <gray>Such eine Feuerschale" : "<gray>Schneesturm <dark_gray>· noch ist es ruhig",
                    1 - next / (double) delay(28), next <= WARN ? BossBar.Color.BLUE : BossBar.Color.WHITE);
            if (next <= 0) {
                storm = STORM;
                say("<aqua>Der Schneesturm ist da!");
                sound(Sound.ITEM_ELYTRA_FLYING, 0.6f, 0.7f);
            }
            draw(next);
            return;
        }
        storm -= STEP;
        bar("<aqua>Schneesturm <gray>· Feuerschalen brennen nur kurz", storm / (double) STORM, BossBar.Color.BLUE);
        draw(storm);
        for (Bowl b : new ArrayList<>(bowls)) {
            boolean used = false;
            for (Player p : players()) if (near(p, b.at, R)) used = true;
            if (used) b.left -= STEP;
            float s = 0.5f + 0.9f * b.left / BURN;
            if (storm % 10 == 0) resize(b.flame, s, s, s, 8);
            if (b.left > 0) continue;
            remove(b.flame);
            bowls.remove(b);
            sound(b.at, Sound.BLOCK_FIRE_EXTINGUISH, 1f, 0.7f);
        }
        for (Player p : players()) {
            p.spawnParticle(Particle.SNOWFLAKE, p.getLocation().add(0, 2, 0), 14, 5, 2, 5, 0.12);
            if (warm(p)) {
                p.setFreezeTicks(0);
                continue;
            }
            p.setFreezeTicks(Math.min(p.getMaxFreezeTicks(), 110));
            if (storm % 20 == 0) {
                hurt(p, 1.7);
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 0, false, false));
            }
        }
        for (LivingEntity e : mobs()) if (warm(e)) mechanics.weaken(e, 10);
        if (storm <= 0) calm();
    }

    private void prepare() {
        for (Location l : spotsAround(3 + players().size() / 2, 9)) {
            Bowl b = new Bowl();
            b.at = l;
            prop(l, Material.POLISHED_BASALT, 0.5f, 0.7f, 0.5f);
            prop(l.clone().add(0, 0.7, 0), Material.IRON_BLOCK, 1.1f, 0.2f, 1.1f);
            b.flame = prop(l.clone().add(0, 0.8, 0), Material.CAMPFIRE, 1.4f, 1.4f, 1.4f);
            bowls.add(b);
        }
        say("<aqua>Feuerschalen flammen auf <gray>· dort bist du gleich sicher");
        sound(Sound.ITEM_FIRECHARGE_USE, 0.8f, 1f);
    }

    private void draw(int t) {
        if (t % 10 != 0) return;
        for (Bowl b : bowls) {
            circle(b.at, R, WARM);
            b.at.getWorld().spawnParticle(Particle.FLAME, b.at.clone().add(0, 1.3, 0), 5, 0.2, 0.3, 0.2, 0.01);
        }
    }

    private boolean warm(Entity e) {
        for (Bowl b : bowls) if (near(e, b.at, R)) return true;
        return false;
    }

    private void calm() {
        clearProps();
        bowls.clear();
        next = delay(28);
        for (Player p : players()) p.setFreezeTicks(0);
    }

    @Override
    void pause() {
        bowls.clear();
        for (Player p : players()) p.setFreezeTicks(0);
    }
}
