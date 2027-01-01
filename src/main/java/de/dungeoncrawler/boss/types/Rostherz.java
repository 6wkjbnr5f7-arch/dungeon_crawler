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
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.List;

/**
 * Rostherz, der Uhrwerkriese – ein Koloss aus Kupfer und Zahnrädern mit dampfendem Schornstein.
 * Zahnradwurf, Dampfstoß, Stampfwelle. Rostet mit jeder Phase weiter (Kupfer -> Grünspan),
 * ruft Zahnradlinge und entlädt in Phase 2 Blitze über Blitzableiter.
 */
public final class Rostherz extends MobType {
    private static final Color COPPER = Color.fromRGB(216, 120, 70);
    private static final Color STEAM = Color.fromRGB(235, 235, 235);
    private static final Color SPARK = Color.fromRGB(120, 230, 255);

    public Rostherz(CustomMobs mobs) {
        super(mobs, "rostherz", true, "Rostherz, der Uhrwerkriese", 380, 8, 0.8, 2.0);
        info = "Boss: Zahnradwurf, Dampfstoß, Stampfwelle, Zahnradlinge, Blitzüberladung, rostet mit jeder Phase";
    }

    @Override
    public EntityType base() {
        return EntityType.ZOMBIE;
    }

    @Override
    protected void configure(LivingEntity e) {
        e.setInvisible(true);
        e.setSilent(true);
        if (e.getEquipment() != null) e.getEquipment().clear();
        e.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, PotionEffect.INFINITE_DURATION, 0, false, false));
    }

    @Override
    protected BlockModel model() {
        return BlockModel.humanoid(Material.CUT_COPPER, Material.COPPER_BLOCK, Material.CUT_COPPER,
                        Material.CHISELED_COPPER, Material.REDSTONE_LAMP, Material.ORANGE_CONCRETE)
                // Zahnrad auf der Brust (Kreuz aus zwei flachen Blöcken)
                .part("zahnrad#a", Material.WAXED_COPPER_GRATE, 0, 2.4f, 0.55f, 0.95f, 0.3f, 0.06f)
                .part("zahnrad#b", Material.WAXED_COPPER_GRATE, 0, 2.4f, 0.55f, 0.3f, 0.95f, 0.06f)
                .part("schornstein", Material.COPPER_BLOCK, -0.45f, 3.6f, -0.35f, 0.35f, 0.9f, 0.35f)
                .part("schornstein#rand", Material.CUT_COPPER, -0.45f, 4.08f, -0.35f, 0.45f, 0.08f, 0.45f)
                .part("blitzableiter#l", Material.LIGHTNING_ROD, 1.25f, 3.45f, 0, 0.12f, 0.6f, 0.12f, "armL", false)
                .part("blitzableiter#r", Material.LIGHTNING_ROD, -1.25f, 3.45f, 0, 0.12f, 0.6f, 0.12f, "armR", false)
                .part("faust#l", Material.CHISELED_COPPER, 1.2f, 1.25f, 0, 0.75f, 0.55f, 0.75f, "armL", false)
                .part("faust#r", Material.CHISELED_COPPER, -1.2f, 1.25f, 0, 0.75f, 0.55f, 0.75f, "armR", false)
                .part("ventil", Material.IRON_BLOCK, 0.45f, 3.0f, -0.52f, 0.22f, 0.22f, 0.12f);
    }

    @Override
    protected void init(ActiveMob am) {
        am.cooldown = 40;
        sound(am.entity.getLocation(), Sound.BLOCK_PISTON_EXTEND, 2f, 0.5f);
        sound(am.entity.getLocation(), Sound.ENTITY_IRON_GOLEM_REPAIR, 2f, 0.5f);
    }

    @Override
    public void tick(ActiveMob am) {
        Location l = am.entity.getLocation();
        if (am.age % 6 == 0) {
            double yaw = Math.toRadians(am.entity.getBodyYaw());
            Vector back = new Vector(Math.sin(yaw) * 0.7, 0, -Math.cos(yaw) * 0.7);
            l.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, l.clone().add(back).add(0, 4.3, 0), 1, 0.05, 0.1, 0.05, 0.01);
        }
        if (!am.busy && am.age % 10 == 0) {
            boolean moving = am.entity.getVelocity().clone().setY(0).lengthSquared() > 0.0004;
            float a = moving ? (am.age % 20 == 0 ? 18 : -18) : 0;
            am.model.rotate("legL", a, 10);
            am.model.rotate("legR", -a, 10);
            am.model.rotate("armL", -a * 0.6f, 10);
            am.model.rotate("armR", a * 0.6f, 10);
            if (am.age % 20 == 0) sound(l, Sound.BLOCK_COPPER_STEP, 1.2f, 0.5f);
        }
        if (am.phase == 1 && am.healthFraction() < 0.5 && !am.busy) {
            am.phase = 2;
            rust(am, Material.WEATHERED_CUT_COPPER, Material.WEATHERED_COPPER, Material.WEATHERED_CHISELED_COPPER);
            for (Player p : viewers(am, 40)) Titles.show(p, "<gold>Überhitzt!", "<gray>Rostherz ruft seine Zahnradlinge", 200, 1500, 400);
            summonGearlings(am, 3);
            am.cooldown = 40;
            return;
        }
        if (am.phase == 2 && am.healthFraction() < 0.25 && !am.flag("oxidized")) {
            am.data.put("oxidized", true);
            rust(am, Material.OXIDIZED_CUT_COPPER, Material.OXIDIZED_COPPER, Material.OXIDIZED_CHISELED_COPPER);
            for (Player p : viewers(am, 40)) HudTask.notice(p, "<aqua>Rostherz' Kern sprüht Funken – gleich entlädt er sich!");
        }
        if (am.busy || --am.cooldown > 0) return;
        LivingEntity t = am.target();
        if (t == null) return;
        double d = dist(am, t);
        int roll = rnd().nextInt(100);
        if (d < 6 && roll < 40) steam(am, t);
        else if (d < 5 && roll < 65) stomp(am);
        else if (am.phase >= 2 && roll < 55) overload(am);
        else gears(am);
    }

    private void rust(ActiveMob am, Material cut, Material block, Material chiseled) {
        Location l = am.entity.getLocation();
        for (String part : List.of("legL", "legR", "armL", "armR")) am.model.setBlock(part, cut);
        am.model.setBlock("torso", block);
        am.model.setBlock("schornstein", block);
        am.model.setBlock("head", chiseled);
        am.model.setBlock("faust", chiseled);
        sound(l, Sound.BLOCK_COPPER_BREAK, 2f, 0.5f);
        l.getWorld().spawnParticle(Particle.SCRAPE, l.clone().add(0, 4, 0), 60, 1.2, 2, 1.2, 0.1);
    }

    /** Wirft Zahnräder auf alle Spieler in der Nähe (Kreise am Boden). */
    private void gears(ActiveMob am) {
        freeze(am, true);
        am.model.rotate("armR", 160, 10);
        Location from = am.entity.getLocation().add(0, 3.5, 0);
        sound(from, Sound.BLOCK_PISTON_CONTRACT, 2f, 0.6f);
        int wind = am.phase >= 2 ? 22 : 28;
        for (LivingEntity p : near(am, 24)) {
            int n = am.phase >= 2 ? 2 : 1;
            for (int i = 0; i < n; i++) {
                Location c = p.getLocation().add(i == 0 ? 0 : rnd().nextDouble(-3, 3), 0, i == 0 ? 0 : rnd().nextDouble(-3, 3));
                Fx.telegraphCircle(plugin(), c, 2.0, wind, COPPER, am::alive, () -> {});
                Fx.lob(plugin(), from, c, Material.WAXED_COPPER_GRATE, wind, 4, am::alive, () -> {
                    sound(c, Sound.BLOCK_ANVIL_LAND, 1f, 1.4f);
                    c.getWorld().spawnParticle(Particle.BLOCK, c, 20, 0.6, 0.2, 0.6, 0, Material.COPPER_BLOCK.createBlockData());
                    for (LivingEntity pl : Fx.foes(am, c, 2.0)) {
                        hit(am, pl, 7);
                        Fx.knock(pl, c, 0.6, 0.4);
                    }
                });
            }
        }
        later(am, 8, () -> am.model.rotate("armR", 0, 6));
        later(am, wind, () -> {
            freeze(am, false);
            am.cooldown = am.phase >= 2 ? 35 : 50;
        });
    }

    /** Dampfstoß: Kegel vor ihm, schleudert zurück und verlangsamt. */
    private void steam(ActiveMob am, LivingEntity t) {
        freeze(am, true);
        Location o = am.entity.getLocation();
        Vector dir = Fx.flatDir(o, t.getLocation());
        o.setDirection(dir);
        am.entity.setRotation(o.getYaw(), 0);
        sound(o, Sound.BLOCK_FIRE_EXTINGUISH, 2f, 0.5f);
        Fx.telegraphCone(plugin(), o, dir, 7, 90, am.phase >= 2 ? 16 : 22, STEAM, am::alive, () -> {
            sound(o, Sound.ENTITY_GENERIC_EXTINGUISH_FIRE, 2f, 0.6f);
            for (double a = -45; a <= 45; a += 9) {
                Vector v = dir.clone().rotateAroundY(Math.toRadians(a));
                for (double dd = 1; dd <= 7; dd += 1.5) {
                    o.getWorld().spawnParticle(Particle.CLOUD, o.clone().add(v.clone().multiply(dd)).add(0, 1, 0), 2, 0.2, 0.3, 0.2, 0.02);
                }
            }
            for (LivingEntity p : Fx.foes(am, o, 7)) {
                if (!Fx.inCone(o, dir, p.getLocation(), 7, 90)) continue;
                hit(am, p, 9);
                Fx.knock(p, o, 1.3, 0.45);
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 50, 1, false, true, true));
            }
            later(am, 6, () -> freeze(am, false));
            am.cooldown = am.phase >= 2 ? 30 : 45;
        });
    }

    /** Stampfwelle: beide Fäuste auf den Boden, Ring um ihn. */
    private void stomp(ActiveMob am) {
        freeze(am, true);
        am.model.rotate("armL", 150, 12);
        am.model.rotate("armR", 150, 12);
        Location c = am.entity.getLocation();
        sound(c, Sound.ENTITY_RAVAGER_ROAR, 1.2f, 0.6f);
        Fx.telegraphCircle(plugin(), c, 5.5, 24, Fx.RED, am::alive, () -> {
            am.model.rotate("armL", -20, 3);
            am.model.rotate("armR", -20, 3);
            sound(c, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 0.6f);
            c.getWorld().spawnParticle(Particle.EXPLOSION, c, 4, 1.5, 0.2, 1.5, 0);
            for (LivingEntity p : Fx.foes(am, c, 5.5)) {
                hit(am, p, 8);
                Fx.knock(p, c, 1.1, 0.6);
            }
            later(am, 10, () -> {
                am.model.rotate("armL", 0, 6);
                am.model.rotate("armR", 0, 6);
                freeze(am, false);
            });
            am.cooldown = 45;
        });
    }

    /** Blitzüberladung (Phase 2): Kreise unter allen Spielern, dann Blitze aus den Blitzableitern. */
    private void overload(ActiveMob am) {
        freeze(am, true);
        am.model.rotate("armL", 175, 10);
        am.model.rotate("armR", 175, 10);
        am.model.setGlowing(true);
        Location l = am.entity.getLocation();
        sound(l, Sound.BLOCK_BEACON_POWER_SELECT, 2f, 0.6f);
        sound(l, Sound.ENTITY_CREEPER_PRIMED, 2f, 0.5f);
        boolean fast = am.flag("oxidized");
        int wind = fast ? 18 : 26;
        for (LivingEntity p : near(am, 26)) {
            Location c = p.getLocation();
            Fx.telegraphCircle(plugin(), c, 2.2, wind, SPARK, am::alive, () -> {
                c.getWorld().strikeLightningEffect(c);
                c.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, c.clone().add(0, 0.5, 0), 40, 1, 0.5, 1, 0.2);
                for (LivingEntity pl : Fx.foes(am, c, 2.2)) hit(am, pl, 10);
            });
            Fx.line(l.clone().add(0, 3.6, 0), c.clone().add(0, 1, 0), SPARK, 0.7);
        }
        if (am.phase >= 2 && mobs.aliveSummons(am) < 2 && rnd().nextBoolean()) summonGearlings(am, 2);
        later(am, wind + 4, () -> {
            am.model.rotate("armL", 0, 6);
            am.model.rotate("armR", 0, 6);
            am.model.setGlowing(false);
            freeze(am, false);
            am.cooldown = fast ? 30 : 45;
        });
    }

    private void summonGearlings(ActiveMob am, int n) {
        Location l = am.entity.getLocation();
        sound(l, Sound.BLOCK_DISPENSER_DISPENSE, 2f, 0.6f);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n + rnd().nextDouble(0.5);
            Location s = Moorkoenigin.ground(l.clone().add(Math.cos(a) * 3.5, 0, Math.sin(a) * 3.5));
            s.getWorld().spawnParticle(Particle.BLOCK, s.clone().add(0, 0.5, 0), 20, 0.3, 0.3, 0.3, 0, Material.COPPER_BLOCK.createBlockData());
            mobs.summon(am, "zahnradling", s, null);
        }
    }

    @Override
    public void onDeath(ActiveMob am, EntityDeathEvent e) {
        Location l = am.entity.getLocation();
        sound(l, Sound.BLOCK_COPPER_BREAK, 2f, 0.4f);
        sound(l, Sound.ENTITY_IRON_GOLEM_DEATH, 2f, 0.5f);
        l.getWorld().spawnParticle(Particle.BLOCK, l.clone().add(0, 3, 0), 200, 1, 2, 1, 0, Material.COPPER_BLOCK.createBlockData());
        // Überraschung: das Uhrwerk springt heraus und rollt in vier Richtungen davon
        for (Player p : Fx.players(l, 40)) HudTask.notice(p, "<gold>Das Uhrwerk springt heraus – Vorsicht, rollende Zahnräder!");
        for (int i = 0; i < 4; i++) {
            Vector dir = new Vector(1, 0, 0).rotateAroundY(Math.PI / 2 * i + Math.PI / 4);
            Fx.telegraphLine(plugin(), l, dir, 10, 24, COPPER, () -> true, () -> {
                for (int k = 0; k < 10; k++) {
                    final int step = k;
                    plugin().getServer().getScheduler().runTaskLater(plugin(), () -> {
                        Location at = l.clone().add(dir.clone().multiply(step + 1));
                        at.getWorld().spawnParticle(Particle.BLOCK, at.clone().add(0, 0.5, 0), 6, 0.3, 0.3, 0.3, 0,
                                Material.WAXED_COPPER_GRATE.createBlockData());
                        if (step % 3 == 0) sound(at, Sound.BLOCK_COPPER_GRATE_STEP, 1f, 0.8f);
                        for (LivingEntity p : Fx.foes(am, at, 1.2)) {
                            p.setNoDamageTicks(0);
                            p.damage(4); // Umgebungsschaden, wird vom Plugin skaliert
                        }
                    }, k);
                }
            });
        }
    }

    // ------------------------------------------------------------ Beschwörung

    /** Kleiner Zahnradkäfer aus Kupfer, flink und lästig. */
    public static final class Zahnradling extends MobType {
        public Zahnradling(CustomMobs m) {
            super(m, "zahnradling", false, "Zahnradling", 12, 3, 1.25, 1);
            hidden = true;
            loot = 0;
            info = "Wird von Rostherz gerufen";
        }

        @Override
        public EntityType base() {
            return EntityType.ZOMBIE;
        }

        @Override
        protected void configure(LivingEntity e) {
            if (e instanceof Zombie z) z.setBaby();
            e.setInvisible(true);
            e.setSilent(true);
            if (e.getEquipment() != null) {
                e.getEquipment().clear();
                e.getEquipment().setHelmet(new ItemStack(Material.AIR));
            }
        }

        @Override
        protected BlockModel model() {
            return new BlockModel()
                    .part("koerper", Material.CUT_COPPER, 0, 0.35f, 0, 0.6f, 0.45f, 0.7f)
                    .part("rad#l", Material.WAXED_COPPER_GRATE, 0.34f, 0.25f, 0, 0.08f, 0.45f, 0.45f)
                    .part("rad#r", Material.WAXED_COPPER_GRATE, -0.34f, 0.25f, 0, 0.08f, 0.45f, 0.45f)
                    .part("auge", Material.REDSTONE_LAMP, 0, 0.45f, 0.36f, 0.3f, 0.12f, 0.04f, null, true)
                    .part("feder", Material.IRON_CHAIN, 0, 0.75f, -0.15f, 0.08f, 0.3f, 0.08f);
        }

        @Override
        public void tick(ActiveMob am) {
            if (am.age % 10 == 0) sound(am.entity.getLocation(), Sound.BLOCK_COPPER_BULB_TURN_ON, 0.4f, 1.8f);
        }
    }
}
