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
import org.joml.Matrix4f;

/** Uhrwerkhallen: Ein Zeiger kreist über das Zifferblatt; der Gong hält die Zeit an oder beschleunigt sie. */
final class GrosseUhr extends Mechanic {
    private static final Color COPPER = Color.fromRGB(230, 140, 80);
    private static final Color GOLD = Color.fromRGB(255, 210, 60);
    private static final int BEAT = 40;
    private static final double LENGTH = 9.2;
    /** Uhrzeit, bei der es schlägt: 12 Uhr liegt im Norden. */
    private static final int HOURS = 12;

    /** Volle Stunde, auf der der Zeiger steht (0 = 12 Uhr). */
    private int hour;
    private int beat;
    private int gold;
    private boolean caught;
    private Location mid;
    private BlockDisplay hand, tip, mark;

    GrosseUhr(Mechanics m, MissionRun run, Location center) {
        super(m, run, center);
    }

    @Override
    void begin() {
        mid = center.clone();
        hour = 0;
        beat = 0;
        hand = prop(mid.clone().add(0, 0.12, 0), Material.CUT_COPPER, 1, 1, 1);
        hand.setTransformationMatrix(new Matrix4f().translate(-0.22f, 0, 1f).scale(0.44f, 0.35f, (float) LENGTH - 1.6f));
        tip = prop(mid.clone().add(0, 0.1, 0), Material.GOLD_BLOCK, 1, 1, 1);
        tip.setTransformationMatrix(new Matrix4f().translate(-0.4f, 0, (float) LENGTH - 0.8f).scale(0.8f, 0.4f, 0.8f));
        turn();
        lap();
    }

    /** Neue Runde: eine der drei goldenen Stunden (3, 6, 9 Uhr) leuchtet. */
    private void lap() {
        gold = 3 * rnd().nextInt(1, 4);
        caught = false;
        remove(mark);
        mark = prop(dial(gold), Material.GLOWSTONE, 1.3f, 0.06f, 1.3f);
    }

    /** Punkt auf dem Zifferblatt: 12 Uhr im Norden, im Uhrzeigersinn. */
    private Location dial(int h) {
        double a = Math.PI * 2 * h / HOURS;
        return mid.clone().add(Math.sin(a) * 8, 0, -Math.cos(a) * 8);
    }

    private void turn() {
        for (BlockDisplay d : new BlockDisplay[]{hand, tip}) {
            Location l = d.getLocation();
            l.setYaw(180 + 360f * hour / HOURS); // Blickrichtung Süden ist 0
            d.teleport(l);
        }
    }

    @Override
    void tick() {
        beat += STEP;
        int len = Math.max(20, (int) (BEAT * mechanics.interval()));
        if (!caught) {
            if (beat % 10 == 0) {
                circle(dial(gold), 1.2, GOLD);
            }
            for (Player p : players()) {
                if (!near(p, dial(gold), 1.4)) continue;
                caught = true;
                remove(mark);
                mark = null;
                say("<gold>Goldene Stunde getroffen! <gray>Beim Gong steht die Zeit still");
                sound(Sound.BLOCK_NOTE_BLOCK_BELL, 1f, 1.5f);
                break;
            }
        }
        if (beat == len - 10) sound(mid, Sound.BLOCK_LEVER_CLICK, 1.5f, 0.6f);
        int until = (HOURS - hour) % HOURS;
        if (until == 0) until = HOURS;
        bar("<gold>" + (hour == 0 ? 12 : hour) + " Uhr <gray>· " + (caught ? "<green>Zeitstillstand beim Gong" : "berühre die goldene Stunde (" + gold + " Uhr)"),
                1 - (until - beat / (double) len) / HOURS, caught ? BossBar.Color.GREEN : BossBar.Color.YELLOW);
        if (beat < len) return;
        beat = 0;
        int from = hour;
        hour = (hour + 1) % HOURS;
        turn();
        sound(mid, Sound.BLOCK_NOTE_BLOCK_HAT, 1.5f, 0.6f);
        sound(mid, Sound.BLOCK_PISTON_EXTEND, 0.6f, 1.4f);
        for (Player p : players()) {
            if (!swept(p, from) || p.getLocation().getY() - mid.getY() > 0.5) continue;
            hurt(p, 3);
            Fx.knock(p, mid, 0.7, 0.35);
        }
        for (LivingEntity e : mobs()) {
            if (!swept(e, from)) continue;
            hurt(e, 0.2);
            if (!boss(e)) Fx.knock(e, mid, 0.6, 0.3);
        }
        for (double d = 1.5; d < LENGTH; d += 0.7) {
            double a = Math.PI * 2 * hour / HOURS;
            Fx.dust(mid.clone().add(Math.sin(a) * d, 0.4, -Math.cos(a) * d), COPPER, 1.1f, 1, 0.1);
        }
        if (hour == 0) gong();
    }

    /** Hat der Zeiger beim Sprung von {@code from} zur nächsten Stunde diese Stelle überstrichen? */
    private boolean swept(LivingEntity e, int from) {
        if (!near(e, mid, LENGTH)) return false;
        double dx = e.getLocation().getX() - mid.getX(), dz = e.getLocation().getZ() - mid.getZ();
        if (dx * dx + dz * dz < 1.2 * 1.2) return false;
        double angle = Math.atan2(dx, -dz) / (Math.PI * 2) * HOURS; // in Stunden
        double off = ((angle - from) % HOURS + HOURS) % HOURS;
        return off <= 1.15 || off >= HOURS - 0.15;
    }

    private void gong() {
        sound(Sound.BLOCK_BELL_USE, 1.2f, 0.5f);
        sound(Sound.BLOCK_BELL_RESONATE, 1f, 0.6f);
        Fx.ring(mid, LENGTH, caught ? GOLD : Fx.RED, 1.5f);
        for (LivingEntity e : mobs()) {
            if (caught) {
                mechanics.stun(e, 100);
                e.getWorld().spawnParticle(Particle.WAX_ON, e.getLocation().add(0, 1, 0), 12, 0.4, 0.6, 0.4, 0);
            } else {
                e.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 140, 1));
            }
        }
        say(caught ? "<green>Zwölf Uhr: Die Zeit steht still!" : "<red>Zwölf Uhr: Für die Gegner läuft die Zeit schneller!");
        lap();
    }
}
