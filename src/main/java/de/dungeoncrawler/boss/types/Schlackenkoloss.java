package de.dungeoncrawler.boss.types;

import de.dungeoncrawler.boss.ActiveMob;
import de.dungeoncrawler.boss.BlockModel;
import de.dungeoncrawler.boss.CustomMobs;
import de.dungeoncrawler.boss.Fx;
import de.dungeoncrawler.boss.MobType;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.MagmaCube;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Schlackenkoloss – ein Riese aus erkalteter Lava. Stampft, reißt glühende Risse in den Boden,
 * brütet Glutlinge aus und zerfällt beim Tod in zwei Schlackenbrocken. Etwa 2 Blöcke hoch.
 */
public final class Schlackenkoloss extends MobType {

    public Schlackenkoloss(CustomMobs mobs) {
        super(mobs, "schlackenkoloss", true, "Schlackenkoloss", 320, 7, 0.75, 1.0);
        info = "Boss: Erdstampfer, Schlackenriss, Glutbrut, Kernschmelze, zerfällt beim Tod";
    }

    @Override
    public EntityType base() {
        return EntityType.HUSK;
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
        return BlockModel.humanoid(Material.POLISHED_BASALT, Material.BLACKSTONE, Material.BASALT,
                        Material.POLISHED_BLACKSTONE, Material.MAGMA_BLOCK, Material.SHROOMLIGHT)
                .part("schulter#l", Material.MAGMA_BLOCK, 1.25f, 3.05f, 0, 0.8f, 0.45f, 0.8f, "armL", false)
                .part("schulter#r", Material.MAGMA_BLOCK, -1.25f, 3.05f, 0, 0.8f, 0.45f, 0.8f, "armR", false)
                .part("faust#l", Material.BLACKSTONE, 1.2f, 1.25f, 0, 0.8f, 0.6f, 0.8f, "armL", false)
                .part("faust#r", Material.BLACKSTONE, -1.2f, 1.25f, 0, 0.8f, 0.6f, 0.8f, "armR", false)
                .part("riss", Material.MAGMA_BLOCK, 0.3f, 2.0f, 0.51f, 0.15f, 0.7f, 0.04f, null, true)
                .part("kiefer", Material.BLACKSTONE, 0, 3.12f, 0.2f, 0.8f, 0.15f, 0.6f)
                .scale(0.5f); // Bauplan ist ~4 Blöcke hoch, der Koloss soll nur 2 Blöcke hoch sein
    }

    @Override
    protected void init(ActiveMob am) {
        am.cooldown = 60;
        sound(am.entity.getLocation(), Sound.ENTITY_RAVAGER_ROAR, 1.5f, 0.5f);
    }

    @Override
    public void tick(ActiveMob am) {
        Location l = am.entity.getLocation();
        // Laufanimation
        if (!am.busy && am.age % 10 == 0) {
            boolean moving = am.entity.getVelocity().clone().setY(0).lengthSquared() > 0.0004;
            float a = moving ? (am.age % 20 == 0 ? 22 : -22) : 0;
            am.model.rotate("legL", a, 10);
            am.model.rotate("legR", -a, 10);
            am.model.rotate("armL", -a * 0.6f, 10);
            am.model.rotate("armR", a * 0.6f, 10);
        }
        if (am.age % 6 == 0) {
            l.getWorld().spawnParticle(am.phase >= 2 ? Particle.FLAME : Particle.SMOKE,
                    l.clone().add(0, 1.3, 0), 2, 0.4, 0.4, 0.4, 0.01);
        }
        double hf = am.healthFraction();
        if (am.phase == 1 && hf < 0.5) {
            am.phase = 2;
            am.model.setBlock("core", Material.SHROOMLIGHT);
            am.model.setBlock("riss", Material.SHROOMLIGHT);
            am.model.setBlock("schulter", Material.SHROOMLIGHT);
            sound(l, Sound.ENTITY_BLAZE_SHOOT, 2f, 0.4f);
            sound(l, Sound.ENTITY_RAVAGER_ROAR, 2f, 0.6f);
            for (Player p : near(am, 30)) p.sendActionBar(de.dungeoncrawler.util.Text.mm("<gold>Der Kern des Kolosses beginnt zu glühen!"));
        }
        if (am.busy) return;
        if (!am.flag("melt") && hf < 0.25) {
            am.data.put("melt", true);
            meltdown(am);
            return;
        }
        if (--am.cooldown > 0) return;
        Player t = am.target();
        if (t == null) return;
        double d = dist(am, t);
        int roll = rnd().nextInt(100);
        if (d < 6 && roll < 55) stomp(am);
        else if (roll < 75 || d >= 6) slagLine(am, t);
        else brood(am);
    }

    private int speed(ActiveMob am, int ticks) {
        return am.phase >= 2 ? (int) (ticks * 0.7) : ticks;
    }

    /** Arme hoch, roter Kreis, dann Schlag auf den Boden. */
    private void stomp(ActiveMob am) {
        freeze(am, true);
        Location c = am.entity.getLocation();
        double r = 5.5;
        int wind = speed(am, 30);
        am.model.rotate("armL", 165, 12);
        am.model.rotate("armR", 165, 12);
        sound(c, Sound.ENTITY_IRON_GOLEM_ATTACK, 1.5f, 0.5f);
        Fx.telegraphCircle(plugin(), c, r, wind, Fx.RED, am::alive, () -> {
            am.model.rotate("armL", 20, 3);
            am.model.rotate("armR", 20, 3);
            c.getWorld().spawnParticle(Particle.EXPLOSION, c, 6, r / 2, 0.2, r / 2, 0);
            c.getWorld().spawnParticle(Particle.BLOCK, c.clone().add(0, 0.3, 0), 80, r / 2, 0.2, r / 2, 0,
                    Material.BLACKSTONE.createBlockData());
            sound(c, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 0.6f);
            for (Player p : Fx.players(c, r)) {
                hit(am, p, 8);
                Fx.knock(p, c, 1.1, 0.6);
            }
            later(am, 12, () -> freeze(am, false));
            am.cooldown = speed(am, 70);
        });
    }

    /** Orangefarbene Linie zum Ziel, dann wandert ein glühender Riss den Boden entlang. */
    private void slagLine(ActiveMob am, Player t) {
        freeze(am, true);
        Location start = am.entity.getLocation();
        Vector dir = Fx.flatDir(start, t.getLocation());
        double len = 16;
        am.model.rotate("armR", 110, 10);
        int lines = am.phase >= 2 ? 3 : 1;
        sound(start, Sound.BLOCK_FIRE_EXTINGUISH, 1.5f, 0.5f);
        for (int i = 0; i < lines; i++) {
            Vector v = dir.clone().rotateAroundY(Math.toRadians((i - (lines - 1) / 2.0) * 25));
            Fx.telegraphLine(plugin(), start, v, len, speed(am, 26), Fx.ORANGE, am::alive, () -> erupt(am, start, v, len));
        }
        later(am, speed(am, 26) + 2, () -> {
            am.model.rotate("armR", -10, 3);
            freeze(am, false);
            am.cooldown = speed(am, 60);
        });
    }

    private void erupt(ActiveMob am, Location start, Vector dir, double len) {
        Set<UUID> hitSet = new HashSet<>();
        new BukkitRunnable() {
            double d = 0.5;

            @Override
            public void run() {
                if (d > len || !am.alive()) {
                    cancel();
                    return;
                }
                Location p = start.clone().add(dir.clone().multiply(d));
                p.getWorld().spawnParticle(Particle.LAVA, p, 3, 0.2, 0.1, 0.2, 0);
                p.getWorld().spawnParticle(Particle.FLAME, p.clone().add(0, 0.4, 0), 6, 0.2, 0.5, 0.2, 0.02);
                if (((int) (d * 2)) % 3 == 0) sound(p, Sound.ENTITY_BLAZE_SHOOT, 0.6f, 0.6f);
                for (Player pl : Fx.players(p, 1.4)) {
                    if (hitSet.add(pl.getUniqueId())) {
                        hit(am, pl, 6);
                        pl.setFireTicks(60);
                        pl.setVelocity(new Vector(0, 0.55, 0));
                    }
                }
                d += 1;
            }
        }.runTaskTimer(plugin(), 0L, 1L);
    }

    /** Glutlinge aus dem Kern. */
    private void brood(ActiveMob am) {
        if (mobs.aliveSummons(am) >= 5) {
            am.cooldown = 20;
            return;
        }
        freeze(am, true);
        am.model.setGlowing(true);
        Location l = am.entity.getLocation();
        sound(l, Sound.ENTITY_MAGMA_CUBE_SQUISH, 1.5f, 0.5f);
        later(am, 20, () -> {
            am.model.setGlowing(false);
            int n = am.phase >= 2 ? 3 : 2;
            for (int i = 0; i < n; i++) {
                Location s = l.clone().add(rnd().nextDouble(-2, 2), 1.5, rnd().nextDouble(-2, 2));
                mobs.summon(am, "glutling", s, null);
                s.getWorld().spawnParticle(Particle.LAVA, s, 8, 0.3, 0.3, 0.3, 0);
            }
            freeze(am, false);
            am.cooldown = speed(am, 60);
        });
    }

    /** Einmalig bei 25 %: riesiger Kreis, wer drin bleibt, wird schwer getroffen. */
    private void meltdown(ActiveMob am) {
        freeze(am, true);
        Location c = am.entity.getLocation();
        double r = 9;
        am.model.setGlowing(true);
        am.model.rotate("armL", 90, 20);
        am.model.rotate("armR", 90, 20);
        sound(c, Sound.ENTITY_WARDEN_SONIC_CHARGE, 2f, 0.5f);
        for (Player p : near(am, 40)) {
            p.showTitle(net.kyori.adventure.title.Title.title(de.dungeoncrawler.util.Text.mm("<red>Kernschmelze!"),
                    de.dungeoncrawler.util.Text.mm("<gray>Lauf aus dem roten Kreis!")));
        }
        new BukkitRunnable() {
            int t;

            @Override
            public void run() {
                if (!am.alive() || t > 60) {
                    cancel();
                    return;
                }
                c.getWorld().spawnParticle(Particle.FLAME, c.clone().add(0, 1.25, 0), 12, 0.5, 0.5, 0.5, 0.05);
                t += 5;
            }
        }.runTaskTimer(plugin(), 0L, 5L);
        Fx.telegraphCircle(plugin(), c, r, 60, Fx.RED, am::alive, () -> {
            am.model.setGlowing(false);
            am.model.rotate("armL", 0, 4);
            am.model.rotate("armR", 0, 4);
            c.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, c, 2, 1, 0.2, 1, 0);
            c.getWorld().spawnParticle(Particle.LAVA, c, 60, r / 2, 0.3, r / 2, 0);
            sound(c, Sound.ENTITY_GENERIC_EXPLODE, 2f, 0.4f);
            for (Player p : Fx.players(c, r)) {
                hit(am, p, 15);
                p.setFireTicks(80);
                Fx.knock(p, c, 1.6, 0.8);
            }
            later(am, 15, () -> freeze(am, false));
            am.cooldown = 50;
        });
    }

    @Override
    public void onAttack(ActiveMob am, EntityDamageByEntityEvent e) {
        if (e.getDamager() != am.entity) return;
        am.model.rotate("armR", 95, 3);
        later(am, 5, () -> am.model.rotate("armR", 0, 6));
        if (e.getEntity() instanceof Player p) Fx.knock(p, am.entity.getLocation(), 0.8, 0.35);
    }

    @Override
    public void onDeath(ActiveMob am, EntityDeathEvent e) {
        Location l = am.entity.getLocation();
        sound(l, Sound.ENTITY_IRON_GOLEM_DEATH, 2f, 0.5f);
        l.getWorld().spawnParticle(Particle.BLOCK, l.clone().add(0, 1, 0), 150, 0.6, 0.8, 0.6, 0,
                Material.BLACKSTONE.createBlockData());
        // Überraschung: der Koloss zerfällt in zwei Brocken
        for (int i = 0; i < 2; i++) {
            Location s = l.clone().add(i == 0 ? 1.5 : -1.5, 1, 0);
            mobs.summon(am, "schlackenbrocken", s, null);
        }
        for (Player p : Fx.players(l, 40)) {
            p.sendActionBar(de.dungeoncrawler.util.Text.mm("<gold>Der Koloss zerfällt – doch die Brocken leben noch!"));
        }
    }

    // ------------------------------------------------------------ Beschwörungen

    /** Kleiner Magmawürfel aus dem Kern des Kolosses. */
    public static final class Glutling extends MobType {
        public Glutling(CustomMobs mobs) {
            super(mobs, "glutling", false, "Glutling", 10, 3, 1.1, 1);
            hidden = true;
            loot = 0;
            info = "Beschwörung des Schlackenkolosses";
        }

        @Override
        public EntityType base() {
            return EntityType.MAGMA_CUBE;
        }

        @Override
        protected void configure(LivingEntity e) {
            if (e instanceof MagmaCube m) m.setSize(1);
            e.setCustomNameVisible(false);
        }
    }

    /** Hälfte des zerfallenen Kolosses: großer, schneller Würfel, der Feuer legt. */
    public static final class Brocken extends MobType {
        public Brocken(CustomMobs mobs) {
            super(mobs, "schlackenbrocken", false, "Schlackenbrocken", 70, 6, 1.2, 1);
            hidden = true;
            loot = 3;
            info = "Entsteht beim Tod des Schlackenkolosses";
        }

        @Override
        public EntityType base() {
            return EntityType.MAGMA_CUBE;
        }

        @Override
        protected void configure(LivingEntity e) {
            if (e instanceof MagmaCube m) m.setSize(3);
        }

        @Override
        public void tick(ActiveMob am) {
            if (am.age % 20 == 0 && am.entity.isOnGround()) {
                am.entity.getWorld().spawnParticle(Particle.FLAME, am.entity.getLocation(), 6, 0.6, 0.1, 0.6, 0.01);
            }
        }

        @Override
        public void onAttack(ActiveMob am, EntityDamageByEntityEvent e) {
            e.getEntity().setFireTicks(60);
        }
    }
}
