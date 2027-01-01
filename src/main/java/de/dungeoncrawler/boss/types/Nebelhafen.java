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
import org.bukkit.attribute.Attribute;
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
 * Mission "Nebelhafen" (1.5.0): Kapitän Grauflut (Boss), Ankerwerfer und Irrgeist (Spezialgegner),
 * Deckmatrose (Beschwörung).
 */
public final class Nebelhafen {
    private Nebelhafen() {}

    static final Color SOUL = Color.fromRGB(90, 230, 220);
    static final Color FOG = Color.fromRGB(170, 180, 190);
    static final Color RUST = Color.fromRGB(150, 90, 50);

    public static List<MobType> all(CustomMobs m) {
        return List.of(new Grauflut(m), new Deckmatrose(m), new Ankerwerfer(m), new Irrgeist(m));
    }

    /** Kanonenkugel: fällt im Bogen und explodiert. */
    static void cannonball(ActiveMob am, Location from, Location c, int wind, double dmg) {
        Fx.telegraphCircle(Kit.plugin(), c, 2.0, wind, Fx.RED, am::alive, () -> {});
        Fx.lob(Kit.plugin(), from, c, Material.COAL_BLOCK, wind, 5, am::alive, () -> {
            c.getWorld().playSound(c, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 1.1f);
            c.getWorld().spawnParticle(Particle.EXPLOSION, c.clone().add(0, 0.5, 0), 1);
            c.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, c.clone().add(0, 0.3, 0), 15, 0.8, 0.2, 0.8, 0.02);
            for (LivingEntity p : Fx.foes(am, c, 2.0)) {
                Fx.hurt(p, dmg, am.entity);
                Fx.knock(p, c, 0.7, 0.4);
            }
        });
    }

    // ------------------------------------------------------------ Boss

    /**
     * Kapitän Grauflut: Geisterkapitän in einem zerschlissenen Mantel, mit Säbel und Schiffsanker,
     * Seelenlicht leuchtet aus Augen und Brust. Kanonensalve (Kreise in Reihe), Ankerwurf (Linie hin und
     * zurück), Entermannschaft. Ab 50 % taucht er im Nebel unter und schlägt hinter einem Spieler zu.
     * Beim Tod läutet die Schiffsglocke und das Geisterschiff feuert eine letzte Salve.
     */
    public static final class Grauflut extends MobType {
        public Grauflut(CustomMobs m) {
            super(m, "grauflut", true, "Kapitän Grauflut", 370, 8, 0.9, 1.8);
            info = "Boss: Kanonensalve, Ankerwurf (hin und zurück), Deckmatrosen, ab 50 % Nebelsprung; beim Tod letzte Salve";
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
            return BlockModel.humanoid(Material.DARK_OAK_PLANKS, Material.BLACK_WOOL, Material.BLACK_WOOL,
                            Material.WARPED_WART_BLOCK, Material.SEA_LANTERN, Material.SEA_LANTERN)
                    .part("mantel", Material.GRAY_WOOL, 0, 2.0f, -0.55f, 1.9f, 2.2f, 0.1f)
                    .part("guertel", Material.GOLD_BLOCK, 0, 1.65f, 0, 1.85f, 0.12f, 1.05f)
                    .part("hut", Material.BLACK_CONCRETE, 0, 4.0f, 0, 1.4f, 0.2f, 1.1f)
                    .part("hut#krone", Material.BLACK_CONCRETE, 0, 4.25f, 0, 0.9f, 0.35f, 0.8f)
                    .part("hut#band", Material.GOLD_BLOCK, 0, 4.12f, 0, 0.92f, 0.06f, 0.82f)
                    .part("bart", Material.LIGHT_GRAY_WOOL, 0, 3.2f, 0.42f, 0.7f, 0.45f, 0.12f)
                    .part("saebel", Material.IRON_BLOCK, -1.2f, 0.9f, 0.9f, 0.1f, 0.12f, 1.4f, "armR", false)
                    .part("saebel#griff", Material.GOLD_BLOCK, -1.2f, 1.1f, 0.25f, 0.2f, 0.2f, 0.15f, "armR", false)
                    .part("anker#schaft", Material.IRON_BLOCK, 1.2f, 0.6f, 0.4f, 0.2f, 1.8f, 0.2f, "armL", false)
                    .part("anker#arm", Material.IRON_BLOCK, 1.2f, -0.2f, 0.4f, 1.1f, 0.2f, 0.2f, "armL", false);
        }

        @Override
        protected void init(ActiveMob am) {
            am.cooldown = 40;
            sound(am.entity.getLocation(), Sound.BLOCK_BELL_USE, 2f, 0.5f);
        }

        @Override
        public void tick(ActiveMob am) {
            Location l = am.entity.getLocation();
            Kit.walk(am, 14, Sound.BLOCK_WOOD_STEP);
            if (am.age % 8 == 0) l.getWorld().spawnParticle(Particle.SOUL, l.clone().add(0, 1.5, 0), 1, 0.6, 1, 0.6, 0.01);
            if (am.phase == 1 && am.healthFraction() < 0.5 && !am.busy) {
                am.phase = 2;
                am.model.setBlock("mantel", Material.CYAN_STAINED_GLASS);
                for (Player p : viewers(am, 40)) Titles.show(p, "<dark_aqua>Nebel zieht auf!", "<gray>Grauflut verschwindet im Dunst", 200, 1500, 400);
                sound(l, Sound.AMBIENT_SOUL_SAND_VALLEY_MOOD, 2f, 0.8f);
                crew(am, 3);
                am.cooldown = 30;
                return;
            }
            if (am.busy || --am.cooldown > 0) return;
            LivingEntity t = am.target();
            if (t == null) return;
            int roll = rnd().nextInt(100);
            if (roll < 35) anchor(am, t);
            else if (am.phase >= 2 && roll < 60) fogStep(am, t);
            else if (roll < 85) salvo(am);
            else if (mobs.aliveSummons(am) < 4) crew(am, 2);
            else salvo(am);
        }

        /** Kanonensalve: auf jeden Spieler eine Reihe von Einschlägen. */
        private void salvo(ActiveMob am) {
            freeze(am, true);
            am.model.rotate("armR", 150, 8);
            Location from = am.entity.getLocation().add(0, 6, 0);
            sound(am.entity.getLocation(), Sound.BLOCK_BELL_USE, 2f, 0.8f);
            for (LivingEntity p : near(am, 26)) {
                Vector dir = Fx.flatDir(am.entity.getLocation(), p.getLocation());
                int n = am.phase >= 2 ? 4 : 3;
                for (int i = 0; i < n; i++) {
                    Location c = Moorkoenigin.ground(p.getLocation().add(dir.clone().multiply((i - 1) * 2.5)));
                    cannonball(am, from, c, 24 + i * 6, 8);
                }
            }
            later(am, 30, () -> {
                am.model.rotate("armR", 0, 6);
                freeze(am, false);
                am.cooldown = am.phase >= 2 ? 35 : 45;
            });
        }

        /** Ankerwurf: Linie nach vorne, der Anker fliegt hinaus und kommt zurück. */
        private void anchor(ActiveMob am, LivingEntity t) {
            freeze(am, true);
            Vector dir = Kit.face(am, t.getLocation());
            Location o = am.entity.getLocation();
            am.model.rotate("armL", 160, 12);
            sound(o, Sound.BLOCK_CHAIN_PLACE, 2f, 0.6f);
            double len = 12;
            Fx.telegraphLine(plugin(), o, dir, len, 24, RUST, am::alive, () -> {
                am.model.setBlock("anker", Material.AIR);
                Set<UUID> out = new HashSet<>(), back = new HashSet<>();
                new BukkitRunnable() {
                    int k;

                    @Override
                    public void run() {
                        if (!am.alive() || k > 2 * len) {
                            cancel();
                            am.model.setBlock("anker", Material.IRON_BLOCK);
                            am.model.rotate("armL", 0, 6);
                            freeze(am, false);
                            return;
                        }
                        double d = k <= len ? k : 2 * len - k;
                        Location at = o.clone().add(dir.clone().multiply(d)).add(0, 0.8, 0);
                        Fx.dust(at, RUST, 2f, 4, 0.2);
                        at.getWorld().spawnParticle(Particle.BLOCK, at, 3, 0.2, 0.2, 0.2, 0, Material.IRON_BLOCK.createBlockData());
                        if (k % 4 == 0) sound(at, Sound.BLOCK_CHAIN_HIT, 1f, 0.7f);
                        Set<UUID> once = k <= len ? out : back;
                        for (LivingEntity p : Fx.foes(am, at, 1.6)) {
                            if (!once.add(p.getUniqueId())) continue;
                            hit(am, p, 9);
                            // zurück: zieht zum Kapitän
                            if (k > len) p.setVelocity(dir.clone().multiply(-1.1).setY(0.3));
                            else Fx.knock(p, at, 0.6, 0.4);
                        }
                        k++;
                    }
                }.runTaskTimer(plugin(), 0L, 1L);
                am.cooldown = 45;
            });
        }

        /** Phase 2: verschwindet im Nebel und taucht hinter einem Spieler mit einem Rundumhieb auf. */
        private void fogStep(ActiveMob am, LivingEntity t) {
            freeze(am, true);
            Location from = am.entity.getLocation();
            from.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, from.clone().add(0, 1.5, 0), 40, 1, 1.5, 1, 0.02);
            sound(from, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 2f, 0.6f);
            Vector behind = t.getLocation().getDirection().setY(0);
            if (behind.lengthSquared() < 0.01) behind = new Vector(1, 0, 0);
            Location to = Moorkoenigin.ground(t.getLocation().subtract(behind.normalize().multiply(2.5)));
            Fx.telegraphCircle(plugin(), to, 3.5, 22, Fx.PURPLE, am::alive, () -> {
                am.entity.teleport(to);
                am.model.follow(to, to.getYaw());
                am.model.rotate("armR", 120, 3);
                sound(to, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 2f, 0.6f);
                to.getWorld().spawnParticle(Particle.SWEEP_ATTACK, to.clone().add(0, 1.2, 0), 8, 1.5, 0.2, 1.5, 0);
                for (LivingEntity p : Fx.foes(am, to, 3.5)) {
                    hit(am, p, 11);
                    Fx.knock(p, to, 0.9, 0.4);
                }
                later(am, 8, () -> {
                    am.model.rotate("armR", 0, 6);
                    freeze(am, false);
                });
                am.cooldown = 40;
            });
        }

        private void crew(ActiveMob am, int n) {
            Location l = am.entity.getLocation();
            sound(l, Sound.ENTITY_SKELETON_AMBIENT, 2f, 0.6f);
            for (int i = 0; i < n; i++) {
                Location s = Kit.around(l, 3.5, Math.PI * 2 * i / n + 0.7);
                s.getWorld().spawnParticle(Particle.SOUL, s.clone().add(0, 0.5, 0), 15, 0.3, 0.5, 0.3, 0.02);
                mobs.summon(am, "deckmatrose", s, null);
            }
        }

        @Override
        public void onDeath(ActiveMob am, EntityDeathEvent e) {
            Location l = am.entity.getLocation();
            sound(l, Sound.BLOCK_BELL_USE, 2f, 0.4f);
            sound(l, Sound.ENTITY_WITHER_DEATH, 0.6f, 1.6f);
            l.getWorld().spawnParticle(Particle.SOUL, l.clone().add(0, 2, 0), 80, 1, 1.5, 1, 0.05);
            // Überraschung: die Glocke läutet, das Geisterschiff feuert eine letzte Salve
            for (Player p : Fx.players(l, 40)) HudTask.notice(p, "<dark_aqua>Die Schiffsglocke läutet – eine letzte Salve!");
            for (LivingEntity p : Fx.foes(am, l, 40)) {
                for (int i = 0; i < 3; i++) {
                    Location c = i == 0 ? p.getLocation() : Kit.around(p.getLocation(), 2.5, rnd().nextDouble(Math.PI * 2));
                    Location from = c.clone().add(rnd().nextDouble(-8, 8), 10, rnd().nextDouble(-8, 8));
                    Fx.telegraphCircle(plugin(), c, 2.0, 30 + i * 8, Fx.RED, () -> true, () -> {});
                    Fx.lob(plugin(), from, c, Material.COAL_BLOCK, 30 + i * 8, 2, () -> true, () -> {
                        c.getWorld().playSound(c, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1.2f);
                        c.getWorld().spawnParticle(Particle.EXPLOSION, c.clone().add(0, 0.5, 0), 1);
                        for (LivingEntity pl : Fx.foes(am, c, 2.0)) {
                            pl.setNoDamageTicks(0);
                            pl.damage(5);
                        }
                    });
                }
            }
        }
    }

    /** Geisterhafter Matrose mit Entermesser. */
    public static final class Deckmatrose extends MobType {
        public Deckmatrose(CustomMobs m) {
            super(m, "deckmatrose", false, "Deckmatrose", 18, 3, 1.05, 1);
            hidden = true;
            loot = 0;
            info = "Wird von Kapitän Grauflut gerufen";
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
                    .pivot("armL", 0.36f, 1.4f, 0).pivot("armR", -0.36f, 1.4f, 0)
                    .pivot("legL", 0.12f, 0.7f, 0).pivot("legR", -0.12f, 0.7f, 0)
                    .part("legL", Material.BLUE_TERRACOTTA, 0.12f, 0.35f, 0, 0.18f, 0.7f, 0.18f, "legL", false)
                    .part("legR", Material.BLUE_TERRACOTTA, -0.12f, 0.35f, 0, 0.18f, 0.7f, 0.18f, "legR", false)
                    .part("hemd", Material.WHITE_WOOL, 0, 1.05f, 0, 0.48f, 0.7f, 0.28f)
                    .part("hemd#streifen", Material.BLUE_WOOL, 0, 1.05f, 0, 0.5f, 0.1f, 0.3f)
                    .part("armL", Material.WHITE_WOOL, 0.36f, 1.05f, 0, 0.14f, 0.65f, 0.14f, "armL", false)
                    .part("armR", Material.WHITE_WOOL, -0.36f, 1.05f, 0, 0.14f, 0.65f, 0.14f, "armR", false)
                    .part("messer", Material.IRON_BLOCK, -0.36f, 0.7f, 0.3f, 0.06f, 0.08f, 0.55f, "armR", false)
                    .part("kopf", Material.CYAN_STAINED_GLASS, 0, 1.65f, 0, 0.38f, 0.38f, 0.38f)
                    .part("kopf#licht", Material.SEA_LANTERN, 0, 1.65f, 0, 0.2f, 0.2f, 0.2f, null, true)
                    .part("kopftuch", Material.RED_WOOL, 0, 1.86f, 0, 0.42f, 0.1f, 0.42f);
        }

        @Override
        public void tick(ActiveMob am) {
            Kit.walk(am, 20, null);
        }
    }

    // ------------------------------------------------------------ Spezialgegner

    /** Ankerwerfer: Hüne mit Kettenanker. Wirft ihn auf einen Kreis, Getroffene werden langsamer. */
    public static final class Ankerwerfer extends MobType {
        Ankerwerfer(CustomMobs m) {
            super(m, "ankerwerfer", false, "Ankerwerfer", 55, 5, 0.85, 1.15);
            loot = 3;
            info = "Wirft seinen Anker auf einen Kreis (braun) – wer getroffen wird, ist kurz verlangsamt";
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
                    .pivot("armL", 0.5f, 1.5f, 0).pivot("armR", -0.5f, 1.5f, 0)
                    .pivot("legL", 0.16f, 0.7f, 0).pivot("legR", -0.16f, 0.7f, 0)
                    .part("legL", Material.BROWN_TERRACOTTA, 0.16f, 0.35f, 0, 0.26f, 0.7f, 0.26f, "legL", false)
                    .part("legR", Material.BROWN_TERRACOTTA, -0.16f, 0.35f, 0, 0.26f, 0.7f, 0.26f, "legR", false)
                    .part("koerper", Material.STRIPPED_SPRUCE_LOG, 0, 1.1f, 0, 0.75f, 0.8f, 0.42f)
                    .part("schuerze", Material.BROWN_WOOL, 0, 0.85f, 0.22f, 0.6f, 0.5f, 0.04f)
                    .part("armL", Material.SPRUCE_PLANKS, 0.5f, 1.1f, 0, 0.22f, 0.75f, 0.22f, "armL", false)
                    .part("armR", Material.SPRUCE_PLANKS, -0.5f, 1.1f, 0, 0.22f, 0.75f, 0.22f, "armR", false)
                    .part("anker#schaft", Material.IRON_BLOCK, -0.5f, 0.6f, 0.25f, 0.1f, 0.9f, 0.1f, "armR", false)
                    .part("anker#arm", Material.IRON_BLOCK, -0.5f, 0.2f, 0.25f, 0.6f, 0.1f, 0.1f, "armR", false)
                    .part("kopf", Material.CYAN_STAINED_GLASS, 0, 1.75f, 0, 0.45f, 0.45f, 0.45f)
                    .part("kopf#licht", Material.SEA_LANTERN, 0, 1.75f, 0, 0.25f, 0.25f, 0.25f, null, true)
                    .part("muetze", Material.GRAY_WOOL, 0, 2.02f, 0, 0.48f, 0.12f, 0.48f);
        }

        @Override
        public void tick(ActiveMob am) {
            Kit.walk(am, 14, null);
            if (--am.cooldown > 0) return;
            LivingEntity t = am.target();
            if (t == null || dist(am, t) > 13 || dist(am, t) < 3) {
                am.cooldown = 20;
                return;
            }
            am.cooldown = 110;
            freeze(am, true);
            am.model.rotate("armR", 170, 10);
            Location c = t.getLocation();
            Location from = am.entity.getLocation().add(0, 2, 0);
            sound(from, Sound.BLOCK_CHAIN_PLACE, 1.5f, 0.6f);
            Fx.telegraphCircle(plugin(), c, 2.2, 24, Fx.BROWN, am::alive, () -> {});
            Fx.lob(plugin(), from, c, Material.IRON_BLOCK, 24, 4, am::alive, () -> {
                sound(c, Sound.BLOCK_ANVIL_LAND, 1.2f, 0.6f);
                c.getWorld().spawnParticle(Particle.BLOCK, c.clone().add(0, 0.3, 0), 20, 0.7, 0.2, 0.7, 0, Material.DARK_OAK_PLANKS.createBlockData());
                for (LivingEntity p : Fx.foes(am, c, 2.2)) {
                    hit(am, p, 7);
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 50, 2, false, true, true));
                }
                Fx.line(from, c.clone().add(0, 0.5, 0), RUST, 0.5);
                am.model.rotate("armR", 0, 6);
                freeze(am, false);
            });
        }
    }

    /** Irrgeist: schwebender Geist, der sich an einen Spieler heftet und ihm Leben entzieht. */
    public static final class Irrgeist extends MobType {
        Irrgeist(CustomMobs m) {
            super(m, "irrgeist", false, "Irrgeist", 26, 2, 1.0, 1);
            loot = 3;
            info = "Saugt Leben über einen türkisen Faden – mehr als 8 Blöcke Abstand reißen ihn";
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
                    .part("schleier", Material.LIGHT_BLUE_STAINED_GLASS, 0, 0.3f, 0, 0.6f, 0.6f, 0.6f)
                    .part("kern", Material.SEA_LANTERN, 0, 0.35f, 0, 0.3f, 0.3f, 0.3f, null, true)
                    .part("schweif", Material.CYAN_STAINED_GLASS, 0, -0.1f, -0.15f, 0.3f, 0.35f, 0.3f);
        }

        @Override
        public void tick(ActiveMob am) {
            Location l = am.entity.getLocation();
            if (am.age % 5 == 0) l.getWorld().spawnParticle(Particle.SOUL, l.clone().add(0, 0.3, 0), 1, 0.2, 0.2, 0.2, 0.01);
            Object tg = am.data.get("tether");
            if (tg instanceof LivingEntity p) {
                int left = am.num("tetherLeft") - 1;
                am.data.put("tetherLeft", left);
                if (left <= 0 || !p.isValid() || p.isDead() || dist(am, p) > 8) {
                    am.data.remove("tether");
                    if (dist(am, p) > 8) HudTask.notice(p, "<aqua>Der Faden ist gerissen!", 1200);
                    am.cooldown = 80;
                    return;
                }
                Fx.line(l.clone().add(0, 0.3, 0), p.getLocation().add(0, 1, 0), SOUL, 0.5);
                if (left % 10 == 0) {
                    hit(am, p, 2.5);
                    var max = am.entity.getAttribute(Attribute.MAX_HEALTH);
                    if (max != null) am.entity.setHealth(Math.min(max.getValue(), am.entity.getHealth() + 3));
                    sound(p.getLocation(), Sound.ENTITY_VEX_CHARGE, 0.8f, 0.6f);
                }
                return;
            }
            if (--am.cooldown > 0) return;
            LivingEntity t = am.target();
            if (t == null || dist(am, t) > 6) {
                am.cooldown = 15;
                return;
            }
            am.data.put("tether", t);
            am.data.put("tetherLeft", 60);
            sound(l, Sound.ENTITY_VEX_AMBIENT, 1f, 0.5f);
            HudTask.notice(t, "<aqua>Ein Irrgeist saugt an dir – lauf weg!", 1500);
        }
    }
}
