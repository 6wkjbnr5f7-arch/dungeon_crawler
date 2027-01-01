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
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Mission "Gezeitentempel" (1.5.0): Nerith, die Gezeitenhüterin (Boss), Muschelwächter und Tiefenrufer
 * (Spezialgegner), Scherenkrabbe (Beschwörung).
 */
public final class Gezeitentempel {
    private Gezeitentempel() {}

    static final Color TIDE = Color.fromRGB(60, 150, 230);
    static final Color FOAM = Color.fromRGB(200, 245, 255);
    static final Color DEEP = Color.fromRGB(30, 50, 140);

    public static List<MobType> all(CustomMobs m) {
        return List.of(new Gezeitenhueterin(m), new Scherenkrabbe(m), new Muschelwaechter(m), new Tiefenrufer(m));
    }

    /** Blasenkerker: Spieler schwebt kurz hilflos nach oben. */
    static void bubble(ActiveMob am, Location c, double r, int wind, double dmg) {
        Fx.telegraphCircle(Kit.plugin(), c, r, wind, FOAM, am::alive, () -> {
            c.getWorld().playSound(c, Sound.BLOCK_BUBBLE_COLUMN_UPWARDS_INSIDE, 1.5f, 1f);
            c.getWorld().spawnParticle(Particle.BUBBLE_POP, c.clone().add(0, 1, 0), 40, r * 0.5, 1, r * 0.5, 0.05);
            for (LivingEntity p : Fx.foes(am, c, r)) {
                Fx.hurt(p, dmg, am.entity);
                p.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 30, 1, false, false, true));
                HudTask.notice(p, "<aqua>Du steckst in einer Blase!", 1200);
            }
        });
    }

    // ------------------------------------------------------------ Boss

    /**
     * Nerith, die Gezeitenhüterin: hohe Gestalt aus Prismarin mit Korallenkrone und Muschelstab.
     * Flutwelle (breite Linie), Blasenkerker (Kreise), Scherenkrabben. Ab 50 % Strudel, die festhalten.
     * Beim Tod laufen drei Ringwellen nach außen: drüber springen!
     */
    public static final class Gezeitenhueterin extends MobType {
        public Gezeitenhueterin(CustomMobs m) {
            super(m, "gezeitenhueterin", true, "Nerith, die Gezeitenhüterin", 360, 8, 0.85, 1.8);
            info = "Boss: Flutwelle, Blasenkerker, Scherenkrabben, ab 50 % Strudel; beim Tod Ringwellen (springen!)";
        }

        @Override
        public EntityType base() {
            return EntityType.ZOMBIE;
        }

        @Override
        protected void configure(LivingEntity e) {
            Kit.hide(e);
            e.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, PotionEffect.INFINITE_DURATION, 0, false, false));
        }

        @Override
        protected BlockModel model() {
            return new BlockModel()
                    .pivot("armL", 0.75f, 3.0f, 0).pivot("armR", -0.75f, 3.0f, 0)
                    .part("schweif", Material.DARK_PRISMARINE, 0, 0.5f, -0.1f, 0.9f, 1.0f, 0.8f)
                    .part("schweif#flosse", Material.PRISMARINE_BRICKS, 0, 0.1f, -0.7f, 1.3f, 0.15f, 0.6f)
                    .part("rock", Material.PRISMARINE, 0, 1.5f, 0, 1.1f, 1.1f, 0.8f)
                    .part("torso", Material.PRISMARINE_BRICKS, 0, 2.55f, 0, 1.0f, 1.0f, 0.6f)
                    .part("core", Material.SEA_LANTERN, 0, 2.6f, 0.3f, 0.35f, 0.35f, 0.04f, null, true)
                    .part("armL", Material.PRISMARINE, 0.75f, 2.4f, 0, 0.32f, 1.3f, 0.32f, "armL", false)
                    .part("armR", Material.PRISMARINE, -0.75f, 2.4f, 0, 0.32f, 1.3f, 0.32f, "armR", false)
                    .part("stab", Material.PRISMARINE_WALL, -0.75f, 2.2f, 0.3f, 0.15f, 2.6f, 0.15f, "armR", false)
                    .part("stab#muschel", Material.PEARLESCENT_FROGLIGHT, -0.75f, 3.55f, 0.3f, 0.45f, 0.45f, 0.2f, "armR", true)
                    .part("kopf", Material.PRISMARINE_BRICKS, 0, 3.4f, 0, 0.6f, 0.6f, 0.6f)
                    .part("auge#l", Material.SEA_LANTERN, 0.14f, 3.45f, 0.3f, 0.12f, 0.08f, 0.02f, null, true)
                    .part("auge#r", Material.SEA_LANTERN, -0.14f, 3.45f, 0.3f, 0.12f, 0.08f, 0.02f, null, true)
                    .part("krone#1", Material.TUBE_CORAL_BLOCK, 0, 3.85f, 0, 0.18f, 0.35f, 0.18f)
                    .part("krone#2", Material.BRAIN_CORAL_BLOCK, 0.22f, 3.8f, 0, 0.14f, 0.25f, 0.14f)
                    .part("krone#3", Material.FIRE_CORAL_BLOCK, -0.22f, 3.8f, 0, 0.14f, 0.25f, 0.14f)
                    .part("haar", Material.DARK_PRISMARINE, 0, 3.1f, -0.35f, 0.55f, 0.9f, 0.12f);
        }

        @Override
        protected void init(ActiveMob am) {
            am.cooldown = 40;
            sound(am.entity.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_AMBIENT, 1.5f, 1.2f);
        }

        @Override
        public void tick(ActiveMob am) {
            Location l = am.entity.getLocation();
            am.model.setBob((float) (Math.sin(am.age / 10.0) * 0.1));
            if (am.age % 6 == 0) l.getWorld().spawnParticle(Particle.DRIPPING_WATER, l.clone().add(0, 3, 0), 3, 0.5, 0.5, 0.5, 0);
            if (am.phase == 1 && am.healthFraction() < 0.5 && !am.busy) {
                am.phase = 2;
                am.model.setBlock("rock", Material.DARK_PRISMARINE);
                am.model.setBlock("core", Material.BEACON);
                for (Player p : viewers(am, 40)) Titles.show(p, "<aqua>Die Flut steigt!", "<gray>Strudel reißen dich mit", 200, 1500, 400);
                sound(l, Sound.ENTITY_ELDER_GUARDIAN_CURSE, 1.5f, 1f);
                crabs(am, 3);
                am.cooldown = 30;
                return;
            }
            if (am.busy || --am.cooldown > 0) return;
            LivingEntity t = am.target();
            if (t == null) return;
            int roll = rnd().nextInt(100);
            if (roll < 35) wave(am, t);
            else if (am.phase >= 2 && roll < 65) whirlpools(am);
            else if (roll < 85) bubbles(am);
            else if (mobs.aliveSummons(am) < 4) crabs(am, 2);
            else wave(am, t);
        }

        /** Flutwelle: drei Linien nebeneinander, die Welle rollt nach vorne. */
        private void wave(ActiveMob am, LivingEntity t) {
            freeze(am, true);
            Vector dir = Kit.face(am, t.getLocation());
            Location o = am.entity.getLocation();
            Vector side = new Vector(-dir.getZ(), 0, dir.getX());
            am.model.rotate("armR", 150, 10);
            am.model.rotate("armL", 150, 10);
            sound(o, Sound.ENTITY_GENERIC_SPLASH, 2f, 0.6f);
            int wind = am.phase >= 2 ? 18 : 24;
            for (int s = -1; s <= 1; s++) {
                Fx.telegraphLine(plugin(), o.clone().add(side.clone().multiply(s * 1.4)), dir, 13, wind, TIDE, am::alive, () -> {});
            }
            later(am, wind, () -> {
                am.model.rotate("armR", -20, 3);
                am.model.rotate("armL", -20, 3);
                Set<UUID> once = new HashSet<>();
                new BukkitRunnable() {
                    int k;

                    @Override
                    public void run() {
                        if (k >= 13) {
                            cancel();
                            return;
                        }
                        Location at = o.clone().add(dir.clone().multiply(k + 1));
                        at.getWorld().spawnParticle(Particle.SPLASH, at.clone().add(0, 0.6, 0), 30, 1.8, 0.4, 0.3, 0.1);
                        at.getWorld().spawnParticle(Particle.BUBBLE_POP, at.clone().add(0, 0.4, 0), 6, 1.8, 0.3, 0.3, 0.02);
                        if (k % 3 == 0) sound(at, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1f, 0.8f);
                        for (LivingEntity p : Kit.inLine(am, o, dir, k + 1.5, 2.3)) {
                            if (p.getLocation().toVector().subtract(o.toVector()).setY(0).dot(dir) < k - 1) continue;
                            if (once.add(p.getUniqueId())) {
                                hit(am, p, 10);
                                p.setVelocity(dir.clone().multiply(1.3).setY(0.5));
                            }
                        }
                        k++;
                    }
                }.runTaskTimer(plugin(), 0L, 1L);
                later(am, 14, () -> {
                    am.model.rotate("armR", 0, 6);
                    am.model.rotate("armL", 0, 6);
                    freeze(am, false);
                });
                am.cooldown = am.phase >= 2 ? 35 : 50;
            });
        }

        private void bubbles(ActiveMob am) {
            freeze(am, true);
            am.model.rotate("armR", 170, 8);
            sound(am.entity.getLocation(), Sound.BLOCK_CONDUIT_ACTIVATE, 1.5f, 1.2f);
            for (LivingEntity p : near(am, 24)) {
                bubble(am, p.getLocation(), 2.0, 26, 6);
                if (am.phase >= 2) bubble(am, Kit.around(p.getLocation(), 3, rnd().nextDouble(Math.PI * 2)), 2.0, 34, 6);
            }
            later(am, 26, () -> {
                am.model.rotate("armR", 0, 6);
                freeze(am, false);
                am.cooldown = 40;
            });
        }

        /** Phase 2: Strudel, die verlangsamen, zur Mitte ziehen und Schaden machen. */
        private void whirlpools(ActiveMob am) {
            freeze(am, true);
            am.model.rotate("armL", 120, 10);
            sound(am.entity.getLocation(), Sound.BLOCK_WATER_AMBIENT, 2f, 0.5f);
            for (Player p : viewers(am, 24)) HudTask.notice(p, "<blue>Strudel! Raus aus den dunkelblauen Kreisen.");
            int n = 0;
            for (LivingEntity p : near(am, 24)) {
                if (n++ >= 4) break;
                Location c = p.getLocation();
                Fx.telegraphCircle(plugin(), c, 2.8, 20, DEEP, am::alive, () -> new BukkitRunnable() {
                    int t;

                    @Override
                    public void run() {
                        if (t >= 80 || !am.alive()) {
                            cancel();
                            return;
                        }
                        for (int i = 0; i < 4; i++) {
                            double a = t * 0.25 + i * Math.PI / 2;
                            double r = 2.6 - (t % 20) * 0.12;
                            c.getWorld().spawnParticle(Particle.BUBBLE_POP, c.clone().add(Math.cos(a) * r, 0.2, Math.sin(a) * r), 1, 0, 0, 0, 0);
                        }
                        Fx.ring(c, 2.8, DEEP, 1f);
                        for (LivingEntity pl : Fx.foes(am, c, 2.8)) {
                            Vector pull = c.toVector().subtract(pl.getLocation().toVector()).setY(0);
                            if (pull.lengthSquared() > 0.2) pl.setVelocity(pl.getVelocity().add(pull.normalize().multiply(0.06)));
                            pl.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 15, 1, false, false, true));
                            if (t % 20 == 0) hit(am, pl, 3);
                        }
                        t += 4;
                    }
                }.runTaskTimer(plugin(), 0L, 4L));
            }
            later(am, 24, () -> {
                am.model.rotate("armL", 0, 6);
                freeze(am, false);
                am.cooldown = 45;
            });
        }

        private void crabs(ActiveMob am, int n) {
            Location l = am.entity.getLocation();
            sound(l, Sound.ENTITY_GENERIC_SPLASH, 1.5f, 1.2f);
            for (int i = 0; i < n; i++) {
                Location s = Kit.around(l, 3.5, Math.PI * 2 * i / n + 0.4);
                s.getWorld().spawnParticle(Particle.SPLASH, s.clone().add(0, 0.5, 0), 25, 0.3, 0.3, 0.3, 0.1);
                mobs.summon(am, "scherenkrabbe", s, null);
            }
        }

        @Override
        public void onDeath(ActiveMob am, EntityDeathEvent e) {
            Location l = am.entity.getLocation();
            sound(l, Sound.ENTITY_ELDER_GUARDIAN_DEATH, 1.5f, 1f);
            l.getWorld().spawnParticle(Particle.SPLASH, l.clone().add(0, 2, 0), 200, 1.5, 1.5, 1.5, 0.2);
            for (Player p : Fx.players(l, 40)) HudTask.notice(p, "<aqua>Die letzte Flut! Spring über die Ringwellen.");
            // Überraschung: drei Ringwellen laufen nach außen, wer am Boden steht, wird getroffen
            for (int w = 0; w < 3; w++) {
                int start = 20 + w * 25;
                new BukkitRunnable() {
                    double r = 1;
                    final Set<UUID> once = new HashSet<>();

                    @Override
                    public void run() {
                        if (r > 14) {
                            cancel();
                            return;
                        }
                        Fx.ring(l, r, TIDE, 1.6f);
                        for (LivingEntity p : Fx.foes(am, l, r + 0.6)) {
                            double d = p.getLocation().distance(l);
                            if (d < r - 0.6 || !((Entity) p).isOnGround() || !once.add(p.getUniqueId())) continue;
                            p.setNoDamageTicks(0);
                            p.damage(5);
                            Fx.knock(p, l, 0.6, 0.4);
                        }
                        r += 0.5;
                    }
                }.runTaskTimer(plugin(), start, 1L);
            }
        }
    }

    /** Kleine Krabbe mit großen Scheren. */
    public static final class Scherenkrabbe extends MobType {
        public Scherenkrabbe(CustomMobs m) {
            super(m, "scherenkrabbe", false, "Scherenkrabbe", 14, 3, 1.15, 1);
            hidden = true;
            loot = 0;
            info = "Wird von Nerith gerufen";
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
                    .part("panzer", Material.RED_TERRACOTTA, 0, 0.3f, 0, 0.7f, 0.3f, 0.5f)
                    .part("schere#l", Material.ORANGE_TERRACOTTA, 0.35f, 0.35f, 0.35f, 0.25f, 0.2f, 0.3f)
                    .part("schere#r", Material.ORANGE_TERRACOTTA, -0.35f, 0.35f, 0.35f, 0.25f, 0.2f, 0.3f)
                    .part("auge#l", Material.BLACK_CONCRETE, 0.1f, 0.52f, 0.2f, 0.06f, 0.12f, 0.06f)
                    .part("auge#r", Material.BLACK_CONCRETE, -0.1f, 0.52f, 0.2f, 0.06f, 0.12f, 0.06f)
                    .part("beine", Material.RED_CONCRETE, 0, 0.08f, 0, 0.9f, 0.08f, 0.3f);
        }
    }

    // ------------------------------------------------------------ Spezialgegner

    /** Muschelwächter: schließt immer wieder seine Schale und ist dann unverwundbar. Pfeile prallen ab. */
    public static final class Muschelwaechter extends MobType {
        Muschelwaechter(CustomMobs m) {
            super(m, "muschelwaechter", false, "Muschelwächter", 50, 5, 0.85, 1.1);
            loot = 3;
            info = "Schließt seine Schale und ist dann unverwundbar – warten, bis sie sich öffnet";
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
                    .pivot("armL", 0, 0.9f, -0.35f).pivot("armR", 0, 0.9f, -0.35f)
                    .part("koerper", Material.PINK_TERRACOTTA, 0, 0.55f, 0, 0.7f, 0.9f, 0.5f)
                    .part("auge#l", Material.SEA_LANTERN, 0.13f, 0.85f, 0.26f, 0.1f, 0.1f, 0.02f, null, true)
                    .part("auge#r", Material.SEA_LANTERN, -0.13f, 0.85f, 0.26f, 0.1f, 0.1f, 0.02f, null, true)
                    .part("speer", Material.PRISMARINE_WALL, 0.45f, 0.8f, 0.25f, 0.08f, 1.4f, 0.08f)
                    // Schale: zwei Hälften, die sich schließen (Gruppe armL = obere Hälfte)
                    .part("schale#unten", Material.SMOOTH_QUARTZ, 0, 0.3f, -0.4f, 1.0f, 0.6f, 0.35f)
                    .part("schale#oben", Material.QUARTZ_BRICKS, 0, 1.15f, -0.4f, 1.0f, 0.8f, 0.3f, "armL", false)
                    .part("schale#rand", Material.PRISMARINE_BRICKS, 0, 1.58f, -0.4f, 1.05f, 0.1f, 0.35f, "armL", false);
        }

        @Override
        public void tick(ActiveMob am) {
            if (--am.cooldown > 0) return;
            if (am.flag("closed")) {
                am.data.put("closed", false);
                am.model.rotate("armL", 0, 8);
                am.model.setGlowing(false);
                freeze(am, false);
                sound(am.entity.getLocation(), Sound.BLOCK_CHEST_OPEN, 1f, 1.4f);
                am.cooldown = 110;
            } else if (am.target() != null) {
                am.data.put("closed", true);
                freeze(am, true);
                am.model.rotate("armL", -70, 6);
                am.model.setGlowing(true);
                sound(am.entity.getLocation(), Sound.BLOCK_CHEST_CLOSE, 1f, 0.8f);
                am.cooldown = 60;
            } else {
                am.cooldown = 20;
            }
        }

        @Override
        public void onHurt(ActiveMob am, EntityDamageByEntityEvent e) {
            if (!am.flag("closed")) return;
            e.setCancelled(true);
            sound(am.entity.getLocation(), Sound.BLOCK_STONE_HIT, 1f, 1.5f);
            Entity d = e.getDamager();
            if (d instanceof Projectile pr && pr.getShooter() instanceof Entity s) d = s;
            if (d instanceof Player p && am.age - am.num("msg") > 40) {
                am.data.put("msg", am.age);
                HudTask.notice(p, "<aqua>Die Schale ist zu! Warte, bis sie sich öffnet.");
            }
        }
    }

    /** Tiefenrufer: Fischpriester, sperrt Spieler in Blasen (Kreis, danach schwebt man hilflos). */
    public static final class Tiefenrufer extends MobType {
        Tiefenrufer(CustomMobs m) {
            super(m, "tiefenrufer", false, "Tiefenrufer", 32, 3, 1.0, 1);
            loot = 3;
            info = "Blasenkerker (hellblauer Kreis): wer drin steht, schwebt hilflos nach oben";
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
                    .part("legL", Material.CYAN_TERRACOTTA, 0.14f, 0.35f, 0, 0.22f, 0.7f, 0.22f, "legL", false)
                    .part("legR", Material.CYAN_TERRACOTTA, -0.14f, 0.35f, 0, 0.22f, 0.7f, 0.22f, "legR", false)
                    .part("koerper", Material.WARPED_WART_BLOCK, 0, 1.05f, 0, 0.55f, 0.7f, 0.34f)
                    .part("armL", Material.CYAN_TERRACOTTA, 0.38f, 1.05f, 0, 0.16f, 0.65f, 0.16f, "armL", false)
                    .part("armR", Material.CYAN_TERRACOTTA, -0.38f, 1.05f, 0, 0.16f, 0.65f, 0.16f, "armR", false)
                    .part("laterne", Material.SEA_LANTERN, -0.38f, 0.6f, 0.15f, 0.2f, 0.2f, 0.2f, "armR", true)
                    .part("kopf", Material.PRISMARINE, 0, 1.68f, 0.05f, 0.42f, 0.38f, 0.5f)
                    .part("maul", Material.DARK_PRISMARINE, 0, 1.56f, 0.32f, 0.3f, 0.1f, 0.06f)
                    .part("flosse", Material.LIGHT_BLUE_STAINED_GLASS, 0, 1.95f, -0.05f, 0.06f, 0.25f, 0.4f)
                    .part("auge#l", Material.GLOWSTONE, 0.2f, 1.74f, 0.2f, 0.06f, 0.08f, 0.08f, null, true)
                    .part("auge#r", Material.GLOWSTONE, -0.2f, 1.74f, 0.2f, 0.06f, 0.08f, 0.08f, null, true);
        }

        @Override
        public void tick(ActiveMob am) {
            Kit.walk(am, 16, null);
            if (am.age % 10 == 0) am.entity.getWorld().spawnParticle(Particle.BUBBLE_POP, am.entity.getLocation().add(0, 1.8, 0), 2, 0.2, 0.2, 0.2, 0);
            if (--am.cooldown > 0) return;
            LivingEntity t = am.target();
            if (t == null || dist(am, t) > 16) {
                am.cooldown = 20;
                return;
            }
            am.cooldown = 120;
            freeze(am, true);
            am.model.rotate("armR", 150, 8);
            sound(am.entity.getLocation(), Sound.ENTITY_GUARDIAN_AMBIENT, 1f, 1.4f);
            bubble(am, t.getLocation(), 1.8, 26, 4);
            later(am, 26, () -> {
                am.model.rotate("armR", 0, 6);
                freeze(am, false);
            });
        }
    }
}
