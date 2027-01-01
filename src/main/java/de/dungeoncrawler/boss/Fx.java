package de.dungeoncrawler.boss;

import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Material;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.core.Keys;
import org.bukkit.persistence.PersistentDataType;
import org.joml.Matrix4f;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Effekte: Warnmarkierungen am Boden (Telegraphen), Schaden, Partikel. */
public final class Fx {
    public static final Color RED = Color.fromRGB(230, 40, 40);
    public static final Color ORANGE = Color.fromRGB(255, 140, 30);
    public static final Color GREEN = Color.fromRGB(90, 200, 60);
    public static final Color ICE = Color.fromRGB(170, 230, 255);
    public static final Color BROWN = Color.fromRGB(110, 80, 40);
    public static final Color PURPLE = Color.fromRGB(170, 80, 220);

    private Fx() {}

    public static List<Player> players(Location c, double r) {
        List<Player> out = new ArrayList<>();
        for (Player p : c.getWorld().getPlayers()) {
            if (p.isDead() || p.getGameMode() == GameMode.SPECTATOR || p.getGameMode() == GameMode.CREATIVE) continue;
            if (p.getLocation().distanceSquared(c) <= r * r) out.add(p);
        }
        return out;
    }

    /** Wen der Gegner im Umkreis treffen kann: Spieler, in der Arena alle aus dem anderen Team. */
    public static List<LivingEntity> foes(ActiveMob am, Location c, double r) {
        if (am.arena) return JavaPlugin.getPlugin(DungeonCrawler.class).arena().enemiesNear(am.entity, c, r);
        return new ArrayList<>(players(c, r));
    }

    /** Wen Trommeln und Heilung des Gegners stärken, ihn selbst eingeschlossen: andere Gegner, in der Arena sein Team. */
    public static List<LivingEntity> allies(ActiveMob am, double r, double height) {
        Location l = am.entity.getLocation();
        if (am.arena) return JavaPlugin.getPlugin(DungeonCrawler.class).arena().alliesNear(am.entity, l, r);
        List<LivingEntity> out = new ArrayList<>();
        for (Entity e : l.getWorld().getNearbyEntities(l, r, height, r)) if (e instanceof LivingEntity le && e instanceof Enemy) out.add(le);
        return out;
    }

    /** Schaden an einem Ziel im Namen des Gegners (wird wie ein Treffer skaliert). */
    public static void hurt(LivingEntity p, double dmg, LivingEntity source) {
        if (p.isDead()) return;
        p.setNoDamageTicks(0);
        p.damage(dmg, source);
    }

    public static void knock(LivingEntity e, Location from, double strength, double up) {
        Vector v = e.getLocation().toVector().subtract(from.toVector()).setY(0);
        if (v.lengthSquared() < 0.01) v = new Vector(0.1, 0, 0);
        e.setVelocity(v.normalize().multiply(strength).setY(up));
    }

    public static void dust(Location l, Color c, float size, int count, double spread) {
        l.getWorld().spawnParticle(Particle.DUST, l, count, spread, spread, spread, 0, new Particle.DustOptions(c, size));
    }

    public static void ring(Location c, double r, Color color, float size) {
        int n = Math.max(12, (int) (r * 10));
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            dust(c.clone().add(Math.cos(a) * r, 0.15, Math.sin(a) * r), color, size, 1, 0);
        }
    }

    /**
     * Kreis-Warnung: Rand sofort sichtbar, ein innerer Ring wächst bis zum Einschlag.
     * @param alive wenn false (z. B. Boss tot), wird abgebrochen
     */
    public static void telegraphCircle(Plugin plugin, Location center, double r, int ticks, Color c,
                                       BooleanSupplier alive, Runnable done) {
        new BukkitRunnable() {
            int t;

            @Override
            public void run() {
                if (!alive.getAsBoolean()) {
                    cancel();
                    return;
                }
                if (t >= ticks) {
                    cancel();
                    done.run();
                    return;
                }
                ring(center, r, c, 1.4f);
                ring(center, Math.max(0.2, r * t / (double) ticks), c, 1.0f);
                t += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    /** Linien-Warnung vom Start in Richtung dir (normalisiert, horizontal). */
    public static void telegraphLine(Plugin plugin, Location start, Vector dir, double length, int ticks, Color c,
                                     BooleanSupplier alive, Runnable done) {
        new BukkitRunnable() {
            int t;

            @Override
            public void run() {
                if (!alive.getAsBoolean()) {
                    cancel();
                    return;
                }
                if (t >= ticks) {
                    cancel();
                    done.run();
                    return;
                }
                double filled = length * t / (double) ticks;
                for (double d = 0.5; d <= length; d += 0.5) {
                    Location p = start.clone().add(dir.clone().multiply(d)).add(0, 0.15, 0);
                    dust(p, c, d <= filled ? 1.4f : 0.8f, 1, 0.05);
                }
                t += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    /** Kegel-Warnung (z. B. Schwerthieb) in Blickrichtung. */
    public static void telegraphCone(Plugin plugin, Location origin, Vector dir, double r, double degrees, int ticks,
                                     Color c, BooleanSupplier alive, Runnable done) {
        new BukkitRunnable() {
            int t;

            @Override
            public void run() {
                if (!alive.getAsBoolean()) {
                    cancel();
                    return;
                }
                if (t >= ticks) {
                    cancel();
                    done.run();
                    return;
                }
                double filled = r * t / (double) ticks;
                for (double a = -degrees / 2; a <= degrees / 2; a += 10) {
                    Vector v = dir.clone().rotateAroundY(Math.toRadians(a));
                    for (double d = 1; d <= r; d += 0.7) {
                        dust(origin.clone().add(v.clone().multiply(d)).add(0, 0.15, 0), c, d <= filled ? 1.3f : 0.7f, 1, 0);
                    }
                }
                t += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    public static boolean inCone(Location origin, Vector dir, Location target, double r, double degrees) {
        Vector to = target.toVector().subtract(origin.toVector()).setY(0);
        if (to.lengthSquared() > r * r) return false;
        if (to.lengthSquared() < 0.25) return true;
        return to.normalize().dot(dir) >= Math.cos(Math.toRadians(degrees / 2));
    }

    public static Vector flatDir(Location from, Location to) {
        Vector v = to.toVector().subtract(from.toVector()).setY(0);
        return v.lengthSquared() < 0.01 ? from.getDirection().setY(0).normalize() : v.normalize();
    }

    // ------------------------------------------------------------ Temporäre Block-Effekte

    private static BlockDisplay display(Location at, Material mat, boolean glow) {
        Location l = at.clone();
        l.setPitch(0);
        l.setYaw(0);
        return l.getWorld().spawn(l, BlockDisplay.class, d -> {
            d.setBlock(mat.createBlockData());
            d.setPersistent(false);
            d.setTeleportDuration(2);
            if (glow) d.setBrightness(new Display.Brightness(15, 15));
            d.getPersistentDataContainer().set(Keys.SUMMON, PersistentDataType.STRING, "model");
        });
    }

    private static Matrix4f box(float sx, float sy, float sz) {
        return new Matrix4f().translate(-sx / 2, 0, -sz / 2).scale(sx, sy, sz);
    }

    /** Block wächst aus dem Boden (z. B. Eisdorn, Wurzel) und verschwindet nach ticks. */
    public static void growBlock(Plugin plugin, Location at, Material mat, float sx, float sy, float sz, int ticks, boolean glow) {
        BlockDisplay d = display(at, mat, glow);
        d.setTransformationMatrix(box(sx, 0.01f, sz));
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!d.isValid()) return;
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(3);
            d.setTransformationMatrix(box(sx, sy, sz));
        }, 2L);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!d.isValid()) return;
            d.setInterpolationDelay(0);
            d.setInterpolationDuration(5);
            d.setTransformationMatrix(box(sx, 0.01f, sz));
        }, Math.max(3, ticks - 5));
        plugin.getServer().getScheduler().runTaskLater(plugin, d::remove, ticks);
    }

    /** Ein Block fliegt im Bogen von from nach to (Bombe, Brocken). */
    public static void lob(Plugin plugin, Location from, Location to, Material mat, int ticks, double height,
                           BooleanSupplier alive, Runnable done) {
        BlockDisplay d = display(from, mat, true);
        d.setTransformationMatrix(new Matrix4f().translate(-0.3f, 0, -0.3f).scale(0.6f));
        new BukkitRunnable() {
            int t;

            @Override
            public void run() {
                if (!alive.getAsBoolean() || !d.isValid()) {
                    d.remove();
                    cancel();
                    return;
                }
                t += 2;
                if (t >= ticks) {
                    d.remove();
                    cancel();
                    done.run();
                    return;
                }
                double f = t / (double) ticks;
                Location p = from.clone().add(to.clone().subtract(from).toVector().multiply(f));
                p.add(0, Math.sin(Math.PI * f) * height, 0);
                d.teleport(p);
                p.getWorld().spawnParticle(Particle.SMOKE, p.clone().add(0, 0.3, 0), 2, 0.05, 0.05, 0.05, 0);
            }
        }.runTaskTimer(plugin, 0L, 2L);
    }

    /** Große Box um einen Punkt (z. B. Eisschild), muss selbst entfernt werden. */
    public static BlockDisplay shell(Location at, Material mat, float size) {
        BlockDisplay d = display(at, mat, true);
        d.setTransformationMatrix(new Matrix4f().translate(-size / 2, -0.2f, -size / 2).scale(size));
        return d;
    }

    /** Partikellinie zwischen zwei Punkten. */
    public static void line(Location a, Location b, Color c, double step) {
        Vector d = b.toVector().subtract(a.toVector());
        double len = d.length();
        if (len < 0.01) return;
        d.normalize();
        for (double x = 0; x <= len; x += step) dust(a.clone().add(d.clone().multiply(x)), c, 0.9f, 1, 0);
    }
}
