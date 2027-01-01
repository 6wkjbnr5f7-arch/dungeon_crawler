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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Kristallkluft: Die Tonfolge der Kristalle in derselben Reihenfolge ablaufen. */
final class Kristalllied extends Mechanic {
    private static final int NOTES = 3, NOTE = 16, TIME = 340;
    private static final Material[] BLOCKS = {Material.AMETHYST_BLOCK, Material.EMERALD_BLOCK, Material.GOLD_BLOCK, Material.LAPIS_BLOCK};
    private static final Color[] COLORS = {Fx.PURPLE, Color.fromRGB(60, 220, 110), Color.fromRGB(255, 205, 50), Color.fromRGB(70, 110, 255)};
    private static final String[] NAMES = {"<light_purple>Violett", "<green>Grün", "<gold>Gold", "<blue>Blau"};
    private static final float[] PITCH = {0.8f, 1f, 1.2f, 1.6f};

    private final List<Location> at = new ArrayList<>();
    private final List<BlockDisplay> crystals = new ArrayList<>();
    private final List<Integer> song = new ArrayList<>();
    /** Spieler -> Kristall, an dem er gerade steht (zählt erst nach dem Weggehen erneut). */
    private final Map<UUID, Integer> touching = new HashMap<>();
    private int next;
    private int singing;
    private int left;
    private int done;

    Kristalllied(Mechanics m, MissionRun run, Location center) {
        super(m, run, center);
    }

    @Override
    void begin() {
        next = delay(10);
        singing = left = 0;
        int[][] xz = {{-6, 0}, {0, -7}, {7, -2}, {0, 5}};
        for (int i = 0; i < 4; i++) {
            Location l = spot(xz[i][0], xz[i][1]);
            at.add(l);
            crystals.add(prop(l, BLOCKS[i], 0.55f, 1.9f, 0.55f));
        }
    }

    @Override
    void tick() {
        if (singing > 0) sing();
        else if (left > 0) listen();
        else {
            next -= STEP;
            bar("<light_purple>Kristalllied <gray>· gleich singen die Kristalle", 1 - next / (double) delay(18), BossBar.Color.WHITE);
            if (next > 0) return;
            song.clear();
            for (int i = 0; i < NOTES; i++) {
                int n = rnd().nextInt(4);
                while (!song.isEmpty() && song.getLast() == n) n = rnd().nextInt(4);
                song.add(n);
            }
            singing = NOTE * NOTES;
            done = 0;
            say("<light_purple>Hör zu! <gray>Merk dir die Reihenfolge der Kristalle");
        }
    }

    private void sing() {
        if (singing % NOTE == 0) {
            int n = song.get(NOTES - singing / NOTE);
            flash(n);
            sound(Sound.BLOCK_NOTE_BLOCK_CHIME, 1f, PITCH[n]);
        }
        singing -= STEP;
        StringBuilder s = new StringBuilder("<white>Melodie:");
        for (int i = 0; i < NOTES - (singing + 1) / NOTE; i++) s.append(' ').append(NAMES[song.get(i)]);
        bar(s.toString(), 1, BossBar.Color.PINK);
        if (singing > 0) return;
        left = TIME;
        touching.clear();
        for (Player p : players()) touching.put(p.getUniqueId(), touched(p));
    }

    private void listen() {
        left -= STEP;
        StringBuilder s = new StringBuilder("<white>Spiel nach:");
        for (int i = 0; i < NOTES; i++) s.append(' ').append(i < done ? "<dark_gray>✔" : NAMES[song.get(i)]);
        bar(s.toString(), left / (double) TIME, BossBar.Color.PURPLE);
        if (left % 10 == 0) for (int i = 0; i < 4; i++) circle(at.get(i), 1.4, COLORS[i]);
        for (Player p : players()) {
            int n = touched(p);
            Integer before = touching.put(p.getUniqueId(), n);
            if (n < 0 || before != null && before == n) continue;
            flash(n);
            sound(Sound.BLOCK_NOTE_BLOCK_CHIME, 1f, PITCH[n]);
            if (song.get(done) != n) {
                fail("<red>Falscher Ton!");
                return;
            }
            if (++done == NOTES) {
                success();
                return;
            }
        }
        if (left <= 0) fail("<red>Das Lied ist verklungen!");
    }

    private int touched(Player p) {
        for (int i = 0; i < 4; i++) if (near(p, at.get(i), 1.5)) return i;
        return -1;
    }

    private void flash(int n) {
        resize(crystals.get(n), 0.9f, 2.6f, 0.9f, 3);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (active && n < crystals.size()) resize(crystals.get(n), 0.55f, 1.9f, 0.55f, 5);
        }, 8L);
        for (int y = 1; y <= 7; y++) Fx.dust(at.get(n).clone().add(0, y * 0.7, 0), COLORS[n], 1.6f, 3, 0.15);
    }

    private void success() {
        left = 0;
        next = delay(18);
        say("<light_purple>Klangstoß! <gray>Alle Gegner sind betäubt");
        sound(Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1.2f, 1f);
        sound(Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.8f);
        for (Player p : players()) heal(p, 0.1);
        for (LivingEntity e : mobs()) {
            e.getWorld().spawnParticle(Particle.SONIC_BOOM, e.getLocation().add(0, 1, 0), 1, 0, 0, 0, 0);
            hurt(e, 0.4);
            mechanics.stun(e, 50);
        }
    }

    private void fail(String why) {
        left = 0;
        next = delay(18);
        say(why + " <gray>Splitter fallen");
        sound(Sound.BLOCK_GLASS_BREAK, 1f, 0.6f);
        for (Player p : players()) {
            Location l = p.getLocation();
            Fx.telegraphCircle(plugin, l, 2.6, 26, Fx.PURPLE, () -> active, () -> {
                for (int i = 0; i < 4; i++) {
                    Fx.growBlock(plugin, l.clone().add(rnd().nextDouble(-1.6, 1.6), 0, rnd().nextDouble(-1.6, 1.6)), Material.AMETHYST_BLOCK, 0.3f, 1.5f, 0.3f, 25, true);
                }
                sound(l, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 1f, 0.8f);
                for (Player o : players()) if (near(o, l, 2.6)) hurt(o, 3.5);
            });
        }
    }

    @Override
    void pause() {
        at.clear();
        crystals.clear();
        touching.clear();
    }

    @Override
    void leave(Player p) {
        touching.remove(p.getUniqueId());
    }
}
