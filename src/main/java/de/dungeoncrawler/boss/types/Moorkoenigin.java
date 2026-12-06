package de.dungeoncrawler.boss.types;

import de.dungeoncrawler.boss.ActiveMob;
import de.dungeoncrawler.boss.BlockModel;
import de.dungeoncrawler.boss.CustomMobs;
import de.dungeoncrawler.boss.Fx;
import de.dungeoncrawler.boss.MobType;
import de.dungeoncrawler.util.Text;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.List;

/**
 * Moorkönigin – Hexe mit schwebender Krone. Lässt Wurzeln aus dem Boden schießen, schickt Schlammwellen,
 * ruft Moorleichen und versteckt sich zwischen Spiegelbildern.
 */
public final class Moorkoenigin extends MobType {

    public Moorkoenigin(CustomMobs mobs) {
        super(mobs, "moorkoenigin", true, "Moorkönigin", 240, 4, 1.0, 1.5);
        info = "Boss: Wurzelfalle, Schlammwelle, Moorleichen, Spiegelbilder, Giftregen";
    }

    @Override
    public EntityType base() {
        return EntityType.WITCH;
    }

    /** Schwebende Krone über dem Kopf. */
    static BlockModel crown(float y) {
        BlockModel m = new BlockModel()
                .part("reif", Material.GOLD_BLOCK, 0, y, 0, 0.75f, 0.14f, 0.75f)
                .part("moos", Material.MOSS_BLOCK, 0, y - 0.09f, 0, 0.6f, 0.06f, 0.6f)
                .part("juwel", Material.EMERALD_BLOCK, 0, y + 0.1f, 0.38f, 0.16f, 0.2f, 0.04f, null, true);
        float[][] spikes = {{0.3f, 0.3f}, {-0.3f, 0.3f}, {0.3f, -0.3f}, {-0.3f, -0.3f}, {0, 0.32f}};
        for (int i = 0; i < spikes.length; i++) {
            m.part("zacke#" + i, Material.GOLD_BLOCK, spikes[i][0], y + 0.2f, spikes[i][1], 0.12f, i == 4 ? 0.32f : 0.22f, 0.12f);
        }
        return m;
    }

    @Override
    protected BlockModel model() {
        return crown(3.3f);
    }

    @Override
    protected void init(ActiveMob am) {
        am.cooldown = 50;
        sound(am.entity.getLocation(), Sound.ENTITY_WITCH_CELEBRATE, 1.5f, 0.6f);
    }

    @Override
    public void tick(ActiveMob am) {
        am.model.setBob((float) Math.sin(am.age / 10.0) * 0.12f);
        Location l = am.entity.getLocation();
        if (am.age % 8 == 0) Fx.dust(l.clone().add(0, 0.2, 0), Fx.GREEN, 1.2f, 3, 0.6);
        double hf = am.healthFraction();
        if (am.phase == 1 && hf < 0.5) {
            am.phase = 2;
            am.entity.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 0, false, false));
            for (Player p : near(am, 40)) {
                p.showTitle(Title.title(Text.mm("<dark_green>Die Königin zürnt!"), Text.mm("<gray>Welche ist die echte?")));
            }
            if (!am.busy) {
                mirror(am, 5);
                return;
            }
        }
        if (am.busy || --am.cooldown > 0) return;
        Player t = am.target();
        if (t == null) return;
        int roll = rnd().nextInt(100);
        if (am.phase >= 2 && roll < 25) poisonRain(am);
        else if (roll < 35) roots(am);
        else if (roll < 55 && dist(am, t) < 9) mudWave(am);
        else if (roll < 75) bog(am);
        else mirror(am, 3);
    }

    /** Grüne Kreise unter jedem Spieler, dann schießen Wurzeln heraus und halten fest. */
    private void roots(ActiveMob am) {
        freeze(am, true);
        sound(am.entity.getLocation(), Sound.ENTITY_EVOKER_PREPARE_ATTACK, 1.2f, 0.7f);
        int wind = am.phase >= 2 ? 18 : 25;
        for (Player p : near(am, 22)) {
            Location c = p.getLocation();
            Fx.telegraphCircle(plugin(), c, 1.8, wind, Fx.GREEN, am::alive, () -> {
                sound(c, Sound.BLOCK_ROOTS_BREAK, 1.5f, 0.6f);
                for (int i = 0; i < 5; i++) {
                    Location r = c.clone().add(rnd().nextDouble(-1.2, 1.2), -0.2, rnd().nextDouble(-1.2, 1.2));
                    Fx.growBlock(plugin(), r, Material.MANGROVE_ROOTS, 0.45f, rnd().nextFloat(1.2f, 2.2f), 0.45f, 60, false);
                }
                for (Player pl : Fx.players(c, 1.8)) {
                    hit(am, pl, 5);
                    pl.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 3, false, true, true));
                }
            });
        }
        later(am, wind + 5, () -> {
            freeze(am, false);
            am.cooldown = am.phase >= 2 ? 45 : 60;
        });
    }

    /** Ein Schlammring breitet sich aus und stößt alle weg. */
    private void mudWave(ActiveMob am) {
        freeze(am, true);
        Location c = am.entity.getLocation();
        double max = 9;
        Fx.telegraphCircle(plugin(), c, max, 20, Fx.BROWN, am::alive, () -> {
            List<Player> hitList = new ArrayList<>();
            sound(c, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 1.5f, 0.5f);
            new BukkitRunnable() {
                double r = 0.5;

                @Override
                public void run() {
                    if (r > max) {
                        cancel();
                        return;
                    }
                    int n = (int) (r * 8);
                    for (int i = 0; i < n; i++) {
                        double a = Math.PI * 2 * i / n;
                        Location p = c.clone().add(Math.cos(a) * r, 0.2, Math.sin(a) * r);
                        p.getWorld().spawnParticle(Particle.BLOCK, p, 2, 0.1, 0.1, 0.1, 0, Material.MUD.createBlockData());
                    }
                    for (Player p : Fx.players(c, r)) {
                        if (hitList.contains(p) || p.getLocation().distance(c) < r - 1.2) continue;
                        hitList.add(p);
                        hit(am, p, 4);
                        Fx.knock(p, c, 1.5, 0.5);
                    }
                    r += 0.75;
                }
            }.runTaskTimer(plugin(), 0L, 1L);
            freeze(am, false);
            am.cooldown = 50;
        });
    }

    /** Moorleichen steigen aus dem Boden. */
    private void bog(ActiveMob am) {
        if (mobs.aliveSummons(am) >= 5) {
            roots(am);
            return;
        }
        freeze(am, true);
        sound(am.entity.getLocation(), Sound.ENTITY_EVOKER_PREPARE_SUMMON, 1.5f, 0.8f);
        List<Location> spots = new ArrayList<>();
        for (int i = 0; i < (am.phase >= 2 ? 3 : 2); i++) {
            Location s = ground(am.entity.getLocation().add(rnd().nextDouble(-5, 5), 0, rnd().nextDouble(-5, 5)));
            spots.add(s);
            Fx.telegraphCircle(plugin(), s, 1.0, 30, Fx.BROWN, am::alive, () -> {
                s.getWorld().spawnParticle(Particle.BLOCK, s, 30, 0.4, 0.3, 0.4, 0, Material.MUD.createBlockData());
                mobs.summon(am, "moorleiche", s, null);
            });
        }
        later(am, 32, () -> {
            freeze(am, false);
            am.cooldown = 70;
        });
    }

    /** Teleport + Spiegelbilder, die bei Berührung in einer Giftwolke zerplatzen. */
    private void mirror(ActiveMob am, int clones) {
        Location from = am.entity.getLocation();
        from.getWorld().spawnParticle(Particle.WITCH, from.clone().add(0, 1.5, 0), 60, 0.6, 1, 0.6, 0);
        sound(from, Sound.ENTITY_ILLUSIONER_MIRROR_MOVE, 1.5f, 0.8f);
        Location to = ground(from.clone().add(rnd().nextDouble(-6, 6), 0, rnd().nextDouble(-6, 6)));
        to.setYaw(from.getYaw());
        am.entity.teleport(to);
        for (int i = 0; i < clones; i++) {
            double a = Math.PI * 2 * i / clones + rnd().nextDouble(0.5);
            Location s = ground(to.clone().add(Math.cos(a) * 4, 0, Math.sin(a) * 4));
            s.getWorld().spawnParticle(Particle.WITCH, s.clone().add(0, 1.5, 0), 30, 0.5, 1, 0.5, 0);
            mobs.summon(am, "spiegelbild", s, null);
        }
        am.cooldown = 60;
    }

    /** Phase 2: Giftregen auf zufällige Stellen rund um die Spieler. */
    private void poisonRain(ActiveMob am) {
        freeze(am, true);
        am.entity.getWorld().playSound(am.entity.getLocation(), Sound.ENTITY_WITCH_THROW, 1.5f, 0.5f);
        for (Player p : near(am, 25)) {
            for (int i = 0; i < 3; i++) {
                Location c = ground(p.getLocation().add(rnd().nextDouble(-4, 4), 0, rnd().nextDouble(-4, 4)));
                if (i == 0) c = p.getLocation();
                Location target = c;
                Fx.telegraphCircle(plugin(), target, 2.2, 30, Fx.PURPLE, am::alive, () -> {
                    target.getWorld().spawnParticle(Particle.FALLING_SPORE_BLOSSOM, target.clone().add(0, 3, 0), 40, 1.2, 0.5, 1.2, 0);
                    target.getWorld().spawnParticle(Particle.WITCH, target.clone().add(0, 0.5, 0), 40, 1.2, 0.3, 1.2, 0);
                    sound(target, Sound.ENTITY_SPLASH_POTION_BREAK, 1f, 0.7f);
                    for (Player pl : Fx.players(target, 2.2)) {
                        hit(am, pl, 4);
                        pl.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 50, 0, false, true, true));
                    }
                });
            }
        }
        later(am, 32, () -> {
            freeze(am, false);
            am.cooldown = 50;
        });
    }

    @Override
    public void onDeath(ActiveMob am, EntityDeathEvent e) {
        Location l = am.entity.getLocation();
        sound(l, Sound.ENTITY_WITCH_DEATH, 1.5f, 0.6f);
        l.getWorld().spawnParticle(Particle.WITCH, l.clone().add(0, 1.5, 0), 100, 0.8, 1.2, 0.8, 0);
        // Krone fällt zu Boden und bleibt kurz liegen
        Fx.growBlock(plugin(), l, Material.GOLD_BLOCK, 0.5f, 0.15f, 0.5f, 100, false);
    }

    /** Sucht festen Boden in der Nähe (gleiche Höhe ±3). */
    static Location ground(Location c) {
        Block b = c.getBlock();
        for (int dy = 0; dy <= 3; dy++) {
            for (int s : new int[]{1, -1}) {
                Block f = b.getRelative(0, dy * s, 0);
                if (f.isPassable() && f.getRelative(0, 1, 0).isPassable() && f.getRelative(0, -1, 0).getType().isSolid()) {
                    return new Location(c.getWorld(), f.getX() + 0.5, f.getY(), f.getZ() + 0.5, c.getYaw(), 0);
                }
            }
        }
        return c;
    }

    // ------------------------------------------------------------ Beschwörungen

    /** Trugbild der Königin: 1 Treffer, zerplatzt in Gift, verschwindet nach 15 s. */
    public static final class Spiegelbild extends MobType {
        public Spiegelbild(CustomMobs mobs) {
            super(mobs, "spiegelbild", false, "Moorkönigin", 1, 1, 1.0, 1.5);
            hidden = true;
            loot = 0;
            info = "Trugbild der Moorkönigin";
        }

        @Override
        public EntityType base() {
            return EntityType.WITCH;
        }

        @Override
        protected BlockModel model() {
            return crown(3.3f);
        }

        @Override
        protected void configure(LivingEntity e) {
            e.setSilent(true);
        }

        @Override
        public void tick(ActiveMob am) {
            am.model.setBob((float) Math.sin(am.age / 10.0) * 0.12f);
            if (am.age > 300) {
                am.entity.getWorld().spawnParticle(Particle.WITCH, am.entity.getLocation().add(0, 1.5, 0), 20, 0.4, 0.8, 0.4, 0);
                am.entity.remove();
            }
        }

        @Override
        public void onAttack(ActiveMob am, EntityDamageByEntityEvent e) {
            e.setDamage(e.getDamage() * 0.3); // Trugbilder sind schwach
        }

        @Override
        public void onDeath(ActiveMob am, EntityDeathEvent e) {
            Location l = am.entity.getLocation();
            sound(l, Sound.ENTITY_SPLASH_POTION_BREAK, 1.2f, 1.2f);
            AreaEffectCloud cloud = l.getWorld().spawn(l, AreaEffectCloud.class, c -> {
                c.setRadius(2.5f);
                c.setDuration(60);
                c.setRadiusPerTick(-0.02f);
                c.setColor(Fx.GREEN);
                c.addCustomEffect(new PotionEffect(PotionEffectType.POISON, 40, 0), true);
                c.setPersistent(false);
            });
            cloud.setSource(am.entity);
        }
    }

    /** Ertrunkene Gestalt aus dem Moor. */
    public static final class Moorleiche extends MobType {
        public Moorleiche(CustomMobs mobs) {
            super(mobs, "moorleiche", false, "Moorleiche", 22, 4, 0.9, 1);
            hidden = true;
            loot = 0.5;
            info = "Beschwörung der Moorkönigin";
        }

        @Override
        public EntityType base() {
            return EntityType.DROWNED;
        }

        @Override
        protected void configure(LivingEntity e) {
            if (e.getEquipment() != null) {
                e.getEquipment().clear();
                e.getEquipment().setHelmet(new ItemStack(Material.MOSS_CARPET));
            }
        }

        @Override
        public void onAttack(ActiveMob am, EntityDamageByEntityEvent e) {
            if (e.getEntity() instanceof Player p) p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 0));
        }
    }
}
