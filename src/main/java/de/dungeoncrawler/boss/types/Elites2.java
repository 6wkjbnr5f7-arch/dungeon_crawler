package de.dungeoncrawler.boss.types;

import de.dungeoncrawler.boss.ActiveMob;
import de.dungeoncrawler.boss.BlockModel;
import de.dungeoncrawler.boss.CustomMobs;
import de.dungeoncrawler.boss.Fx;
import de.dungeoncrawler.boss.MobType;
import de.dungeoncrawler.hud.HudTask;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/** Spezialgegner aus 1.3.0: Nebelweber, Kettenwärter, Wurzelhirte, Grabschaufler. */
public final class Elites2 {
    private Elites2() {}

    public static List<MobType> all(CustomMobs m) {
        return List.of(new Nebelweber(m), new Kettenwaerter(m), new Wurzelhirte(m), new Grabschaufler(m));
    }

    static final Color WEB = Color.fromRGB(225, 225, 235);

    // ------------------------------------------------------------ Nebelweber

    /** Spinne mit Nebelsack: spuckt Netzklumpen, die ein klebriges Feld hinterlassen (verlangsamt stark). */
    public static final class Nebelweber extends MobType {
        Nebelweber(CustomMobs m) {
            super(m, "nebelweber", false, "Nebelweber", 36, 3, 1.0, 1.2);
            loot = 3;
            info = "Spuckt Netzklumpen – im weißen Kreis bleibt man kleben";
        }

        @Override
        public EntityType base() {
            return EntityType.SPIDER;
        }

        @Override
        protected BlockModel model() {
            return new BlockModel()
                    .part("sack", Material.WHITE_WOOL, 0, 0.75f, -0.75f, 0.7f, 0.55f, 0.75f)
                    .part("sack#streifen", Material.LIGHT_GRAY_WOOL, 0, 1.03f, -0.75f, 0.5f, 0.04f, 0.6f)
                    .part("auge#1", Material.SEA_LANTERN, 0.15f, 0.62f, 0.72f, 0.1f, 0.1f, 0.04f, null, true)
                    .part("auge#2", Material.SEA_LANTERN, -0.15f, 0.62f, 0.72f, 0.1f, 0.1f, 0.04f, null, true);
        }

        @Override
        public void tick(ActiveMob am) {
            if (am.age % 8 == 0) am.entity.getWorld().spawnParticle(Particle.WHITE_ASH, am.entity.getLocation().add(0, 0.8, 0), 3, 0.5, 0.3, 0.5, 0);
            if (--am.cooldown > 0) return;
            Player t = am.target();
            if (t == null || dist(am, t) > 16 || dist(am, t) < 2.5) {
                am.cooldown = 20;
                return;
            }
            am.cooldown = 110;
            Location target = t.getLocation();
            double r = 2.4;
            sound(am.entity.getLocation(), Sound.ENTITY_SPIDER_AMBIENT, 1.2f, 0.6f);
            Fx.telegraphCircle(plugin(), target, r, 26, WEB, () -> true, () -> {});
            Fx.lob(plugin(), am.entity.getLocation().add(0, 0.8, 0), target, Material.COBWEB, 26, 3, () -> true,
                    () -> webField(target, r));
        }

        private void webField(Location c, double r) {
            sound(c, Sound.BLOCK_WOOL_PLACE, 1.4f, 0.6f);
            List<BlockDisplay> parts = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                double a = Math.PI * 2 * i / 6 + rnd().nextDouble(0.4);
                double d = rnd().nextDouble(0.3, r - 0.4);
                Location at = c.clone().add(Math.cos(a) * d, 0.02, Math.sin(a) * d);
                at.setYaw(rnd().nextFloat() * 360);
                at.setPitch(0);
                parts.add(at.getWorld().spawn(at, BlockDisplay.class, b -> {
                    b.setBlock(Material.COBWEB.createBlockData());
                    b.setPersistent(false);
                    b.setTransformationMatrix(new Matrix4f().translate(-0.6f, 0, -0.6f).scale(1.2f, 0.05f, 1.2f));
                }));
            }
            new BukkitRunnable() {
                int t;

                @Override
                public void run() {
                    if (t >= 80) {
                        cancel();
                        parts.forEach(Entity::remove);
                        return;
                    }
                    if (t % 10 == 0) Fx.ring(c, r, WEB, 0.8f);
                    for (Player p : Fx.players(c, r)) {
                        p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 25, 3, false, false, true));
                        if (t % 20 == 0) HudTask.notice(p, "<white>Du klebst im Netz fest! Raus aus dem Kreis.", 1500);
                    }
                    t += 5;
                }
            }.runTaskTimer(plugin(), 0L, 5L);
        }
    }

    // ------------------------------------------------------------ Kettenwärter

    /** Gefängniswärter mit Kettenhaken: zieht Spieler aus der Gruppe zu sich heran. */
    public static final class Kettenwaerter extends MobType {
        Kettenwaerter(CustomMobs m) {
            super(m, "kettenwaerter", false, "Kettenwärter", 48, 5, 0.95, 1.1);
            loot = 3;
            info = "Wirft einen Kettenhaken und zieht dich heran (graue Linie warnt) – zur Seite ausweichen";
        }

        @Override
        public EntityType base() {
            return EntityType.VINDICATOR;
        }

        @Override
        protected void configure(LivingEntity e) {
            if (e.getEquipment() != null) e.getEquipment().setItemInMainHand(new ItemStack(Material.IRON_AXE));
        }

        @Override
        protected BlockModel model() {
            return new BlockModel()
                    .part("kette#1", Material.IRON_CHAIN, 0.25f, 1.3f, -0.33f, 0.12f, 0.75f, 0.12f)
                    .part("kette#2", Material.IRON_CHAIN, -0.25f, 1.3f, -0.33f, 0.12f, 0.75f, 0.12f)
                    .part("rolle", Material.IRON_BLOCK, 0, 1.0f, -0.36f, 0.6f, 0.22f, 0.22f)
                    .part("schluessel", Material.GOLD_BLOCK, 0.28f, 0.85f, 0.2f, 0.08f, 0.22f, 0.04f, null, true)
                    .part("haken", Material.ANVIL, -0.38f, 0.95f, 0.3f, 0.18f, 0.25f, 0.12f);
        }

        @Override
        public void tick(ActiveMob am) {
            if (am.busy || --am.cooldown > 0) return;
            Player t = am.target();
            if (t == null || dist(am, t) > 12 || dist(am, t) < 4) {
                am.cooldown = 20;
                return;
            }
            freeze(am, true);
            Location o = am.entity.getLocation();
            Vector dir = Fx.flatDir(o, t.getLocation());
            o.setDirection(dir);
            am.entity.setRotation(o.getYaw(), 0);
            double len = Math.min(12, dist(am, t) + 1.5);
            sound(o, Sound.BLOCK_CHAIN_PLACE, 1.5f, 0.6f);
            Fx.telegraphLine(plugin(), o, dir, len, 22, Color.fromRGB(150, 150, 160), am::alive, () -> {
                freeze(am, false);
                am.cooldown = 140;
                sound(o, Sound.ENTITY_FISHING_BOBBER_THROW, 1.5f, 0.5f);
                for (double d = 0.5; d <= len; d += 0.4) {
                    o.getWorld().spawnParticle(Particle.BLOCK, o.clone().add(dir.clone().multiply(d)).add(0, 1.1, 0), 1, 0, 0, 0, 0,
                            Material.IRON_CHAIN.createBlockData());
                }
                for (Player p : Fx.players(o, len + 0.5)) {
                    Vector to = p.getLocation().toVector().subtract(o.toVector()).setY(0);
                    double along = to.dot(dir);
                    double side = to.clone().subtract(dir.clone().multiply(along)).length();
                    if (along < 0 || along > len || side > 1.2) continue;
                    hit(am, p, 3);
                    Vector pull = o.toVector().subtract(p.getLocation().toVector()).setY(0);
                    p.setVelocity(pull.multiply(0.22).setY(0.35));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 1, false, false, true));
                    sound(p.getLocation(), Sound.BLOCK_CHAIN_BREAK, 1.5f, 0.8f);
                    HudTask.notice(p, "<gray>Der Kettenwärter hat dich am Haken!", 2000);
                }
            });
        }
    }

    // ------------------------------------------------------------ Wurzelhirte

    /** Waldschrat mit Geweih aus Ästen: heilt Gegner in der Nähe, hält Abstand. Zuerst ausschalten! */
    public static final class Wurzelhirte extends MobType {
        Wurzelhirte(CustomMobs m) {
            super(m, "wurzelhirte", false, "Wurzelhirte", 42, 3, 0.9, 1.15);
            loot = 3;
            info = "Heilt Gegner in der Nähe (grüner Kreis) – zuerst ausschalten!";
        }

        @Override
        public EntityType base() {
            return EntityType.HUSK;
        }

        @Override
        protected void configure(LivingEntity e) {
            EntityEquipment eq = e.getEquipment();
            if (eq != null) {
                eq.clear();
                eq.setHelmet(new ItemStack(Material.MOSS_BLOCK));
                eq.setChestplate(Elites.leather(Material.LEATHER_CHESTPLATE, Color.fromRGB(80, 60, 35)));
                eq.setItemInMainHand(new ItemStack(Material.STICK));
            }
        }

        @Override
        protected BlockModel model() {
            float h = 1.15f;
            return new BlockModel()
                    .part("ast#l1", Material.OAK_LOG, 0.22f * h, 2.15f * h, 0, 0.08f, 0.45f, 0.08f)
                    .part("ast#l2", Material.OAK_LOG, 0.36f * h, 2.3f * h, 0, 0.22f, 0.07f, 0.07f)
                    .part("ast#r1", Material.OAK_LOG, -0.22f * h, 2.15f * h, 0, 0.08f, 0.45f, 0.08f)
                    .part("ast#r2", Material.OAK_LOG, -0.36f * h, 2.3f * h, 0, 0.22f, 0.07f, 0.07f)
                    .part("blatt#1", Material.AZALEA_LEAVES, 0.45f * h, 2.38f * h, 0, 0.16f, 0.12f, 0.16f)
                    .part("blatt#2", Material.FLOWERING_AZALEA_LEAVES, -0.45f * h, 2.38f * h, 0, 0.16f, 0.12f, 0.16f)
                    .part("schulter", Material.MOSS_BLOCK, 0, 1.5f * h, 0, 0.75f, 0.12f, 0.4f);
        }

        @Override
        public void tick(ActiveMob am) {
            Location l = am.entity.getLocation();
            Player t = am.target();
            if (t != null && am.age % 10 == 0 && am.entity instanceof Mob mob && dist(am, t) < 7) {
                mob.getPathfinder().moveTo(l.clone().add(Fx.flatDir(t.getLocation(), l).multiply(6)), 1.2);
            }
            if (am.age % 12 == 0) l.getWorld().spawnParticle(Particle.FALLING_SPORE_BLOSSOM, l.clone().add(0, 2.3, 0), 2, 0.3, 0.1, 0.3, 0);
            int beat = am.age % 120;
            if (beat == 90) {
                Fx.telegraphCircle(plugin(), l, 8, 30, Fx.GREEN, am::alive, () -> heal(am));
                sound(l, Sound.BLOCK_AZALEA_LEAVES_HIT, 1.5f, 0.6f);
            }
        }

        private void heal(ActiveMob am) {
            Location l = am.entity.getLocation();
            sound(l, Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.6f);
            for (Entity e : l.getWorld().getNearbyEntities(l, 8, 4, 8)) {
                if (!(e instanceof LivingEntity le) || !(e instanceof Enemy) || e instanceof Player) continue;
                var max = le.getAttribute(Attribute.MAX_HEALTH);
                if (max == null) continue;
                le.setHealth(Math.min(max.getValue(), le.getHealth() + max.getValue() * 0.25));
                le.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, le.getLocation().add(0, 1.5, 0), 6, 0.3, 0.4, 0.3, 0);
            }
        }
    }

    // ------------------------------------------------------------ Grabschaufler

    /** Totengräber mit Schaufel: gräbt sich ein, wühlt unter der Erde heran und bricht unter dir hervor. */
    public static final class Grabschaufler extends MobType {
        Grabschaufler(CustomMobs m) {
            super(m, "grabschaufler", false, "Grabschaufler", 40, 5, 1.0, 1.0);
            loot = 3;
            info = "Gräbt sich ein und bricht unter dir hervor (brauner Kreis) – in Bewegung bleiben";
        }

        @Override
        public EntityType base() {
            return EntityType.ZOMBIE;
        }

        @Override
        protected void configure(LivingEntity e) {
            EntityEquipment eq = e.getEquipment();
            if (eq != null) {
                eq.clear();
                Color c = Color.fromRGB(60, 50, 40);
                eq.setHelmet(Elites.leather(Material.LEATHER_HELMET, c));
                eq.setChestplate(Elites.leather(Material.LEATHER_CHESTPLATE, Color.fromRGB(95, 80, 60)));
                eq.setItemInMainHand(new ItemStack(Material.IRON_SHOVEL));
            }
        }

        @Override
        protected BlockModel model() {
            return new BlockModel()
                    .part("laterne", Material.LANTERN, 0.32f, 1.05f, 0.05f, 0.18f, 0.22f, 0.18f, null, true)
                    .part("sack", Material.BROWN_WOOL, -0.05f, 1.15f, -0.32f, 0.45f, 0.5f, 0.25f);
        }

        @Override
        public void tick(ActiveMob am) {
            if (am.flag("buried")) {
                buriedTick(am);
                return;
            }
            if (am.busy || --am.cooldown > 0) return;
            Player t = am.target();
            if (t == null || dist(am, t) > 18 || dist(am, t) < 4) {
                am.cooldown = 20;
                return;
            }
            // eingraben
            Location l = am.entity.getLocation();
            sound(l, Sound.BLOCK_GRAVEL_BREAK, 1.5f, 0.6f);
            l.getWorld().spawnParticle(Particle.BLOCK, l, 30, 0.4, 0.2, 0.4, 0, Material.COARSE_DIRT.createBlockData());
            am.entity.setInvisible(true);
            am.entity.setInvulnerable(true);
            am.entity.setCustomNameVisible(false);
            if (am.model != null) am.model.setBob(-2.2f);
            freeze(am, true);
            am.data.put("buried", true);
            am.data.put("buriedTicks", 0);
            am.data.put("victim", t);
        }

        private void buriedTick(ActiveMob am) {
            int bt = am.num("buriedTicks") + 1;
            am.data.put("buriedTicks", bt);
            Player t = am.data.get("victim") instanceof Player p && p.isValid() && !p.isDead() ? p : null;
            Location l = am.entity.getLocation();
            if (t == null || !t.getWorld().equals(l.getWorld())) {
                surface(am, null);
                return;
            }
            if (bt < 40) {
                // unter der Erde heranwühlen
                Vector step = Fx.flatDir(l, t.getLocation()).multiply(0.35);
                Location next = l.clone().add(step);
                if (next.getBlock().isPassable()) am.entity.teleport(next.setDirection(step));
                if (bt % 2 == 0) l.getWorld().spawnParticle(Particle.BLOCK, l.clone().add(0, 0.1, 0), 6, 0.3, 0.05, 0.3, 0,
                        Material.COARSE_DIRT.createBlockData());
                if (bt % 8 == 0) sound(l, Sound.BLOCK_ROOTED_DIRT_BREAK, 1f, 0.6f);
                return;
            }
            if (bt == 40) {
                Location spot = t.getLocation();
                am.data.put("spot", spot);
                Fx.telegraphCircle(plugin(), spot, 1.8, 18, Fx.BROWN, am::alive, () -> surface(am, spot));
            }
        }

        private void surface(ActiveMob am, Location spot) {
            am.data.put("buried", false);
            Location at = spot != null ? Moorkoenigin.ground(spot) : am.entity.getLocation();
            am.entity.teleport(at);
            am.entity.setInvisible(false);
            am.entity.setInvulnerable(false);
            am.entity.setCustomNameVisible(true);
            if (am.model != null) am.model.setBob(0);
            freeze(am, false);
            am.cooldown = 160;
            sound(at, Sound.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 1.2f, 0.7f);
            at.getWorld().spawnParticle(Particle.BLOCK, at, 50, 0.8, 0.3, 0.8, 0, Material.COARSE_DIRT.createBlockData());
            if (spot == null) return;
            for (Player p : Fx.players(at, 1.8)) {
                hit(am, p, 7);
                p.setVelocity(new Vector(0, 0.85, 0));
            }
        }

        @Override
        public void onHurt(ActiveMob am, EntityDamageByEntityEvent e) {
            if (am.flag("buried")) e.setCancelled(true);
        }

        @Override
        public void cleanup(ActiveMob am) {
            am.entity.setInvulnerable(false);
        }
    }

    /** Hilfsfunktion für leuchtende Effekt-Displays. */
    static BlockDisplay glowBlock(Location at, Material mat, Matrix4f m) {
        return at.getWorld().spawn(at, BlockDisplay.class, b -> {
            b.setBlock(mat.createBlockData());
            b.setPersistent(false);
            b.setBrightness(new Display.Brightness(15, 15));
            b.setTransformationMatrix(m);
        });
    }
}
