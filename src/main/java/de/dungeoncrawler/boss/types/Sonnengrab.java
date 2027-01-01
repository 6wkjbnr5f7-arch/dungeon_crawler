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
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Mission "Sonnengrab" (1.5.0): Aurex, der Sonnenwächter (Boss), Sandwirbler und Fluchbinder (Spezialgegner),
 * Sandling (Beschwörung).
 */
public final class Sonnengrab {
    private Sonnengrab() {}

    static final Color SUN = Color.fromRGB(255, 220, 80);
    static final Color SAND = Color.fromRGB(220, 190, 120);
    static final Color CURSE = Color.fromRGB(150, 60, 200);

    public static List<MobType> all(CustomMobs m) {
        return List.of(new Sonnenwaechter(m), new Sandling(m), new Sandwirbler(m), new Fluchbinder(m));
    }

    // ------------------------------------------------------------ Boss

    /**
     * Aurex, der Sonnenwächter: Wächterstatue aus Sandstein und Gold mit einer Sonnenscheibe im Rücken.
     * Sonnenstrahl (dreht sich wie ein Uhrzeiger), Sandbeben (Kreise mit Sanddornen), Sandlinge.
     * Ab 50 % zwei Strahlen gleichzeitig. Beim Tod zerspringt die Sonnenscheibe in Splitter.
     */
    public static final class Sonnenwaechter extends MobType {
        public Sonnenwaechter(CustomMobs m) {
            super(m, "sonnenwaechter", true, "Aurex, der Sonnenwächter", 380, 8, 0.7, 2.0);
            info = "Boss: kreisender Sonnenstrahl, Sandbeben, Sandlinge, ab 50 % Doppelstrahl; beim Tod Sonnensplitter";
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
            return BlockModel.humanoid(Material.CUT_SANDSTONE, Material.CHISELED_SANDSTONE, Material.SMOOTH_SANDSTONE,
                            Material.CHISELED_SANDSTONE, Material.GOLD_BLOCK, Material.SHROOMLIGHT)
                    .part("schurz", Material.CUT_RED_SANDSTONE, 0, 1.5f, 0.45f, 1.0f, 0.6f, 0.08f)
                    .part("kragen", Material.GOLD_BLOCK, 0, 3.05f, 0, 1.6f, 0.15f, 1.05f)
                    .part("kopfschmuck#l", Material.LAPIS_BLOCK, 0.5f, 3.4f, -0.05f, 0.15f, 0.9f, 0.85f)
                    .part("kopfschmuck#r", Material.LAPIS_BLOCK, -0.5f, 3.4f, -0.05f, 0.15f, 0.9f, 0.85f)
                    .part("sonne", Material.GOLD_BLOCK, 0, 3.6f, -0.65f, 1.9f, 1.9f, 0.1f, null, true)
                    .part("sonne#kern", Material.SHROOMLIGHT, 0, 3.6f, -0.6f, 1.1f, 1.1f, 0.12f, null, true)
                    .part("stab", Material.END_ROD, 1.2f, 1.6f, 0.45f, 0.12f, 2.4f, 0.12f, "armL", true);
        }

        @Override
        protected void init(ActiveMob am) {
            am.cooldown = 40;
            sound(am.entity.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 2f, 0.6f);
        }

        @Override
        public void tick(ActiveMob am) {
            Location l = am.entity.getLocation();
            Kit.walk(am, 12, Sound.BLOCK_SAND_STEP);
            if (am.age % 10 == 0) l.getWorld().spawnParticle(Particle.WAX_OFF, l.clone().add(0, 3.6, 0), 3, 0.8, 0.8, 0.8, 0);
            if (am.phase == 1 && am.healthFraction() < 0.5 && !am.busy) {
                am.phase = 2;
                am.model.setBlock("sonne", Material.RAW_GOLD_BLOCK);
                am.model.setBlock("core", Material.SHROOMLIGHT);
                am.model.setGlowing(true);
                later(am, 30, () -> am.model.setGlowing(false));
                for (Player p : viewers(am, 40)) Titles.show(p, "<yellow>Mittagsglut!", "<gray>Aurex brennt mit zwei Strahlen", 200, 1500, 400);
                sandlings(am, 3);
                am.cooldown = 30;
                return;
            }
            if (am.busy || --am.cooldown > 0) return;
            LivingEntity t = am.target();
            if (t == null) return;
            int roll = rnd().nextInt(100);
            if (roll < 40) beam(am, t);
            else if (roll < 80) quake(am);
            else if (mobs.aliveSummons(am) < 4) sandlings(am, 2);
            else quake(am);
        }

        /** Sonnenstrahl: startet in Richtung des Ziels und dreht sich um 200 Grad. */
        private void beam(ActiveMob am, LivingEntity t) {
            freeze(am, true);
            Vector start = Kit.face(am, t.getLocation());
            Location o = am.entity.getLocation();
            boolean dbl = am.phase >= 2;
            int dirSign = rnd().nextBoolean() ? 1 : -1;
            am.model.rotate("armL", 90, 10);
            sound(o, Sound.BLOCK_BEACON_POWER_SELECT, 2f, 0.8f);
            for (Player p : viewers(am, 30)) HudTask.notice(p, "<yellow>Der Sonnenstrahl dreht sich – lauf mit ihm oder spring darüber!");
            Fx.telegraphLine(plugin(), o, start, 13, 24, SUN, am::alive, () -> {});
            if (dbl) Fx.telegraphLine(plugin(), o, start.clone().multiply(-1), 13, 24, SUN, am::alive, () -> {});
            Map<UUID, Integer> lastHit = new HashMap<>();
            new BukkitRunnable() {
                int t2;

                @Override
                public void run() {
                    if (!am.alive()) {
                        cancel();
                        return;
                    }
                    if (t2 < 24) {
                        t2 += 2;
                        return;
                    }
                    int step = t2 - 24;
                    if (step > 60) {
                        cancel();
                        am.model.rotate("armL", 0, 6);
                        freeze(am, false);
                        am.cooldown = dbl ? 35 : 50;
                        return;
                    }
                    double ang = Math.toRadians(dirSign * step * 200.0 / 60);
                    for (int b = 0; b < (dbl ? 2 : 1); b++) {
                        Vector dir = start.clone().rotateAroundY(ang + b * Math.PI);
                        Location eye = o.clone().add(0, 2.0, 0);
                        for (double d = 1; d <= 13; d += 0.6) {
                            Fx.dust(eye.clone().add(dir.clone().multiply(d)).add(0, -d * 0.12, 0), SUN, 1.5f, 1, 0.02);
                        }
                        for (LivingEntity p : Kit.inLine(am, o, dir, 13, 0.9)) {
                            if (step - lastHit.getOrDefault(p.getUniqueId(), -100) < 10) continue;
                            if (p.getLocation().getY() > o.getY() + 1.4) continue; // drübergesprungen
                            lastHit.put(p.getUniqueId(), step);
                            hit(am, p, 7);
                            p.setFireTicks(40);
                        }
                    }
                    if (step % 10 == 0) sound(o, Sound.BLOCK_BEACON_AMBIENT, 2f, 1.6f);
                    t2 += 2;
                }
            }.runTaskTimer(plugin(), 0L, 2L);
        }

        /** Sandbeben: Kreise unter den Spielern, Sanddornen schießen hoch. */
        private void quake(ActiveMob am) {
            freeze(am, true);
            am.model.rotate("armL", 150, 10);
            am.model.rotate("armR", 150, 10);
            sound(am.entity.getLocation(), Sound.BLOCK_SAND_BREAK, 2f, 0.5f);
            int wind = am.phase >= 2 ? 18 : 24;
            for (LivingEntity p : near(am, 24)) {
                for (int i = 0; i < (am.phase >= 2 ? 2 : 1); i++) {
                    Location c = i == 0 ? p.getLocation() : Kit.around(p.getLocation(), 3, rnd().nextDouble(Math.PI * 2));
                    Fx.telegraphCircle(plugin(), c, 2.0, wind + i * 8, SAND, am::alive, () -> {
                        sound(c, Sound.BLOCK_POINTED_DRIPSTONE_LAND, 1.5f, 0.6f);
                        for (int k = 0; k < 4; k++) {
                            Fx.growBlock(plugin(), Kit.around(c, rnd().nextDouble(0, 1.4), k * 1.6), Material.SMOOTH_SANDSTONE, 0.4f, 1.6f, 0.4f, 24, false);
                        }
                        c.getWorld().spawnParticle(Particle.BLOCK, c.clone().add(0, 0.5, 0), 25, 0.8, 0.4, 0.8, 0, Material.SAND.createBlockData());
                        for (LivingEntity pl : Fx.foes(am, c, 2.0)) {
                            hit(am, pl, 8);
                            pl.setVelocity(pl.getVelocity().setY(0.7));
                        }
                    });
                }
            }
            later(am, 12, () -> {
                am.model.rotate("armL", -10, 3);
                am.model.rotate("armR", -10, 3);
            });
            later(am, wind + 6, () -> {
                am.model.rotate("armL", 0, 6);
                am.model.rotate("armR", 0, 6);
                freeze(am, false);
                am.cooldown = 40;
            });
        }

        private void sandlings(ActiveMob am, int n) {
            Location l = am.entity.getLocation();
            sound(l, Sound.BLOCK_SAND_PLACE, 2f, 0.6f);
            for (int i = 0; i < n; i++) {
                Location s = Kit.around(l, 3.5, Math.PI * 2 * i / n + 1);
                s.getWorld().spawnParticle(Particle.BLOCK, s.clone().add(0, 0.5, 0), 25, 0.3, 0.5, 0.3, 0, Material.SAND.createBlockData());
                mobs.summon(am, "sandling", s, null);
            }
        }

        @Override
        public void onDeath(ActiveMob am, EntityDeathEvent e) {
            Location l = am.entity.getLocation();
            sound(l, Sound.BLOCK_BEACON_DEACTIVATE, 2f, 0.6f);
            sound(l, Sound.BLOCK_GLASS_BREAK, 2f, 0.5f);
            l.getWorld().spawnParticle(Particle.BLOCK, l.clone().add(0, 3, 0), 150, 1, 1.5, 1, 0, Material.GOLD_BLOCK.createBlockData());
            // Überraschung: die Sonnenscheibe zerspringt, Splitter schlagen ringsum ein
            for (Player p : Fx.players(l, 40)) HudTask.notice(p, "<yellow>Die Sonnenscheibe zerspringt – Splitter fallen!");
            Location from = l.clone().add(0, 4, 0);
            for (int i = 0; i < 8; i++) {
                Location c = Kit.around(l, 3 + rnd().nextDouble(4), Math.PI * 2 * i / 8);
                Fx.telegraphCircle(plugin(), c, 1.6, 30 + i * 3, SUN, () -> true, () -> {});
                Fx.lob(plugin(), from, c, Material.GOLD_BLOCK, 30 + i * 3, 4, () -> true, () -> {
                    c.getWorld().spawnParticle(Particle.FLASH, c.clone().add(0, 0.5, 0), 1, 0, 0, 0, 0, Color.WHITE);
                    for (LivingEntity p : Fx.foes(am, c, 1.6)) {
                        p.setNoDamageTicks(0);
                        p.damage(5);
                    }
                });
            }
        }
    }

    /** Sandling: kleiner Sandgolem, schnell und zäh. */
    public static final class Sandling extends MobType {
        public Sandling(CustomMobs m) {
            super(m, "sandling", false, "Sandling", 16, 3, 1.1, 1);
            hidden = true;
            loot = 0;
            info = "Wird von Aurex gerufen";
        }

        @Override
        public EntityType base() {
            return EntityType.ZOMBIE;
        }

        @Override
        protected void configure(LivingEntity e) {
            if (e instanceof Zombie z) z.setBaby();
            Kit.hide(e);
        }

        @Override
        protected BlockModel model() {
            return new BlockModel()
                    .part("koerper", Material.SANDSTONE, 0, 0.45f, 0, 0.5f, 0.5f, 0.35f)
                    .part("kopf", Material.CHISELED_SANDSTONE, 0, 0.85f, 0, 0.35f, 0.3f, 0.35f)
                    .part("auge", Material.GLOWSTONE, 0, 0.88f, 0.18f, 0.2f, 0.06f, 0.02f, null, true)
                    .part("bein#l", Material.CUT_SANDSTONE, 0.12f, 0.1f, 0, 0.15f, 0.2f, 0.15f)
                    .part("bein#r", Material.CUT_SANDSTONE, -0.12f, 0.1f, 0, 0.15f, 0.2f, 0.15f);
        }

        @Override
        public void tick(ActiveMob am) {
            if (am.age % 8 == 0 && Kit.moving(am)) {
                am.entity.getWorld().spawnParticle(Particle.BLOCK, am.entity.getLocation(), 2, 0.1, 0, 0.1, 0, Material.SAND.createBlockData());
            }
        }
    }

    // ------------------------------------------------------------ Spezialgegner

    /** Sandwirbler: eine wandernde Sandhose. In der Nähe sieht man kaum etwas und kommt schwer voran. */
    public static final class Sandwirbler extends MobType {
        Sandwirbler(CustomMobs m) {
            super(m, "sandwirbler", false, "Sandwirbler", 30, 3, 1.15, 1);
            loot = 3;
            info = "Sandhose: in 3,5 Blöcken Umkreis wird man geblendet und langsamer";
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
                    .part("wirbel#1", Material.SAND, 0, 0.25f, 0, 0.4f, 0.5f, 0.4f)
                    .part("wirbel#2", Material.SANDSTONE, 0, 0.75f, 0, 0.65f, 0.5f, 0.65f)
                    .part("wirbel#3", Material.SAND, 0, 1.25f, 0, 0.9f, 0.5f, 0.9f)
                    .part("wirbel#4", Material.SMOOTH_SANDSTONE, 0, 1.75f, 0, 1.15f, 0.5f, 1.15f)
                    .part("auge#l", Material.SHROOMLIGHT, 0.15f, 1.75f, 0.58f, 0.12f, 0.1f, 0.02f, null, true)
                    .part("auge#r", Material.SHROOMLIGHT, -0.15f, 1.75f, 0.58f, 0.12f, 0.1f, 0.02f, null, true);
        }

        @Override
        public void tick(ActiveMob am) {
            Location l = am.entity.getLocation();
            // Drehung durch kreisende Partikel, das Modell selbst wackelt leicht
            am.model.setBob((float) (Math.sin(am.age / 3.0) * 0.05));
            if (am.age % 2 == 0) {
                double a = am.age * 0.5;
                for (int i = 0; i < 3; i++) {
                    double r = 0.4 + i * 0.35;
                    l.getWorld().spawnParticle(Particle.BLOCK, l.clone().add(Math.cos(a + i) * r, 0.4 + i * 0.6, Math.sin(a + i) * r), 1, 0, 0, 0, 0,
                            Material.SAND.createBlockData());
                }
            }
            if (am.age % 10 != 0) return;
            for (LivingEntity p : Fx.foes(am, l, 3.5)) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 30, 0, false, false, true));
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 25, 1, false, false, true));
                if (am.age % 40 == 0) hit(am, p, 2);
            }
            if (am.age % 30 == 0) sound(l, Sound.BLOCK_SAND_FALL, 1f, 0.6f);
        }
    }

    /** Fluchbinder: Grabpriester in Leinenbinden. Belegt einen Spieler mit einem Fluchmal, das nach 3 s platzt. */
    public static final class Fluchbinder extends MobType {
        Fluchbinder(CustomMobs m) {
            super(m, "fluchbinder", false, "Fluchbinder", 38, 4, 0.9, 1);
            loot = 3;
            info = "Fluchmal (lila Ring am Spieler) platzt nach 3 s und trifft alle in der Nähe – weg von den Mitspielern!";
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
                    .pivot("armL", 0.38f, 1.4f, 0).pivot("armR", -0.38f, 1.4f, 0)
                    .pivot("legL", 0.14f, 0.7f, 0).pivot("legR", -0.14f, 0.7f, 0)
                    .part("legL", Material.WHITE_TERRACOTTA, 0.14f, 0.35f, 0, 0.22f, 0.7f, 0.22f, "legL", false)
                    .part("legR", Material.WHITE_TERRACOTTA, -0.14f, 0.35f, 0, 0.22f, 0.7f, 0.22f, "legR", false)
                    .part("koerper", Material.BIRCH_PLANKS, 0, 1.05f, 0, 0.55f, 0.7f, 0.32f)
                    .part("binde#1", Material.WHITE_TERRACOTTA, 0, 0.9f, 0, 0.57f, 0.07f, 0.34f)
                    .part("binde#2", Material.WHITE_TERRACOTTA, 0, 1.2f, 0, 0.57f, 0.07f, 0.34f)
                    .part("armL", Material.BIRCH_PLANKS, 0.38f, 1.05f, 0, 0.16f, 0.65f, 0.16f, "armL", false)
                    .part("armR", Material.BIRCH_PLANKS, -0.38f, 1.05f, 0, 0.16f, 0.65f, 0.16f, "armR", false)
                    .part("kopf", Material.WHITE_TERRACOTTA, 0, 1.68f, 0, 0.4f, 0.4f, 0.4f)
                    .part("auge#l", Material.AMETHYST_BLOCK, 0.09f, 1.7f, 0.2f, 0.08f, 0.06f, 0.02f, null, true)
                    .part("auge#r", Material.AMETHYST_BLOCK, -0.09f, 1.7f, 0.2f, 0.08f, 0.06f, 0.02f, null, true)
                    .part("kopfband", Material.LAPIS_BLOCK, 0, 1.82f, 0, 0.44f, 0.07f, 0.44f);
        }

        @Override
        public void tick(ActiveMob am) {
            Kit.walk(am, 12, null);
            if (--am.cooldown > 0) return;
            LivingEntity t = am.target();
            if (t == null || dist(am, t) > 14) {
                am.cooldown = 20;
                return;
            }
            am.cooldown = 140;
            freeze(am, true);
            am.model.rotate("armL", 90, 6);
            am.model.rotate("armR", 90, 6);
            sound(am.entity.getLocation(), Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1f, 0.7f);
            Fx.line(am.entity.getLocation().add(0, 1.4, 0), t.getLocation().add(0, 1, 0), CURSE, 0.6);
            HudTask.notice(t, "<light_purple>Fluchmal! Lauf weg von deinen Mitspielern.", 2500);
            new BukkitRunnable() {
                int k;

                @Override
                public void run() {
                    if (!t.isValid() || t.isDead()) {
                        cancel();
                        return;
                    }
                    Location c = t.getLocation();
                    if (k >= 60) {
                        cancel();
                        c.getWorld().playSound(c, Sound.ENTITY_EVOKER_CAST_SPELL, 1.2f, 0.6f);
                        c.getWorld().spawnParticle(Particle.WITCH, c.clone().add(0, 1, 0), 40, 1.5, 0.5, 1.5, 0.05);
                        for (LivingEntity p : Fx.foes(am, c, 3)) {
                            Fx.hurt(p, p == t ? 4 : 7, am.entity);
                            p.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 60, 0, false, false, true));
                        }
                        return;
                    }
                    Fx.ring(c, 3, CURSE, k > 40 ? 1.4f : 0.9f);
                    k += 4;
                }
            }.runTaskTimer(plugin(), 0L, 4L);
            later(am, 12, () -> {
                am.model.rotate("armL", 0, 6);
                am.model.rotate("armR", 0, 6);
                freeze(am, false);
            });
        }
    }
}
