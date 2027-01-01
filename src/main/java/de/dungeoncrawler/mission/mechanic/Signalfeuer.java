package de.dungeoncrawler.mission.mechanic;

import de.dungeoncrawler.boss.Fx;
import de.dungeoncrawler.combat.CombatListener;
import de.dungeoncrawler.mission.MissionRun;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/** Räuberlager: Signalfeuer löschen, bevor sie Verstärkung rufen. */
final class Signalfeuer extends Mechanic {
    private static final Color FIRE = Color.fromRGB(255, 130, 30);
    private static final int LIFE = 300, WORK = 50;

    private int next;
    private int left;
    private int work;
    private Location at;

    Signalfeuer(Mechanics m, MissionRun run, Location center) {
        super(m, run, center);
    }

    @Override
    void begin() {
        at = null;
        next = delay(12);
    }

    @Override
    void tick() {
        if (at == null) {
            next -= STEP;
            bar("<gold>Signalfeuer <gray>· die Räuber sammeln Holz", 1 - next / (double) delay(26), BossBar.Color.WHITE);
            if (next <= 0) ignite();
            return;
        }
        left -= STEP;
        int near = 0;
        for (Player p : players()) if (near(p, at, 2.6)) near++;
        if (near > 0) {
            work += STEP * near;
            at.getWorld().spawnParticle(Particle.SPLASH, at.clone().add(0, 0.8, 0), 6, 0.4, 0.2, 0.4, 0);
            if (left % 8 == 0) sound(at, Sound.BLOCK_FIRE_EXTINGUISH, 0.4f, 1.5f);
        }
        if (left % 10 == 0) {
            circle(at, 2.6, near > 0 ? Fx.ICE : FIRE);
            at.getWorld().spawnParticle(Particle.CAMPFIRE_SIGNAL_SMOKE, at.clone().add(0, 1, 0), 1, 0.1, 0.1, 0.1, 0.02);
            at.getWorld().spawnParticle(Particle.FLAME, at.clone().add(0, 0.8, 0), 6, 0.25, 0.3, 0.25, 0.01);
        }
        if (near > 0) bar("<aqua>Signalfeuer wird gelöscht ...", work / (double) WORK, BossBar.Color.BLUE);
        else bar("<red>Signalfeuer brennt! <gray>Stell dich daneben", left / (double) LIFE, BossBar.Color.RED);
        if (work >= WORK) {
            say("<green>Signalfeuer gelöscht!");
            sound(at, Sound.BLOCK_FIRE_EXTINGUISH, 1f, 0.8f);
            CombatListener.dropCrystals(at.clone().add(0, 0.5, 0), 4);
            clear();
        } else if (left <= 0) {
            say("<red>Das Signal wurde gesehen, Verstärkung kommt!");
            sound(Sound.EVENT_RAID_HORN, 1f, 1.3f);
            int n = 1 + (players().size() + 1) / 2;
            for (int i = 0; i < n; i++) plugin.missions().spawnExtra(run, i == 0 ? "PILLAGER" : "ZOMBIE", randomSpot(8, 13), 0.8);
            clear();
        }
    }

    private void ignite() {
        at = randomSpot(5, 13);
        left = LIFE;
        work = 0;
        prop(at, Material.DARK_OAK_LOG, 0.35f, 0.7f, 0.35f);
        prop(at, Material.OAK_LOG, 1.2f, 0.25f, 0.3f);
        prop(at, Material.OAK_LOG, 0.3f, 0.25f, 1.2f);
        prop(at.clone().add(0, 0.3, 0), Material.CAMPFIRE, 1.1f, 1.1f, 1.1f);
        say("<red>Ein Signalfeuer brennt! <gray>Lösche es, bevor Verstärkung kommt");
        sound(at, Sound.ITEM_FLINTANDSTEEL_USE, 2f, 0.8f);
        sound(Sound.BLOCK_BELL_USE, 0.6f, 1.2f);
    }

    private void clear() {
        clearProps();
        at = null;
        next = delay(26);
    }
}
