package de.dungeoncrawler.ability;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.core.Keys;
import de.dungeoncrawler.gear.Gear;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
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
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Alle Artefakt-Fähigkeiten, ausgelöst von Spielern oder Arena-NPCs. Werte kommen aus artifacts.yml, Schaden skaliert mit der Stärke. */
public final class Abilities {
    private static int abilityDepth;

    private final DungeonCrawler plugin;
    private final Map<UUID, List<Entity>> summons = new HashMap<>();
    /** Schutz der Bollwerkglocke: Spieler -> (Ende in ms, Faktor auf erlittenen Schaden). */
    private final Map<UUID, double[]> shields = new HashMap<>();
    /** Alle noch lebenden Effekt-Displays (für das Aufräumen beim Plugin-Stopp). */
    private final java.util.Set<Entity> fxEntities = new java.util.HashSet<>();

    public Abilities(DungeonCrawler plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------ Hilfen

    public static boolean isAbilityDamage() {
        return abilityDepth > 0;
    }

    /** Schaden durch Fähigkeiten: zählt als Treffer des Kämpfers (Kills, Belohnungen). */
    public static void damage(LivingEntity target, double amount, LivingEntity source) {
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

    /** Alles, was {@code p} bekämpft: Gegner im Umkreis und im Duell den anderen Kämpfer. */
    public List<LivingEntity> targetsNear(Location l, double radius, LivingEntity p) {
        List<LivingEntity> out = enemiesNear(l, radius);
        LivingEntity rival = plugin.arena().opponent(p);
        if (rival != null && rival.getWorld().equals(l.getWorld()) && rival.getLocation().distanceSquared(l) <= radius * radius) out.add(rival);
        return out;
    }

    /** Alle, denen Heilung und Schutz von {@code p} zugutekommen: Spieler im Umkreis außer dem Duellgegner; ein NPC hilft nur sich selbst. */
    private List<LivingEntity> alliesNear(Location l, double radius, LivingEntity p) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity o : p instanceof Player ? l.getWorld().getPlayers() : List.of(p)) {
            if (o.isDead() || !o.getWorld().equals(l.getWorld()) || o.getLocation().distanceSquared(l) > radius * radius) continue;
            if (o instanceof Player pl && !plugin.dungeon().isActive(pl) || o.equals(plugin.arena().opponent(p))) continue;
            out.add(o);
        }
        return out;
    }

    /** Ist der Auslöser noch da (Spieler online, NPC nicht entfernt)? */
    private static boolean present(LivingEntity p) {
        return p instanceof Player pl ? pl.isOnline() : p.isValid();
    }

    /** Hinweiston: Die Fähigkeit findet gerade kein Ziel. */
    private static void failed(LivingEntity p) {
        if (p instanceof Player pl) pl.playSound(pl.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.6f, 1f);
    }

    private double playerMult() {
        return plugin.getConfig().getDouble("combat.player-damage-multiplier", 1.6);
    }

    private Location targetPoint(LivingEntity p, double range) {
        RayTraceResult r = p.rayTraceBlocks(range);
        if (plugin.arena().inDuel(p)) return arenaPoint(p, r, range);
        if (r != null) return r.getHitPosition().toLocation(p.getWorld());
        Location l = p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(range));
        return l.getWorld().getHighestBlockAt(l).getLocation().add(0.5, 1, 0.5);
    }

    /** Zielpunkt in der Arena: immer auf dem Boden, auch wenn der Blick an der unsichtbaren Barriere endet. */
    private static Location arenaPoint(LivingEntity p, RayTraceResult hit, double range) {
        Location eye = p.getEyeLocation();
        double d = hit == null ? range : Math.max(0, hit.getHitPosition().distance(eye.toVector()) - 0.3);
        Location at = eye.add(eye.getDirection().multiply(d));
        RayTraceResult ground = at.getWorld().rayTraceBlocks(at, new Vector(0, -1, 0), 32);
        return ground == null ? at : ground.getHitPosition().toLocation(at.getWorld());
    }

    private void ring(Location c, double radius, Particle particle) {
        for (int i = 0; i < 32; i++) {
            double a = Math.PI * 2 * i / 32;
            c.getWorld().spawnParticle(particle, c.clone().add(Math.cos(a) * radius, 0.15, Math.sin(a) * radius), 1, 0, 0, 0, 0);
        }
    }

    // ------------------------------------------------------------ Auslösen

    /** @return true, wenn die Fähigkeit ausgelöst wurde (dann startet die Abklingzeit). */
    public boolean activate(LivingEntity p, Gear g) {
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
            case "raureifring" -> frostRing(p, c, pm);
            case "klingenwirbel" -> bladeWhirl(p, c, pm);
            case "irrlichtlaterne" -> wispLantern(p, c, pm);
            case "bollwerkglocke" -> bulwarkBell(p, c);
            case "sternenanker" -> starAnchor(p, c, pm);
            case "zeitsanduhr" -> hourglass(p, c);
            case "glutmeteor" -> meteor(p, c, pm);
            case "dornenranke" -> thornVines(p, c, pm);
            case "schattensprung" -> shadowStep(p, c);
            case Totem.ID -> {
                if (p instanceof Player pl) de.dungeoncrawler.hud.HudTask.notice(pl, "<gold>Das Totem wirkt von selbst, sobald du tödlich getroffen wirst.");
                yield false;
            }
            default -> {
                plugin.getLogger().warning("Artefakt ohne Fähigkeit: " + g.def.id());
                yield false;
            }
        };
    }

    private boolean healCircle(LivingEntity p, ConfigurationSection c, double pm) {
        Location center = p.getLocation();
        double radius = c.getDouble("radius", 5);
        int seconds = c.getInt("duration-seconds", 6);
        double pct = c.getDouble("heal-percent-per-second", 5) * pm / 100.0;
        p.getWorld().playSound(center, Sound.BLOCK_BEACON_ACTIVATE, 0.8f, 1.6f);
        new BukkitRunnable() {
            int ticks;

            @Override
            public void run() {
                if (ticks >= seconds * 2 || !present(p)) {
                    cancel();
                    return;
                }
                ticks++;
                ring(center, radius, Particle.HAPPY_VILLAGER);
                for (LivingEntity other : alliesNear(center, radius, p)) {
                    double max = plugin.dungeon().maxHealthOf(other);
                    other.setHealth(Math.min(max, other.getHealth() + max * pct / 2));
                    other.getWorld().spawnParticle(Particle.HEART, other.getLocation().add(0, 2, 0), 1, 0.2, 0.1, 0.2);
                }
            }
        }.runTaskTimer(plugin, 0L, 10L);
        return true;
    }

    private boolean flameWave(LivingEntity p, ConfigurationSection c, double pm) {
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
        for (LivingEntity le : targetsNear(origin, range, p)) {
            Vector to = le.getLocation().toVector().subtract(origin.toVector()).setY(0);
            if (to.lengthSquared() < 0.01 || to.normalize().dot(dir) >= cos) {
                damage(le, dmg, p);
                le.setFireTicks(Math.max(le.getFireTicks(), fire * 20));
            }
        }
        return true;
    }

    private boolean quake(LivingEntity p, ConfigurationSection c, double pm) {
        double radius = c.getDouble("radius", 4.5);
        double dmg = c.getDouble("damage", 6) * pm * playerMult();
        double kb = c.getDouble("knockback", 1.4);
        Location l = p.getLocation();
        l.getWorld().playSound(l, Sound.ENTITY_GENERIC_EXPLODE, 0.7f, 1.4f);
        l.getWorld().spawnParticle(Particle.EXPLOSION, l, 3, 1, 0.2, 1, 0);
        ring(l, radius, Particle.CLOUD);
        for (LivingEntity le : targetsNear(l, radius, p)) {
            damage(le, dmg, p);
            Vector away = le.getLocation().toVector().subtract(l.toVector()).setY(0);
            if (away.lengthSquared() < 0.01) away = new Vector(0.1, 0, 0);
            le.setVelocity(away.normalize().multiply(kb).setY(0.45));
            le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1));
        }
        return true;
    }

    private boolean dash(LivingEntity p, ConfigurationSection c) {
        Vector dir = p.getLocation().getDirection().setY(0).normalize().multiply(c.getDouble("dash", 1.6)).setY(0.25);
        p.setVelocity(dir);
        p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, c.getInt("speed-seconds", 5) * 20, 2, false, false, true));
        p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation(), 20, 0.3, 0.1, 0.3, 0.05);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_BREEZE_WIND_BURST, 0.8f, 1.2f);
        return true;
    }

    private boolean arrowRain(LivingEntity p, ConfigurationSection c, double pm) {
        Location target = targetPoint(p, 24);
        int count = c.getInt("arrows", 28);
        double radius = c.getDouble("radius", 4);
        double dmg = c.getDouble("damage", 5) * pm;
        target.getWorld().playSound(target, Sound.ENTITY_ARROW_SHOOT, 1f, 0.6f);
        new BukkitRunnable() {
            int spawned;

            @Override
            public void run() {
                if (spawned >= count || !present(p)) {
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

    private boolean poisonCloud(LivingEntity p, ConfigurationSection c, double pm) {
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
                if (ticks >= seconds * 2 || !present(p)) {
                    cancel();
                    return;
                }
                ticks++;
                target.getWorld().spawnParticle(Particle.DUST, target, 40, radius / 2, 0.6, radius / 2, 0, dust);
                for (LivingEntity le : targetsNear(target, radius, p)) damage(le, dps / 2, p);
            }
        }.runTaskTimer(plugin, 0L, 10L);
        return true;
    }

    private boolean thunder(LivingEntity p, ConfigurationSection c, double pm) {
        double range = c.getDouble("range", 14);
        int targets = c.getInt("targets", 3);
        double dmg = c.getDouble("damage", 16) * pm * playerMult();
        List<LivingEntity> list = targetsNear(p.getLocation(), range, p);
        if (list.isEmpty()) {
            failed(p);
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

    private boolean wolves(LivingEntity p, ConfigurationSection c, double pm) {
        cleanup(p);
        int count = c.getInt("wolves", 2);
        int seconds = c.getInt("duration-seconds", 25);
        List<Entity> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Location l = p.getLocation().add(ThreadLocalRandom.current().nextDouble(-1.5, 1.5), 0, ThreadLocalRandom.current().nextDouble(-1.5, 1.5));
            Wolf wolf = p.getWorld().spawn(l, Wolf.class, w -> {
                if (p instanceof Player owner) {
                    w.setTamed(true);
                    w.setOwner(owner);
                } else {
                    w.setAngry(true); // gezähmt ohne Besitzer (NPC) bliebe er nur sitzen
                }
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
            LivingEntity rival = plugin.arena().opponent(p);
            if (rival != null) wolf.setTarget(rival);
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

    // ------------------------------------------------------------ Effekt-Displays (1.2.0)

    /** Block-Display für Artefakt-Effekte. Matrix in Blöcken relativ zur Position. */
    private BlockDisplay fx(Location at, Material mat, Matrix4f m, boolean glow) {
        Location l = at.clone();
        l.setPitch(0);
        BlockDisplay d = l.getWorld().spawn(l, BlockDisplay.class, b -> {
            b.setBlock(mat.createBlockData());
            b.setPersistent(false);
            b.setTeleportDuration(2);
            b.setInterpolationDuration(2);
            b.setViewRange(1.0f);
            if (glow) b.setBrightness(new Display.Brightness(15, 15));
            b.setTransformationMatrix(m);
            b.getPersistentDataContainer().set(Keys.FX, PersistentDataType.STRING, "1");
        });
        fxEntities.add(d);
        return d;
    }

    /** Würfel mit Mittelpunkt (cx, cy, cz) und Größe (sx, sy, sz). */
    private static Matrix4f box(float cx, float cy, float cz, float sx, float sy, float sz) {
        return new Matrix4f().translate(cx - sx / 2, cy - sy / 2, cz - sz / 2).scale(sx, sy, sz);
    }

    private static void morph(BlockDisplay d, Matrix4f m, int ticks) {
        if (d == null || !d.isValid()) return;
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(Math.max(1, ticks));
        d.setTransformationMatrix(m);
    }

    private void removeLater(List<? extends Entity> list, long ticks) {
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            for (Entity e : list) {
                e.remove();
                fxEntities.remove(e);
            }
        }, ticks);
    }

    /** Raureifring: Eissplitter schießen ringförmig nach außen, Gegner frieren ein. */
    private boolean frostRing(LivingEntity p, ConfigurationSection c, double pm) {
        double radius = c.getDouble("radius", 5);
        double dmg = c.getDouble("damage", 5) * pm * playerMult();
        int freeze = c.getInt("freeze-seconds", 3);
        Location l = p.getLocation();
        List<BlockDisplay> shards = new ArrayList<>();
        for (int i = 0; i < 14; i++) {
            Location at = l.clone();
            at.setYaw(i * 360f / 14);
            BlockDisplay d = fx(at, i % 2 == 0 ? Material.PACKED_ICE : Material.BLUE_ICE, box(0, 0.3f, 0.6f, 0.15f, 0.5f, 0.15f), true);
            shards.add(d);
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            float r = (float) radius;
            for (BlockDisplay d : shards) morph(d, box(0, 0.5f, r, 0.45f, 1.1f, 0.45f), 6);
        }, 2L);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            for (BlockDisplay d : shards) morph(d, box(0, 0.05f, (float) radius, 0.05f, 0.05f, 0.05f), 8);
        }, 24L);
        removeLater(shards, 34L);
        l.getWorld().playSound(l, Sound.BLOCK_GLASS_BREAK, 1f, 0.6f);
        l.getWorld().playSound(l, Sound.ENTITY_PLAYER_HURT_FREEZE, 1f, 1.2f);
        ring(l, radius, Particle.SNOWFLAKE);
        for (LivingEntity le : targetsNear(l, radius, p)) {
            damage(le, dmg, p);
            le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, freeze * 20, 6, false, true));
            le.setFreezeTicks(Math.max(le.getFreezeTicks(), freeze * 20 + 140));
            le.getWorld().spawnParticle(Particle.SNOWFLAKE, le.getLocation().add(0, 1, 0), 12, 0.3, 0.6, 0.3, 0.01);
        }
        return true;
    }

    /** Klingenwirbel: drei Klingen kreisen um den Spieler und treffen alles im Umkreis. */
    private boolean bladeWhirl(LivingEntity p, ConfigurationSection c, double pm) {
        double radius = c.getDouble("radius", 2.8);
        int seconds = c.getInt("duration-seconds", 4);
        double dmg = c.getDouble("damage-per-hit", 3) * pm * playerMult();
        float r = (float) (radius - 0.6);
        List<BlockDisplay> blades = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            Location at = p.getLocation();
            at.setYaw(i * 120f);
            BlockDisplay blade = fx(at, Material.IRON_BLOCK, box(0, 1.0f, r, 0.08f, 0.12f, 1.1f), false);
            BlockDisplay hilt = fx(at, Material.GOLD_BLOCK, box(0, 1.0f, r - 0.6f, 0.3f, 0.14f, 0.1f), false);
            blades.add(blade);
            blades.add(hilt);
        }
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_1, 0.8f, 1.4f);
        new BukkitRunnable() {
            int ticks;
            float yaw;

            @Override
            public void run() {
                if (ticks >= seconds * 20 || !present(p) || p.isDead()) {
                    cancel();
                    for (BlockDisplay d : blades) {
                        d.remove();
                        fxEntities.remove(d);
                    }
                    return;
                }
                ticks += 2;
                yaw += 40;
                Location base = p.getLocation();
                for (int i = 0; i < blades.size(); i++) {
                    BlockDisplay d = blades.get(i);
                    if (!d.isValid()) continue;
                    Location at = base.clone();
                    at.setYaw(yaw + (i / 2) * 120f);
                    at.setPitch(0);
                    d.teleport(at);
                }
                if (ticks % 10 == 0) {
                    p.getWorld().playSound(base, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.4f, 1.6f);
                    for (LivingEntity le : targetsNear(base, radius, p)) {
                        damage(le, dmg, p);
                        le.getWorld().spawnParticle(Particle.SWEEP_ATTACK, le.getLocation().add(0, 1, 0), 1);
                    }
                }
            }
        }.runTaskTimer(plugin, 1L, 2L);
        return true;
    }

    /** Irrlichtlaterne: eine Laterne schwebt über der Schulter und beschießt den nächsten Gegner. */
    private boolean wispLantern(LivingEntity p, ConfigurationSection c, double pm) {
        int seconds = c.getInt("duration-seconds", 10);
        double range = c.getDouble("range", 10);
        double dmg = c.getDouble("damage", 5) * pm * playerMult();
        int interval = Math.max(2, (int) Math.round(20 / Math.max(0.2, c.getDouble("shots-per-second", 2))));
        List<BlockDisplay> parts = new ArrayList<>();
        Location start = p.getLocation();
        parts.add(fx(start, Material.SOUL_LANTERN, box(0.8f, 2.3f, 0, 0.5f, 0.5f, 0.5f), true));
        parts.add(fx(start, Material.IRON_CHAIN, box(0.8f, 2.75f, 0, 0.12f, 0.4f, 0.12f), false));
        p.getWorld().playSound(start, Sound.BLOCK_SOUL_SAND_PLACE, 1f, 0.6f);
        new BukkitRunnable() {
            int ticks;

            @Override
            public void run() {
                if (ticks >= seconds * 20 || !present(p) || p.isDead()) {
                    cancel();
                    for (BlockDisplay d : parts) {
                        d.getWorld().spawnParticle(Particle.SOUL, d.getLocation().add(0.8, 2.3, 0), 8, 0.2, 0.2, 0.2, 0.02);
                        d.remove();
                        fxEntities.remove(d);
                    }
                    return;
                }
                ticks += 2;
                Location base = p.getLocation();
                base.setYaw(p.getYaw() + 90);
                base.setPitch(0);
                double bobY = Math.sin(ticks / 6.0) * 0.12;
                base.add(0, bobY, 0);
                for (BlockDisplay d : parts) if (d.isValid()) d.teleport(base);
                if (ticks % interval < 2) {
                    Vector side = p.getLocation().getDirection().setY(0).normalize().rotateAroundY(-Math.PI / 2).multiply(0.8);
                    Location from = p.getLocation().add(side).add(0, 2.3 + bobY, 0);
                    LivingEntity best = null;
                    double bestD = range * range;
                    for (LivingEntity le : targetsNear(from, range, p)) {
                        double d = le.getLocation().distanceSquared(from);
                        if (d < bestD && p.hasLineOfSight(le)) {
                            bestD = d;
                            best = le;
                        }
                    }
                    if (best != null) {
                        Location to = best.getLocation().add(0, best.getHeight() / 2, 0);
                        Vector step = to.toVector().subtract(from.toVector());
                        int n = (int) Math.max(2, step.length() * 3);
                        step.multiply(1.0 / n);
                        Location cur = from.clone();
                        for (int i = 0; i < n; i++) {
                            cur.add(step);
                            cur.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, cur, 1, 0, 0, 0, 0);
                        }
                        damage(best, dmg, p);
                        best.getWorld().playSound(to, Sound.ENTITY_ALLAY_HURT, 0.5f, 1.8f);
                    }
                }
            }
        }.runTaskTimer(plugin, 1L, 2L);
        return true;
    }

    /** Bollwerkglocke: eine Glocke aus Licht senkt sich über die Gruppe und dämpft Schaden. */
    private boolean bulwarkBell(LivingEntity p, ConfigurationSection c) {
        double radius = c.getDouble("radius", 6);
        int seconds = c.getInt("duration-seconds", 6);
        double factor = Math.max(0.05, 1 - c.getDouble("damage-reduction-percent", 40) / 100.0);
        Location center = p.getLocation();
        center.setYaw(0);
        float r = (float) radius;
        float[][] layers = {{0.2f, 2f * r, 0.4f}, {0.8f, 1.8f * r, 0.8f}, {1.8f, 1.45f * r, 1.2f}, {3.0f, r, 1.2f}, {4.0f, 0.5f * r, 0.8f}};
        List<BlockDisplay> parts = new ArrayList<>();
        for (float[] layer : layers) {
            BlockDisplay d = fx(center, Material.YELLOW_STAINED_GLASS, box(0, layer[0] + 8, 0, layer[1], layer[2], layer[1]), true);
            parts.add(d);
        }
        BlockDisplay knob = fx(center, Material.GOLD_BLOCK, box(0, 4.7f + 8, 0, 0.6f, 0.6f, 0.6f), true);
        parts.add(knob);
        // von oben herabsenken
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            for (int i = 0; i < layers.length; i++) {
                morph(parts.get(i), box(0, layers[i][0] + layers[i][2] / 2, 0, layers[i][1], layers[i][2], layers[i][1]), 8);
            }
            morph(knob, box(0, 4.7f + 0.6f, 0, 0.6f, 0.6f, 0.6f), 8);
        }, 2L);
        removeLater(parts, seconds * 20L);
        long until = System.currentTimeMillis() + seconds * 1000L;
        for (LivingEntity other : alliesNear(center, radius, p)) {
            shields.put(other.getUniqueId(), new double[]{until, factor});
            other.getWorld().spawnParticle(Particle.WAX_ON, other.getLocation().add(0, 1, 0), 10, 0.4, 0.6, 0.4, 0);
        }
        center.getWorld().playSound(center, Sound.BLOCK_BELL_USE, 1.2f, 0.7f);
        center.getWorld().playSound(center, Sound.BLOCK_BELL_RESONATE, 1f, 1f);
        return true;
    }

    /** Faktor auf erlittenen Schaden durch die Bollwerkglocke (1 = kein Schutz). */
    public double shieldFactor(LivingEntity p) {
        double[] s = shields.get(p.getUniqueId());
        if (s == null) return 1;
        if (s[0] < System.currentTimeMillis()) {
            shields.remove(p.getUniqueId());
            return 1;
        }
        return s[1];
    }

    /** Sternenanker: ein Anker stürzt herab, zieht Gegner zusammen und schlägt ein. */
    private boolean starAnchor(LivingEntity p, ConfigurationSection c, double pm) {
        Location target = targetPoint(p, 20);
        double radius = c.getDouble("radius", 6);
        double pull = c.getDouble("pull", 0.9);
        double dmg = c.getDouble("damage", 22) * pm * playerMult();
        Location sky = target.clone().add(0, 12, 0);
        sky.setYaw(p.getYaw());
        List<BlockDisplay> parts = new ArrayList<>();
        parts.add(fx(sky, Material.IRON_BLOCK, box(0, 1.6f, 0, 0.3f, 2.6f, 0.3f), false));       // Schaft
        parts.add(fx(sky, Material.IRON_BLOCK, box(0, 2.4f, 0, 1.4f, 0.25f, 0.25f), false));     // Querstock
        parts.add(fx(sky, Material.GOLD_BLOCK, box(0, 3.1f, 0, 0.5f, 0.5f, 0.2f), true));        // Ring
        parts.add(fx(sky, Material.IRON_BLOCK, box(0, 0.35f, 0, 1.8f, 0.3f, 0.3f), false));      // Bogen unten
        parts.add(fx(sky, Material.IRON_BLOCK, box(0.95f, 0.65f, 0, 0.3f, 0.7f, 0.3f), false));  // Flunke rechts
        parts.add(fx(sky, Material.IRON_BLOCK, box(-0.95f, 0.65f, 0, 0.3f, 0.7f, 0.3f), false)); // Flunke links
        parts.add(fx(sky, Material.SEA_LANTERN, box(0, 1.6f, 0, 0.36f, 0.36f, 0.36f), true));    // Sternenkern
        for (BlockDisplay d : parts) d.setTeleportDuration(10);
        // Landestelle markieren
        ring(target, radius, Particle.END_ROD);
        target.getWorld().playSound(target, Sound.ENTITY_PHANTOM_SWOOP, 1f, 0.6f);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            Location ground = target.clone();
            ground.setYaw(p.getYaw());
            for (BlockDisplay d : parts) if (d.isValid()) d.teleport(ground);
        }, 2L);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!present(p)) return;
            World w = target.getWorld();
            w.playSound(target, Sound.ENTITY_GENERIC_EXPLODE, 1f, 0.7f);
            w.playSound(target, Sound.BLOCK_ANVIL_LAND, 1f, 0.5f);
            w.spawnParticle(Particle.EXPLOSION, target, 4, 1, 0.2, 1, 0);
            w.spawnParticle(Particle.END_ROD, target, 40, radius / 2, 0.3, radius / 2, 0.05);
            for (LivingEntity le : targetsNear(target, radius, p)) {
                Vector in = target.toVector().subtract(le.getLocation().toVector()).setY(0);
                if (in.lengthSquared() > 0.01) le.setVelocity(in.normalize().multiply(pull).setY(0.3));
                damage(le, dmg, p);
            }
        }, 12L);
        removeLater(parts, 40L);
        return true;
    }

    // ------------------------------------------------------------ Artefakte (1.3.0)

    /** Zeitsanduhr: eine schwebende Sanduhr verlangsamt alle Gegner in der Zone stark. */
    private boolean hourglass(LivingEntity p, ConfigurationSection c) {
        double radius = c.getDouble("radius", 7);
        int seconds = c.getInt("duration-seconds", 5);
        int amp = Math.max(0, (int) Math.round(c.getDouble("slow-percent", 70) / 15.0) - 1);
        Location center = p.getLocation();
        center.setYaw(0);
        List<BlockDisplay> parts = new ArrayList<>();
        parts.add(fx(center, Material.GOLD_BLOCK, box(0, 3.0f, 0, 0.9f, 0.12f, 0.9f), true));   // Deckel
        parts.add(fx(center, Material.GOLD_BLOCK, box(0, 1.9f, 0, 0.9f, 0.12f, 0.9f), true));   // Boden
        parts.add(fx(center, Material.GLASS, box(0, 2.7f, 0, 0.6f, 0.45f, 0.6f), false));       // oberer Kolben
        parts.add(fx(center, Material.GLASS, box(0, 2.2f, 0, 0.6f, 0.45f, 0.6f), false));       // unterer Kolben
        parts.add(fx(center, Material.GLASS, box(0, 2.45f, 0, 0.18f, 0.12f, 0.18f), false));    // Hals
        BlockDisplay sandTop = fx(center, Material.SAND, box(0, 2.7f, 0, 0.45f, 0.35f, 0.45f), true);
        BlockDisplay sandBottom = fx(center, Material.SAND, box(0, 2.0f, 0, 0.45f, 0.02f, 0.45f), true);
        parts.add(sandTop);
        parts.add(sandBottom);
        for (float[] o : new float[][]{{0.4f, 0.4f}, {-0.4f, 0.4f}, {0.4f, -0.4f}, {-0.4f, -0.4f}}) {
            parts.add(fx(center, Material.GOLD_BLOCK, box(o[0], 2.45f, o[1], 0.08f, 1.1f, 0.08f), true)); // Säulen
        }
        int ticksTotal = seconds * 20;
        morph(sandTop, box(0, 2.55f, 0, 0.45f, 0.02f, 0.45f), ticksTotal);
        morph(sandBottom, box(0, 2.15f, 0, 0.45f, 0.3f, 0.45f), ticksTotal);
        center.getWorld().playSound(center, Sound.BLOCK_BEACON_POWER_SELECT, 1f, 0.6f);
        center.getWorld().playSound(center, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1f, 0.5f);
        new BukkitRunnable() {
            int ticks;

            @Override
            public void run() {
                if (ticks >= ticksTotal || !present(p)) {
                    cancel();
                    for (BlockDisplay d : parts) {
                        d.remove();
                        fxEntities.remove(d);
                    }
                    return;
                }
                if (ticks % 10 == 0) {
                    ring(center, radius, Particle.WAX_OFF);
                    for (LivingEntity le : targetsNear(center, radius, p)) {
                        le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20, amp, false, true));
                        le.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 20, 0, false, false));
                        le.getWorld().spawnParticle(Particle.REVERSE_PORTAL, le.getLocation().add(0, 1, 0), 4, 0.3, 0.5, 0.3, 0.01);
                    }
                }
                if (ticks % 20 == 0) center.getWorld().playSound(center, Sound.BLOCK_NOTE_BLOCK_HAT, 0.6f, 0.5f);
                ticks += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);
        return true;
    }

    /** Glutmeteor: ein glühender Brocken stürzt auf den Zielpunkt. */
    private boolean meteor(LivingEntity p, ConfigurationSection c, double pm) {
        Location target = targetPoint(p, 22);
        double radius = c.getDouble("radius", 3.5);
        double dmg = c.getDouble("damage", 18) * pm * playerMult();
        int fire = c.getInt("fire-seconds", 4);
        Location sky = target.clone().add(4, 16, 4);
        List<BlockDisplay> parts = new ArrayList<>();
        parts.add(fx(sky, Material.MAGMA_BLOCK, box(0, 0.8f, 0, 1.3f, 1.3f, 1.3f), true));
        parts.add(fx(sky, Material.SHROOMLIGHT, box(0.15f, 1.0f, 0.15f, 1.45f, 0.9f, 0.9f), true));
        parts.add(fx(sky, Material.BLACKSTONE, box(-0.2f, 0.6f, -0.1f, 0.9f, 1.4f, 1.0f), false));
        for (BlockDisplay d : parts) d.setTeleportDuration(14);
        ring(target, radius, Particle.FLAME);
        target.getWorld().playSound(target, Sound.ENTITY_BLAZE_SHOOT, 1f, 0.5f);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            for (BlockDisplay d : parts) if (d.isValid()) d.teleport(target);
        }, 2L);
        new BukkitRunnable() {
            int t;

            @Override
            public void run() {
                if (++t > 7) {
                    cancel();
                    return;
                }
                double f = t / 8.0;
                Location trail = sky.clone().add(target.clone().subtract(sky).toVector().multiply(f)).add(0, 0.8, 0);
                trail.getWorld().spawnParticle(Particle.LARGE_SMOKE, trail, 4, 0.3, 0.3, 0.3, 0.01);
                trail.getWorld().spawnParticle(Particle.FLAME, trail, 6, 0.3, 0.3, 0.3, 0.02);
            }
        }.runTaskTimer(plugin, 2L, 2L);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            World w = target.getWorld();
            w.playSound(target, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 0.6f);
            w.playSound(target, Sound.BLOCK_LAVA_EXTINGUISH, 1f, 0.8f);
            w.spawnParticle(Particle.EXPLOSION_EMITTER, target, 1);
            w.spawnParticle(Particle.LAVA, target, 20, radius / 2, 0.2, radius / 2, 0);
            for (LivingEntity le : targetsNear(target, radius, p)) {
                damage(le, dmg, p);
                le.setFireTicks(Math.max(le.getFireTicks(), fire * 20));
                Vector away = le.getLocation().toVector().subtract(target.toVector()).setY(0);
                if (away.lengthSquared() > 0.01) le.setVelocity(away.normalize().multiply(0.6).setY(0.4));
            }
            // Brocken zerfällt in glühende Splitter
            for (BlockDisplay d : parts) morph(d, box(0, 0.05f, 0, 0.9f, 0.1f, 0.9f), 10);
        }, 16L);
        removeLater(parts, 40L);
        return true;
    }

    /** Dornenranke: Ranken schießen in Blickrichtung aus dem Boden und halten Gegner fest. */
    private boolean thornVines(LivingEntity p, ConfigurationSection c, double pm) {
        double range = c.getDouble("range", 9);
        double dmg = c.getDouble("damage", 6) * pm * playerMult();
        int root = (int) Math.round(c.getDouble("root-seconds", 2.5) * 20);
        Location origin = p.getLocation();
        Vector dir = origin.getDirection().setY(0).normalize();
        List<BlockDisplay> parts = new ArrayList<>();
        java.util.Set<UUID> hit = new java.util.HashSet<>();
        p.getWorld().playSound(origin, Sound.BLOCK_AZALEA_LEAVES_PLACE, 1.2f, 0.6f);
        int steps = (int) Math.ceil(range / 1.2);
        for (int i = 1; i <= steps; i++) {
            final int step = i;
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (!present(p)) return;
                Location at = origin.clone().add(dir.clone().multiply(step * 1.2));
                at.setYaw(ThreadLocalRandom.current().nextFloat() * 360);
                BlockDisplay stem = fx(at, Material.MOSS_BLOCK, box(0, -0.3f, 0, 0.35f, 0.1f, 0.35f), false);
                BlockDisplay spike = fx(at, Material.OAK_LEAVES, box(0.1f, -0.3f, 0, 0.18f, 0.1f, 0.18f), false);
                BlockDisplay thorn = fx(at, Material.MANGROVE_ROOTS,
                        box(-0.12f, -0.3f, 0.05f, 0.12f, 0.1f, 0.12f), false);
                parts.add(stem);
                parts.add(spike);
                parts.add(thorn);
                morph(stem, box(0, 0.5f, 0, 0.3f, 1.1f, 0.3f), 4);
                morph(spike, box(0.12f, 0.9f, 0, 0.2f, 0.7f, 0.2f), 5);
                morph(thorn, box(-0.15f, 0.6f, 0.08f, 0.14f, 0.9f, 0.14f), 6);
                at.getWorld().spawnParticle(Particle.BLOCK, at, 8, 0.3, 0.1, 0.3, 0, Material.MOSS_BLOCK.createBlockData());
                for (LivingEntity le : targetsNear(at, 1.6, p)) {
                    if (!hit.add(le.getUniqueId())) continue;
                    damage(le, dmg, p);
                    le.setVelocity(new Vector(0, 0, 0));
                    le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, root, 9, false, true));
                    // Hält Monster am Boden; Spieler und NPCs würde es beim Springen hochschleudern
                    if (le instanceof Enemy) le.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, root, 128, false, false));
                    le.getWorld().spawnParticle(Particle.SPORE_BLOSSOM_AIR, le.getLocation().add(0, 1, 0), 6, 0.3, 0.4, 0.3, 0);
                }
            }, i * 2L);
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            for (BlockDisplay d : parts) morph(d, box(0, -0.3f, 0, 0.1f, 0.05f, 0.1f), 8);
        }, steps * 2L + root);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            for (BlockDisplay d : parts) {
                d.remove();
                fxEntities.remove(d);
            }
        }, steps * 2L + root + 10);
        return true;
    }

    /** Schattensprung: Sprung nach vorne, an der alten Stelle bleibt ein Schatten, der Gegner ablenkt. */
    private boolean shadowStep(LivingEntity p, ConfigurationSection c) {
        double distance = c.getDouble("distance", 7);
        int seconds = c.getInt("decoy-seconds", 4);
        Location from = p.getLocation();
        Vector dir = from.getDirection().setY(0).normalize();
        Location dest = null;
        for (double d = distance; d >= 1.5; d -= 0.5) {
            Location test = from.clone().add(dir.clone().multiply(d));
            if (test.getBlock().isPassable() && test.clone().add(0, 1, 0).getBlock().isPassable()
                    && test.clone().add(0, -1, 0).getBlock().getType().isSolid()) {
                RayTraceResult wall = p.getWorld().rayTraceBlocks(from.clone().add(0, 1, 0), dir, d);
                if (wall == null) {
                    dest = test;
                    break;
                }
            }
        }
        if (dest == null) {
            failed(p);
            return false;
        }
        // Schatten als Köder (unverwundbarer Rüstungsständer in dunkler Rüstung)
        org.bukkit.entity.ArmorStand decoy = from.getWorld().spawn(from, org.bukkit.entity.ArmorStand.class, a -> {
            a.setPersistent(false);
            a.setInvulnerable(true);
            a.setArms(true);
            a.setBasePlate(false);
            a.setGravity(false);
            a.getPersistentDataContainer().set(Keys.SUMMON, PersistentDataType.STRING, p.getUniqueId().toString());
            Color shadow = Color.fromRGB(20, 14, 30);
            var eq = a.getEquipment();
            eq.setHelmet(dyed(Material.LEATHER_HELMET, shadow));
            eq.setChestplate(dyed(Material.LEATHER_CHESTPLATE, shadow));
            eq.setLeggings(dyed(Material.LEATHER_LEGGINGS, shadow));
            eq.setBoots(dyed(Material.LEATHER_BOOTS, shadow));
        });
        fxEntities.add(decoy);
        from.getWorld().spawnParticle(Particle.LARGE_SMOKE, from.clone().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.02);
        from.getWorld().playSound(from, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1f, 0.8f);
        dest.setYaw(from.getYaw());
        dest.setPitch(from.getPitch());
        p.teleport(dest);
        p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, dest.clone().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.05);
        p.getWorld().playSound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1.3f);
        new BukkitRunnable() {
            int ticks;

            @Override
            public void run() {
                if (ticks >= seconds * 20 || !decoy.isValid()) {
                    cancel();
                    if (decoy.isValid()) {
                        decoy.getWorld().spawnParticle(Particle.LARGE_SMOKE, decoy.getLocation().add(0, 1, 0), 20, 0.3, 0.6, 0.3, 0.02);
                        for (Entity e : decoy.getNearbyEntities(14, 6, 14)) {
                            if (e instanceof org.bukkit.entity.Mob m && m.getTarget() == decoy) m.setTarget(null);
                        }
                    }
                    decoy.remove();
                    fxEntities.remove(decoy);
                    return;
                }
                if (ticks % 10 == 0) {
                    decoy.getWorld().spawnParticle(Particle.SMOKE, decoy.getLocation().add(0, 1, 0), 6, 0.25, 0.6, 0.25, 0.01);
                    for (Entity e : decoy.getNearbyEntities(12, 5, 12)) {
                        if (e instanceof org.bukkit.entity.Mob m && isEnemy(e) && Keys.str(e, Keys.BOSS) == null) m.setTarget(decoy);
                    }
                }
                ticks += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);
        return true;
    }

    private static org.bukkit.inventory.ItemStack dyed(Material m, Color c) {
        org.bukkit.inventory.ItemStack it = new org.bukkit.inventory.ItemStack(m);
        if (it.getItemMeta() instanceof org.bukkit.inventory.meta.LeatherArmorMeta meta) {
            meta.setColor(c);
            it.setItemMeta(meta);
        }
        return it;
    }

    /** Beim Plugin-Stopp: alle Effekt-Displays entfernen. */
    public void shutdown() {
        for (Entity e : fxEntities) e.remove();
        fxEntities.clear();
        for (UUID id : new ArrayList<>(summons.keySet())) {
            List<Entity> list = summons.remove(id);
            if (list != null) list.forEach(Entity::remove);
        }
    }

    /** Entfernt Schild und beschworene Wölfe eines Kämpfers. */
    public void cleanup(LivingEntity p) {
        shields.remove(p.getUniqueId());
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
