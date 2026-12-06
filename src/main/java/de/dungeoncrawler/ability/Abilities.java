package de.dungeoncrawler.ability;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.core.Keys;
import de.dungeoncrawler.gear.Gear;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Alle Artefakt-Fähigkeiten. Werte kommen aus artifacts.yml, Schaden skaliert mit der Stärke. */
public final class Abilities {
    private static int abilityDepth;

    private final DungeonCrawler plugin;
    private final Map<UUID, List<Entity>> summons = new HashMap<>();

    public Abilities(DungeonCrawler plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------ Hilfen

    public static boolean isAbilityDamage() {
        return abilityDepth > 0;
    }

    /** Schaden durch Fähigkeiten: zählt als Treffer des Spielers (Kills, Belohnungen). */
    public static void damage(LivingEntity target, double amount, Player source) {
        if (target.isDead() || amount <= 0) return;
        abilityDepth++;
        try {
            target.setNoDamageTicks(0);
            target.damage(amount, source);
        } finally {
            abilityDepth--;
        }
    }

    public static boolean isEnemy(Entity e) {
        return e instanceof LivingEntity le && e instanceof Enemy && !le.isDead() && le.isValid()
                && Keys.str(e, Keys.SHOP) == null && Keys.str(e, Keys.SUMMON) == null;
    }

    public static List<LivingEntity> enemiesNear(Location l, double radius) {
        List<LivingEntity> out = new ArrayList<>();
        for (Entity e : l.getWorld().getNearbyEntities(l, radius, radius, radius)) {
            if (isEnemy(e) && e.getLocation().distanceSquared(l) <= radius * radius) out.add((LivingEntity) e);
        }
        return out;
    }

    private double playerMult() {
        return plugin.getConfig().getDouble("combat.player-damage-multiplier", 1.6);
    }

    private static Location targetPoint(Player p, double range) {
        RayTraceResult r = p.rayTraceBlocks(range);
        if (r != null) return r.getHitPosition().toLocation(p.getWorld());
        Location l = p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(range));
        return l.getWorld().getHighestBlockAt(l).getLocation().add(0.5, 1, 0.5);
    }

    private void ring(Location c, double radius, Particle particle) {
        for (int i = 0; i < 32; i++) {
            double a = Math.PI * 2 * i / 32;
            c.getWorld().spawnParticle(particle, c.clone().add(Math.cos(a) * radius, 0.15, Math.sin(a) * radius), 1, 0, 0, 0, 0);
        }
    }

    // ------------------------------------------------------------ Auslösen

    /** @return true, wenn die Fähigkeit ausgelöst wurde (dann startet die Abklingzeit). */
    public boolean activate(Player p, Gear g) {
        ConfigurationSection c = plugin.catalog().artifact(g.def.id());
        double pm = g.powerMult();
        return switch (g.def.id()) {
            case "heilkreis" -> healCircle(p, c, pm);
            case "flammenwelle" -> flameWave(p, c, pm);
            case "erdstoss" -> quake(p, c, pm);
            case "windschritt" -> dash(p, c);
            case "pfeilhagel" -> arrowRain(p, c, pm);
            case "giftnebel" -> poisonCloud(p, c, pm);
            case "donnerruf" -> thunder(p, c, pm);
            case "wolfsruf" -> wolves(p, c, pm);
            default -> {
                plugin.getLogger().warning("Artefakt ohne Fähigkeit: " + g.def.id());
                yield false;
            }
        };
    }

    private boolean healCircle(Player p, ConfigurationSection c, double pm) {
        Location center = p.getLocation();
        double radius = c.getDouble("radius", 5);
        int seconds = c.getInt("duration-seconds", 6);
        double pct = c.getDouble("heal-percent-per-second", 5) * pm / 100.0;
        p.getWorld().playSound(center, Sound.BLOCK_BEACON_ACTIVATE, 0.8f, 1.6f);
        new BukkitRunnable() {
            int ticks;

            @Override
            public void run() {
                if (ticks >= seconds * 2 || !p.isOnline()) {
                    cancel();
                    return;
                }
                ticks++;
                ring(center, radius, Particle.HAPPY_VILLAGER);
                for (Player other : center.getWorld().getPlayers()) {
                    if (other.getLocation().distanceSquared(center) > radius * radius || other.isDead()) continue;
                    if (!plugin.dungeon().isActive(other)) continue;
                    double max = plugin.dungeon().maxHealthOf(other);
                    other.setHealth(Math.min(max, other.getHealth() + max * pct / 2));
                    other.getWorld().spawnParticle(Particle.HEART, other.getLocation().add(0, 2, 0), 1, 0.2, 0.1, 0.2);
                }
            }
        }.runTaskTimer(plugin, 0L, 10L);
        return true;
    }

    private boolean flameWave(Player p, ConfigurationSection c, double pm) {
        double range = c.getDouble("range", 7);
        double dmg = c.getDouble("damage", 9) * pm * playerMult();
        int fire = c.getInt("fire-seconds", 3);
        Vector dir = p.getLocation().getDirection().setY(0).normalize();
        Location origin = p.getLocation().add(0, 1, 0);
        World w = p.getWorld();
        for (double d = 1; d <= range; d += 0.6) {
            for (double a = -35; a <= 35; a += 12) {
                Vector v = dir.clone().rotateAroundY(Math.toRadians(a)).multiply(d);
                w.spawnParticle(Particle.FLAME, origin.clone().add(v), 1, 0.05, 0.1, 0.05, 0.01);
            }
        }
        w.playSound(origin, Sound.ITEM_FIRECHARGE_USE, 1f, 0.8f);
        double cos = Math.cos(Math.toRadians(40));
        for (LivingEntity le : enemiesNear(origin, range)) {
            Vector to = le.getLocation().toVector().subtract(origin.toVector()).setY(0);
            if (to.lengthSquared() < 0.01 || to.normalize().dot(dir) >= cos) {
                damage(le, dmg, p);
                le.setFireTicks(Math.max(le.getFireTicks(), fire * 20));
            }
        }
        return true;
    }

    private boolean quake(Player p, ConfigurationSection c, double pm) {
        double radius = c.getDouble("radius", 4.5);
        double dmg = c.getDouble("damage", 6) * pm * playerMult();
        double kb = c.getDouble("knockback", 1.4);
        Location l = p.getLocation();
        l.getWorld().playSound(l, Sound.ENTITY_GENERIC_EXPLODE, 0.7f, 1.4f);
        l.getWorld().spawnParticle(Particle.EXPLOSION, l, 3, 1, 0.2, 1, 0);
        ring(l, radius, Particle.CLOUD);
        for (LivingEntity le : enemiesNear(l, radius)) {
            damage(le, dmg, p);
            Vector away = le.getLocation().toVector().subtract(l.toVector()).setY(0);
            if (away.lengthSquared() < 0.01) away = new Vector(0.1, 0, 0);
            le.setVelocity(away.normalize().multiply(kb).setY(0.45));
            le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1));
        }
        return true;
    }

    private boolean dash(Player p, ConfigurationSection c) {
        Vector dir = p.getLocation().getDirection().setY(0).normalize().multiply(c.getDouble("dash", 1.6)).setY(0.25);
        p.setVelocity(dir);
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, c.getInt("speed-seconds", 5) * 20, 2, false, false, true));
        p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation(), 20, 0.3, 0.1, 0.3, 0.05);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_WIND_BURST, 0.8f, 1.2f);
        return true;
    }

    private boolean arrowRain(Player p, ConfigurationSection c, double pm) {
        Location target = targetPoint(p, 24);
        int count = c.getInt("arrows", 28);
        double radius = c.getDouble("radius", 4);
        double dmg = c.getDouble("damage", 5) * pm;
        target.getWorld().playSound(target, Sound.ENTITY_ARROW_SHOOT, 1f, 0.6f);
        new BukkitRunnable() {
            int spawned;

            @Override
            public void run() {
                if (spawned >= count || !p.isOnline()) {
                    cancel();
                    return;
                }
                for (int i = 0; i < 4 && spawned < count; i++, spawned++) {
                    ThreadLocalRandom r = ThreadLocalRandom.current();
                    double a = r.nextDouble(Math.PI * 2), d = Math.sqrt(r.nextDouble()) * radius;
                    Location from = target.clone().add(Math.cos(a) * d, 12, Math.sin(a) * d);
                    Arrow arrow = target.getWorld().spawnArrow(from, new Vector(0, -1, 0), 1.6f, 2f);
                    arrow.setShooter(p);
                    arrow.setDamage(dmg / 1.6);
                    arrow.setPickupStatus(Arrow.PickupStatus.DISALLOWED);
                    arrow.getPersistentDataContainer().set(Keys.ARROW_MULT, PersistentDataType.DOUBLE, 1.0);
                    plugin.getServer().getScheduler().runTaskLater(plugin, arrow::remove, 60L);
                }
            }
        }.runTaskTimer(plugin, 0L, 2L);
        return true;
    }

    private boolean poisonCloud(Player p, ConfigurationSection c, double pm) {
        Location target = targetPoint(p, 16);
        double radius = c.getDouble("radius", 3.5);
        int seconds = c.getInt("duration-seconds", 6);
        double dps = c.getDouble("damage-per-second", 4) * pm * playerMult();
        Particle.DustOptions dust = new Particle.DustOptions(Color.fromRGB(130, 220, 70), 1.6f);
        target.getWorld().playSound(target, Sound.BLOCK_BREWING_STAND_BREW, 1f, 0.7f);
        new BukkitRunnable() {
            int ticks;

            @Override
            public void run() {
                if (ticks >= seconds * 2 || !p.isOnline()) {
                    cancel();
                    return;
                }
                ticks++;
                target.getWorld().spawnParticle(Particle.DUST, target, 40, radius / 2, 0.6, radius / 2, 0, dust);
                for (LivingEntity le : enemiesNear(target, radius)) damage(le, dps / 2, p);
            }
        }.runTaskTimer(plugin, 0L, 10L);
        return true;
    }

    private boolean thunder(Player p, ConfigurationSection c, double pm) {
        double range = c.getDouble("range", 14);
        int targets = c.getInt("targets", 3);
        double dmg = c.getDouble("damage", 16) * pm * playerMult();
        List<LivingEntity> list = enemiesNear(p.getLocation(), range);
        if (list.isEmpty()) {
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.6f, 1f);
            return false; // keine Abklingzeit verschwenden
        }
        list.sort(Comparator.comparingDouble(le -> le.getLocation().distanceSquared(p.getLocation())));
        for (int i = 0; i < Math.min(targets, list.size()); i++) {
            LivingEntity le = list.get(i);
            le.getWorld().strikeLightningEffect(le.getLocation());
            damage(le, dmg, p);
        }
        return true;
    }

    private boolean wolves(Player p, ConfigurationSection c, double pm) {
        cleanup(p);
        int count = c.getInt("wolves", 2);
        int seconds = c.getInt("duration-seconds", 25);
        List<Entity> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Location l = p.getLocation().add(ThreadLocalRandom.current().nextDouble(-1.5, 1.5), 0, ThreadLocalRandom.current().nextDouble(-1.5, 1.5));
            Wolf wolf = p.getWorld().spawn(l, Wolf.class, w -> {
                w.setTamed(true);
                w.setOwner(p);
                w.setAdult();
                w.setPersistent(false);
                w.getPersistentDataContainer().set(Keys.SUMMON, PersistentDataType.STRING, p.getUniqueId().toString());
                AttributeInstance dmg = w.getAttribute(Attribute.ATTACK_DAMAGE);
                if (dmg != null) dmg.setBaseValue(4 * pm * playerMult() * 1.5);
                AttributeInstance hp = w.getAttribute(Attribute.MAX_HEALTH);
                if (hp != null) {
                    hp.setBaseValue(40);
                    w.setHealth(40);
                }
            });
            list.add(wolf);
        }
        summons.put(p.getUniqueId(), list);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WOLF_GROWL, 1f, 0.8f);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            List<Entity> cur = summons.get(p.getUniqueId());
            if (cur == list) cleanup(p);
        }, seconds * 20L);
        return true;
    }

    /** Entfernt beschworene Wölfe eines Spielers. */
    public void cleanup(Player p) {
        List<Entity> list = summons.remove(p.getUniqueId());
        if (list == null) return;
        for (Entity e : list) {
            if (e.isValid()) {
                e.getWorld().spawnParticle(Particle.POOF, e.getLocation(), 8, 0.3, 0.3, 0.3, 0.02);
                e.remove();
            }
        }
    }
}
