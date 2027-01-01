package de.dungeoncrawler.combat;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.ability.Abilities;
import de.dungeoncrawler.core.DungeonManager;
import de.dungeoncrawler.core.Keys;
import de.dungeoncrawler.gear.Ench;
import de.dungeoncrawler.gear.Gear;
import de.dungeoncrawler.gear.GearType;
import org.bukkit.Difficulty;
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
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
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
    /** Läuft gerade zurückgeworfener Schaden? Verhindert, dass zwei Seiten sich endlos gegenseitig treffen. */
    private boolean reflecting;

    public CombatListener(DungeonCrawler plugin) {
        this.plugin = plugin;
        this.dm = plugin.dungeon();
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::magnetTick, 20L, 5L);
    }

    private double cfg(String path, double def) {
        return plugin.getConfig().getDouble(path, def);
    }

    // ------------------------------------------------------------ Schaden

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        LivingEntity victim = fighter(e.getEntity());
        if (victim == null) return;
        if (e instanceof EntityDamageByEntityEvent) return; // separat behandelt
        if (e.getCause() == EntityDamageEvent.DamageCause.VOID || e.getCause() == EntityDamageEvent.DamageCause.KILL) return;
        // Umgebungsschaden an die höheren Lebenspunkte anpassen
        e.setDamage(e.getDamage() * cfg("combat.mob-damage-multiplier", 4.0) * (1 - dm.armorReduction(victim) * 0.5)
                * plugin.tonics().defenseFactor(victim) * plugin.abilities().shieldFactor(victim)
                * (plugin.arena().inDuel(victim) ? plugin.arena().damageMultiplier() : 1)); // z. B. Feuer aus einer Feuerklinge
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        Entity damager = e.getDamager();
        Entity direct = damager instanceof Projectile pr && pr.getShooter() instanceof Entity sh ? sh : damager;
        LivingEntity attacker = direct instanceof Player p ? p : fighter(direct);

        // --- Spieler oder Arena-NPC wird getroffen
        LivingEntity victim = fighter(e.getEntity());
        if (victim != null) {
            String summoner = Keys.str(damager, Keys.SUMMON);
            LivingEntity rival = attacker != null ? attacker
                    : summoner != null ? plugin.arena().fighter(java.util.UUID.fromString(summoner)) : null;
            boolean pvp = rival != null && plugin.arena().canHit(rival, victim);
            if ((attacker != null || summoner != null) && !pvp) { // Spieler und ihre Wölfe treffen Spieler nur im Arena-Duell
                e.setCancelled(true);
                return;
            }
            // Vanilla ändert Schaden von Nicht-Spielern an Spielern nach dem Schwierigkeitsgrad der Welt; im Duell zählt nur die Ausrüstung
            if (pvp && victim instanceof Player && !(direct instanceof Player)) e.setDamage(unscaled(e.getDamage(), victim.getWorld().getDifficulty()));
            double taken = (1 - dm.armorReduction(victim)) * plugin.tonics().defenseFactor(victim) * plugin.abilities().shieldFactor(victim);
            int stand = dm.enchantLevel(victim, GearType.ARMOR, Ench.LETZTES_GEFECHT);
            if (stand > 0 && victim.getHealth() < dm.maxHealthOf(victim) * 0.4) {
                taken *= Math.max(0.1, 1 - stand * Ench.LETZTES_GEFECHT.perLevel / 100.0);
            }
            // Zurückgeworfener Schaden wurde schon beim ersten Treffer gedämpft
            double arenaMult = reflecting ? 1 : plugin.arena().damageMultiplier();
            if (attacker != null) strike(e, damager, attacker, victim, taken * arenaMult);
            else if (pvp) e.setDamage(e.getDamage() * taken * arenaMult);
            else e.setDamage(e.getDamage() * cfg("combat.mob-damage-multiplier", 4.0) * Keys.dbl(direct, Keys.DMG_MULT, 1.0) * taken);
            double dmg = e.getDamage();
            int thorns = dm.enchantLevel(victim, GearType.ARMOR, Ench.DORNEN);
            double reflect = thorns * Ench.DORNEN.perLevel / 100.0 + plugin.tonics().thorns(victim);
            // Stachelschaden (Wächter) nie zurückwerfen: der Wächter würde sofort wieder stechen, endlos im selben Tick
            if (reflect > 0 && !reflecting && e.getCause() != EntityDamageEvent.DamageCause.THORNS
                    && direct instanceof LivingEntity le && (pvp || !(le instanceof Player))) {
                reflecting = true;
                try {
                    Abilities.damage(le, dmg * reflect, victim);
                } finally {
                    reflecting = false;
                }
            }
            return;
        }

        // --- Arena-Monster trifft ein Monster aus dem anderen Team
        if (attacker == null && direct instanceof LivingEntity mob && e.getEntity() instanceof LivingEntity other
                && plugin.arena().canHit(mob, other) && Keys.str(mob, Keys.SUMMON) == null) {
            e.setDamage(e.getDamage() * cfg("combat.mob-damage-multiplier", 4.0) * Keys.dbl(mob, Keys.DMG_MULT, 1.0) * plugin.arena().damageMultiplier());
            return;
        }

        // --- Spieler trifft ein Monster
        if (attacker == null || fighter(attacker) == null || !(e.getEntity() instanceof LivingEntity target)) return;
        if (target instanceof Player) return;
        if (Keys.str(target, Keys.SHOP) != null || Keys.str(target, Keys.SUMMON) != null) {
            e.setCancelled(true);
            return;
        }
        strike(e, damager, attacker, target, 1);
    }

    /** Spieler im Dungeon-Modus oder Arena-NPC, sonst null. */
    private LivingEntity fighter(Entity e) {
        if (e instanceof Player p) return dm.isActive(p) ? p : null;
        return plugin.arena().npc(e) == null ? null : (LivingEntity) e;
    }

    /** Macht die Anpassung an den Schwierigkeitsgrad rückgängig, die Minecraft vor dem Ereignis anwendet. */
    static double unscaled(double dmg, Difficulty d) {
        return switch (d) {
            case EASY -> dmg <= 2 ? dmg : (dmg - 1) * 2;
            case HARD -> dmg / 1.5;
            default -> dmg;
        };
    }

    /**
     * Schaden und Verzauberungen eines Treffers durch einen Spieler oder Arena-NPC.
     *
     * @param taken Anteil, der beim Ziel ankommt (Monster: 1; im Duell nach Rüstung, Tränken und PvP-Faktor)
     */
    private void strike(EntityDamageByEntityEvent e, Entity damager, LivingEntity attacker, LivingEntity target, double taken) {
        plugin.tonics().breakStealth(attacker);
        // Trank-Wirkung "Schaden" gilt für Artefakte, Pfeile und Nahkampf
        double playerMult = cfg("combat.player-damage-multiplier", 1.6) * plugin.tonics().damageFactor(attacker);
        if (Abilities.isAbilityDamage()) { // Artefakt-Schaden ist schon berechnet
            e.setDamage(e.getDamage() * plugin.tonics().damageFactor(attacker) * taken);
            return;
        }

        if (damager instanceof Projectile proj) {
            double m = Keys.dbl(proj, Keys.ARROW_MULT, 0);
            e.setDamage(e.getDamage() * (m > 0 ? m * playerMult : 1) * taken);
            Integer frost = proj.getPersistentDataContainer().get(Keys.ARROW_FROST, PersistentDataType.INTEGER);
            if (frost != null && frost > 0) {
                target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20 * frost * Ench.FROSTPFEIL.perLevel + 20, 1));
            }
            heal(attacker, e.getDamage() * plugin.tonics().lifesteal(attacker));
            Integer bounce = proj.getPersistentDataContainer().get(Keys.ARROW_BOUNCE, PersistentDataType.INTEGER);
            if (bounce != null && bounce > 0) bounceArrow(attacker, target, e.getDamage() * 0.6, bounce);
            return;
        }

        Gear g = Gear.read(attacker.getEquipment() == null ? null : attacker.getEquipment().getItemInMainHand(), plugin.catalog());
        if (g == null || g.def.type() != GearType.MELEE) {
            e.setDamage(taken); // Faust / Artefakt in der Hand
            return;
        }
        double mult = g.powerMult() * (1 + g.level(Ench.SCHAERFE) * Ench.SCHAERFE.perLevel / 100.0) * playerMult;
        int exec = g.level(Ench.HINRICHTUNG);
        var maxHp = target.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
        if (exec > 0 && maxHp != null && target.getHealth() < maxHp.getValue() * 0.3) {
            mult *= 1 + exec * Ench.HINRICHTUNG.perLevel / 100.0;
            target.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR, target.getLocation().add(0, 1.2, 0), 4, 0.3, 0.3, 0.3, 0.1);
        }
        e.setDamage(e.getDamage() * mult * taken);
        heal(attacker, e.getDamage() * plugin.tonics().lifesteal(attacker));
        int quake = g.level(Ench.ERSCHUETTERUNG);
        if (quake > 0 && ThreadLocalRandom.current().nextDouble() < quake * Ench.ERSCHUETTERUNG.perLevel / 100.0) {
            shockwave(attacker, target, g.damage() * 0.8 * cfg("combat.player-damage-multiplier", 1.6));
        }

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
            for (LivingEntity le : plugin.abilities().targetsNear(l, 3.0, attacker)) Abilities.damage(le, dmg, attacker);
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
        loose(p, arrow, g);
        // Armbrust verbraucht beim Laden Pfeile -> auffüllen
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (dm.isActive(p)) p.getInventory().setItem(DungeonManager.SLOT_ARROWS, dm.arrowItem());
        });
    }

    /** Gibt einem abgeschossenen Pfeil die Werte der Waffe, bei Mehrfachschuss mit zwei weiteren Pfeilen. */
    public void loose(LivingEntity p, AbstractArrow arrow, Gear g) {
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
    }

    private void tagArrow(AbstractArrow arrow, Gear g) {
        double mult = g.damage() * (1 + g.level(Ench.KRAFT) * Ench.KRAFT.perLevel / 100.0);
        arrow.getPersistentDataContainer().set(Keys.ARROW_MULT, PersistentDataType.DOUBLE, mult);
        int frost = g.level(Ench.FROSTPFEIL);
        if (frost > 0) arrow.getPersistentDataContainer().set(Keys.ARROW_FROST, PersistentDataType.INTEGER, frost);
        int blast = g.level(Ench.SPRENGPFEIL);
        if (blast > 0 && ThreadLocalRandom.current().nextDouble() < blast * Ench.SPRENGPFEIL.perLevel / 100.0) {
            arrow.getPersistentDataContainer().set(Keys.ARROW_BLAST, PersistentDataType.DOUBLE,
                    5.0 * mult * cfg("combat.player-damage-multiplier", 1.6));
        }
        int bounce = g.level(Ench.ABPRALLER);
        if (bounce > 0) arrow.getPersistentDataContainer().set(Keys.ARROW_BOUNCE, PersistentDataType.INTEGER, bounce * Ench.ABPRALLER.perLevel);
        int pierce = g.level(Ench.DURCHBOHREN);
        if (pierce > 0) arrow.setPierceLevel(Math.min(127, pierce * Ench.DURCHBOHREN.perLevel));
        arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
    }

    /** Sprengpfeil: Explosion beim Einschlag (Gegner oder Boden), trifft nur Gegner. */
    @EventHandler
    public void onArrowLand(ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof AbstractArrow arrow) || !(arrow.getShooter() instanceof LivingEntity p)) return;
        Double blast = arrow.getPersistentDataContainer().get(Keys.ARROW_BLAST, PersistentDataType.DOUBLE);
        if (blast == null || blast <= 0 || fighter(p) == null) return;
        arrow.getPersistentDataContainer().remove(Keys.ARROW_BLAST);
        Location l = e.getHitEntity() != null ? e.getHitEntity().getLocation() : arrow.getLocation();
        l.getWorld().spawnParticle(Particle.EXPLOSION, l, 1, 0, 0, 0, 0);
        l.getWorld().spawnParticle(Particle.FLAME, l, 16, 1.0, 0.3, 1.0, 0.03);
        l.getWorld().playSound(l, Sound.ENTITY_GENERIC_EXPLODE, 0.6f, 1.5f);
        for (LivingEntity le : plugin.abilities().targetsNear(l, 2.8, p)) Abilities.damage(le, blast, p);
        if (e.getHitBlock() != null) arrow.remove();
    }

    /** Abpraller: der Pfeil springt als Lichtstrahl zu weiteren Gegnern in der Nähe. */
    private void bounceArrow(LivingEntity p, LivingEntity first, double dmg, int jumps) {
        java.util.Set<java.util.UUID> hit = new java.util.HashSet<>();
        hit.add(first.getUniqueId());
        LivingEntity[] cur = {first};
        for (int i = 0; i < jumps; i++) {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (fighter(p) == null || cur[0] == null) return;
                Location from = cur[0].getLocation().add(0, cur[0].getHeight() / 2, 0);
                LivingEntity next = null;
                double best = 49;
                for (LivingEntity le : plugin.abilities().targetsNear(from, 7, p)) {
                    double d = le.getLocation().distanceSquared(from);
                    if (!hit.contains(le.getUniqueId()) && d < best) {
                        best = d;
                        next = le;
                    }
                }
                if (next == null) {
                    cur[0] = null;
                    return;
                }
                hit.add(next.getUniqueId());
                Location to = next.getLocation().add(0, next.getHeight() / 2, 0);
                org.bukkit.util.Vector step = to.toVector().subtract(from.toVector());
                int n = (int) Math.max(2, step.length() * 3);
                step.multiply(1.0 / n);
                Location at = from.clone();
                for (int k = 0; k < n; k++) at.getWorld().spawnParticle(Particle.CRIT, at.add(step), 1, 0, 0, 0, 0);
                at.getWorld().playSound(to, Sound.ENTITY_ARROW_HIT, 0.7f, 1.6f);
                Abilities.damage(next, dmg, p);
                cur[0] = next;
            }, 3L * (i + 1));
        }
    }

    /** Erschütterung: Schockwelle um das getroffene Ziel. */
    private void shockwave(LivingEntity p, LivingEntity center, double dmg) {
        Location l = center.getLocation();
        l.getWorld().spawnParticle(Particle.BLOCK, l, 30, 1.2, 0.1, 1.2, 0, Material.DIRT.createBlockData());
        l.getWorld().spawnParticle(Particle.SWEEP_ATTACK, l.clone().add(0, 0.5, 0), 3, 1, 0.1, 1, 0);
        l.getWorld().playSound(l, Sound.ENTITY_IRON_GOLEM_ATTACK, 1f, 0.6f);
        for (LivingEntity le : plugin.abilities().targetsNear(l, 3.2, p)) {
            if (le != center) Abilities.damage(le, dmg, p);
            Vector away = le.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
            if (away.lengthSquared() > 0.01) le.setVelocity(away.normalize().multiply(0.8).setY(0.35));
        }
    }

    private void heal(LivingEntity p, double amount) {
        if (amount <= 0 || p.isDead()) return;
        double max = dm.maxHealthOf(p);
        p.setHealth(Math.min(max, p.getHealth() + amount));
        if (ThreadLocalRandom.current().nextInt(3) == 0) {
            p.getWorld().spawnParticle(Particle.DAMAGE_INDICATOR, p.getLocation().add(0, 1.6, 0), 1, 0.2, 0.2, 0.2, 0);
        }
    }

    /** Nebeltrunk: getarnte Spieler werden von normalen Gegnern nicht anvisiert (Bosse lassen sich nicht täuschen). */
    @EventHandler(ignoreCancelled = true)
    public void onTarget(org.bukkit.event.entity.EntityTargetLivingEntityEvent e) {
        if (!(e.getTarget() instanceof Player p) || !dm.isActive(p) || !plugin.tonics().stealthed(p)) return;
        if (Keys.str(e.getEntity(), Keys.BOSS) != null) return;
        e.setCancelled(true);
    }

    /** Kristallmagnet: liegende Kristalle fliegen zum Spieler. */
    private void magnetTick() {
        for (java.util.UUID id : dm.activePlayers()) {
            Player p = plugin.getServer().getPlayer(id);
            if (p == null || p.isDead()) continue;
            int lvl = dm.enchantLevel(p, GearType.ARMOR, Ench.KRISTALLMAGNET);
            if (lvl <= 0) continue;
            double r = lvl * Ench.KRISTALLMAGNET.perLevel;
            Location eye = p.getLocation().add(0, 0.8, 0);
            for (Entity e : p.getNearbyEntities(r, r, r)) {
                if (!(e instanceof Item item) || item.getPickupDelay() > 0) continue;
                ItemStack st = item.getItemStack();
                if (!st.hasItemMeta() || !st.getItemMeta().getPersistentDataContainer().has(Keys.CRYSTAL, PersistentDataType.INTEGER)) continue;
                Vector v = eye.toVector().subtract(item.getLocation().toVector());
                if (v.lengthSquared() > r * r || v.lengthSquared() < 0.01) continue;
                item.setVelocity(v.normalize().multiply(0.45));
            }
        }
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

        plugin.quests().onKill(dead);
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
        ItemStack it = new ItemStack(Gear.BASE, Math.max(1, Math.min(99, amount)));
        ItemMeta meta = it.getItemMeta();
        meta.setItemModel(new NamespacedKey(Gear.MODEL_NS, "kristall"));
        meta.itemName(de.dungeoncrawler.util.Text.item("<#7ff0dc>Kristall"));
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

    /**
     * Plugin-Items (Kristalle, Artefakte, Tränke, Menü) sind nur Träger für ein Modell auf einem
     * Vanilla-Grundmaterial und dürfen nie als Zutat in Vanilla-Rezepten landen.
     */
    @EventHandler
    public void onPrepareCraft(PrepareItemCraftEvent e) {
        for (ItemStack st : e.getInventory().getMatrix()) {
            if (Gear.isDungeonItem(st)) {
                e.getInventory().setResult(null);
                return;
            }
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
        plugin.quests().onCrystals(p, stack.getAmount());
        e.getItem().remove();
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.6f);
    }
}
