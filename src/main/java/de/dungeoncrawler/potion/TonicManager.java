package de.dungeoncrawler.potion;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.bedrock.Bedrock;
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
import org.bukkit.entity.LivingEntity;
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
    private static final NamespacedKey MOD_TONIC_ABSORB = new NamespacedKey(Keys.NS, "tonic_absorb");
    private static final NamespacedKey TONIC_ID = new NamespacedKey(Keys.NS, "tonic");
    /** Tränke, für die das Resource Pack ein eigenes Modell mitbringt (dungeon:trank_<id>). */
    private static final Set<String> PACK_MODELS = Set.of("glutsud", "windtinktur", "steinhaut", "moostrunk", "uhrwerkphiole",
            "bernsteintonikum", "blutbeerensaft", "nebeltrunk", "dornensaft");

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

    /** Plätze im Trankgürtel: Slot 7, Slot 8 und die Nebenhand (Taste F, auf Bedrock Schleichen + Ausrüstungs-Item). */
    public static final int BELT_SIZE = 3;
    private static final NamespacedKey BELT_SLOT = new NamespacedKey(Keys.NS, "tonic_slot");

    /**
     * Gürtel des Spielers (bereinigt: nur gekaufte, bekannte Tränke, höchstens 3). Profile aus 1.1.x bekommen
     * beim ersten Aufruf den bisher ausgewählten Trank und weitere gekaufte Tränke eingetragen.
     */
    public List<Tonic> belt(Profile prof) {
        prof.tonicBelt.removeIf(id -> get(id) == null || !owns(prof, id));
        if (prof.tonicBelt.isEmpty() && !prof.tonics.isEmpty() && prof.selectedTonic != null) {
            if (get(prof.selectedTonic) != null && owns(prof, prof.selectedTonic)) prof.tonicBelt.add(prof.selectedTonic);
            for (Tonic t : tonics.values()) {
                if (prof.tonicBelt.size() >= BELT_SIZE) break;
                if (owns(prof, t.id()) && !prof.tonicBelt.contains(t.id())) prof.tonicBelt.add(t.id());
            }
            prof.selectedTonic = null;
            prof.dirty = true;
        }
        while (prof.tonicBelt.size() > BELT_SIZE) prof.tonicBelt.removeLast();
        List<Tonic> out = new ArrayList<>();
        for (String id : prof.tonicBelt) out.add(get(id));
        return out;
    }

    /** Platz (0–2) eines Tranks im Gürtel oder -1. */
    public int beltPosition(Profile prof, String id) {
        belt(prof);
        return prof.tonicBelt.indexOf(id);
    }

    /** Legt einen gekauften Trank in den Gürtel bzw. nimmt ihn heraus. @return neue Position, -1 = herausgenommen, -2 = Gürtel voll */
    public int toggleBelt(Player p, Tonic t) {
        Profile prof = plugin.dungeon().profile(p);
        belt(prof);
        int pos = prof.tonicBelt.indexOf(t.id());
        int result;
        if (pos >= 0) {
            prof.tonicBelt.remove(pos);
            result = -1;
        } else if (prof.tonicBelt.size() >= BELT_SIZE) {
            return -2;
        } else {
            prof.tonicBelt.add(t.id());
            result = prof.tonicBelt.size() - 1;
        }
        prof.dirty = true;
        refreshSlot(p);
        return result;
    }

    /** Schaltet einen Trank dauerhaft frei und legt ihn in den Gürtel, falls dort Platz ist. */
    public void unlock(Player p, Tonic t) {
        Profile prof = plugin.dungeon().profile(p);
        prof.tonics.put(t.id(), 1);
        belt(prof);
        if (prof.tonicBelt.size() < BELT_SIZE && !prof.tonicBelt.contains(t.id())) prof.tonicBelt.add(t.id());
        prof.dirty = true;
        refreshSlot(p);
    }

    public void refreshSlot(Player p) {
        if (!plugin.dungeon().isActive(p)) return;
        Profile prof = plugin.dungeon().profile(p);
        List<Tonic> belt = belt(prof);
        var inv = p.getInventory();
        inv.setItem(DungeonManager.SLOT_TONIC, beltItem(p, prof, belt, 0));
        inv.setItem(DungeonManager.SLOT_TONIC2, beltItem(p, prof, belt, 1));
        inv.setItemInOffHand(beltItem(p, prof, belt, 2));
    }

    public boolean isTonic(ItemStack it) {
        return Gear.isSpecial(it, SPECIAL);
    }

    /** Gürtelplatz eines Trank-Items (aus den Item-Daten, sonst aus dem Hotbar-Slot). */
    public int beltIndex(ItemStack it, int heldSlot) {
        if (it != null && it.hasItemMeta()) {
            Integer i = it.getItemMeta().getPersistentDataContainer().get(BELT_SLOT, PersistentDataType.INTEGER);
            if (i != null) return i;
        }
        return heldSlot == DungeonManager.SLOT_TONIC2 ? 1 : 0;
    }

    // ------------------------------------------------------------ Items

    /** Anzeige-Item eines Tranks (für Gürtel und Händler). */
    public ItemStack item(Tonic t, List<String> extraLore) {
        List<String> lore = new ArrayList<>();
        lore.add(t.description());
        lore.add("<gray>Abklingzeit: <white>" + t.cooldown() + "s");
        if (extraLore != null) lore.addAll(extraLore);
        // Mit eigenem Modell aus dem Resource Pack; ohne Modell (selbst ergänzte Tränke) eine eingefärbte Flasche.
        ItemStack it = Gear.special(t.model() != null ? Gear.BASE : Material.POTION, t.model(), SPECIAL, t.name(), lore);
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

    private static String beltHint(Player p, int index) {
        if (index < 2) return "Rechtsklick zum Trinken";
        return Bedrock.isBedrock(p) ? "Zum Trinken: schleichen und das Ausrüstungs-Item benutzen" : "Taste F (Hand wechseln) zum Trinken";
    }

    /** Name eines Gürtelplatzes, passend zur Edition des Spielers. */
    public static String beltName(Player p, int index) {
        return switch (index) {
            case 0 -> "Slot 7";
            case 1 -> "Slot 8";
            default -> Bedrock.isBedrock(p) ? "Nebenhand, Schleichen + Ausrüstungs-Item" : "Nebenhand, Taste F";
        };
    }

    private ItemStack beltItem(Player p, Profile prof, List<Tonic> belt, int index) {
        if (index >= belt.size()) return null;
        Tonic t = belt.get(index);
        List<String> extra = new ArrayList<>();
        extra.add("");
        extra.add("<dark_gray>Trankgürtel, Platz " + (index + 1));
        extra.add("<dark_gray>" + beltHint(p, index));
        long spare = tonics.values().stream().filter(o -> owns(prof, o.id()) && !prof.tonicBelt.contains(o.id())).count();
        if (spare > 0 && index < 2) extra.add("<dark_gray>Schleichen + Rechtsklick: anderen Trank einsetzen");
        ItemStack it = item(t, extra);
        ItemMeta meta = it.getItemMeta();
        meta.getPersistentDataContainer().set(BELT_SLOT, PersistentDataType.INTEGER, index);
        it.setItemMeta(meta);
        return it;
    }

    // ------------------------------------------------------------ Benutzen

    /** Trinkt den Trank auf dem Gürtelplatz (0–2). Schleichen tauscht ihn gegen einen anderen gekauften Trank. */
    public void use(Player p, int index) {
        Profile prof = plugin.dungeon().profile(p);
        List<Tonic> belt = belt(prof);
        if (index < 0 || index >= belt.size()) return;
        if (p.isSneaking() && index < 2) {
            cycle(p, prof, index);
            return;
        }
        Tonic t = belt.get(index);
        NamespacedKey cdKey = cooldownKey(t);
        if (p.getCooldown(cdKey) > 0) {
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.5f, 0.6f);
            return;
        }
        apply(p, t);
        splash(p, t);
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
    }

    /** Farbige Partikel beim Trinken. */
    public static void splash(LivingEntity p, Tonic t) {
        Color c = Color.fromRGB(t.color() & 0xFFFFFF);
        p.getWorld().spawnParticle(Particle.ENTITY_EFFECT, p.getLocation().add(0, 1, 0), 20, 0.4, 0.6, 0.4, 1, c);
    }

    /** Sperre für alle anderen Tränke nach dem Trinken (Sekunden). */
    public int sharedLockSeconds() {
        return sharedLockSeconds;
    }

    /** Ersetzt den Trank auf einem Gürtelplatz durch den nächsten gekauften, der noch nicht im Gürtel steckt. */
    private void cycle(Player p, Profile prof, int index) {
        List<Tonic> spare = tonics.values().stream()
                .filter(t -> owns(prof, t.id()) && !prof.tonicBelt.contains(t.id())).toList();
        if (spare.isEmpty()) return;
        Tonic next = spare.getFirst();
        prof.tonicBelt.set(index, next.id());
        prof.dirty = true;
        p.playSound(p.getLocation(), Sound.ITEM_BOTTLE_FILL, 0.6f, 1.4f);
        de.dungeoncrawler.hud.HudTask.notice(p, ("Platz " + (index + 1) + ": " + next.name()));
        refreshSlot(p);
    }

    /** Wirkung eines Tranks auf einen Spieler oder Arena-NPC (ohne Abklingzeit). */
    public void apply(LivingEntity p, Tonic t) {
        if (t.effect() == Tonic.Effect.COOLDOWN) {
            if (!(p instanceof Player pl)) return; // Abklingzeiten eines NPCs verwaltet der NPC selbst
            Profile prof = plugin.dungeon().profile(pl);
            for (ItemStack art : prof.artifacts) {
                Gear g = Gear.read(art, plugin.catalog());
                if (g != null && g.def.type() == GearType.ARTIFACT) pl.setCooldown(Gear.cooldownKey(g.def.id()), 0);
            }
            pl.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.3f);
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
        if (t.effect() == Tonic.Effect.ABSORB) setAbsorb(p, plugin.dungeon().maxHealthOf(p) * t.strength() / 100.0);
        if (t.effect() == Tonic.Effect.STEALTH) {
            p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.INVISIBILITY,
                    t.seconds() * 20, 0, false, false, true));
            for (org.bukkit.entity.Entity e : p.getNearbyEntities(32, 16, 32)) {
                if (e instanceof org.bukkit.entity.Mob m && m.getTarget() == p && Keys.str(e, Keys.BOSS) == null) m.setTarget(null);
            }
            p.getWorld().spawnParticle(Particle.LARGE_SMOKE, p.getLocation().add(0, 1, 0), 25, 0.4, 0.7, 0.4, 0.02);
        }
    }

    // ------------------------------------------------------------ Wirkungen

    private double strength(LivingEntity p, Tonic.Effect effect) {
        EnumMap<Tonic.Effect, Active> map = active.get(p.getUniqueId());
        if (map == null) return 0;
        Active a = map.get(effect);
        return a == null || a.until < System.currentTimeMillis() ? 0 : a.strength;
    }

    /** Faktor auf ausgeteilten Schaden (1 = keine Wirkung). */
    public double damageFactor(LivingEntity p) {
        return 1 + strength(p, Tonic.Effect.DAMAGE) / 100.0;
    }

    /** Faktor auf erlittenen Schaden (1 = keine Wirkung). */
    public double defenseFactor(LivingEntity p) {
        return Math.max(0.1, 1 - strength(p, Tonic.Effect.DEFENSE) / 100.0);
    }

    /** Anteil des ausgeteilten Schadens, der als Leben zurückkommt (0 = keine Wirkung). */
    public double lifesteal(LivingEntity p) {
        return strength(p, Tonic.Effect.LIFESTEAL) / 100.0;
    }

    /** Anteil des erlittenen Schadens, der auf den Angreifer zurückgeht (0 = keine Wirkung). */
    public double thorns(LivingEntity p) {
        return strength(p, Tonic.Effect.THORNS) / 100.0;
    }

    /** Getarnt durch den Nebeltrunk? Bosse lassen sich davon nicht täuschen. */
    public boolean stealthed(LivingEntity p) {
        return strength(p, Tonic.Effect.STEALTH) > 0 || hasStealthEntry(p);
    }

    private boolean hasStealthEntry(LivingEntity p) {
        EnumMap<Tonic.Effect, Active> map = active.get(p.getUniqueId());
        if (map == null) return false;
        Active a = map.get(Tonic.Effect.STEALTH);
        return a != null && a.until >= System.currentTimeMillis();
    }

    /** Angriff beendet die Tarnung. */
    public void breakStealth(LivingEntity p) {
        EnumMap<Tonic.Effect, Active> map = active.get(p.getUniqueId());
        if (map == null || map.remove(Tonic.Effect.STEALTH) == null) return;
        p.removePotionEffect(org.bukkit.potion.PotionEffectType.INVISIBILITY);
    }

    private void tick() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, EnumMap<Tonic.Effect, Active>>> it = active.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            LivingEntity p = plugin.arena().fighter(entry.getKey());
            if (p == null || p instanceof Player pl && !plugin.dungeon().isActive(pl)) {
                if (p != null) {
                    setSpeed(p, 0);
                    setAbsorb(p, 0);
                }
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
            Active absorb = map.get(Tonic.Effect.ABSORB);
            if (absorb != null && (absorb.until < now || p.getAbsorptionAmount() <= 0)) {
                setAbsorb(p, 0);
                map.remove(Tonic.Effect.ABSORB);
            }
            map.values().removeIf(a -> a.until < now);
            if (map.isEmpty()) it.remove();
        }
    }

    private static void setAbsorb(LivingEntity p, double amount) {
        AttributeInstance inst = p.getAttribute(Attribute.MAX_ABSORPTION);
        if (inst == null) return;
        inst.removeModifier(MOD_TONIC_ABSORB);
        if (amount > 0) {
            inst.addModifier(new AttributeModifier(MOD_TONIC_ABSORB, amount, AttributeModifier.Operation.ADD_NUMBER));
            p.setAbsorptionAmount(amount);
        } else {
            p.setAbsorptionAmount(0);
        }
    }

    private static void setSpeed(LivingEntity p, double value) {
        AttributeInstance inst = p.getAttribute(Attribute.MOVEMENT_SPEED);
        if (inst == null) return;
        inst.removeModifier(MOD_TONIC_SPEED);
        if (value != 0) inst.addModifier(new AttributeModifier(MOD_TONIC_SPEED, value, AttributeModifier.Operation.ADD_SCALAR));
    }

    /** Beim Verlassen des Dungeons / Ausloggen: alle Wirkungen beenden. */
    public void cleanup(LivingEntity p) {
        EnumMap<Tonic.Effect, Active> map = active.remove(p.getUniqueId());
        setSpeed(p, 0);
        setAbsorb(p, 0);
        if (map != null && map.containsKey(Tonic.Effect.STEALTH)) p.removePotionEffect(org.bukkit.potion.PotionEffectType.INVISIBILITY);
    }
}
