package de.dungeoncrawler.boss.types;

import de.dungeoncrawler.boss.ActiveMob;
import de.dungeoncrawler.boss.BlockModel;
import de.dungeoncrawler.boss.CustomMobs;
import de.dungeoncrawler.boss.Fx;
import de.dungeoncrawler.boss.MobType;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Kryos, der Eisritter – Riese aus Eis mit Schwert. Eisdornen, Frostschwung, Blizzard, Sprungangriff.
 * Ruft Frostwächter, die ihn mit einem Eisschild schützen, solange sie leben.
 */
public final class Kryos extends MobType {

    public Kryos(CustomMobs mobs) {
        super(mobs, "kryos", true, "Kryos, der Eisritter", 360, 8, 0.85, 2.0);
        info = "Boss: Eisdornen, Frostschwung, Eisschild mit Wächtern, Blizzard, Sprung, Todesfrost";
    }

    @Override
    public EntityType base() {
        return EntityType.STRAY;
    }

    @Override
    protected void configure(LivingEntity e) {
        e.setInvisible(true);
        e.setSilent(true);
        if (e.getEquipment() != null) e.getEquipment().clear(); // kein Bogen -> Nahkampf-KI
        e.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, PotionEffect.INFINITE_DURATION, 0, false, false));
    }

    @Override
    protected BlockModel model() {
        return BlockModel.humanoid(Material.PACKED_ICE, Material.BLUE_ICE, Material.PACKED_ICE,
                        Material.SNOW_BLOCK, Material.SEA_LANTERN, Material.LIGHT_BLUE_CONCRETE)
                .part("helmkamm", Material.BLUE_ICE, 0, 4.0f, -0.05f, 0.15f, 0.3f, 0.8f)
                .part("visier", Material.PACKED_ICE, 0, 3.32f, 0.47f, 0.8f, 0.12f, 0.06f)
                .part("schulter#l", Material.BLUE_ICE, 1.25f, 3.1f, 0, 0.9f, 0.4f, 0.9f, "armL", false)
                .part("schulter#r", Material.BLUE_ICE, -1.25f, 3.1f, 0, 0.9f, 0.4f, 0.9f, "armR", false)
                .part("griff", Material.IRON_BLOCK, -1.2f, 1.35f, 0.15f, 0.14f, 0.14f, 0.5f, "armR", false)
                .part("parier", Material.IRON_BLOCK, -1.2f, 1.35f, 0.45f, 0.7f, 0.14f, 0.12f, "armR", false)
                .part("klinge", Material.ICE, -1.2f, 1.35f, 1.65f, 0.12f, 0.3f, 2.3f, "armR", true);
    }

    @Override
    protected void init(ActiveMob am) {
        am.cooldown = 40;
        am.data.put("guards", new ArrayList<UUID>());
        sound(am.entity.getLocation(), Sound.ENTITY_WITHER_SKELETON_AMBIENT, 1.5f, 0.5f);
        later(am, 20, () -> shield(am));
    }

    @SuppressWarnings("unchecked")
    private List<UUID> guards(ActiveMob am) {
        return (List<UUID>) am.data.get("guards");
    }

    private int liveGuards(ActiveMob am) {
        List<UUID> g = guards(am);
        g.removeIf(id -> {
            Entity e = Bukkit.getEntity(id);
            return e == null || !e.isValid() || e.isDead();
        });
        return g.size();
    }

    @Override
    public void tick(ActiveMob am) {
        Location l = am.entity.getLocation();
        if (am.age % 5 == 0) l.getWorld().spawnParticle(Particle.SNOWFLAKE, l.clone().add(0, 2, 0), 3, 0.8, 1, 0.8, 0);
        if (!am.busy && am.age % 10 == 0) {
            boolean moving = am.entity.getVelocity().clone().setY(0).lengthSquared() > 0.0004;
            float a = moving ? (am.age % 20 == 0 ? 20 : -20) : 0;
            am.model.rotate("legL", a, 10);
            am.model.rotate("legR", -a, 10);
            am.model.rotate("armL", -a * 0.5f, 10);
        }
        // Eisschild
        BlockDisplay shell = (BlockDisplay) am.data.get("shell");
        if (shell != null) {
            if (liveGuards(am) == 0) {
                shell.remove();
                am.data.remove("shell");
                sound(l, Sound.BLOCK_GLASS_BREAK, 2f, 0.6f);
                l.getWorld().spawnParticle(Particle.BLOCK, l.clone().add(0, 2, 0), 80, 1.2, 1.5, 1.2, 0, Material.ICE.createBlockData());
                for (Player p : viewers(am, 30)) de.dungeoncrawler.hud.HudTask.notice(p, ("<aqua>Der Eisschild ist zerbrochen!"));
            } else {
                shell.teleport(l);
                if (am.age % 4 == 0) {
                    for (UUID id : guards(am)) {
                        Entity g = Bukkit.getEntity(id);
                        if (g != null) Fx.line(g.getLocation().add(0, 1.2, 0), l.clone().add(0, 2.5, 0), Fx.ICE, 0.8);
                    }
                }
            }
        }
        if (am.phase == 1 && am.healthFraction() < 0.5 && !am.busy) {
            am.phase = 2;
            for (Player p : viewers(am, 40)) {
                de.dungeoncrawler.util.Titles.show(p, "<aqua>Kryos ruft den ewigen Winter!", "<gray>Die Wächter kehren zurück");
            }
            shield(am);
            return;
        }
        if (am.busy || --am.cooldown > 0) return;
        LivingEntity t = am.target();
        if (t == null) return;
        double d = dist(am, t);
        int roll = rnd().nextInt(100);
        if (d < 6 && roll < 45) swing(am, t);
        else if (am.phase >= 2 && roll < 70 && d > 5) leap(am, t);
        else if (roll < 75) spikes(am);
        else blizzard(am);
    }

    /** Ruft 3 Frostwächter; solange einer lebt, ist Kryos unverwundbar. */
    private void shield(ActiveMob am) {
        freeze(am, true);
        Location l = am.entity.getLocation();
        sound(l, Sound.BLOCK_BEACON_ACTIVATE, 2f, 1.6f);
        am.model.rotate("armR", 170, 12);
        later(am, 15, () -> {
            for (int i = 0; i < 3; i++) {
                double a = Math.PI * 2 * i / 3;
                Location s = Moorkoenigin.ground(l.clone().add(Math.cos(a) * 6, 0, Math.sin(a) * 6));
                s.getWorld().spawnParticle(Particle.SNOWFLAKE, s.clone().add(0, 1, 0), 40, 0.4, 1, 0.4, 0.02);
                LivingEntity g = mobs.summon(am, "frostwaechter", s, null);
                guards(am).add(g.getUniqueId());
            }
            if (am.data.get("shell") == null) am.data.put("shell", Fx.shell(am.entity.getLocation(), Material.LIGHT_BLUE_STAINED_GLASS, 4.6f));
            am.model.rotate("armR", 0, 6);
            freeze(am, false);
            am.cooldown = 40;
        });
    }

    /** Kegel vor ihm, dann Schwerthieb. */
    private void swing(ActiveMob am, LivingEntity t) {
        freeze(am, true);
        Location o = am.entity.getLocation();
        Vector dir = Fx.flatDir(o, t.getLocation());
        o.setDirection(dir);
        am.entity.setRotation(o.getYaw(), 0);
        am.model.rotate("armR", 150, 14);
        sound(o, Sound.ITEM_TRIDENT_RETURN, 1.5f, 0.6f);
        int wind = am.phase >= 2 ? 14 : 20;
        Fx.telegraphCone(plugin(), o, dir, 7, 120, wind, Fx.ICE, am::alive, () -> {
            am.model.rotate("armR", -15, 3);
            sound(o, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 2f, 0.5f);
            for (double a = -60; a <= 60; a += 10) {
                Vector v = dir.clone().rotateAroundY(Math.toRadians(a));
                o.getWorld().spawnParticle(Particle.SNOWFLAKE, o.clone().add(v.multiply(4)).add(0, 1, 0), 3, 0.3, 0.3, 0.3, 0.02);
            }
            for (LivingEntity p : Fx.foes(am, o, 7)) {
                if (!Fx.inCone(o, dir, p.getLocation(), 7, 120)) continue;
                hit(am, p, 10);
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1, false, true, true));
                Fx.knock(p, o, 0.9, 0.3);
            }
            later(am, 8, () -> {
                am.model.rotate("armR", 0, 6);
                freeze(am, false);
            });
            am.cooldown = am.phase >= 2 ? 35 : 50;
        });
    }

    /** Kreise unter allen Spielern, dann Eisdornen aus dem Boden. */
    private void spikes(ActiveMob am) {
        freeze(am, true);
        am.model.rotate("armL", 120, 10);
        sound(am.entity.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 2f, 0.5f);
        int wind = am.phase >= 2 ? 16 : 22;
        for (LivingEntity p : near(am, 22)) {
            List<Location> spots = new ArrayList<>();
            spots.add(p.getLocation());
            if (am.phase >= 2) {
                Vector v = p.getVelocity().setY(0).multiply(12);
                spots.add(p.getLocation().add(v)); // dort, wo er hinläuft
            }
            for (Location c : spots) {
                Fx.telegraphCircle(plugin(), c, 1.6, wind, Fx.ICE, am::alive, () -> {
                    sound(c, Sound.BLOCK_GLASS_BREAK, 1.2f, 0.5f);
                    Fx.growBlock(plugin(), c.clone().add(0, -0.3, 0), Material.PACKED_ICE, 0.55f, 2.6f, 0.55f, 40, false);
                    for (int i = 0; i < 3; i++) {
                        Location s = c.clone().add(rnd().nextDouble(-0.9, 0.9), -0.3, rnd().nextDouble(-0.9, 0.9));
                        Fx.growBlock(plugin(), s, Material.ICE, 0.35f, rnd().nextFloat(1.2f, 1.9f), 0.35f, 40, false);
                    }
                    for (LivingEntity pl : Fx.foes(am, c, 1.6)) {
                        hit(am, pl, 7);
                        pl.setVelocity(new Vector(0, 0.9, 0));
                    }
                });
            }
        }
        later(am, wind + 4, () -> {
            am.model.rotate("armL", 0, 6);
            freeze(am, false);
            am.cooldown = 45;
        });
    }

    /** Eissturm: zieht alle zu sich heran und verlangsamt, danach direkter Frostschwung. */
    private void blizzard(ActiveMob am) {
        freeze(am, true);
        Location c = am.entity.getLocation();
        sound(c, Sound.ITEM_ELYTRA_FLYING, 1.5f, 0.6f);
        for (Player p : viewers(am, 30)) de.dungeoncrawler.hud.HudTask.notice(p, ("<aqua>Ein Blizzard zieht dich zu Kryos!"));
        new BukkitRunnable() {
            int t;

            @Override
            public void run() {
                if (!am.alive() || t >= 70) {
                    cancel();
                    if (am.alive()) {
                        freeze(am, false);
                        LivingEntity tg = am.target();
                        if (tg != null && dist(am, tg) < 7) swing(am, tg);
                        else am.cooldown = 30;
                    }
                    return;
                }
                c.getWorld().spawnParticle(Particle.SNOWFLAKE, c.clone().add(0, 2, 0), 40, 7, 2, 7, 0.05);
                for (LivingEntity p : Fx.foes(am, c, 15)) {
                    Vector v = c.toVector().subtract(p.getLocation().toVector()).setY(0);
                    if (v.lengthSquared() > 4) p.setVelocity(p.getVelocity().add(v.normalize().multiply(0.13)));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20, 0, false, false, true));
                    if (t % 20 == 0) hit(am, p, 1.5);
                }
                t += 5;
            }
        }.runTaskTimer(plugin(), 0L, 5L);
    }

    /** Phase 2: springt hoch und landet auf dem markierten Spieler. */
    private void leap(ActiveMob am, LivingEntity t) {
        freeze(am, true);
        Location target = t.getLocation();
        double r = 3.5;
        sound(am.entity.getLocation(), Sound.ENTITY_RAVAGER_ATTACK, 1.5f, 0.5f);
        am.entity.setVelocity(new Vector(0, 1.4, 0));
        am.model.rotate("armR", 170, 10);
        later(am, 14, () -> am.entity.teleport(target.clone().add(0, 7, 0)));
        Fx.telegraphCircle(plugin(), target, r, 32, Fx.ICE, am::alive, () -> {
            am.entity.teleport(target);
            am.model.rotate("armR", -10, 3);
            target.getWorld().spawnParticle(Particle.EXPLOSION, target, 4, 1, 0.2, 1, 0);
            target.getWorld().spawnParticle(Particle.BLOCK, target, 80, r / 2, 0.3, r / 2, 0, Material.PACKED_ICE.createBlockData());
            sound(target, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 0.8f);
            for (LivingEntity p : Fx.foes(am, target, r)) {
                hit(am, p, 9);
                Fx.knock(p, target, 1.2, 0.6);
            }
            later(am, 10, () -> {
                am.model.rotate("armR", 0, 6);
                freeze(am, false);
            });
            am.cooldown = 50;
        });
    }

    @Override
    public void onHurt(ActiveMob am, EntityDamageByEntityEvent e) {
        if (am.data.get("shell") == null) return;
        e.setCancelled(true);
        Location l = am.entity.getLocation();
        sound(l, Sound.BLOCK_GLASS_HIT, 1.5f, 0.6f);
        if (am.age - am.num("shieldMsg") > 40) {
            am.data.put("shieldMsg", am.age);
            Entity d = e.getDamager();
            if (d instanceof org.bukkit.entity.Projectile pr && pr.getShooter() instanceof Entity s) d = s;
            if (d instanceof Player p) de.dungeoncrawler.hud.HudTask.notice(p, ("<aqua>Unverwundbar! Besiege zuerst die Frostwächter."));
        }
    }

    @Override
    public void onAttack(ActiveMob am, EntityDamageByEntityEvent e) {
        if (e.getDamager() != am.entity) return;
        am.model.rotate("armR", 110, 3);
        later(am, 5, () -> am.model.rotate("armR", 0, 6));
        if (e.getEntity() instanceof LivingEntity p) p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 0));
    }

    @Override
    public void onDeath(ActiveMob am, EntityDeathEvent e) {
        Location l = am.entity.getLocation();
        sound(l, Sound.BLOCK_GLASS_BREAK, 2f, 0.4f);
        l.getWorld().spawnParticle(Particle.BLOCK, l.clone().add(0, 2, 0), 200, 1, 1.8, 1, 0, Material.PACKED_ICE.createBlockData());
        // Überraschung: Todesfrost – ein letzter Dornenring
        for (Player p : Fx.players(l, 40)) de.dungeoncrawler.hud.HudTask.notice(p, ("<aqua>Das Eis bricht auf ... weg da!"));
        Fx.telegraphCircle(plugin(), l, 5, 30, Fx.ICE, () -> true, () -> {
            for (int i = 0; i < 10; i++) {
                double a = Math.PI * 2 * i / 10;
                Fx.growBlock(plugin(), l.clone().add(Math.cos(a) * 3, -0.3, Math.sin(a) * 3), Material.PACKED_ICE, 0.5f, 2.4f, 0.5f, 50, false);
            }
            sound(l, Sound.BLOCK_GLASS_BREAK, 2f, 0.7f);
            for (LivingEntity p : Fx.foes(am, l, 5)) {
                p.setNoDamageTicks(0);
                p.damage(6); // Umgebungsschaden, wird vom Plugin skaliert
                p.setVelocity(new Vector(0, 0.8, 0));
            }
        });
    }

    @Override
    public void cleanup(ActiveMob am) {
        if (am.data.get("shell") instanceof BlockDisplay d) d.remove();
    }

    // ------------------------------------------------------------ Beschwörungen

    /** Wächter mit Bogen, an Kryos gebunden (Eisschild). */
    public static final class Frostwaechter extends MobType {
        public Frostwaechter(CustomMobs mobs) {
            super(mobs, "frostwaechter", false, "Frostwächter", 30, 3, 1.0, 1.15);
            hidden = true;
            loot = 1;
            info = "Hält den Eisschild von Kryos aufrecht";
        }

        @Override
        public EntityType base() {
            return EntityType.STRAY;
        }

        @Override
        protected void configure(LivingEntity e) {
            if (e.getEquipment() != null) {
                e.getEquipment().setItemInMainHand(new ItemStack(Material.BOW));
                e.getEquipment().setHelmet(new ItemStack(Material.LIGHT_BLUE_STAINED_GLASS));
            }
            e.setGlowing(true);
        }
    }
}
