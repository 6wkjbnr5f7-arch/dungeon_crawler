package de.dungeoncrawler.boss;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.boss.types.Elites;
import de.dungeoncrawler.boss.types.Kryos;
import de.dungeoncrawler.boss.types.Moorkoenigin;
import de.dungeoncrawler.boss.types.Schlackenkoloss;
import de.dungeoncrawler.core.Keys;
import de.dungeoncrawler.util.Text;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.AbstractSkeleton;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.SlimeSplitEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** Registriert, spawnt und steuert alle Spezialgegner und Bosse. */
public final class CustomMobs implements Listener {
    private final DungeonCrawler plugin;
    private final Map<String, MobType> types = new LinkedHashMap<>();
    private final Map<UUID, ActiveMob> active = new HashMap<>();

    public CustomMobs(DungeonCrawler plugin) {
        this.plugin = plugin;
        register(new Schlackenkoloss(this));
        register(new Schlackenkoloss.Glutling(this));
        register(new Schlackenkoloss.Brocken(this));
        register(new Moorkoenigin(this));
        register(new Moorkoenigin.Spiegelbild(this));
        register(new Moorkoenigin.Moorleiche(this));
        register(new Kryos(this));
        register(new Kryos.Frostwaechter(this));
        for (MobType t : Elites.all(this)) register(t);
        register(new de.dungeoncrawler.boss.types.Rostherz(this));
        register(new de.dungeoncrawler.boss.types.Rostherz.Zahnradling(this));
        for (MobType t : de.dungeoncrawler.boss.types.Elites2.all(this)) register(t);
        // Neu in 1.5.0: sechs Missionen mit je einem Boss, zwei Spezialgegnern und einer Beschwörung
        for (MobType t : de.dungeoncrawler.boss.types.Glutschlund.all(this)) register(t);
        for (MobType t : de.dungeoncrawler.boss.types.Sturmspitze.all(this)) register(t);
        for (MobType t : de.dungeoncrawler.boss.types.Gezeitentempel.all(this)) register(t);
        for (MobType t : de.dungeoncrawler.boss.types.Sonnengrab.all(this)) register(t);
        for (MobType t : de.dungeoncrawler.boss.types.Kristallkluft.all(this)) register(t);
        for (MobType t : de.dungeoncrawler.boss.types.Nebelhafen.all(this)) register(t);
    }

    private void register(MobType t) {
        types.put(t.id, t);
    }

    public DungeonCrawler plugin() {
        return plugin;
    }

    public void load(YamlConfiguration y) {
        for (MobType t : types.values()) t.load(y.getConfigurationSection("mobs." + t.id));
    }

    public boolean has(String id) {
        return id != null && types.containsKey(id.toLowerCase());
    }

    public MobType type(String id) {
        return types.get(id.toLowerCase());
    }

    public Collection<MobType> types() {
        return types.values();
    }

    public ActiveMob get(Entity e) {
        return e == null ? null : active.get(e.getUniqueId());
    }

    // ------------------------------------------------------------ Spawnen

    public ActiveMob spawn(String id, Location l, Consumer<LivingEntity> extra) {
        MobType type = type(id);
        Class<? extends Entity> cls = type.base().getEntityClass();
        if (cls == null) throw new IllegalStateException("Kein Entity-Typ für " + id);
        Entity ent = l.getWorld().spawn(l, cls, e -> {
            if (!(e instanceof LivingEntity le)) return;
            type.configure(le); // vor den Attributen: z. B. Schleimgröße setzt eigene Werte
            var pdc = le.getPersistentDataContainer();
            pdc.set(Keys.CUSTOM, PersistentDataType.STRING, type.id);
            if (type.boss) pdc.set(Keys.BOSS, PersistentDataType.STRING, "1");
            if (type.loot <= 0) pdc.set(Keys.NOLOOT, PersistentDataType.STRING, "1");
            else if (type.loot != 1) pdc.set(Keys.LOOT_MULT, PersistentDataType.DOUBLE, type.loot);
            base(le, Attribute.MAX_HEALTH, type.health);
            base(le, Attribute.ATTACK_DAMAGE, type.damage);
            AttributeInstance spd = le.getAttribute(Attribute.MOVEMENT_SPEED);
            if (spd != null) spd.setBaseValue(spd.getDefaultValue() * type.speed);
            base(le, Attribute.SCALE, type.scale);
            le.customName(Text.mm((type.boss ? "<red><b>" : "<gold>") + type.name));
            le.setCustomNameVisible(!type.boss && !type.hidden);
            le.setRemoveWhenFarAway(false);
            le.setPersistent(false);
            if (le instanceof Mob m) m.setCanPickupItems(false);
            if (le instanceof Zombie z) {
                z.setShouldBurnInDay(false);
                z.setAdult();
            }
            if (le instanceof AbstractSkeleton s) s.setShouldBurnInDay(false);
            noDrops(le);
            if (extra != null) extra.accept(le);
        });
        LivingEntity le = (LivingEntity) ent;
        AttributeInstance hp = le.getAttribute(Attribute.MAX_HEALTH);
        if (hp != null) le.setHealth(hp.getValue());

        ActiveMob am = new ActiveMob(type, le);
        am.runId = Keys.str(le, Keys.RUN);
        am.arena = plugin.arena().side(le) >= 0;
        am.dmgMult = Keys.dbl(le, Keys.DMG_MULT, 1.0);
        am.model = type.model();
        if (am.model != null) am.model.spawn(le.getLocation());
        if (type.boss) {
            am.bar = BossBar.bossBar(Text.mm("<red><b>" + type.name), 1f, BossBar.Color.RED, BossBar.Overlay.NOTCHED_20);
        }
        active.put(le.getUniqueId(), am);
        type.init(am);
        return am;
    }

    private static void base(LivingEntity le, Attribute a, double v) {
        AttributeInstance inst = le.getAttribute(a);
        if (inst != null && v > 0) inst.setBaseValue(v);
    }

    private static void noDrops(LivingEntity le) {
        if (le.getEquipment() == null) return;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            try {
                le.getEquipment().setDropChance(slot, 0f);
            } catch (Exception ignored) {
            }
        }
    }

    /** Beschwörung durch einen Gegner: zählt in der Mission mit, erbt Schadensfaktor. */
    public LivingEntity summon(ActiveMob owner, String idOrType, Location l, Consumer<LivingEntity> configure) {
        Consumer<LivingEntity> tags = e -> {
            var pdc = e.getPersistentDataContainer();
            if (owner.runId != null) pdc.set(Keys.RUN, PersistentDataType.STRING, owner.runId);
            pdc.set(Keys.DMG_MULT, PersistentDataType.DOUBLE, owner.dmgMult);
            if (owner.arena) pdc.set(Keys.NOLOOT, PersistentDataType.STRING, "1");
            pdc.set(Keys.SUMMONER, PersistentDataType.STRING, owner.entity.getUniqueId().toString());
            if (configure != null) configure.accept(e);
        };
        LivingEntity spawned;
        if (has(idOrType)) {
            spawned = spawn(idOrType, l, tags).entity;
        } else {
            EntityType t = EntityType.valueOf(idOrType.toUpperCase());
            spawned = (LivingEntity) l.getWorld().spawn(l, t.getEntityClass(), e -> {
                if (!(e instanceof LivingEntity le)) return;
                le.setPersistent(false);
                le.setRemoveWhenFarAway(false);
                if (le instanceof Zombie z) z.setShouldBurnInDay(false);
                if (le instanceof AbstractSkeleton s) s.setShouldBurnInDay(false);
                noDrops(le);
                tags.accept(le);
            });
        }
        if (spawned instanceof Mob m && owner.target() != null) m.setTarget(owner.target());
        owner.summons.add(spawned.getUniqueId());
        if (owner.runId != null) plugin.missions().track(owner.runId, spawned);
        return spawned;
    }

    public int aliveSummons(ActiveMob owner) {
        int n = 0;
        Iterator<UUID> it = owner.summons.iterator();
        while (it.hasNext()) {
            Entity e = Bukkit.getEntity(it.next());
            if (e == null || !e.isValid() || e.isDead()) it.remove();
            else n++;
        }
        return n;
    }

    public void removeSummons(ActiveMob owner) {
        for (UUID id : owner.summons) {
            Entity e = Bukkit.getEntity(id);
            if (e != null && e.isValid()) e.remove();
        }
        owner.summons.clear();
    }

    // ------------------------------------------------------------ Ablauf

    public void tick() {
        for (ActiveMob am : new ArrayList<>(active.values())) {
            if (!am.alive()) {
                // Der Server kann einen Chunk kurz aus dem Spiel nehmen und gleich wieder aufnehmen
                if (!am.entity.isDead() && ++am.paused < 40) continue;
                finish(am);
                continue;
            }
            am.paused = 0;
            am.age++;
            if (am.model != null) am.model.follow(am.entity.getLocation(), am.entity.getBodyYaw());
            if (am.arena && plugin.arena().frozen()) { // vor dem Startsignal und nach dem Kampf
                if (am.bar != null && am.age % 5 == 0) updateBar(am);
                continue;
            }
            if (!am.arena && am.entity instanceof Mob m && m.getTarget() == null && am.age % 10 == 0) {
                List<Player> near = Fx.players(am.entity.getLocation(), 24);
                for (Player p : near) {
                    if (plugin.dungeon().isActive(p)) {
                        m.setTarget(p);
                        break;
                    }
                }
            }
            if (am.bar != null && am.age % 5 == 0) updateBar(am);
            if (plugin.missions().mechanics().stunned(am.entity.getUniqueId())) continue;
            try {
                am.type.tick(am);
            } catch (Exception ex) {
                plugin.getLogger().warning("Fehler in Gegner " + am.type.id + ": " + ex);
            }
        }
    }

    private void updateBar(ActiveMob am) {
        am.bar.progress((float) Math.max(0, Math.min(1, am.healthFraction())));
        List<Player> near = Fx.players(am.entity.getLocation(), 48);
        for (Player p : near) {
            if (am.barViewers.add(p.getUniqueId())) p.showBossBar(am.bar);
        }
        Iterator<UUID> it = am.barViewers.iterator();
        while (it.hasNext()) {
            Player p = Bukkit.getPlayer(it.next());
            if (p == null || !near.contains(p)) {
                if (p != null) p.hideBossBar(am.bar);
                it.remove();
            }
        }
    }

    private void finish(ActiveMob am) {
        active.remove(am.entity.getUniqueId());
        try {
            am.type.cleanup(am);
        } catch (Exception ignored) {
        }
        if (am.model != null) am.model.remove();
        if (am.bar != null) {
            for (UUID id : am.barViewers) {
                Player p = Bukkit.getPlayer(id);
                if (p != null) p.hideBossBar(am.bar);
            }
            am.barViewers.clear();
        }
    }

    public void shutdown() {
        for (ActiveMob am : new ArrayList<>(active.values())) {
            finish(am);
            am.entity.remove();
        }
    }

    public int removeAll() {
        int n = active.size();
        for (ActiveMob am : new ArrayList<>(active.values())) {
            removeSummons(am);
            finish(am);
            am.entity.remove();
        }
        return n;
    }

    public int count() {
        return active.size();
    }

    /** Entfernt alle Spezialgegner im Umkreis (Admin-Befehl). */
    public int removeNear(Location l, double r) {
        int n = 0;
        for (ActiveMob am : new ArrayList<>(active.values())) {
            if (am.entity.getWorld().equals(l.getWorld()) && am.entity.getLocation().distanceSquared(l) <= r * r) {
                removeSummons(am);
                finish(am);
                am.entity.remove();
                n++;
            }
        }
        return n;
    }

    // ------------------------------------------------------------ Events

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        ActiveMob victim = active.get(e.getEntity().getUniqueId());
        if (victim != null) victim.type.onHurt(victim, e);
        if (e.isCancelled()) return;
        Entity d = e.getDamager();
        if (d instanceof Projectile pr && pr.getShooter() instanceof Entity sh) d = sh;
        ActiveMob attacker = active.get(d.getUniqueId());
        if (attacker != null && (e.getEntity() instanceof Player || attacker.arena)) attacker.type.onAttack(attacker, e);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(EntityDeathEvent e) {
        ActiveMob am = active.get(e.getEntity().getUniqueId());
        if (am == null) return;
        if (am.type.boss) removeSummons(am);
        try {
            am.type.onDeath(am, e);
        } catch (Exception ex) {
            plugin.getLogger().warning("Fehler beim Tod von " + am.type.id + ": " + ex);
        }
        finish(am);
    }

    /** Beschworene Schleime/Brocken teilen sich nicht (sonst bleiben Gegner außerhalb der Welle übrig). */
    @EventHandler(ignoreCancelled = true)
    public void onSplit(SlimeSplitEvent e) {
        if (Keys.str(e.getEntity(), Keys.CUSTOM) != null || Keys.str(e.getEntity(), Keys.SUMMONER) != null) e.setCancelled(true);
    }

    /** Übrig gebliebene Gegner aus alten Sitzungen entfernen (normalerweise werden sie nicht gespeichert). */
    @EventHandler
    public void onLoad(EntitiesLoadEvent e) {
        for (Entity ent : e.getEntities()) {
            // Nicht gespeicherte stammen aus dieser Sitzung: Ihr Chunk war nur kurz außer Betrieb
            if (!ent.isPersistent() || active.containsKey(ent.getUniqueId())) continue;
            if (Keys.str(ent, Keys.CUSTOM) != null || "model".equals(Keys.str(ent, Keys.SUMMON))) ent.remove();
        }
    }
}
