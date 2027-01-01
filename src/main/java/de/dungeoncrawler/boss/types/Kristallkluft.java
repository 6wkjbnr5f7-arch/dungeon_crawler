package de.dungeoncrawler.boss.types;

import de.dungeoncrawler.boss.ActiveMob;
import de.dungeoncrawler.boss.BlockModel;
import de.dungeoncrawler.boss.CustomMobs;
import de.dungeoncrawler.boss.Fx;
import de.dungeoncrawler.boss.MobType;
import de.dungeoncrawler.hud.HudTask;
import de.dungeoncrawler.util.Titles;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Mission "Kristallkluft" (1.5.0): Vitrea, die Splitterkönigin (Boss), Splitterschütze und Klangkristall
 * (Spezialgegner), Resonanzsäule (Beschwörung).
 */
public final class Kristallkluft {
    private Kristallkluft() {}

    static final Color SHARD = Color.fromRGB(200, 120, 255);
    static final Color PRISM = Color.fromRGB(255, 160, 240);

    public static List<MobType> all(CustomMobs m) {
        return List.of(new Splitterkoenigin(m), new Resonanzsaeule(m), new Splitterschuetze(m), new Klangkristall(m));
    }

    /** Splitterlinie: Warnung, dann schießen Kristalle aus dem Boden. */
    static void shardLine(ActiveMob am, Location o, Vector dir, double len, int wind, double dmg) {
        Fx.telegraphLine(Kit.plugin(), o, dir, len, wind, SHARD, am::alive, () -> {
            o.getWorld().playSound(o, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 1.5f, 0.8f);
            for (double d = 1; d <= len; d += 1.5) {
                Fx.growBlock(Kit.plugin(), o.clone().add(dir.clone().multiply(d)), Material.AMETHYST_BLOCK, 0.35f, 1.3f, 0.35f, 20, true);
            }
            for (LivingEntity p : Kit.inLine(am, o, dir, len, 1.1)) Fx.hurt(p, dmg, am.entity);
        });
    }

    /** Ringwelle, die nach außen läuft. Wer am Boden steht, wird getroffen (springen!). */
    static void ringWave(ActiveMob am, Location c, double max, double dmg, Color color) {
        Set<UUID> once = new HashSet<>();
        new BukkitRunnable() {
            double r = 0.8;

            @Override
            public void run() {
                if (r > max || !am.alive()) {
                    cancel();
                    return;
                }
                Fx.ring(c, r, color, 1.4f);
                for (LivingEntity p : Fx.foes(am, c, r + 0.6)) {
                    if (p.getLocation().distance(c) < r - 0.6 || !((Entity) p).isOnGround() || !once.add(p.getUniqueId())) continue;
                    Fx.hurt(p, dmg, am.entity);
                }
                r += 0.45;
            }
        }.runTaskTimer(Kit.plugin(), 0L, 1L);
    }

    // ------------------------------------------------------------ Boss

    /**
     * Vitrea, die Splitterkönigin: schwebende Gestalt aus Amethyst und Glas, Kristalle kreisen um ihre Krone.
     * Splitterfächer (Linien), Prismaschlag (Kreis um sie), Resonanzsäulen, solange sie stehen, nimmt sie kaum
     * Schaden. Ab 50 % Ringwellen und doppelter Fächer. Beim Tod zerspringt sie in acht Richtungen.
     */
    public static final class Splitterkoenigin extends MobType {
        public Splitterkoenigin(CustomMobs m) {
            super(m, "splitterkoenigin", true, "Vitrea, die Splitterkönigin", 360, 8, 0.8, 1.8);
            info = "Boss: Splitterfächer, Prismaschlag, Resonanzsäulen (solange sie stehen: 70 % weniger Schaden), ab 50 % Ringwellen";
        }

        @Override
        public EntityType base() {
            return EntityType.ZOMBIE;
        }

        @Override
        protected void configure(LivingEntity e) {
            Kit.hide(e);
        }

        @Override
        protected BlockModel model() {
            return new BlockModel()
                    .pivot("armL", 0.7f, 2.9f, 0).pivot("armR", -0.7f, 2.9f, 0)
                    .part("spitze", Material.AMETHYST_BLOCK, 0, 0.7f, 0, 0.4f, 0.9f, 0.4f, null, true)
                    .part("rock", Material.PURPLE_STAINED_GLASS, 0, 1.6f, 0, 1.2f, 1.1f, 1.0f)
                    .part("rock#kern", Material.AMETHYST_BLOCK, 0, 1.6f, 0, 0.8f, 1.0f, 0.7f)
                    .part("torso", Material.BUDDING_AMETHYST, 0, 2.55f, 0, 0.9f, 0.9f, 0.55f)
                    .part("core", Material.PEARLESCENT_FROGLIGHT, 0, 2.6f, 0.28f, 0.3f, 0.3f, 0.04f, null, true)
                    .part("armL", Material.PURPLE_STAINED_GLASS, 0.7f, 2.35f, 0, 0.28f, 1.2f, 0.28f, "armL", false)
                    .part("armR", Material.PURPLE_STAINED_GLASS, -0.7f, 2.35f, 0, 0.28f, 1.2f, 0.28f, "armR", false)
                    .part("hand#l", Material.AMETHYST_BLOCK, 0.7f, 1.7f, 0, 0.32f, 0.3f, 0.32f, "armL", true)
                    .part("hand#r", Material.AMETHYST_BLOCK, -0.7f, 1.7f, 0, 0.32f, 0.3f, 0.32f, "armR", true)
                    .part("kopf", Material.WHITE_STAINED_GLASS, 0, 3.3f, 0, 0.55f, 0.6f, 0.55f)
                    .part("kopf#kern", Material.PINK_STAINED_GLASS, 0, 3.3f, 0, 0.35f, 0.4f, 0.35f, null, true)
                    .part("krone#1", Material.AMETHYST_BLOCK, 0, 3.8f, 0, 0.15f, 0.45f, 0.15f, null, true)
                    .part("krone#2", Material.AMETHYST_BLOCK, 0.25f, 3.72f, 0, 0.12f, 0.3f, 0.12f, null, true)
                    .part("krone#3", Material.AMETHYST_BLOCK, -0.25f, 3.72f, 0, 0.12f, 0.3f, 0.12f, null, true)
                    .part("splitter#1", Material.AMETHYST_BLOCK, 1.1f, 3.6f, 0.5f, 0.2f, 0.35f, 0.2f, null, true)
                    .part("splitter#2", Material.AMETHYST_BLOCK, -1.1f, 3.6f, -0.5f, 0.2f, 0.35f, 0.2f, null, true);
        }

        @Override
        protected void init(ActiveMob am) {
            am.cooldown = 40;
            sound(am.entity.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 2f, 0.6f);
        }

        @Override
        public void tick(ActiveMob am) {
            Location l = am.entity.getLocation();
            am.model.setBob((float) (0.3 + Math.sin(am.age / 9.0) * 0.15));
            if (am.age % 6 == 0) l.getWorld().spawnParticle(Particle.END_ROD, l.clone().add(0, 3.6, 0), 1, 0.8, 0.4, 0.8, 0.01);
            if (am.age % 20 == 0 && mobs.aliveSummons(am) > 0) {
                for (Entity e : l.getWorld().getNearbyEntities(l, 30, 10, 30)) {
                    if ("resonanzsaeule".equals(de.dungeoncrawler.core.Keys.str(e, de.dungeoncrawler.core.Keys.CUSTOM))) {
                        Fx.line(e.getLocation().add(0, 1.5, 0), l.clone().add(0, 2.6, 0), PRISM, 0.7);
                    }
                }
            }
            if (am.phase == 1 && am.healthFraction() < 0.5 && !am.busy) {
                am.phase = 2;
                am.model.setBlock("rock", Material.MAGENTA_STAINED_GLASS);
                am.model.setBlock("kopf#kern", Material.MAGENTA_STAINED_GLASS);
                for (Player p : viewers(am, 40)) Titles.show(p, "<light_purple>Die Kluft singt!", "<gray>Spring über die Ringwellen", 200, 1500, 400);
                sound(l, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 2f, 0.5f);
                pillars(am);
                am.cooldown = 30;
                return;
            }
            if (am.busy || --am.cooldown > 0) return;
            LivingEntity t = am.target();
            if (t == null) return;
            int roll = rnd().nextInt(100);
            if (am.data.get("pillarsAt") == null || (am.age - am.num("pillarsAt") > 600 && mobs.aliveSummons(am) == 0)) pillars(am);
            else if (dist(am, t) < 5 && roll < 40) prism(am);
            else if (am.phase >= 2 && roll < 45) waves(am);
            else fan(am, t);
        }

        private void fan(ActiveMob am, LivingEntity t) {
            freeze(am, true);
            Vector dir = Kit.face(am, t.getLocation());
            Location o = am.entity.getLocation();
            am.model.rotate("armR", 100, 8);
            sound(o, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 2f, 1.2f);
            int n = am.phase >= 2 ? 7 : 5;
            for (int i = 0; i < n; i++) {
                double a = -60 + 120.0 * i / (n - 1);
                shardLine(am, o, dir.clone().rotateAroundY(Math.toRadians(a)), 12, 24, 8);
            }
            later(am, 28, () -> {
                am.model.rotate("armR", 0, 6);
                freeze(am, false);
                am.cooldown = am.phase >= 2 ? 35 : 45;
            });
        }

        private void prism(ActiveMob am) {
            freeze(am, true);
            Location c = am.entity.getLocation();
            am.model.rotate("armL", 160, 10);
            am.model.rotate("armR", 160, 10);
            sound(c, Sound.BLOCK_BEACON_POWER_SELECT, 2f, 1.4f);
            Fx.telegraphCircle(plugin(), c, 5, 22, PRISM, am::alive, () -> {
                sound(c, Sound.BLOCK_GLASS_BREAK, 2f, 0.6f);
                c.getWorld().spawnParticle(Particle.FLASH, c.clone().add(0, 1, 0), 1, 0, 0, 0, 0, Color.WHITE);
                for (int k = 0; k < 10; k++) {
                    Fx.growBlock(plugin(), Kit.around(c, rnd().nextDouble(1, 4.8), k * 0.63), Material.AMETHYST_BLOCK, 0.4f, 1.6f, 0.4f, 24, true);
                }
                for (LivingEntity p : Fx.foes(am, c, 5)) {
                    hit(am, p, 10);
                    Fx.knock(p, c, 1.0, 0.5);
                }
                later(am, 10, () -> {
                    am.model.rotate("armL", 0, 6);
                    am.model.rotate("armR", 0, 6);
                    freeze(am, false);
                });
                am.cooldown = 40;
            });
        }

        private void waves(ActiveMob am) {
            freeze(am, true);
            Location c = am.entity.getLocation();
            for (Player p : viewers(am, 30)) HudTask.notice(p, "<light_purple>Ringwellen – spring darüber!");
            sound(c, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 2f, 0.6f);
            for (int w = 0; w < 3; w++) later(am, 10 + w * 18, () -> {
                sound(c, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 2f, 1.6f);
                ringWave(am, c, 13, 7, SHARD);
            });
            later(am, 60, () -> {
                freeze(am, false);
                am.cooldown = 35;
            });
        }

        /** Drei Resonanzsäulen im Dreieck um sie herum. */
        private void pillars(ActiveMob am) {
            am.data.put("pillarsAt", am.age);
            Location l = am.entity.getLocation();
            sound(l, Sound.BLOCK_AMETHYST_CLUSTER_PLACE, 2f, 0.6f);
            for (Player p : viewers(am, 40)) HudTask.notice(p, "<light_purple>Resonanzsäulen schützen Vitrea – zerschlage sie!");
            for (int i = 0; i < 3; i++) {
                Location s = Kit.around(l, 7, Math.PI * 2 * i / 3 + rnd().nextDouble(0.5));
                s.getWorld().spawnParticle(Particle.END_ROD, s.clone().add(0, 1, 0), 20, 0.3, 0.8, 0.3, 0.02);
                mobs.summon(am, "resonanzsaeule", s, null);
            }
            am.cooldown = 30;
        }

        @Override
        public void onHurt(ActiveMob am, EntityDamageByEntityEvent e) {
            if (mobs.aliveSummons(am) == 0) return;
            boolean pillar = false;
            for (Entity n : am.entity.getNearbyEntities(30, 10, 30)) {
                if ("resonanzsaeule".equals(de.dungeoncrawler.core.Keys.str(n, de.dungeoncrawler.core.Keys.CUSTOM)) && n.isValid()) {
                    pillar = true;
                    break;
                }
            }
            if (!pillar) return;
            e.setDamage(e.getDamage() * 0.3);
            sound(am.entity.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_HIT, 1.5f, 1.2f);
            Entity d = e.getDamager();
            if (d instanceof Projectile pr && pr.getShooter() instanceof Entity s) d = s;
            if (d instanceof Player p && am.age - am.num("msg") > 60) {
                am.data.put("msg", am.age);
                HudTask.notice(p, "<light_purple>Die Resonanzsäulen schützen sie! Zerschlage zuerst die Säulen.");
            }
        }

        @Override
        public void onDeath(ActiveMob am, EntityDeathEvent e) {
            Location l = am.entity.getLocation();
            sound(l, Sound.BLOCK_GLASS_BREAK, 2f, 0.4f);
            sound(l, Sound.BLOCK_AMETHYST_BLOCK_BREAK, 2f, 0.5f);
            l.getWorld().spawnParticle(Particle.BLOCK, l.clone().add(0, 2.5, 0), 200, 1, 1.5, 1, 0, Material.AMETHYST_BLOCK.createBlockData());
            for (Player p : Fx.players(l, 40)) HudTask.notice(p, "<light_purple>Vitrea zerspringt – Splitter fliegen in alle Richtungen!");
            for (int i = 0; i < 8; i++) {
                Vector dir = new Vector(1, 0, 0).rotateAroundY(Math.PI / 4 * i);
                Fx.telegraphLine(plugin(), l, dir, 12, 30, SHARD, () -> true, () -> {
                    for (double d = 1; d <= 12; d += 1.5) {
                        Fx.growBlock(plugin(), l.clone().add(dir.clone().multiply(d)), Material.AMETHYST_BLOCK, 0.35f, 1.2f, 0.35f, 20, true);
                    }
                    for (LivingEntity p : Kit.inLine(am, l, dir, 12, 1.0)) {
                        p.setNoDamageTicks(0);
                        p.damage(6);
                    }
                });
            }
        }
    }

    /** Resonanzsäule: steht still und schießt Splitterlinien auf den nächsten Spieler. */
    public static final class Resonanzsaeule extends MobType {
        public Resonanzsaeule(CustomMobs m) {
            super(m, "resonanzsaeule", false, "Resonanzsäule", 30, 1, 0.0001, 1);
            hidden = true;
            loot = 0;
            info = "Wird von Vitrea gerufen und schützt sie";
        }

        @Override
        public EntityType base() {
            return EntityType.ZOMBIE;
        }

        @Override
        protected void configure(LivingEntity e) {
            Kit.hide(e);
            if (e instanceof Mob m) m.setAware(false);
            e.setCustomNameVisible(true);
        }

        @Override
        protected BlockModel model() {
            return new BlockModel()
                    .part("sockel", Material.CALCITE, 0, 0.2f, 0, 0.9f, 0.4f, 0.9f)
                    .part("saeule", Material.AMETHYST_BLOCK, 0, 1.2f, 0, 0.5f, 1.7f, 0.5f, null, true)
                    .part("spitze", Material.BUDDING_AMETHYST, 0, 2.2f, 0, 0.3f, 0.4f, 0.3f, null, true);
        }

        @Override
        public void tick(ActiveMob am) {
            am.entity.setVelocity(new Vector());
            if (--am.cooldown > 0) return;
            am.cooldown = 70;
            LivingEntity near = null;
            double best = 18;
            for (LivingEntity p : near(am, 18)) {
                double d = dist(am, p);
                if (d < best) {
                    best = d;
                    near = p;
                }
            }
            if (near == null) return;
            Location o = am.entity.getLocation();
            shardLine(am, o, Fx.flatDir(o, near.getLocation()), Math.min(14, best + 2), 26, 5);
        }
    }

    // ------------------------------------------------------------ Spezialgegner

    /** Splitterschütze: Kristallbogenschütze. Schießt Pfeile und ab und zu eine Splitterlinie. */
    public static final class Splitterschuetze extends MobType {
        Splitterschuetze(CustomMobs m) {
            super(m, "splitterschuetze", false, "Splitterschütze", 30, 3, 1.0, 1);
            loot = 3;
            info = "Bogenschütze aus Kristall, schießt zusätzlich Splitterlinien (lila)";
        }

        @Override
        public EntityType base() {
            return EntityType.SKELETON;
        }

        @Override
        protected void configure(LivingEntity e) {
            Kit.hide(e);
            if (e.getEquipment() != null) e.getEquipment().setItemInMainHand(new ItemStack(org.bukkit.Material.BOW));
        }

        @Override
        protected BlockModel model() {
            return new BlockModel()
                    .pivot("armL", 0.36f, 1.4f, 0).pivot("armR", -0.36f, 1.4f, 0)
                    .pivot("legL", 0.12f, 0.7f, 0).pivot("legR", -0.12f, 0.7f, 0)
                    .part("legL", Material.CALCITE, 0.12f, 0.35f, 0, 0.16f, 0.7f, 0.16f, "legL", false)
                    .part("legR", Material.CALCITE, -0.12f, 0.35f, 0, 0.16f, 0.7f, 0.16f, "legR", false)
                    .part("koerper", Material.AMETHYST_BLOCK, 0, 1.05f, 0, 0.45f, 0.7f, 0.25f)
                    .part("armL", Material.CALCITE, 0.36f, 1.05f, 0, 0.13f, 0.65f, 0.13f, "armL", false)
                    .part("armR", Material.CALCITE, -0.36f, 1.05f, 0, 0.13f, 0.65f, 0.13f, "armR", false)
                    .part("kopf", Material.PURPLE_STAINED_GLASS, 0, 1.65f, 0, 0.38f, 0.38f, 0.38f)
                    .part("kopf#kern", Material.AMETHYST_BLOCK, 0, 1.65f, 0, 0.22f, 0.22f, 0.22f, null, true)
                    .part("koecher", Material.PURPLE_TERRACOTTA, 0.1f, 1.15f, -0.2f, 0.15f, 0.55f, 0.12f);
        }

        @Override
        public void tick(ActiveMob am) {
            Kit.walk(am, 18, null);
            if (--am.cooldown > 0) return;
            LivingEntity t = am.target();
            if (t == null || dist(am, t) > 14) {
                am.cooldown = 20;
                return;
            }
            am.cooldown = 110;
            Location o = am.entity.getLocation();
            sound(o, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1f, 1.4f);
            shardLine(am, o, Kit.face(am, t.getLocation()), 13, 24, 5);
        }
    }

    /** Klangkristall: langsamer Kristallblock, der Ringwellen aussendet. Darüber springen! */
    public static final class Klangkristall extends MobType {
        Klangkristall(CustomMobs m) {
            super(m, "klangkristall", false, "Klangkristall", 60, 4, 0.6, 1.2);
            loot = 3;
            info = "Sendet Ringwellen aus – drüberspringen";
        }

        @Override
        public EntityType base() {
            return EntityType.ZOMBIE;
        }

        @Override
        protected void configure(LivingEntity e) {
            Kit.hide(e);
        }

        @Override
        protected BlockModel model() {
            return new BlockModel()
                    .part("fuss", Material.CALCITE, 0, 0.15f, 0, 0.8f, 0.3f, 0.8f)
                    .part("kristall", Material.AMETHYST_BLOCK, 0, 0.85f, 0, 0.6f, 1.2f, 0.6f, null, true)
                    .part("kristall#l", Material.AMETHYST_BLOCK, 0.4f, 0.6f, 0.1f, 0.3f, 0.7f, 0.3f)
                    .part("kristall#r", Material.AMETHYST_BLOCK, -0.35f, 0.55f, -0.15f, 0.28f, 0.6f, 0.28f)
                    .part("spitze", Material.PINK_STAINED_GLASS, 0, 1.6f, 0, 0.35f, 0.35f, 0.35f, null, true);
        }

        @Override
        public void tick(ActiveMob am) {
            if (--am.cooldown > 0) return;
            LivingEntity t = am.target();
            if (t == null || dist(am, t) > 10) {
                am.cooldown = 20;
                return;
            }
            am.cooldown = 90;
            Location c = am.entity.getLocation();
            am.model.setGlowing(true);
            sound(c, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 2f, 0.7f);
            Fx.telegraphCircle(plugin(), c, 1.5, 16, PRISM, am::alive, () -> {
                am.model.setGlowing(false);
                sound(c, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 2f, 1.5f);
                ringWave(am, c, 8, 5, PRISM);
            });
        }
    }
}
