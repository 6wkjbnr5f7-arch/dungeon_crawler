package de.dungeoncrawler.potion;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.core.DungeonManager;
import de.dungeoncrawler.core.Keys;
import de.dungeoncrawler.data.Profile;
import de.dungeoncrawler.gear.Gear;
import de.dungeoncrawler.gear.GearType;
import de.dungeoncrawler.util.Text;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.TooltipDisplay;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Tränke des Trank-Händlers: Definitionen aus shops.yml ("tonics"), Trankgürtel-Slot, Trinken und laufende Wirkungen.
 * Ein Trank wird einmal gekauft und ist danach dauerhaft im Gürtel. Nach dem Trinken hat er eine eigene
 * Abklingzeit (wie der Heiltrank), statt verbraucht zu werden. Der Gürtel-Slot zeigt den ausgewählten Trank.
 */
public final class TonicManager {
    public static final String SPECIAL = "tonic";
    private static final NamespacedKey MOD_TONIC_SPEED = new NamespacedKey(Keys.NS, "tonic_speed");
    private static final NamespacedKey TONIC_ID = new NamespacedKey(Keys.NS, "tonic");
    /** Tränke, für die das Resource Pack ein eigenes Modell mitbringt (dungeon:trank_<id>). */
    private static final Set<String> PACK_MODELS = Set.of("glutsud", "windtinktur", "steinhaut", "moostrunk", "uhrwerkphiole");

    private record Active(double strength, long until, double healPerTick) {}

    private final DungeonCrawler plugin;
    private final Map<String, Tonic> tonics = new LinkedHashMap<>();
    private final Map<UUID, EnumMap<Tonic.Effect, Active>> active = new HashMap<>();
    /** Kurze Sperre für alle anderen Tränke nach dem Trinken (Sekunden). */
    private int sharedLockSeconds = 3;

    public TonicManager(DungeonCrawler plugin) {
        this.plugin = plugin;
    }

    public void load(YamlConfiguration y) {
        tonics.clear();
        sharedLockSeconds = Math.max(0, y.getInt("tonic-settings.cooldown-seconds", 3));
        ConfigurationSection sec = y.getConfigurationSection("tonics");
        if (sec == null) return;
        for (String id : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(id);
            if (s == null) continue;
            try {
                Tonic.Effect effect = Tonic.Effect.valueOf(s.getString("effect", "REGEN").toUpperCase());
                String hex = s.getString("color", "#c050ff").replace("#", "");
                int seconds = Math.max(1, s.getInt("seconds", 15));
                int fallbackCd = effect.timed() ? seconds * 3 : 90;
                String model = s.getString("model", PACK_MODELS.contains(id) ? "dungeon:trank_" + id : "");
                tonics.put(id, new Tonic(id, s.getString("name", id), Integer.parseInt(hex, 16), effect,
                        s.getDouble("strength", 25), seconds, Math.max(0, s.getInt("price", 120)),
                        Math.max(1, s.getInt("cooldown", fallbackCd)), model == null || model.isBlank() ? null : model));
            } catch (Exception e) {
                plugin.getLogger().warning("shops.yml: Trank '" + id + "' fehlerhaft: " + e.getMessage());
            }
        }
    }

    public void start() {
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 10L, 10L);
    }

    public Collection<Tonic> all() {
        return tonics.values();
    }

    public Tonic get(String id) {
        return id == null ? null : tonics.get(id);
    }

    /** Abklingzeit-Gruppe eines Tranks (jeder Trank hat seine eigene). */
    public static NamespacedKey cooldownKey(Tonic t) {
        return Gear.cooldownKey("tonic_" + t.id());
    }

    // ------------------------------------------------------------ Bestand

    /** Besitzt der Spieler den Trank? (Profile älterer Versionen speichern eine Anzahl, alles über 0 zählt.) */
    public boolean owns(Profile prof, String id) {
        return prof.tonics.getOrDefault(id, 0) > 0;
    }

    /** Ausgewählter Trank, oder der erste vorhandene, falls die Auswahl leer ist. */
    public Tonic selected(Profile prof) {
        Tonic sel = get(prof.selectedTonic);
        if (sel != null && owns(prof, sel.id())) return sel;
        for (Tonic t : tonics.values()) {
            if (owns(prof, t.id())) {
                prof.selectedTonic = t.id();
                return t;
            }
        }
        return null;
    }

    /** Schaltet einen Trank dauerhaft frei und wählt ihn im Gürtel aus. */
    public void unlock(Player p, Tonic t) {
        Profile prof = plugin.dungeon().profile(p);
        prof.tonics.put(t.id(), 1);
        prof.selectedTonic = t.id();
        prof.dirty = true;
        refreshSlot(p);
    }

    public void refreshSlot(Player p) {
        if (!plugin.dungeon().isActive(p)) return;
        p.getInventory().setItem(DungeonManager.SLOT_TONIC, beltItem(plugin.dungeon().profile(p)));
    }

    // ------------------------------------------------------------ Items

    /** Anzeige-Item eines Tranks (für Gürtel und Händler). */
    public ItemStack item(Tonic t, List<String> extraLore) {
        List<String> lore = new ArrayList<>();
        lore.add(t.description());
        lore.add("<gray>Abklingzeit: <white>" + t.cooldown() + "s");
        if (extraLore != null) lore.addAll(extraLore);
        // Mit eigenem Modell aus dem Resource Pack; ohne Modell (selbst ergänzte Tränke) eine eingefärbte Flasche.
        ItemStack it = Gear.special(t.model() != null ? Material.PAPER : Material.POTION, t.model(), SPECIAL, t.name(), lore);
        ItemMeta meta = it.getItemMeta();
        if (meta instanceof PotionMeta pm) pm.setColor(Color.fromRGB(t.color() & 0xFFFFFF));
        meta.setMaxStackSize(1);
        meta.getPersistentDataContainer().set(TONIC_ID, PersistentDataType.STRING, t.id());
        var cd = meta.getUseCooldown();
        cd.setCooldownSeconds(t.cooldown());
        cd.setCooldownGroup(cooldownKey(t));
        meta.setUseCooldown(cd);
        it.setItemMeta(meta);
        it.unsetData(DataComponentTypes.CONSUMABLE); // nicht wie ein normaler Trank trinkbar
        it.setData(DataComponentTypes.TOOLTIP_DISPLAY, TooltipDisplay.tooltipDisplay()
                .addHiddenComponents(DataComponentTypes.POTION_CONTENTS, DataComponentTypes.ATTRIBUTE_MODIFIERS).build());
        return it;
    }

    private ItemStack beltItem(Profile prof) {
        Tonic t = selected(prof);
        if (t == null) return null;
        List<String> extra = new ArrayList<>();
        extra.add("");
        long kinds = tonics.values().stream().filter(o -> owns(prof, o.id())).count();
        extra.add("<dark_gray>Rechtsklick zum Trinken");
        if (kinds > 1) extra.add("<dark_gray>Schleichen + Rechtsklick: nächster Trank");
        return item(t, extra);
    }

    // ------------------------------------------------------------ Benutzen

    public void use(Player p) {
        Profile prof = plugin.dungeon().profile(p);
        if (p.isSneaking()) {
            cycle(p, prof);
            return;
        }
        Tonic t = selected(prof);
        if (t == null) return;
        NamespacedKey cdKey = cooldownKey(t);
        if (p.getCooldown(cdKey) > 0) {
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.5f, 0.6f);
            return;
        }
        apply(p, t);
        p.setCooldown(cdKey, t.cooldown() * 20);
        // Kurze gemeinsame Sperre, damit nicht alle Tränke im selben Moment getrunken werden
        if (sharedLockSeconds > 0) {
            for (Tonic o : tonics.values()) {
                if (o == t || !owns(prof, o.id())) continue;
                NamespacedKey k = cooldownKey(o);
                if (p.getCooldown(k) < sharedLockSeconds * 20) p.setCooldown(k, sharedLockSeconds * 20);
            }
        }
        p.playSound(p.getLocation(), Sound.ENTITY_GENERIC_DRINK, 1f, 1.1f);
        Color c = Color.fromRGB(t.color() & 0xFFFFFF);
        p.getWorld().spawnParticle(Particle.ENTITY_EFFECT, p.getLocation().add(0, 1, 0), 20, 0.4, 0.6, 0.4, 1, c);
        refreshSlot(p);
    }

    private void cycle(Player p, Profile prof) {
        List<Tonic> owned = tonics.values().stream().filter(t -> owns(prof, t.id())).toList();
        if (owned.size() < 2) return;
        Tonic cur = selected(prof);
        int idx = cur == null ? -1 : owned.indexOf(cur);
        Tonic next = owned.get((idx + 1) % owned.size());
        prof.selectedTonic = next.id();
        prof.dirty = true;
        p.playSound(p.getLocation(), Sound.ITEM_BOTTLE_FILL, 0.6f, 1.4f);
        p.sendActionBar(Text.mm("Trank: " + next.name()));
        refreshSlot(p);
    }

    private void apply(Player p, Tonic t) {
        if (t.effect() == Tonic.Effect.COOLDOWN) {
            Profile prof = plugin.dungeon().profile(p);
            for (ItemStack art : prof.artifacts) {
                Gear g = Gear.read(art, plugin.catalog());
                if (g != null && g.def.type() == GearType.ARTIFACT) p.setCooldown(Gear.cooldownKey(g.def.id()), 0);
            }
            p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.3f);
            return;
        }
        long until = System.currentTimeMillis() + t.seconds() * 1000L;
        double healPerTick = 0;
        if (t.effect() == Tonic.Effect.REGEN) {
            // Tick alle 10 Server-Ticks = 2 pro Sekunde
            healPerTick = plugin.dungeon().maxHealthOf(p) * t.strength() / 100.0 / (t.seconds() * 2.0);
        }
        active.computeIfAbsent(p.getUniqueId(), k -> new EnumMap<>(Tonic.Effect.class))
                .put(t.effect(), new Active(t.strength(), until, healPerTick));
        if (t.effect() == Tonic.Effect.SPEED) setSpeed(p, t.strength() / 100.0);
    }

    // ------------------------------------------------------------ Wirkungen

    private double strength(Player p, Tonic.Effect effect) {
        EnumMap<Tonic.Effect, Active> map = active.get(p.getUniqueId());
        if (map == null) return 0;
        Active a = map.get(effect);
        return a == null || a.until < System.currentTimeMillis() ? 0 : a.strength;
    }

    /** Faktor auf ausgeteilten Schaden (1 = keine Wirkung). */
    public double damageFactor(Player p) {
        return 1 + strength(p, Tonic.Effect.DAMAGE) / 100.0;
    }

    /** Faktor auf erlittenen Schaden (1 = keine Wirkung). */
    public double defenseFactor(Player p) {
        return Math.max(0.1, 1 - strength(p, Tonic.Effect.DEFENSE) / 100.0);
    }

    private void tick() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, EnumMap<Tonic.Effect, Active>>> it = active.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            Player p = Bukkit.getPlayer(entry.getKey());
            if (p == null || !plugin.dungeon().isActive(p)) {
                if (p != null) setSpeed(p, 0);
                it.remove();
                continue;
            }
            var map = entry.getValue();
            Active regen = map.get(Tonic.Effect.REGEN);
            if (regen != null && regen.until >= now && !p.isDead()) {
                double max = plugin.dungeon().maxHealthOf(p);
                p.setHealth(Math.min(max, p.getHealth() + regen.healPerTick));
            }
            Active speed = map.get(Tonic.Effect.SPEED);
            if (speed != null && speed.until < now) setSpeed(p, 0);
            map.values().removeIf(a -> a.until < now);
            if (map.isEmpty()) it.remove();
        }
    }

    private static void setSpeed(Player p, double value) {
        AttributeInstance inst = p.getAttribute(Attribute.MOVEMENT_SPEED);
        if (inst == null) return;
        inst.removeModifier(MOD_TONIC_SPEED);
        if (value != 0) inst.addModifier(new AttributeModifier(MOD_TONIC_SPEED, value, AttributeModifier.Operation.ADD_SCALAR));
    }

    /** Beim Verlassen des Dungeons / Ausloggen: alle Wirkungen beenden. */
    public void cleanup(Player p) {
        active.remove(p.getUniqueId());
        setSpeed(p, 0);
    }
}
