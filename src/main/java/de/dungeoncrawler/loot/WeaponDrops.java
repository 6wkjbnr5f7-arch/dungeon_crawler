package de.dungeoncrawler.loot;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.core.Keys;
import de.dungeoncrawler.data.Profile;
import de.dungeoncrawler.gear.Gear;
import de.dungeoncrawler.gear.GearType;
import de.dungeoncrawler.gear.ItemDef;
import de.dungeoncrawler.gear.Rarity;
import de.dungeoncrawler.util.Text;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/** Waffen-Drops besiegter Gegner nach loot.yml: Tabelle pro Gegner bzw. Gegnerklasse, gewichtet nach Seltenheit. */
public final class WeaponDrops {

    /** Eine Drop-Tabelle. */
    public record Table(double chance, Set<GearType> pool, EnumMap<Rarity, Double> weights, List<String> items, int powerBonus) {}

    private final DungeonCrawler plugin;
    private final Map<String, Table> classes = new HashMap<>();
    private final Map<String, Table> mobs = new HashMap<>();
    private boolean enabled = true;
    private int despawnSeconds = 120;

    public WeaponDrops(DungeonCrawler plugin) {
        this.plugin = plugin;
    }

    public void load(YamlConfiguration y) {
        classes.clear();
        mobs.clear();
        enabled = y.getBoolean("enabled", true);
        despawnSeconds = Math.max(10, y.getInt("despawn-seconds", 120));
        Table fallback = new Table(0.03, EnumSet.of(GearType.MELEE, GearType.RANGED), defaultWeights(), List.of(), 0);
        ConfigurationSection c = y.getConfigurationSection("classes");
        if (c != null) for (String k : c.getKeys(false)) classes.put(k.toLowerCase(Locale.ROOT), parse(c.getConfigurationSection(k), fallback));
        classes.putIfAbsent("default", fallback);
        ConfigurationSection m = y.getConfigurationSection("mobs");
        if (m != null) {
            for (String k : m.getKeys(false)) {
                String id = k.toLowerCase(Locale.ROOT);
                Table base = classes.getOrDefault(plugin.mobs().has(id) && plugin.mobs().type(id).boss ? "boss" : "default", fallback);
                mobs.put(id, parse(m.getConfigurationSection(k), base));
            }
        }
    }

    private static EnumMap<Rarity, Double> defaultWeights() {
        EnumMap<Rarity, Double> w = new EnumMap<>(Rarity.class);
        for (Rarity r : Rarity.values()) w.put(r, r.weight * 100);
        return w;
    }

    /** Liest eine Tabelle; fehlende Werte kommen aus der Basistabelle. */
    private Table parse(ConfigurationSection s, Table base) {
        if (s == null) return base;
        Set<GearType> pool = EnumSet.noneOf(GearType.class);
        for (String t : s.getStringList("pool")) {
            try {
                pool.add(GearType.valueOf(t.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("loot.yml: unbekannter Typ '" + t + "' in " + s.getCurrentPath());
            }
        }
        if (pool.isEmpty()) pool = base.pool();
        EnumMap<Rarity, Double> w = new EnumMap<>(base.weights());
        ConfigurationSection r = s.getConfigurationSection("rarity");
        if (r != null) {
            for (Rarity rar : Rarity.values()) w.put(rar, Math.max(0, r.getDouble(rar.name().toLowerCase(Locale.ROOT), w.getOrDefault(rar, 0.0))));
        }
        List<String> items = s.isList("items") ? s.getStringList("items") : base.items();
        return new Table(Math.max(0, Math.min(1, s.getDouble("chance", base.chance()))), pool, w, items,
                s.getInt("power-bonus", base.powerBonus()));
    }

    /** Tabelle für einen Gegner: eigener Eintrag, sonst Klasse boss / elite / default. */
    public Table tableFor(LivingEntity dead) {
        String custom = Keys.str(dead, Keys.CUSTOM);
        if (custom != null && mobs.containsKey(custom.toLowerCase(Locale.ROOT))) return mobs.get(custom.toLowerCase(Locale.ROOT));
        String vanilla = dead.getType().name().toLowerCase(Locale.ROOT);
        if (custom == null && mobs.containsKey(vanilla)) return mobs.get(vanilla);
        if (Keys.str(dead, Keys.BOSS) != null) return classes.getOrDefault("boss", classes.get("default"));
        if (custom != null) return classes.getOrDefault("elite", classes.get("default"));
        return classes.get("default");
    }

    /**
     * Zieht ein Item aus der Tabelle (erst die Seltenheit nach Gewicht, dann ein passendes Item).
     * Beute-Waffen (drop-only) gibt es nur von Spezialgegnern und Bossen: über eine feste Item-Liste
     * oder, bei Typ-Tabellen, nur wenn der Gegner ein eigener ist ({@code custom}).
     */
    public ItemDef roll(Table t, boolean custom) {
        Map<Rarity, List<ItemDef>> byRarity = new EnumMap<>(Rarity.class);
        for (ItemDef d : plugin.catalog().all()) {
            if (!t.pool().contains(d.type()) && t.items().isEmpty()) continue;
            if (!t.items().isEmpty() && !t.items().contains(d.id())) continue;
            if (d.dropOnly() && !custom) continue;
            byRarity.computeIfAbsent(d.rarity(), k -> new ArrayList<>()).add(d);
        }
        double total = 0;
        for (var e : byRarity.entrySet()) total += t.weights().getOrDefault(e.getKey(), 0.0);
        if (total <= 0) {
            // Nur Seltenheiten mit Gewicht 0 vorhanden: gleichmäßig aus allen ziehen
            List<ItemDef> all = new ArrayList<>();
            byRarity.values().forEach(all::addAll);
            return all.isEmpty() ? null : all.get(ThreadLocalRandom.current().nextInt(all.size()));
        }
        double r = ThreadLocalRandom.current().nextDouble() * total;
        for (var e : byRarity.entrySet()) {
            r -= t.weights().getOrDefault(e.getKey(), 0.0);
            if (r <= 0) {
                List<ItemDef> list = e.getValue();
                return list.get(ThreadLocalRandom.current().nextInt(list.size()));
            }
        }
        return null;
    }

    /** Beim Tod eines Gegners: eventuell eine Waffe für den Spieler fallen lassen. */
    public void onKill(LivingEntity dead, Player killer) {
        if (!enabled || killer == null) return;
        Table t = tableFor(dead);
        if (t.chance() <= 0 || ThreadLocalRandom.current().nextDouble() >= t.chance()) return;
        ItemDef def = roll(t, Keys.str(dead, Keys.CUSTOM) != null);
        if (def == null) return;
        Profile prof = plugin.dungeon().profile(killer);
        int bonus = t.powerBonus() + plugin.missions().lootPowerBonus(Keys.str(dead, Keys.RUN), prof.level);
        ItemStack stack = Gear.roll(def, plugin.shops().rollPower(killer) + bonus, new java.util.Random()).toItem(plugin.catalog());
        drop(dead.getLocation(), stack, killer, def.rarity());
    }

    private void drop(Location l, ItemStack stack, Player owner, Rarity rarity) {
        Item item = l.getWorld().dropItemNaturally(l.clone().add(0, 0.5, 0), stack, it -> {
            it.setOwner(owner.getUniqueId());
            it.setGlowing(true);
            it.setPickupDelay(15);
            it.setCanMobPickup(false);
            it.customName(stack.getItemMeta().itemName());
            it.setCustomNameVisible(true);
            it.getPersistentDataContainer().set(Keys.LOOT_OWNER, PersistentDataType.STRING, owner.getUniqueId().toString());
        });
        l.getWorld().spawnParticle(rarity == Rarity.UNIQUE ? Particle.TOTEM_OF_UNDYING : Particle.HAPPY_VILLAGER,
                l.clone().add(0, 1, 0), rarity == Rarity.COMMON ? 6 : 20, 0.3, 0.5, 0.3, 0.1);
        owner.playSound(owner.getLocation(), rarity == Rarity.UNIQUE ? Sound.UI_TOAST_CHALLENGE_COMPLETE : Sound.ENTITY_ITEM_PICKUP,
                rarity == Rarity.UNIQUE ? 0.5f : 0.8f, rarity == Rarity.COMMON ? 0.8f : 1.2f);
        Text.send(owner, "Beute: " + Text.plain(stack.getItemMeta().itemName()) + " <dark_gray>(" + rarity.label + ", aufheben fürs Lager)");
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (item.isValid()) item.remove();
        }, despawnSeconds * 20L);
    }

    /** Aufheben eines Drops: ins Lager oder, wenn es voll ist, als Kristalle. @return true, wenn es ein Drop war */
    public boolean pickup(Player p, Item item) {
        String owner = item.getPersistentDataContainer().get(Keys.LOOT_OWNER, PersistentDataType.STRING);
        if (owner == null) return false;
        if (!owner.equals(p.getUniqueId().toString())) return true; // fremde Beute: liegen lassen
        ItemStack stack = item.getItemStack();
        Gear g = Gear.read(stack, plugin.catalog());
        if (g == null) {
            item.remove();
            return true;
        }
        Profile prof = plugin.dungeon().profile(p);
        if (prof.stashFull()) {
            int value = g.salvageValue();
            plugin.dungeon().addCrystals(p, value);
            Text.send(p, "<yellow>Lager voll:</yellow> " + Text.plain(stack.getItemMeta().itemName()) + " für <#7ff0dc>" + value + " Kristalle</#7ff0dc> zerlegt.");
        } else {
            prof.stash.add(stack);
            prof.dirty = true;
            Text.send(p, "Ins Lager gelegt: " + Text.plain(stack.getItemMeta().itemName()));
        }
        item.remove();
        p.playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_GENERIC, 0.8f, 1.2f);
        return true;
    }
}
