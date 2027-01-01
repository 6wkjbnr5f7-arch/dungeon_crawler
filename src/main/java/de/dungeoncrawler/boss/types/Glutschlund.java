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
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.List;

/**
 * Mission "Glutschlund" (1.5.0): Ambossfürst (Boss), Aschenrufer und Glutpanzer (Spezialgegner),
 * Schmiedefunke (Beschwörung).
 */
public final class Glutschlund {
    private Glutschlund() {}

    static final Color EMBER = Color.fromRGB(255, 120, 20);
    static final Color ASH = Color.fromRGB(90, 85, 85);

    public static List<MobType> all(CustomMobs m) {
        return List.of(new Ambossfuerst(m), new Schmiedefunke(m), new Aschenrufer(m), new Glutpanzer(m));
    }

    /** Glutbecken: brennt einige Sekunden am Boden. */
    static void emberPool(ActiveMob am, Location c, double r, int ticks, double dps) {
        Fx.growBlock(Kit.plugin(), c.clone().add(0, -0.05, 0),
                Material.MAGMA_BLOCK, (float) r * 1.6f, 0.12f, (float) r * 1.6f, ticks, true);
        new BukkitRunnable() {
            int t;

            @Override
            public void run() {
                if (t >= ticks) {
                    cancel();
                    return;
                }
                c.getWorld().spawnParticle(Particle.LAVA, c.clone().add(0, 0.2, 0), 1, r * 0.5, 0, r * 0.5, 0);
                if (t % 10 == 0) {
                    for (LivingEntity p : Fx.foes(am, c, r)) {
                        Fx.hurt(p, dps / 2, am.entity);
                        p.setFireTicks(Math.max(p.getFireTicks(), 30));
                    }
                }
                t += 5;
            }
        }.runTaskTimer(Kit.plugin(), 0L, 5L);
    }

    // ------------------------------------------------------------ Boss

    /**
     * Der Ambossfürst: gedrungener Schmiederiese aus Schwarzstein mit glühender Esse in der Brust und
     * einem Hammer, so groß wie ein Tor. Hammerschlag (Linie mit Glutspur), Funkenregen (Kreise),
     * ruft Schmiedefunken. Ab 50 % glüht die Esse und es regnet Ambosse. Beim Tod birst die Esse.
     */
    public static final class Ambossfuerst extends MobType {
        public Ambossfuerst(CustomMobs m) {
            super(m, "ambossfuerst", true, "Der Ambossfürst", 400, 9, 0.75, 2.0);
            info = "Boss: Hammerschlag mit Glutspur, Funkenregen, Schmiedefunken, ab 50 % Ambossregen; beim Tod birst die Esse";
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
            return BlockModel.humanoid(Material.POLISHED_BLACKSTONE_BRICKS, Material.POLISHED_BLACKSTONE, Material.BLACKSTONE,
                            Material.GILDED_BLACKSTONE, Material.MAGMA_BLOCK, Material.SHROOMLIGHT)
                    // Schürze aus Leder (dunkle Wolle) und Esse mit Gitter
                    .part("schuerze", Material.BROWN_WOOL, 0, 1.75f, 0.52f, 1.3f, 1.2f, 0.08f)
                    .part("esse#gitter", Material.IRON_BARS, 0, 2.4f, 0.56f, 0.7f, 0.7f, 0.05f)
                    .part("schulter#l", Material.IRON_BLOCK, 1.2f, 3.15f, 0, 0.8f, 0.3f, 0.8f, "armL", false)
                    .part("schulter#r", Material.IRON_BLOCK, -1.2f, 3.15f, 0, 0.8f, 0.3f, 0.8f, "armR", false)
                    .part("bart", Material.BLACKSTONE_WALL, 0, 3.05f, 0.4f, 0.7f, 0.35f, 0.2f)
                    // Hammer in der rechten Hand: Stiel + Kopf (Amboss)
                    .part("hammer#stiel", Material.DARK_OAK_LOG, -1.2f, 1.1f, 0.55f, 0.18f, 2.0f, 0.18f, "armR", false)
                    .part("hammer#kopf", Material.ANVIL, -1.2f, 0.25f, 0.55f, 1.1f, 0.7f, 0.7f, "armR", false)
                    .part("hammer#band", Material.GOLD_BLOCK, -1.2f, 0.25f, 0.55f, 1.14f, 0.12f, 0.74f, "armR", false);
        }

        @Override
        protected void init(ActiveMob am) {
            am.cooldown = 40;
            sound(am.entity.getLocation(), Sound.BLOCK_ANVIL_PLACE, 2f, 0.5f);
            sound(am.entity.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 2f, 0.5f);
        }

        @Override
        public void tick(ActiveMob am) {
            Location l = am.entity.getLocation();
            Kit.walk(am, 16, Sound.BLOCK_BASALT_STEP);
            if (am.age % 5 == 0) {
                l.getWorld().spawnParticle(Particle.FLAME, l.clone().add(Kit.facing(am).multiply(0.6)).add(0, 2.4, 0), 2, 0.15, 0.15, 0.15, 0.01);
            }
            if (am.phase == 1 && am.healthFraction() < 0.5 && !am.busy) {
                am.phase = 2;
                am.model.setBlock("torso", Material.MAGMA_BLOCK);
                am.model.setBlock("core", Material.SHROOMLIGHT);
                am.model.setBlock("schulter", Material.GOLD_BLOCK);
                for (Player p : viewers(am, 40)) Titles.show(p, "<gold>Die Esse lodert!", "<gray>Achtung, es regnet Ambosse", 200, 1500, 400);
                sound(l, Sound.ITEM_FIRECHARGE_USE, 2f, 0.5f);
                summon(am, 3);
                am.cooldown = 30;
                return;
            }
            if (am.busy || --am.cooldown > 0) return;
            LivingEntity t = am.target();
            if (t == null) return;
            int roll = rnd().nextInt(100);
            if (dist(am, t) < 10 && roll < 40) slam(am, t);
            else if (am.phase >= 2 && roll < 70) anvils(am);
            else if (roll < 85) sparks(am);
            else if (mobs.aliveSummons(am) < 3) summon(am, 2);
            else sparks(am);
        }

        /** Hammerschlag: Linie nach vorne, danach brennt sie. */
        private void slam(ActiveMob am, LivingEntity t) {
            freeze(am, true);
            Vector dir = Kit.face(am, t.getLocation());
            Location o = am.entity.getLocation();
            am.model.rotate("armR", 170, 14);
            sound(o, Sound.BLOCK_ANVIL_USE, 2f, 0.5f);
            int wind = am.phase >= 2 ? 18 : 24;
            Fx.telegraphLine(plugin(), o, dir, 11, wind, Fx.ORANGE, am::alive, () -> {
                am.model.rotate("armR", -10, 3);
                sound(o, Sound.BLOCK_ANVIL_LAND, 2f, 0.5f);
                sound(o, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 0.8f);
                for (double d = 1; d <= 11; d += 1) {
                    Location p = o.clone().add(dir.clone().multiply(d));
                    p.getWorld().spawnParticle(Particle.LAVA, p.clone().add(0, 0.3, 0), 3, 0.3, 0.1, 0.3, 0);
                    p.getWorld().spawnParticle(Particle.BLOCK, p, 8, 0.3, 0.1, 0.3, 0, Material.BLACKSTONE.createBlockData());
                }
                for (LivingEntity p : Kit.inLine(am, o, dir, 11, 1.3)) {
                    hit(am, p, 11);
                    Fx.knock(p, o, 0.6, 0.7);
                }
                for (double d = 3; d <= 11; d += 4) emberPool(am, o.clone().add(dir.clone().multiply(d)), 1.4, 80, 4);
                later(am, 12, () -> {
                    am.model.rotate("armR", 0, 8);
                    freeze(am, false);
                });
                am.cooldown = am.phase >= 2 ? 35 : 50;
            });
        }

        /** Funkenregen: Kreise unter allen Spielern, glühende Schlacke fällt herab. */
        private void sparks(ActiveMob am) {
            freeze(am, true);
            am.model.rotate("armL", 170, 10);
            Location from = am.entity.getLocation().add(0, 4, 0);
            sound(from, Sound.ENTITY_BLAZE_SHOOT, 2f, 0.6f);
            int wind = 26;
            for (LivingEntity p : near(am, 24)) {
                Location c = p.getLocation();
                Fx.telegraphCircle(plugin(), c, 2.2, wind, EMBER, am::alive, () -> {});
                Fx.lob(plugin(), from, c, Material.MAGMA_BLOCK, wind, 6, am::alive, () -> {
                    sound(c, Sound.ENTITY_GENERIC_BURN, 1.2f, 0.8f);
                    c.getWorld().spawnParticle(Particle.FLAME, c.clone().add(0, 0.3, 0), 30, 1, 0.2, 1, 0.05);
                    for (LivingEntity pl : Fx.foes(am, c, 2.2)) {
                        hit(am, pl, 7);
                        pl.setFireTicks(60);
                    }
                });
            }
            later(am, 10, () -> am.model.rotate("armL", 0, 6));
            later(am, wind, () -> {
                freeze(am, false);
                am.cooldown = am.phase >= 2 ? 35 : 45;
            });
        }

        /** Phase 2: Ambosse stürzen auf viele Stellen rund um die Spieler. */
        private void anvils(ActiveMob am) {
            freeze(am, true);
            am.model.rotate("armL", 175, 10);
            am.model.rotate("armR", 175, 10);
            sound(am.entity.getLocation(), Sound.BLOCK_ANVIL_USE, 2f, 0.4f);
            for (Player p : viewers(am, 30)) HudTask.notice(p, "<gold>Ambossregen – raus aus den Kreisen!");
            int n = 0;
            for (LivingEntity p : near(am, 26)) {
                for (int i = 0; i < 3 && n < 12; i++, n++) {
                    Location c = i == 0 ? p.getLocation() : Kit.around(p.getLocation(), rnd().nextDouble(2, 5), rnd().nextDouble(Math.PI * 2));
                    int wind = 22 + i * 6;
                    Fx.telegraphCircle(plugin(), c, 1.8, wind, Fx.RED, am::alive, () -> {});
                    Fx.lob(plugin(), c.clone().add(0, 12, 0), c, Material.ANVIL, wind, 0, am::alive, () -> {
                        sound(c, Sound.BLOCK_ANVIL_LAND, 1.5f, 0.8f);
                        c.getWorld().spawnParticle(Particle.BLOCK, c, 20, 0.6, 0.2, 0.6, 0, Material.ANVIL.createBlockData());
                        for (LivingEntity pl : Fx.foes(am, c, 1.8)) hit(am, pl, 10);
                    });
                }
            }
            later(am, 40, () -> {
                am.model.rotate("armL", 0, 6);
                am.model.rotate("armR", 0, 6);
                freeze(am, false);
                am.cooldown = 40;
            });
        }

        private void summon(ActiveMob am, int n) {
            Location l = am.entity.getLocation();
            sound(l, Sound.ENTITY_BLAZE_AMBIENT, 2f, 0.6f);
            for (int i = 0; i < n; i++) {
                Location s = Kit.around(l, 3, Math.PI * 2 * i / n).add(0, 1, 0);
                s.getWorld().spawnParticle(Particle.FLAME, s, 20, 0.3, 0.3, 0.3, 0.05);
                mobs.summon(am, "schmiedefunke", s, null);
            }
        }

        @Override
        public void onDeath(ActiveMob am, EntityDeathEvent e) {
            Location l = am.entity.getLocation();
            sound(l, Sound.BLOCK_ANVIL_DESTROY, 2f, 0.5f);
            sound(l, Sound.ENTITY_BLAZE_DEATH, 2f, 0.5f);
            l.getWorld().spawnParticle(Particle.LAVA, l.clone().add(0, 2.5, 0), 60, 1, 1.5, 1, 0);
            // Überraschung: die Esse birst, ein Glutring breitet sich aus
            for (Player p : Fx.players(l, 40)) HudTask.notice(p, "<gold>Die Esse birst – weg vom Ambossfürsten!");
            Fx.telegraphCircle(plugin(), l, 7, 40, Fx.RED, () -> true, () -> {
                sound(l, Sound.ENTITY_GENERIC_EXPLODE, 2f, 0.6f);
                Fx.ring(l, 7, EMBER, 2f);
                l.getWorld().spawnParticle(Particle.EXPLOSION, l, 6, 2.5, 0.3, 2.5, 0);
                for (LivingEntity p : Fx.foes(am, l, 7)) {
                    p.setNoDamageTicks(0);
                    p.damage(8);
                    p.setFireTicks(60);
                }
            });
        }
    }

    /** Kleiner fliegender Glutfunke, vom Ambossfürsten gerufen. */
    public static final class Schmiedefunke extends MobType {
        public Schmiedefunke(CustomMobs m) {
            super(m, "schmiedefunke", false, "Schmiedefunke", 10, 3, 1.0, 1);
            hidden = true;
            loot = 0;
            info = "Wird vom Ambossfürsten gerufen";
        }

        @Override
        public EntityType base() {
            return EntityType.VEX;
        }

        @Override
        protected void configure(LivingEntity e) {
            Kit.hide(e);
        }

        @Override
        protected BlockModel model() {
            return new BlockModel()
                    .part("kern", Material.SHROOMLIGHT, 0, 0.3f, 0, 0.35f, 0.35f, 0.35f, null, true)
                    .part("huelle", Material.MAGMA_BLOCK, 0, 0.3f, 0, 0.5f, 0.2f, 0.5f, null, true);
        }

        @Override
        public void tick(ActiveMob am) {
            if (am.age % 4 == 0) am.entity.getWorld().spawnParticle(Particle.FLAME, am.entity.getLocation().add(0, 0.3, 0), 1, 0.1, 0.1, 0.1, 0.01);
        }

        @Override
        public void onAttack(ActiveMob am, org.bukkit.event.entity.EntityDamageByEntityEvent e) {
            e.getEntity().setFireTicks(40);
        }
    }

    // ------------------------------------------------------------ Spezialgegner

    /** Aschenrufer: Kuttenträger mit Glutkrone, hält Abstand und ruft Feuerregen auf drei Kreise. */
    public static final class Aschenrufer extends MobType {
        Aschenrufer(CustomMobs m) {
            super(m, "aschenrufer", false, "Aschenrufer", 34, 3, 0.95, 1);
            loot = 3;
            info = "Hält Abstand und ruft Feuerregen (orange Kreise)";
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
                    .pivot("armL", 0.4f, 1.4f, 0).pivot("armR", -0.4f, 1.4f, 0)
                    .part("kutte", Material.GRAY_WOOL, 0, 0.6f, 0, 0.62f, 1.2f, 0.45f)
                    .part("kutte#saum", Material.BLACK_WOOL, 0, 0.08f, 0, 0.7f, 0.16f, 0.5f)
                    .part("brust", Material.DEEPSLATE_TILES, 0, 1.3f, 0, 0.55f, 0.35f, 0.38f)
                    .part("armL", Material.GRAY_WOOL, 0.4f, 1.0f, 0, 0.18f, 0.7f, 0.18f, "armL", false)
                    .part("armR", Material.GRAY_WOOL, -0.4f, 1.0f, 0, 0.18f, 0.7f, 0.18f, "armR", false)
                    .part("stab", Material.BLACKSTONE_WALL, -0.4f, 1.0f, 0.2f, 0.08f, 1.5f, 0.08f, "armR", false)
                    .part("stab#glut", Material.MAGMA_BLOCK, -0.4f, 1.8f, 0.2f, 0.2f, 0.2f, 0.2f, "armR", true)
                    .part("kopf", Material.COAL_BLOCK, 0, 1.7f, 0, 0.42f, 0.42f, 0.42f)
                    .part("auge#l", Material.SHROOMLIGHT, 0.09f, 1.72f, 0.21f, 0.08f, 0.06f, 0.02f, null, true)
                    .part("auge#r", Material.SHROOMLIGHT, -0.09f, 1.72f, 0.21f, 0.08f, 0.06f, 0.02f, null, true)
                    .part("krone", Material.CAMPFIRE, 0, 2.02f, 0, 0.36f, 0.25f, 0.36f, null, true);
        }

        @Override
        public void tick(ActiveMob am) {
            Kit.walk(am, 14, null);
            LivingEntity t = am.target();
            if (t != null && dist(am, t) < 5 && am.age % 10 == 0 && !am.busy) {
                // zurückweichen
                Vector away = am.entity.getLocation().toVector().subtract(t.getLocation().toVector()).setY(0);
                if (away.lengthSquared() > 0.01) am.entity.setVelocity(away.normalize().multiply(0.45).setY(0.1));
            }
            if (am.age % 12 == 0) am.entity.getWorld().spawnParticle(Particle.SMOKE, am.entity.getLocation().add(0, 2.1, 0), 2, 0.1, 0.1, 0.1, 0.01);
            if (--am.cooldown > 0 || t == null) return;
            if (dist(am, t) > 18) {
                am.cooldown = 20;
                return;
            }
            am.cooldown = 120;
            freeze(am, true);
            am.model.rotate("armR", 160, 8);
            sound(am.entity.getLocation(), Sound.ENTITY_EVOKER_PREPARE_ATTACK, 1.2f, 0.7f);
            Location c = t.getLocation();
            for (int i = 0; i < 3; i++) {
                Location at = i == 0 ? c : Kit.around(c, 2.5, Math.PI * 2 * i / 3 + rnd().nextDouble());
                Fx.telegraphCircle(plugin(), at, 1.7, 26, EMBER, am::alive, () -> {
                    at.getWorld().spawnParticle(Particle.FLAME, at.clone().add(0, 0.5, 0), 25, 0.7, 0.4, 0.7, 0.03);
                    sound(at, Sound.ENTITY_BLAZE_SHOOT, 0.8f, 1.2f);
                    for (LivingEntity p : Fx.foes(am, at, 1.7)) {
                        hit(am, p, 5);
                        p.setFireTicks(40);
                    }
                });
            }
            later(am, 26, () -> {
                am.model.rotate("armR", 0, 6);
                freeze(am, false);
            });
        }
    }

    /** Glutpanzer: Käfer mit Magmapanzer. Zieht eine Linie und stürmt los, die Spur brennt. */
    public static final class Glutpanzer extends MobType {
        Glutpanzer(CustomMobs m) {
            super(m, "glutpanzer", false, "Glutpanzer", 55, 5, 0.85, 1.1);
            loot = 3;
            info = "Stürmt die gezeigte Linie entlang, die Spur brennt. Zur Seite ausweichen!";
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
                    .part("panzer", Material.MAGMA_BLOCK, 0, 0.55f, -0.1f, 1.1f, 0.6f, 1.4f, null, true)
                    .part("panzer#naht", Material.BLACKSTONE, 0, 0.87f, -0.1f, 0.08f, 0.06f, 1.4f)
                    .part("bauch", Material.BLACKSTONE, 0, 0.25f, -0.1f, 1.0f, 0.2f, 1.3f)
                    .part("kopf", Material.POLISHED_BLACKSTONE, 0, 0.45f, 0.75f, 0.7f, 0.45f, 0.4f)
                    .part("horn", Material.POINTED_DRIPSTONE, 0, 0.75f, 0.95f, 0.14f, 0.45f, 0.14f)
                    .part("auge#l", Material.SHROOMLIGHT, 0.22f, 0.5f, 0.96f, 0.1f, 0.08f, 0.02f, null, true)
                    .part("auge#r", Material.SHROOMLIGHT, -0.22f, 0.5f, 0.96f, 0.1f, 0.08f, 0.02f, null, true)
                    .part("bein#1", Material.BLACKSTONE_WALL, 0.6f, 0.15f, 0.3f, 0.12f, 0.3f, 0.12f)
                    .part("bein#2", Material.BLACKSTONE_WALL, -0.6f, 0.15f, 0.3f, 0.12f, 0.3f, 0.12f)
                    .part("bein#3", Material.BLACKSTONE_WALL, 0.6f, 0.15f, -0.5f, 0.12f, 0.3f, 0.12f)
                    .part("bein#4", Material.BLACKSTONE_WALL, -0.6f, 0.15f, -0.5f, 0.12f, 0.3f, 0.12f);
        }

        @Override
        public void tick(ActiveMob am) {
            if (--am.cooldown > 0) return;
            LivingEntity t = am.target();
            if (t == null || dist(am, t) > 12 || dist(am, t) < 3) {
                am.cooldown = 20;
                return;
            }
            am.cooldown = 100;
            freeze(am, true);
            Vector dir = Kit.face(am, t.getLocation());
            Location o = am.entity.getLocation();
            sound(o, Sound.ENTITY_RAVAGER_ROAR, 0.8f, 1.6f);
            Fx.telegraphLine(plugin(), o, dir, 9, 22, Fx.ORANGE, am::alive, () -> {
                sound(o, Sound.ENTITY_RAVAGER_ATTACK, 1f, 1.4f);
                java.util.Set<java.util.UUID> hitOnce = new java.util.HashSet<>();
                new BukkitRunnable() {
                    int k;

                    @Override
                    public void run() {
                        if (!am.alive() || k >= 9) {
                            cancel();
                            freeze(am, false);
                            return;
                        }
                        Location at = o.clone().add(dir.clone().multiply(k + 1));
                        at.setDirection(dir);
                        if (at.clone().add(0, 0.5, 0).getBlock().isPassable()) am.entity.teleport(at);
                        at.getWorld().spawnParticle(Particle.FLAME, at.clone().add(0, 0.2, 0), 4, 0.3, 0.05, 0.3, 0.01);
                        for (LivingEntity p : Fx.foes(am, at, 1.4)) {
                            if (hitOnce.add(p.getUniqueId())) {
                                hit(am, p, 7);
                                Fx.knock(p, at, 0.9, 0.5);
                            }
                        }
                        k++;
                    }
                }.runTaskTimer(plugin(), 0L, 1L);
                emberPool(am, o.clone().add(dir.clone().multiply(5)), 1.2, 60, 3);
            });
        }
    }
}
