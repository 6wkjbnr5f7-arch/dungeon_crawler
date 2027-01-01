package de.dungeoncrawler.boss;

import de.dungeoncrawler.DungeonCrawler;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;

/** Bauplan eines Spezialgegners oder Bosses. Werte können in mobs.yml überschrieben werden. */
public abstract class MobType {
    public final String id;
    protected final CustomMobs mobs;
    public final boolean boss;
    public String name;
    public double health, damage, speed, scale;
    /** Faktor für Kristalle/XP beim Tod (0 = keine Beute). */
    public double loot = 1;
    /** Nur intern (Beschwörungen) – nicht in /dc gegner liste und Missionen vorschlagen. */
    public boolean hidden;
    /** Kann in einem Arena-Team mitkämpfen. */
    public boolean arena = true;
    /** Kurzbeschreibung für /dc gegner liste. */
    public String info = "";

    protected MobType(CustomMobs mobs, String id, boolean boss, String name, double health, double damage,
                      double speed, double scale) {
        this.mobs = mobs;
        this.id = id;
        this.boss = boss;
        this.name = name;
        this.health = health;
        this.damage = damage;
        this.speed = speed;
        this.scale = scale;
    }

    public void load(ConfigurationSection s) {
        if (s == null) return;
        name = s.getString("name", name);
        health = s.getDouble("health", health);
        damage = s.getDouble("damage", damage);
        speed = s.getDouble("speed", speed);
        scale = s.getDouble("scale", scale);
        loot = s.getDouble("loot", loot);
    }

    /** Vanilla-Grundlage (Trefferbox, KI). */
    public abstract EntityType base();

    /** Ausrüstung, Unsichtbarkeit usw. – direkt nach dem Spawnen. */
    protected void configure(LivingEntity e) {}

    /** 3D-Modell aus Blöcken oder null. */
    protected BlockModel model() {
        return null;
    }

    /** Wird nach dem Spawnen aufgerufen (Modell existiert bereits). */
    protected void init(ActiveMob am) {}

    /** Jeden Tick. */
    public void tick(ActiveMob am) {}

    /** Gegner wird getroffen (nach der Schadensberechnung des Plugins). */
    public void onHurt(ActiveMob am, EntityDamageByEntityEvent e) {}

    /** Gegner trifft einen Spieler (in der Arena: jemanden aus dem anderen Team). */
    public void onAttack(ActiveMob am, EntityDamageByEntityEvent e) {}

    public void onDeath(ActiveMob am, EntityDeathEvent e) {}

    /** Wird beim Entfernen (Tod, Missionsende, Plugin-Stopp) aufgerufen. */
    public void cleanup(ActiveMob am) {}

    // ------------------------------------------------------------ Hilfen für Fähigkeiten

    protected DungeonCrawler plugin() {
        return mobs.plugin();
    }

    /** Gegner bleibt stehen (Zauber wird gewirkt) bzw. läuft wieder. */
    protected static void freeze(ActiveMob am, boolean frozen) {
        am.busy = frozen;
        if (am.entity instanceof Mob m) m.setAware(!frozen);
    }

    /** Verzögert ausführen, nur solange der Gegner lebt. */
    protected void later(ActiveMob am, int ticks, Runnable r) {
        plugin().getServer().getScheduler().runTaskLater(plugin(), () -> {
            if (am.alive()) r.run();
        }, Math.max(1, ticks));
    }

    /** Alle im Umkreis, die der Gegner bekämpft. */
    protected static List<LivingEntity> near(ActiveMob am, double r) {
        return Fx.foes(am, am.entity.getLocation(), r);
    }

    /** Spieler im Umkreis, die Hinweise zu seinen Fähigkeiten sehen. */
    protected static List<Player> viewers(ActiveMob am, double r) {
        return Fx.players(am.entity.getLocation(), r);
    }

    protected static double dist(ActiveMob am, LivingEntity p) {
        return p.getWorld().equals(am.entity.getWorld()) ? p.getLocation().distance(am.entity.getLocation()) : 1e9;
    }

    protected static void sound(Location l, Sound s, float vol, float pitch) {
        l.getWorld().playSound(l, s, vol, pitch);
    }

    protected static ThreadLocalRandom rnd() {
        return ThreadLocalRandom.current();
    }

    /** Treffer im Namen des Gegners (Rüstung und Schwierigkeitsfaktor werden angewendet). */
    protected static void hit(ActiveMob am, LivingEntity p, double dmg) {
        Fx.hurt(p, dmg, am.entity);
    }
}
