package de.dungeoncrawler.boss.types;

import de.dungeoncrawler.boss.ActiveMob;
import de.dungeoncrawler.boss.Fx;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.List;

/** Gemeinsame Hilfen für die Gegner aus 1.5.0. */
final class Kit {
    private Kit() {}

    static de.dungeoncrawler.DungeonCrawler plugin() {
        return org.bukkit.plugin.java.JavaPlugin.getPlugin(de.dungeoncrawler.DungeonCrawler.class);
    }

    /** Unsichtbare Vanilla-Grundlage für ein Block-Display-Modell. */
    static void hide(LivingEntity e) {
        if (e.getEquipment() != null) e.getEquipment().clear();
        e.setInvisible(true);
        e.setSilent(true);
        e.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, PotionEffect.INFINITE_DURATION, 0, false, false));
    }

    static boolean moving(ActiveMob am) {
        return am.entity.getVelocity().clone().setY(0).lengthSquared() > 0.0004;
    }

    /** Schwingt Beine und Arme beim Laufen (Gruppen legL/legR/armL/armR, fehlende werden ignoriert). */
    static void walk(ActiveMob am, float amp, Sound step) {
        if (am.busy || am.age % 10 != 0) return;
        boolean moving = moving(am);
        float a = moving ? (am.age % 20 == 0 ? amp : -amp) : 0;
        am.model.rotate("legL", a, 10);
        am.model.rotate("legR", -a, 10);
        am.model.rotate("armL", -a * 0.6f, 10);
        am.model.rotate("armR", a * 0.6f, 10);
        if (moving && step != null && am.age % 20 == 0) am.entity.getWorld().playSound(am.entity.getLocation(), step, 1.2f, 0.6f);
    }

    /** Blickrichtung (waagerecht) des Gegners. */
    static Vector facing(ActiveMob am) {
        double yaw = Math.toRadians(am.entity.getBodyYaw());
        return new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    /** Dreht den Gegner zum Ziel und liefert die Richtung. */
    static Vector face(ActiveMob am, Location target) {
        Location o = am.entity.getLocation();
        Vector dir = Fx.flatDir(o, target);
        o.setDirection(dir);
        am.entity.setRotation(o.getYaw(), 0);
        return dir;
    }

    /** Punkt im Kreis um c auf dem Boden. */
    static Location around(Location c, double r, double angle) {
        return Moorkoenigin.ground(c.clone().add(Math.cos(angle) * r, 0, Math.sin(angle) * r));
    }

    static List<Player> inLine(Location start, Vector dir, double length, double width) {
        List<Player> out = new java.util.ArrayList<>();
        for (Player p : Fx.players(start, length + 1)) {
            Vector to = p.getLocation().toVector().subtract(start.toVector()).setY(0);
            double along = to.dot(dir);
            if (along < -0.5 || along > length) continue;
            double side = to.clone().subtract(dir.clone().multiply(along)).length();
            if (side <= width) out.add(p);
        }
        return out;
    }
}
