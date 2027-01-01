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
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Mission "Sturmspitze" (1.5.0): Kaskarr, der Sturmgreif (Boss), Böenwirker und Blitzruferin (Spezialgegner),
 * Federling (Beschwörung).
 */
public final class Sturmspitze {
    private Sturmspitze() {}

    static final Color WIND = Color.fromRGB(220, 240, 255);
    static final Color STORM = Color.fromRGB(110, 170, 255);

    public static List<MobType> all(CustomMobs m) {
        return List.of(new Sturmgreif(m), new Federling(m), new Boeenwirker(m), new Blitzruferin(m));
    }

    /** Windstoß in einem Kegel: schiebt Spieler weg. */
    static void gust(ActiveMob am, Location o, Vector dir, double r, double deg, double push, double dmg) {
        for (double a = -deg / 2; a <= deg / 2; a += 10) {
            Vector v = dir.clone().rotateAroundY(Math.toRadians(a));
            for (double d = 1; d <= r; d += 1.2) {
                o.getWorld().spawnParticle(Particle.CLOUD, o.clone().add(v.clone().multiply(d)).add(0, 1, 0), 1, 0.1, 0.2, 0.1, 0.05);
            }
        }
        o.getWorld().playSound(o, Sound.ENTITY_BREEZE_WIND_BURST, 1.5f, 0.8f);
        for (LivingEntity p : Fx.foes(am, o, r)) {
            if (!Fx.inCone(o, dir, p.getLocation(), r, deg)) continue;
            if (dmg > 0) Fx.hurt(p, dmg, am.entity);
            Fx.knock(p, o, push, 0.55);
        }
    }

    // ------------------------------------------------------------ Boss

    /**
     * Kaskarr, der Sturmgreif: ein großer Greif aus weißem und grauem Gefieder mit goldenem Schnabel.
     * Flügelschlag (Kegel, stößt weg), Federhagel (Kreise), Sturzflug (Linie). Ab 50 % ein Wirbelsturm,
     * der alle zur Mitte zieht, und Federlinge. Beim Tod ein letzter Orkan.
     */
    public static final class Sturmgreif extends MobType {
        public Sturmgreif(CustomMobs m) {
            super(m, "sturmgreif", true, "Kaskarr, der Sturmgreif", 340, 8, 1.0, 1.8);
            info = "Boss: Flügelschlag (stößt weg), Federhagel, Sturzflug, ab 50 % Wirbelsturm und Federlinge";
        }

        @Override
        public EntityType base() {
            return EntityType.ZOMBIE;
        }

        @Override
        protected void configure(LivingEntity e) {
            Kit.hide(e);
            e.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, PotionEffect.INFINITE_DURATION, 0, false, false));
        }

        @Override
        protected BlockModel model() {
            return new BlockModel()
                    .pivot("armL", 0.55f, 2.3f, 0).pivot("armR", -0.55f, 2.3f, 0)
                    .pivot("legL", 0.35f, 1.1f, 0).pivot("legR", -0.35f, 1.1f, 0)
                    .part("legL", Material.YELLOW_TERRACOTTA, 0.35f, 0.55f, 0.1f, 0.22f, 1.1f, 0.22f, "legL", false)
                    .part("legR", Material.YELLOW_TERRACOTTA, -0.35f, 0.55f, 0.1f, 0.22f, 1.1f, 0.22f, "legR", false)
                    .part("kralle#l", Material.GRAY_TERRACOTTA, 0.35f, 0.06f, 0.25f, 0.4f, 0.12f, 0.45f, "legL", false)
                    .part("kralle#r", Material.GRAY_TERRACOTTA, -0.35f, 0.06f, 0.25f, 0.4f, 0.12f, 0.45f, "legR", false)
                    .part("rumpf", Material.WHITE_WOOL, 0, 1.75f, 0, 1.1f, 1.1f, 1.7f)
                    .part("ruecken", Material.LIGHT_GRAY_WOOL, 0, 2.33f, -0.1f, 1.0f, 0.08f, 1.5f)
                    .part("schwanz", Material.LIGHT_GRAY_WOOL, 0, 1.9f, -1.15f, 0.8f, 0.15f, 0.8f)
                    .part("schwanz#spitze", Material.GRAY_WOOL, 0, 1.9f, -1.6f, 0.5f, 0.12f, 0.3f)
                    .part("hals", Material.WHITE_WOOL, 0, 2.45f, 0.75f, 0.6f, 0.7f, 0.5f)
                    .part("kopf", Material.WHITE_CONCRETE, 0, 2.95f, 0.95f, 0.6f, 0.55f, 0.6f)
                    .part("schnabel", Material.GOLD_BLOCK, 0, 2.85f, 1.35f, 0.24f, 0.22f, 0.35f)
                    .part("schnabel#haken", Material.GOLD_BLOCK, 0, 2.72f, 1.5f, 0.14f, 0.18f, 0.1f)
                    .part("auge#l", Material.SEA_LANTERN, 0.26f, 3.02f, 1.15f, 0.08f, 0.1f, 0.1f, null, true)
                    .part("auge#r", Material.SEA_LANTERN, -0.26f, 3.02f, 1.15f, 0.08f, 0.1f, 0.1f, null, true)
                    .part("schopf", Material.LIGHT_BLUE_WOOL, 0, 3.3f, 0.8f, 0.2f, 0.25f, 0.5f)
                    // Flügel (Gruppen armL/armR, flach)
                    .part("armL", Material.WHITE_WOOL, 1.35f, 2.2f, 0, 1.6f, 0.12f, 1.2f, "armL", false)
                    .part("armR", Material.WHITE_WOOL, -1.35f, 2.2f, 0, 1.6f, 0.12f, 1.2f, "armR", false)
                    .part("schwinge#l", Material.LIGHT_BLUE_WOOL, 2.35f, 2.2f, -0.2f, 0.7f, 0.1f, 1.0f, "armL", false)
                    .part("schwinge#r", Material.LIGHT_BLUE_WOOL, -2.35f, 2.2f, -0.2f, 0.7f, 0.1f, 1.0f, "armR", false);
        }

        @Override
        protected void init(ActiveMob am) {
            am.cooldown = 40;
            sound(am.entity.getLocation(), Sound.ENTITY_PHANTOM_AMBIENT, 2f, 0.5f);
        }

        @Override
        public void tick(ActiveMob am) {
            Location l = am.entity.getLocation();
            am.model.setBob((float) (Math.sin(am.age / 8.0) * 0.15));
            if (!am.busy && am.age % 8 == 0) {
                boolean up = am.age % 16 == 0;
                am.model.rotate("armL", up ? 25 : -15, 8);
                am.model.rotate("armR", up ? 25 : -15, 8);
                if (up) sound(l, Sound.ENTITY_PHANTOM_FLAP, 1f, 0.6f);
            }
            if (am.age % 10 == 0) l.getWorld().spawnParticle(Particle.CLOUD, l.clone().add(0, 0.2, 0), 2, 0.8, 0, 0.8, 0.01);
            if (am.phase == 1 && am.healthFraction() < 0.5 && !am.busy) {
                am.phase = 2;
                am.model.setBlock("schwinge", Material.BLUE_WOOL);
                am.model.setBlock("schopf", Material.BLUE_WOOL);
                for (Player p : viewers(am, 40)) Titles.show(p, "<aqua>Der Sturm erwacht!", "<gray>Kaskarr ruft seine Federlinge", 200, 1500, 400);
                for (int i = 0; i < 3; i++) mobs.summon(am, "federling", Kit.around(l, 3, i * 2.1).add(0, 1.5, 0), null);
                am.cooldown = 30;
                return;
            }
            if (am.busy || --am.cooldown > 0) return;
            LivingEntity t = am.target();
            if (t == null) return;
            double d = dist(am, t);
            int roll = rnd().nextInt(100);
            if (d < 7 && roll < 40) wings(am, t);
            else if (d > 5 && roll < 65) dive(am, t);
            else if (am.phase >= 2 && roll < 85) tornado(am);
            else feathers(am);
        }

        private void wings(ActiveMob am, LivingEntity t) {
            freeze(am, true);
            Vector dir = Kit.face(am, t.getLocation());
            Location o = am.entity.getLocation();
            am.model.rotate("armL", 70, 12);
            am.model.rotate("armR", 70, 12);
            Fx.telegraphCone(plugin(), o, dir, 8, 100, am.phase >= 2 ? 16 : 22, WIND, am::alive, () -> {
                am.model.rotate("armL", -40, 3);
                am.model.rotate("armR", -40, 3);
                gust(am, o, dir, 8, 100, 1.8, 8);
                later(am, 8, () -> freeze(am, false));
                am.cooldown = am.phase >= 2 ? 30 : 45;
            });
        }

        private void dive(ActiveMob am, LivingEntity t) {
            freeze(am, true);
            Vector dir = Kit.face(am, t.getLocation());
            Location o = am.entity.getLocation();
            am.model.rotate("armL", 60, 10);
            am.model.rotate("armR", 60, 10);
            sound(o, Sound.ENTITY_PHANTOM_SWOOP, 2f, 0.6f);
            double len = Math.min(14, dist(am, t) + 3);
            Fx.telegraphLine(plugin(), o, dir, len, 24, Fx.RED, am::alive, () -> {
                Set<UUID> once = new HashSet<>();
                new BukkitRunnable() {
                    int k;

                    @Override
                    public void run() {
                        if (!am.alive() || k >= len) {
                            cancel();
                            am.model.rotate("armL", 0, 6);
                            am.model.rotate("armR", 0, 6);
                            freeze(am, false);
                            return;
                        }
                        Location at = o.clone().add(dir.clone().multiply(k + 1));
                        at.setDirection(dir);
                        if (at.clone().add(0, 0.5, 0).getBlock().isPassable()) am.entity.teleport(at);
                        at.getWorld().spawnParticle(Particle.CLOUD, at.clone().add(0, 1, 0), 3, 0.4, 0.3, 0.4, 0.02);
                        for (LivingEntity p : Fx.foes(am, at, 1.8)) {
                            if (once.add(p.getUniqueId())) {
                                hit(am, p, 10);
                                Fx.knock(p, at, 1.0, 0.6);
                            }
                        }
                        k++;
                    }
                }.runTaskTimer(plugin(), 0L, 1L);
                am.cooldown = 45;
            });
        }

        private void feathers(ActiveMob am) {
            freeze(am, true);
            am.model.rotate("armL", 80, 8);
            am.model.rotate("armR", 80, 8);
            Location from = am.entity.getLocation().add(0, 4, 0);
            sound(from, Sound.ENTITY_PHANTOM_FLAP, 2f, 1.2f);
            int wind = 24;
            for (LivingEntity p : near(am, 24)) {
                int n = am.phase >= 2 ? 3 : 2;
                for (int i = 0; i < n; i++) {
                    Location c = i == 0 ? p.getLocation() : Kit.around(p.getLocation(), rnd().nextDouble(2, 4), rnd().nextDouble(Math.PI * 2));
                    Fx.telegraphCircle(plugin(), c, 1.6, wind + i * 4, WIND, am::alive, () -> {});
                    Fx.lob(plugin(), from, c, Material.WHITE_WOOL, wind + i * 4, 3, am::alive, () -> {
                        c.getWorld().spawnParticle(Particle.CLOUD, c.clone().add(0, 0.3, 0), 12, 0.6, 0.1, 0.6, 0.02);
                        for (LivingEntity pl : Fx.foes(am, c, 1.6)) hit(am, pl, 6);
                    });
                }
            }
            later(am, wind, () -> {
                am.model.rotate("armL", 0, 6);
                am.model.rotate("armR", 0, 6);
                freeze(am, false);
                am.cooldown = 40;
            });
        }

        /** Phase 2: Wirbelsturm zieht alle Spieler zur Mitte, dann Einschlag in der Mitte. */
        private void tornado(ActiveMob am) {
            freeze(am, true);
            Location c = am.entity.getLocation();
            for (Player p : viewers(am, 30)) HudTask.notice(p, "<aqua>Wirbelsturm! Lauf gegen den Wind aus dem blauen Kreis.");
            sound(c, Sound.ITEM_ELYTRA_FLYING, 2f, 0.6f);
            new BukkitRunnable() {
                int t;

                @Override
                public void run() {
                    if (!am.alive() || t >= 60) {
                        cancel();
                        return;
                    }
                    for (int i = 0; i < 6; i++) {
                        double a = t * 0.3 + i * Math.PI / 3;
                        double r = 1 + (t % 20) * 0.3;
                        c.getWorld().spawnParticle(Particle.CLOUD, c.clone().add(Math.cos(a) * r, 0.5 + i * 0.6, Math.sin(a) * r), 1, 0, 0, 0, 0);
                    }
                    for (LivingEntity p : Fx.foes(am, c, 12)) {
                        Vector pull = c.toVector().subtract(p.getLocation().toVector()).setY(0);
                        if (pull.lengthSquared() > 1) p.setVelocity(p.getVelocity().add(pull.normalize().multiply(0.09)));
                    }
                    t += 2;
                }
            }.runTaskTimer(plugin(), 0L, 2L);
            Fx.telegraphCircle(plugin(), c, 4, 60, STORM, am::alive, () -> {
                sound(c, Sound.ENTITY_BREEZE_WIND_BURST, 2f, 0.5f);
                c.getWorld().spawnParticle(Particle.GUST_EMITTER_LARGE, c.clone().add(0, 1, 0), 1);
                for (LivingEntity p : Fx.foes(am, c, 4)) {
                    hit(am, p, 12);
                    Fx.knock(p, c, 1.4, 0.9);
                }
                freeze(am, false);
                am.cooldown = 40;
            });
        }

        @Override
        public void onDeath(ActiveMob am, EntityDeathEvent e) {
            Location l = am.entity.getLocation();
            sound(l, Sound.ENTITY_PHANTOM_DEATH, 2f, 0.5f);
            l.getWorld().spawnParticle(Particle.CLOUD, l.clone().add(0, 2, 0), 120, 2, 1.5, 2, 0.1);
            // Überraschung: ein letzter Orkan wirft alle weit weg
            for (Player p : Fx.players(l, 40)) HudTask.notice(p, "<aqua>Kaskarrs letzter Schrei entfesselt einen Orkan!");
            Fx.telegraphCircle(plugin(), l, 9, 30, STORM, () -> true, () -> {
                l.getWorld().spawnParticle(Particle.GUST_EMITTER_LARGE, l.clone().add(0, 1, 0), 3, 1, 0.5, 1, 0);
                sound(l, Sound.ENTITY_BREEZE_WIND_BURST, 2f, 0.4f);
                for (LivingEntity p : Fx.foes(am, l, 9)) {
                    p.setNoDamageTicks(0);
                    p.damage(5);
                    Fx.knock(p, l, 2.2, 1.0);
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 60, 0, false, false, true));
                }
            });
        }
    }

    /** Kleiner Sturmvogel, fliegt und pickt. */
    public static final class Federling extends MobType {
        public Federling(CustomMobs m) {
            super(m, "federling", false, "Federling", 10, 3, 1.0, 1);
            hidden = true;
            loot = 0;
            info = "Wird von Kaskarr gerufen";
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
                    .pivot("armL", 0.12f, 0.35f, 0).pivot("armR", -0.12f, 0.35f, 0)
                    .part("koerper", Material.WHITE_WOOL, 0, 0.35f, 0, 0.25f, 0.25f, 0.4f)
                    .part("schnabel", Material.GOLD_BLOCK, 0, 0.35f, 0.25f, 0.08f, 0.08f, 0.12f)
                    .part("armL", Material.LIGHT_BLUE_WOOL, 0.3f, 0.4f, 0, 0.35f, 0.04f, 0.25f, "armL", false)
                    .part("armR", Material.LIGHT_BLUE_WOOL, -0.3f, 0.4f, 0, 0.35f, 0.04f, 0.25f, "armR", false);
        }

        @Override
        public void tick(ActiveMob am) {
            if (am.age % 4 == 0) {
                float a = am.age % 8 == 0 ? 35 : -35;
                am.model.rotate("armL", a, 4);
                am.model.rotate("armR", a, 4);
            }
        }
    }

    // ------------------------------------------------------------ Spezialgegner

    /** Böenwirker: Windmagier mit Fächer, bläst Spieler in einem Kegel weg. */
    public static final class Boeenwirker extends MobType {
        Boeenwirker(CustomMobs m) {
            super(m, "boeenwirker", false, "Böenwirker", 36, 3, 1.0, 1);
            loot = 3;
            info = "Bläst Spieler im weißen Kegel weit weg – Vorsicht an Kanten";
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
                    .pivot("legL", 0.14f, 0.7f, 0).pivot("legR", -0.14f, 0.7f, 0)
                    .part("legL", Material.LIGHT_GRAY_WOOL, 0.14f, 0.35f, 0, 0.22f, 0.7f, 0.22f, "legL", false)
                    .part("legR", Material.LIGHT_GRAY_WOOL, -0.14f, 0.35f, 0, 0.22f, 0.7f, 0.22f, "legR", false)
                    .part("koerper", Material.LIGHT_BLUE_WOOL, 0, 1.05f, 0, 0.55f, 0.7f, 0.32f)
                    .part("schal", Material.WHITE_WOOL, 0, 1.42f, 0.05f, 0.6f, 0.12f, 0.4f)
                    .part("schal#ende", Material.WHITE_WOOL, 0.15f, 1.2f, -0.22f, 0.12f, 0.45f, 0.05f)
                    .part("armL", Material.LIGHT_BLUE_WOOL, 0.38f, 1.05f, 0, 0.16f, 0.65f, 0.16f, "armL", false)
                    .part("armR", Material.LIGHT_BLUE_WOOL, -0.38f, 1.05f, 0, 0.16f, 0.65f, 0.16f, "armR", false)
                    .part("faecher", Material.WHITE_STAINED_GLASS, -0.38f, 0.65f, 0.2f, 0.5f, 0.4f, 0.04f, "armR", false)
                    .part("kopf", Material.WHITE_CONCRETE, 0, 1.72f, 0, 0.4f, 0.4f, 0.4f)
                    .part("maske", Material.LIGHT_BLUE_CONCRETE, 0, 1.7f, 0.2f, 0.34f, 0.12f, 0.02f)
                    .part("hut", Material.LIGHT_GRAY_CARPET, 0, 1.94f, 0, 0.7f, 0.06f, 0.7f);
        }

        @Override
        public void tick(ActiveMob am) {
            Kit.walk(am, 20, null);
            if (am.age % 10 == 0) am.entity.getWorld().spawnParticle(Particle.CLOUD, am.entity.getLocation().add(0, 0.2, 0), 1, 0.3, 0, 0.3, 0.01);
            if (--am.cooldown > 0) return;
            LivingEntity t = am.target();
            if (t == null || dist(am, t) > 7) {
                am.cooldown = 15;
                return;
            }
            am.cooldown = 90;
            freeze(am, true);
            Vector dir = Kit.face(am, t.getLocation());
            Location o = am.entity.getLocation();
            am.model.rotate("armR", 100, 8);
            Fx.telegraphCone(plugin(), o, dir, 7, 70, 20, WIND, am::alive, () -> {
                am.model.rotate("armR", -30, 3);
                gust(am, o, dir, 7, 70, 1.6, 3);
                later(am, 8, () -> {
                    am.model.rotate("armR", 0, 6);
                    freeze(am, false);
                });
            });
        }
    }

    /** Blitzruferin: Ruft zwei Blitze nacheinander auf den Boden unter ihrem Ziel. */
    public static final class Blitzruferin extends MobType {
        Blitzruferin(CustomMobs m) {
            super(m, "blitzruferin", false, "Blitzruferin", 32, 3, 0.95, 1);
            loot = 3;
            info = "Zwei Blitze nacheinander (blaue Kreise) – nach dem ersten gleich weiterlaufen";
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
                    .part("robe", Material.BLUE_WOOL, 0, 0.6f, 0, 0.6f, 1.2f, 0.42f)
                    .part("robe#gurt", Material.GOLD_BLOCK, 0, 1.0f, 0, 0.62f, 0.06f, 0.44f)
                    .part("brust", Material.BLUE_CONCRETE, 0, 1.3f, 0, 0.52f, 0.35f, 0.36f)
                    .part("armL", Material.BLUE_WOOL, 0.38f, 1.05f, 0, 0.16f, 0.65f, 0.16f, "armL", false)
                    .part("armR", Material.BLUE_WOOL, -0.38f, 1.05f, 0, 0.16f, 0.65f, 0.16f, "armR", false)
                    .part("stab", Material.LIGHTNING_ROD, -0.38f, 1.2f, 0.18f, 0.1f, 1.4f, 0.1f, "armR", false)
                    .part("kopf", Material.WHITE_TERRACOTTA, 0, 1.7f, 0, 0.4f, 0.4f, 0.4f)
                    .part("auge#l", Material.SEA_LANTERN, 0.09f, 1.72f, 0.2f, 0.08f, 0.06f, 0.02f, null, true)
                    .part("auge#r", Material.SEA_LANTERN, -0.09f, 1.72f, 0.2f, 0.08f, 0.06f, 0.02f, null, true)
                    .part("kapuze", Material.BLUE_CONCRETE, 0, 1.85f, -0.05f, 0.46f, 0.3f, 0.42f);
        }

        @Override
        public void tick(ActiveMob am) {
            Kit.walk(am, 14, null);
            if (am.age % 8 == 0) am.entity.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, am.entity.getLocation().add(-0.4, 2, 0.2), 2, 0.1, 0.1, 0.1, 0.02);
            if (--am.cooldown > 0) return;
            LivingEntity t = am.target();
            if (t == null || dist(am, t) > 20) {
                am.cooldown = 20;
                return;
            }
            am.cooldown = 130;
            freeze(am, true);
            am.model.rotate("armR", 170, 8);
            sound(am.entity.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.6f);
            strike(am, t.getLocation(), 0);
            later(am, 22, () -> {
                if (t.isValid()) strike(am, t.getLocation(), 0);
            });
            later(am, 48, () -> {
                am.model.rotate("armR", 0, 6);
                freeze(am, false);
            });
        }

        private void strike(ActiveMob am, Location c, int delay) {
            Fx.line(am.entity.getLocation().add(-0.4, 2, 0), c.clone().add(0, 1, 0), STORM, 0.8);
            Fx.telegraphCircle(plugin(), c, 1.8, 24, STORM, am::alive, () -> {
                c.getWorld().strikeLightningEffect(c);
                for (LivingEntity p : Fx.foes(am, c, 1.8)) hit(am, p, 6);
            });
        }
    }
}
