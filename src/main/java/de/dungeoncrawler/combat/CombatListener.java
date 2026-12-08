package de.dungeoncrawler.combat;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.ability.Abilities;
import de.dungeoncrawler.core.DungeonManager;
import de.dungeoncrawler.core.Keys;
import de.dungeoncrawler.gear.Ench;
import de.dungeoncrawler.gear.Gear;
import de.dungeoncrawler.gear.GearType;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.player.PlayerPickupArrowEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.concurrent.ThreadLocalRandom;

/** Schaden, Rüstung, Verzauberungs-Effekte, Belohnungen für Kills. */
public final class CombatListener implements Listener {
    private final DungeonCrawler plugin;
    private final DungeonManager dm;

    public CombatListener(DungeonCrawler plugin) {
        this.plugin = plugin;
        this.dm = plugin.dungeon();
    }

    private double cfg(String path, double def) {
        return plugin.getConfig().getDouble(path, def);
    }

    // ------------------------------------------------------------ Schaden

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player victim) || !dm.isActive(victim)) return;
        if (e instanceof EntityDamageByEntityEvent) return; // separat behandelt
        if (e.getCause() == EntityDamageEvent.DamageCause.VOID || e.getCause() == EntityDamageEvent.DamageCause.KILL) return;
        // Umgebungsschaden an die höheren Lebenspunkte anpassen
        e.setDamage(e.getDamage() * cfg("combat.mob-damage-multiplier", 4.0) * (1 - dm.armorReduction(victim) * 0.5)
                * plugin.tonics().defenseFactor(victim) * plugin.abilities().shieldFactor(victim));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        Entity damager = e.getDamager();
        Player attacker = damager instanceof Player p ? p
                : damager instanceof Projectile pr && pr.getShooter() instanceof Player p2 ? p2 : null;

        // --- Spieler wird getroffen
        if (e.getEntity() instanceof Player victim && dm.isActive(victim)) {
            if (attacker != null) { // kein PvP im Dungeon
                e.setCancelled(true);
                return;
            }
            if (Keys.str(damager, Keys.SUMMON) != null) { // eigene Wölfe
                e.setCancelled(true);
                return;
            }
            Entity source = damager instanceof Projectile pr && pr.getShooter() instanceof Entity sh ? sh : damager;
            double mult = cfg("combat.mob-damage-multiplier", 4.0) * Keys.dbl(source, Keys.DMG_MULT, 1.0);
            double dmg = e.getDamage() * mult * (1 - dm.armorReduction(victim)) * plugin.tonics().defenseFactor(victim)
                    * plugin.abilities().shieldFactor(victim);
            e.setDamage(dmg);
            int thorns = dm.enchantLevel(victim, GearType.ARMOR, Ench.DORNEN);
            if (thorns > 0 && source instanceof LivingEntity le && !(le instanceof Player)) {
                Abilities.damage(le, dmg * thorns * Ench.DORNEN.perLevel / 100.0, victim);
            }
            return;
        }

        // --- Spieler trifft ein Monster
        if (attacker == null || !dm.isActive(attacker) || !(e.getEntity() instanceof LivingEntity target)) return;
        if (target instanceof Player) return;
        if (Keys.str(target, Keys.SHOP) != null || Keys.str(target, Keys.SUMMON) != null) {
            e.setCancelled(true);
            return;
        }
        // Trank-Wirkung "Schaden" gilt für Artefakte, Pfeile und Nahkampf
        double playerMult = cfg("combat.player-damage-multiplier", 1.6) * plugin.tonics().damageFactor(attacker);
        if (Abilities.isAbilityDamage()) { // Artefakt-Schaden ist schon berechnet
            e.setDamage(e.getDamage() * plugin.tonics().damageFactor(attacker));
            return;
        }

        if (damager instanceof Projectile proj) {
            double m = Keys.dbl(proj, Keys.ARROW_MULT, 0);
            if (m > 0) e.setDamage(e.getDamage() * m * playerMult);
            Integer frost = proj.getPersistentDataContainer().get(Keys.ARROW_FROST, PersistentDataType.INTEGER);
            if (frost != null && frost > 0) {
                target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20 * frost * Ench.FROSTPFEIL.perLevel + 20, 1));
            }
            return;
        }

        Gear g = Gear.read(attacker.getInventory().getItemInMainHand(), plugin.catalog());
        if (g == null || g.def.type() != GearType.MELEE) {
            e.setDamage(1.0); // Faust / Artefakt in der Hand
            return;
        }
        double mult = g.powerMult() * (1 + g.level(Ench.SCHAERFE) * Ench.SCHAERFE.perLevel / 100.0) * playerMult;
        e.setDamage(e.getDamage() * mult);

        int fire = g.level(Ench.FEUERKLINGE);
        if (fire > 0) target.setFireTicks(Math.max(target.getFireTicks(), 20 * fire * Ench.FEUERKLINGE.perLevel));
        int frost = g.level(Ench.FROSTBISS);
        if (frost > 0) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20 * (frost * Ench.FROSTBISS.perLevel + 1), 1));
            target.getWorld().spawnParticle(Particle.SNOWFLAKE, target.getLocation().add(0, 1, 0), 8, 0.3, 0.5, 0.3, 0.02);
        }
        int thunder = g.level(Ench.DONNERSCHLAG);
        if (thunder > 0 && ThreadLocalRandom.current().nextDouble() < thunder * Ench.DONNERSCHLAG.perLevel / 100.0) {
            Location l = target.getLocation();
            l.getWorld().strikeLightningEffect(l);
            double dmg = g.damage() * 1.5 * cfg("combat.player-damage-multiplier", 1.6); // Trank wirkt über Abilities.damage
            for (LivingEntity le : Abilities.enemiesNear(l, 3.0)) Abilities.damage(le, dmg, attacker);
        }
    }

    // ------------------------------------------------------------ Bogen / Armbrust

    @EventHandler(ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p) || !dm.isActive(p)) return;
        Gear g = Gear.read(e.getBow(), plugin.catalog());
        if (g == null || g.def.type() != GearType.RANGED) return;
        e.setConsumeItem(false);
        if (!(e.getProjectile() instanceof AbstractArrow arrow)) return;
        tagArrow(arrow, g);

        int multi = g.level(Ench.MEHRFACHSCHUSS);
        if (multi > 0 && ThreadLocalRandom.current().nextDouble() < multi * Ench.MEHRFACHSCHUSS.perLevel / 100.0) {
            Vector v = arrow.getVelocity();
            for (double angle : new double[]{-12, 12}) {
                Vector dir = v.clone().rotateAroundY(Math.toRadians(angle));
                Arrow extra = p.getWorld().spawnArrow(arrow.getLocation(), dir, (float) v.length(), 0f);
                extra.setShooter(p);
                tagArrow(extra, g);
            }
        }
        // Armbrust verbraucht beim Laden Pfeile -> auffüllen
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (dm.isActive(p)) p.getInventory().setItem(DungeonManager.SLOT_ARROWS, new ItemStack(Material.ARROW, 64));
        });
    }

    private void tagArrow(AbstractArrow arrow, Gear g) {
        double mult = g.damage() * (1 + g.level(Ench.KRAFT) * Ench.KRAFT.perLevel / 100.0);
        arrow.getPersistentDataContainer().set(Keys.ARROW_MULT, PersistentDataType.DOUBLE, mult);
        int frost = g.level(Ench.FROSTPFEIL);
        if (frost > 0) arrow.getPersistentDataContainer().set(Keys.ARROW_FROST, PersistentDataType.INTEGER, frost);
        int pierce = g.level(Ench.DURCHBOHREN);
        if (pierce > 0) arrow.setPierceLevel(Math.min(127, pierce * Ench.DURCHBOHREN.perLevel));
        arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
    }

    @EventHandler(ignoreCancelled = true)
    public void onArrowPickup(PlayerPickupArrowEvent e) {
        if (dm.isActive(e.getPlayer())) e.setCancelled(true);
    }

    // ------------------------------------------------------------ Kills & Kristalle

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        LivingEntity dead = e.getEntity();
        if (dead instanceof Player || !dm.isDungeonWorld(dead.getWorld())) return;
        if (Keys.str(dead, Keys.SUMMON) != null || Keys.str(dead, Keys.SHOP) != null || Keys.str(dead, Keys.NOLOOT) != null) {
            e.getDrops().clear();
            e.setDroppedExp(0);
            return;
        }
        e.getDrops().clear();
        e.setDroppedExp(0);

        boolean boss = Keys.str(dead, Keys.BOSS) != null;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        if (boss || r.nextDouble() < cfg("drops.crystal-chance", 0.7)) {
            int min = plugin.getConfig().getInt("drops.crystals-min", 1);
            int max = Math.max(min, plugin.getConfig().getInt("drops.crystals-max", 3));
            int amount = (int) Math.round(r.nextInt(min, max + 1) * (boss ? 10 : 1) * Keys.dbl(dead, Keys.LOOT_MULT, 1.0));
            dropCrystals(dead.getLocation(), amount);
        }

        Player killer = dead.getKiller();
        if (killer != null && dm.isActive(killer)) {
            String type = dead.getType().name();
            int xp = plugin.getConfig().getInt("drops.xp." + type, plugin.getConfig().getInt("drops.xp-default", 10));
            dm.addXp(killer, (int) Math.round((boss ? xp * 5 : xp) * Keys.dbl(dead, Keys.LOOT_MULT, 1.0)));
            plugin.drops().onKill(dead, killer);
            Gear g = Gear.read(killer.getInventory().getItemInMainHand(), plugin.catalog());
            if (g != null && g.level(Ench.LEBENSRAUB) > 0) {
                double heal = dm.maxHealthOf(killer) * g.level(Ench.LEBENSRAUB) * Ench.LEBENSRAUB.perLevel / 100.0;
                killer.setHealth(Math.min(dm.maxHealthOf(killer), killer.getHealth() + heal));
                killer.getWorld().spawnParticle(Particle.HEART, killer.getLocation().add(0, 2, 0), 2, 0.3, 0.2, 0.3);
            }
        }
    }

    public static ItemStack crystalStack(int amount) {
        ItemStack it = new ItemStack(Material.PAPER, Math.max(1, Math.min(99, amount)));
        ItemMeta meta = it.getItemMeta();
        meta.setItemModel(new NamespacedKey(Gear.MODEL_NS, "kristall"));
        meta.setMaxStackSize(99);
        meta.getPersistentDataContainer().set(Keys.CRYSTAL, PersistentDataType.INTEGER, 1);
        it.setItemMeta(meta);
        return it;
    }

    public static void dropCrystals(Location l, int amount) {
        while (amount > 0) {
            int n = Math.min(amount, ThreadLocalRandom.current().nextInt(1, 4));
            amount -= n;
            Item item = l.getWorld().dropItemNaturally(l, crystalStack(n));
            item.setGlowing(true);
            item.setPickupDelay(10);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        ItemStack stack = e.getItem().getItemStack();
        boolean crystal = stack.hasItemMeta()
                && stack.getItemMeta().getPersistentDataContainer().has(Keys.CRYSTAL, PersistentDataType.INTEGER);
        if (!(e.getEntity() instanceof Player p)) {
            if (crystal) e.setCancelled(true); // Mobs sammeln keine Kristalle
            return;
        }
        if (!dm.isActive(p)) {
            if (crystal || e.getItem().getPersistentDataContainer().has(Keys.LOOT_OWNER)) e.setCancelled(true);
            return;
        }
        e.setCancelled(true);
        if (!crystal) {
            plugin.drops().pickup(p, e.getItem());
            return;
        }
        dm.addCrystals(p, stack.getAmount());
        e.getItem().remove();
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.6f);
    }
}
