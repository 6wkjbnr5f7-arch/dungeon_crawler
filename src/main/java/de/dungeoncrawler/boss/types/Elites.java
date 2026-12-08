package de.dungeoncrawler.boss.types;

import de.dungeoncrawler.boss.ActiveMob;
import de.dungeoncrawler.boss.BlockModel;
import de.dungeoncrawler.boss.CustomMobs;
import de.dungeoncrawler.boss.Fx;
import de.dungeoncrawler.boss.MobType;
import de.dungeoncrawler.combat.CombatListener;
import de.dungeoncrawler.util.Text;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Vex;
import org.bukkit.entity.Zombie;
import org.bukkit.entity.Enemy;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Spezialgegner (Elite): stärker als normale Monster, je eine besondere Eigenschaft. */
public final class Elites {
    private Elites() {}

    public static List<MobType> all(CustomMobs m) {
        return List.of(new Kriegstrommler(m), new Schattenpirscher(m), new Sporenbalg(m), new Sporling(m),
                new Schildwaechter(m), new Kristalldieb(m), new Funkenwerfer(m));
    }

    static ItemStack leather(Material m, Color c) {
        ItemStack it = new ItemStack(m);
        if (it.getItemMeta() instanceof LeatherArmorMeta meta) {
            meta.setColor(c);
            it.setItemMeta(meta);
        }
        return it;
    }

    // ------------------------------------------------------------ Kriegstrommler

    /** Trommelt alle 5 s: Gegner in der Nähe werden schneller und stärker. Hält Abstand. */
    public static final class Kriegstrommler extends MobType {
        Kriegstrommler(CustomMobs m) {
            super(m, "kriegstrommler", false, "Kriegstrommler", 40, 3, 1.0, 1);
            loot = 3;
            info = "Stärkt Gegner in der Nähe mit Trommelschlägen, hält Abstand – zuerst ausschalten!";
        }

        @Override
        public EntityType base() {
            return EntityType.PILLAGER;
        }

        @Override
        protected void configure(LivingEntity e) {
            if (e.getEquipment() != null) e.getEquipment().clear(); // ohne Armbrust
        }

        @Override
        protected BlockModel model() {
            return new BlockModel()
                    .part("trommel", Material.NOTE_BLOCK, 0, 1.15f, -0.42f, 0.6f, 0.45f, 0.35f)
                    .part("fell", Material.WHITE_WOOL, 0, 1.39f, -0.42f, 0.55f, 0.04f, 0.3f)
                    .part("gurt", Material.BROWN_WOOL, 0, 1.25f, -0.1f, 0.5f, 0.08f, 0.6f);
        }

        @Override
        public void tick(ActiveMob am) {
            Location l = am.entity.getLocation();
            Player t = am.target();
            // Abstand halten
            if (t != null && am.age % 10 == 0 && am.entity instanceof Mob mob && dist(am, t) < 6) {
                Vector away = Fx.flatDir(t.getLocation(), l).multiply(6);
                mob.getPathfinder().moveTo(l.clone().add(away), 1.3);
            }
            int beat = am.age % 100;
            if (beat == 70) Fx.ring(l, 10, Fx.ORANGE, 1.0f); // Ankündigung
            if (beat == 80 || beat == 86 || beat == 92) sound(l, Sound.BLOCK_NOTE_BLOCK_BASEDRUM, 2f, 0.6f);
            if (beat == 0 && am.age > 0) {
                sound(l, Sound.EVENT_RAID_HORN, 0.5f, 1.6f);
                l.getWorld().spawnParticle(Particle.NOTE, l.clone().add(0, 2, 0), 8, 0.5, 0.3, 0.5, 1);
                for (Entity e : l.getWorld().getNearbyEntities(l, 10, 5, 10)) {
                    if (e == am.entity || !(e instanceof LivingEntity le) || !(e instanceof Enemy)) continue;
                    le.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 120, 1, false, true));
                    le.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 120, 0, false, true));
                    le.getWorld().spawnParticle(Particle.ANGRY_VILLAGER, le.getLocation().add(0, 2, 0), 1);
                }
            }
        }
    }

    // ------------------------------------------------------------ Schattenpirscher

    /** Unsichtbar bis auf die Rüstung; erscheint hinter seinem Ziel. Vorher sammelt sich ein Schatten. */
    public static final class Schattenpirscher extends MobType {
        Schattenpirscher(CustomMobs m) {
            super(m, "schattenpirscher", false, "Schattenpirscher", 34, 5, 1.1, 1);
            loot = 3;
            info = "Fast unsichtbar, taucht hinter dir auf (violetter Schatten warnt)";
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
                Color c = Color.fromRGB(25, 15, 35);
                eq.setHelmet(leather(Material.LEATHER_HELMET, c));
                eq.setChestplate(leather(Material.LEATHER_CHESTPLATE, c));
                eq.setLeggings(leather(Material.LEATHER_LEGGINGS, c));
                eq.setBoots(leather(Material.LEATHER_BOOTS, c));
            }
            e.setInvisible(true);
            e.setSilent(true);
        }

        @Override
        public void tick(ActiveMob am) {
            Location l = am.entity.getLocation();
            if (am.age % 4 == 0) l.getWorld().spawnParticle(Particle.SMOKE, l.clone().add(0, 1, 0), 2, 0.2, 0.4, 0.2, 0);
            int visible = am.num("visible");
            if (visible > 0) {
                am.data.put("visible", visible - 1);
                if (visible == 1) am.entity.setInvisible(true);
            }
            if (am.busy || --am.cooldown > 0) return;
            Player t = am.target();
            if (t == null || dist(am, t) < 3 || dist(am, t) > 16) {
                am.cooldown = 20;
                return;
            }
            am.busy = true;
            for (int i = 0; i < 6; i++) {
                later(am, i * 3, () -> {
                    Location behind = t.getLocation().subtract(t.getLocation().getDirection().setY(0).normalize().multiply(1.6));
                    Fx.dust(behind.add(0, 1, 0), Fx.PURPLE, 1.5f, 8, 0.25);
                });
            }
            sound(t.getLocation(), Sound.ENTITY_ENDERMAN_AMBIENT, 0.6f, 1.6f);
            later(am, 18, () -> {
                am.busy = false;
                am.cooldown = 120;
                if (!t.isValid() || t.isDead() || !t.getWorld().equals(am.entity.getWorld())) return;
                Location behind = t.getLocation().subtract(t.getLocation().getDirection().setY(0).normalize().multiply(1.6));
                if (!behind.getBlock().isPassable() || !behind.clone().add(0, 1, 0).getBlock().isPassable()) return;
                behind.setDirection(Fx.flatDir(behind, t.getLocation()));
                l.getWorld().spawnParticle(Particle.LARGE_SMOKE, am.entity.getLocation().add(0, 1, 0), 15, 0.3, 0.6, 0.3, 0.02);
                am.entity.teleport(behind);
                sound(behind, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.7f);
                am.entity.setInvisible(false);
                am.data.put("visible", 60);
            });
        }
    }

    // ------------------------------------------------------------ Sporenbalg

    /** Pilzbefallener Zombie: platzt beim Tod in einer Giftwolke und setzt Sporlinge frei. */
    public static final class Sporenbalg extends MobType {
        Sporenbalg(CustomMobs m) {
            super(m, "sporenbalg", false, "Sporenbalg", 45, 4, 0.85, 1.25);
            loot = 3;
            info = "Platzt beim Tod: Giftwolke + 3 Sporlinge";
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
                eq.setHelmet(new ItemStack(Material.RED_MUSHROOM_BLOCK));
                eq.setChestplate(leather(Material.LEATHER_CHESTPLATE, Color.fromRGB(80, 110, 50)));
            }
        }

        @Override
        protected BlockModel model() {
            float h = 1.25f;
            return new BlockModel()
                    .part("pilz#1", Material.BROWN_MUSHROOM_BLOCK, 0.15f * h, 1.35f * h, -0.2f * h, 0.25f, 0.12f, 0.25f)
                    .part("pilz#2", Material.RED_MUSHROOM_BLOCK, -0.12f * h, 1.1f * h, -0.2f * h, 0.2f, 0.1f, 0.2f)
                    .part("pilz#3", Material.BROWN_MUSHROOM_BLOCK, 0.25f * h, 0.95f * h, 0.18f * h, 0.16f, 0.08f, 0.16f);
        }

        @Override
        public void tick(ActiveMob am) {
            if (am.age % 10 == 0) {
                am.entity.getWorld().spawnParticle(Particle.SPORE_BLOSSOM_AIR, am.entity.getLocation().add(0, 1.5, 0), 3, 0.4, 0.5, 0.4, 0);
            }
        }

        @Override
        public void onDeath(ActiveMob am, EntityDeathEvent e) {
            Location l = am.entity.getLocation();
            sound(l, Sound.BLOCK_FUNGUS_BREAK, 1.5f, 0.5f);
            sound(l, Sound.ENTITY_PUFFER_FISH_BLOW_UP, 1.2f, 0.6f);
            l.getWorld().spawnParticle(Particle.FALLING_SPORE_BLOSSOM, l.clone().add(0, 1, 0), 60, 1.5, 1, 1.5, 0);
            AreaEffectCloud c = l.getWorld().spawn(l, AreaEffectCloud.class, cl -> {
                cl.setRadius(3f);
                cl.setDuration(80);
                cl.setRadiusPerTick(-0.015f);
                cl.setColor(Color.fromRGB(120, 160, 40));
                cl.addCustomEffect(new PotionEffect(PotionEffectType.POISON, 60, 0), true);
                cl.setPersistent(false);
            });
            c.setSource(am.entity);
            for (int i = 0; i < 3; i++) {
                mobs.summon(am, "sporling", l.clone().add(rnd().nextDouble(-1, 1), 0.3, rnd().nextDouble(-1, 1)), null);
            }
        }
    }

    public static final class Sporling extends MobType {
        Sporling(CustomMobs m) {
            super(m, "sporling", false, "Sporling", 8, 2, 1.0, 1);
            hidden = true;
            loot = 0;
            info = "Entsteht aus einem Sporenbalg";
        }

        @Override
        public EntityType base() {
            return EntityType.ZOMBIE;
        }

        @Override
        protected void configure(LivingEntity e) {
            if (e instanceof Zombie z) z.setBaby();
            if (e.getEquipment() != null) {
                e.getEquipment().clear();
                e.getEquipment().setHelmet(new ItemStack(Material.BROWN_MUSHROOM_BLOCK));
            }
        }
    }

    // ------------------------------------------------------------ Schildwächter

    /** Trägt einen großen Schild: von vorne fast unverwundbar. Rammt mit dem Schild. */
    public static final class Schildwaechter extends MobType {
        Schildwaechter(CustomMobs m) {
            super(m, "schildwaechter", false, "Schildwächter", 50, 5, 0.9, 1.1);
            loot = 3;
            info = "Von vorne fast unverwundbar (85 % weniger Schaden) – greif von hinten an. Schildramme";
        }

        @Override
        public EntityType base() {
            return EntityType.VINDICATOR;
        }

        @Override
        protected BlockModel model() {
            return new BlockModel()
                    .part("schild", Material.SPRUCE_PLANKS, 0, 1.15f, 0.55f, 1.0f, 1.3f, 0.1f)
                    .part("rand#o", Material.IRON_BLOCK, 0, 1.8f, 0.56f, 1.04f, 0.08f, 0.12f)
                    .part("rand#u", Material.IRON_BLOCK, 0, 0.5f, 0.56f, 1.04f, 0.08f, 0.12f)
                    .part("wappen", Material.GOLD_BLOCK, 0, 1.2f, 0.61f, 0.3f, 0.3f, 0.03f);
        }

        @Override
        public void tick(ActiveMob am) {
            if (am.busy || --am.cooldown > 0) return;
            Player t = am.target();
            if (t == null || dist(am, t) > 9 || dist(am, t) < 3) {
                am.cooldown = 20;
                return;
            }
            freeze(am, true);
            Location o = am.entity.getLocation();
            Vector dir = Fx.flatDir(o, t.getLocation());
            o.setDirection(dir);
            am.entity.setRotation(o.getYaw(), 0);
            sound(o, Sound.ITEM_SHIELD_BLOCK, 1.2f, 0.6f);
            Fx.telegraphLine(plugin(), o, dir, 9, 20, Fx.RED, am::alive, () -> {
                freeze(am, false);
                Set<UUID> hit = new HashSet<>();
                for (int i = 0; i < 8; i++) {
                    later(am, i, () -> {
                        am.entity.setVelocity(dir.clone().multiply(1.1).setY(-0.1));
                        for (Player p : Fx.players(am.entity.getLocation(), 1.6)) {
                            if (hit.add(p.getUniqueId())) {
                                hit(am, p, 5);
                                Fx.knock(p, am.entity.getLocation(), 1.4, 0.5);
                                sound(p.getLocation(), Sound.ITEM_SHIELD_BREAK, 1f, 0.8f);
                            }
                        }
                    });
                }
                am.cooldown = 160;
            });
        }

        @Override
        public void onHurt(ActiveMob am, EntityDamageByEntityEvent e) {
            Entity d = e.getDamager();
            Location from = d.getLocation();
            if (d instanceof Projectile pr && pr.getShooter() instanceof Entity s && d.getVelocity().lengthSquared() < 0.01) {
                from = s.getLocation();
            }
            Location me = am.entity.getLocation();
            Vector facing = new Vector(-Math.sin(Math.toRadians(am.entity.getBodyYaw())), 0, Math.cos(Math.toRadians(am.entity.getBodyYaw())));
            if (Fx.inCone(me, facing, from, 100, 110)) {
                e.setDamage(e.getDamage() * 0.15);
                sound(me, Sound.ITEM_SHIELD_BLOCK, 1f, 1f);
                me.getWorld().spawnParticle(Particle.CRIT, me.clone().add(facing.multiply(0.6)).add(0, 1.2, 0), 6, 0.3, 0.3, 0.3, 0.1);
            }
        }
    }

    // ------------------------------------------------------------ Kristalldieb

    /** Fliegender Dieb: stiehlt Kristalle statt Schaden zu machen und flieht. Wer ihn erwischt, bekommt das Doppelte. */
    public static final class Kristalldieb extends MobType {
        Kristalldieb(CustomMobs m) {
            super(m, "kristalldieb", false, "Kristalldieb", 16, 1, 1.0, 1.2);
            loot = 1;
            info = "Stiehlt Kristalle und flieht – erwische ihn, um das Doppelte zurückzubekommen";
        }

        @Override
        public EntityType base() {
            return EntityType.VEX;
        }

        @Override
        protected void configure(LivingEntity e) {
            if (e instanceof Vex v) v.setLimitedLifetime(false);
            if (e.getEquipment() != null) e.getEquipment().setItemInMainHand(new ItemStack(Material.AMETHYST_SHARD));
            e.setGlowing(true);
        }

        @Override
        public void tick(ActiveMob am) {
            Location l = am.entity.getLocation();
            if (am.age % 5 == 0) l.getWorld().spawnParticle(Particle.END_ROD, l.clone().add(0, 0.5, 0), 1, 0.2, 0.2, 0.2, 0);
            if (!am.flag("flee")) return;
            int t = am.num("fleeTicks") + 1;
            am.data.put("fleeTicks", t);
            Player victim = am.data.get("victim") instanceof Player p ? p : null;
            if (am.entity instanceof Mob m) m.setTarget(null);
            Vector away = victim != null && victim.getWorld().equals(l.getWorld())
                    ? l.toVector().subtract(victim.getLocation().toVector()).setY(0)
                    : new Vector(1, 0, 0);
            if (away.lengthSquared() < 0.01) away = new Vector(1, 0, 0);
            am.entity.setVelocity(away.normalize().multiply(0.32).setY(t < 20 ? 0.12 : 0.02));
            if (t % 10 == 0) sound(l, Sound.ENTITY_VEX_AMBIENT, 1f, 1.8f);
            if (t >= 160) {
                int stolen = am.num("stolen");
                l.getWorld().spawnParticle(Particle.PORTAL, l, 40, 0.3, 0.3, 0.3, 0.5);
                for (Player p : Fx.players(l, 40)) {
                    de.dungeoncrawler.hud.HudTask.notice(p, ("<light_purple>Der Kristalldieb ist mit " + stolen + " Kristallen entkommen!"));
                }
                am.entity.remove();
            }
        }

        @Override
        public void onAttack(ActiveMob am, EntityDamageByEntityEvent e) {
            if (!(e.getEntity() instanceof Player p) || am.flag("flee")) return;
            e.setCancelled(true);
            var prof = plugin().dungeon().profile(p);
            int amount = (int) Math.min(60, Math.max(0, Math.min(prof.crystals, 10 + prof.crystals / 10)));
            if (amount <= 0) {
                e.setCancelled(false);
                return;
            }
            plugin().dungeon().addCrystals(p, -amount);
            am.data.put("stolen", amount);
            am.data.put("victim", p);
            am.data.put("flee", true);
            if (am.entity instanceof Mob m) m.setAware(false); // eigene Fluchtsteuerung
            sound(p.getLocation(), Sound.ENTITY_ALLAY_ITEM_TAKEN, 1.5f, 0.6f);
            p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, p.getLocation().add(0, 1.5, 0), 10, 0.3, 0.3, 0.3, 0);
            de.dungeoncrawler.hud.HudTask.notice(p, ("<light_purple>Ein Kristalldieb hat dir " + amount + " Kristalle gestohlen! Schnapp ihn!"));
        }

        @Override
        public void onDeath(ActiveMob am, EntityDeathEvent e) {
            int stolen = am.num("stolen");
            if (stolen <= 0) return;
            Location l = am.entity.getLocation();
            CombatListener.dropCrystals(l, stolen * 2);
            sound(l, Sound.BLOCK_AMETHYST_BLOCK_BREAK, 1.5f, 1.2f);
            l.getWorld().spawnParticle(Particle.FIREWORK, l, 30, 0.3, 0.3, 0.3, 0.15);
        }
    }

    // ------------------------------------------------------------ Funkenwerfer

    /** Skelett mit TNT-Helm: wirft Feuerbomben im Bogen (Landestelle wird markiert). */
    public static final class Funkenwerfer extends MobType {
        Funkenwerfer(CustomMobs m) {
            super(m, "funkenwerfer", false, "Funkenwerfer", 30, 3, 1.0, 1);
            loot = 3;
            info = "Wirft Feuerbomben – raus aus dem orangen Kreis";
        }

        @Override
        public EntityType base() {
            return EntityType.SKELETON;
        }

        @Override
        protected void configure(LivingEntity e) {
            if (e.getEquipment() != null) {
                e.getEquipment().clear();
                e.getEquipment().setItemInMainHand(new ItemStack(Material.BOW));
                e.getEquipment().setHelmet(new ItemStack(Material.TNT));
            }
        }

        @Override
        public void tick(ActiveMob am) {
            if (am.age % 6 == 0) {
                am.entity.getWorld().spawnParticle(Particle.SMALL_FLAME, am.entity.getEyeLocation().add(0, 0.6, 0), 1, 0.05, 0.05, 0.05, 0.01);
            }
            if (--am.cooldown > 0) return;
            Player t = am.target();
            if (t == null || dist(am, t) > 18) {
                am.cooldown = 20;
                return;
            }
            am.cooldown = 100;
            Location target = t.getLocation();
            Location from = am.entity.getEyeLocation();
            double r = 2.6;
            sound(from, Sound.ENTITY_TNT_PRIMED, 1f, 1.4f);
            Fx.telegraphCircle(plugin(), target, r, 30, Fx.ORANGE, () -> true, () -> {});
            Fx.lob(plugin(), from, target, Material.TNT, 30, 4, () -> true, () -> {
                target.getWorld().spawnParticle(Particle.EXPLOSION, target, 2, 0.5, 0.2, 0.5, 0);
                target.getWorld().spawnParticle(Particle.FLAME, target, 40, r / 2, 0.2, r / 2, 0.05);
                sound(target, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.3f);
                for (Player p : Fx.players(target, r)) {
                    if (am.entity.isValid()) hit(am, p, 6);
                    else {
                        p.setNoDamageTicks(0);
                        p.damage(6);
                    }
                    p.setFireTicks(60);
                }
            });
        }
    }
}
