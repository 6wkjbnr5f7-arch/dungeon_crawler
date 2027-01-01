package de.dungeoncrawler.arena;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.ability.Totem;
import de.dungeoncrawler.data.Profile;
import de.dungeoncrawler.gear.Catalog;
import de.dungeoncrawler.gear.Ench;
import de.dungeoncrawler.gear.Gear;
import de.dungeoncrawler.gear.GearType;
import de.dungeoncrawler.gear.ItemDef;
import de.dungeoncrawler.gear.Rarity;
import de.dungeoncrawler.potion.Tonic;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Vom Spieler eingestellter NPC-Gegner: Können und Ausrüstung. Wird als eine Textzeile im Spielerprofil gespeichert. */
public final class NpcSetup {
    public static final int MAX_POWER = 200;

    /** Fertige Ausrüstungen; {@code power} ist der Abstand zur Stärke der eigenen Ausrüstung. */
    public enum Preset {
        EINFACH("Einfach", -4, 0, 1, 1, Rarity.COMMON),
        SOLIDE("Solide", 0, 1, 2, 2, Rarity.RARE),
        STARK("Stark", 3, 2, 3, 3, Rarity.RARE, Rarity.UNIQUE),
        MEISTERHAFT("Meisterhaft", 6, 3, 3, 3, Rarity.UNIQUE);

        public final String label;
        public final int power, enchant;
        final int artifacts, tonics;
        final List<Rarity> rarities;

        Preset(String label, int power, int enchant, int artifacts, int tonics, Rarity... rarities) {
            this.label = label;
            this.power = power;
            this.enchant = enchant;
            this.artifacts = artifacts;
            this.tonics = tonics;
            this.rarities = List.of(rarities);
        }
    }

    public NpcSkill skill = NpcSkill.GEUEBT;
    /** Genau die eigene Ausrüstung samt Stärke und Verzauberungen; dann gelten die übrigen Felder nicht. */
    public boolean mirror;
    /** Stärke aller Teile und Stufe aller Verzauberungen (0-3). */
    public int power = 1, enchant;
    /** IDs der Teile, leer = Platz bleibt frei. */
    public String melee = "", ranged = "", armor = "";
    public final String[] artifacts = {"", "", ""};
    public final String[] tonics = {"", "", ""};

    // ------------------------------------------------------------ Speichern

    /** Einstellung aus dem Profil; ohne gespeicherte eine einfache, passend zur Stärke des Spielers. */
    public static NpcSetup load(DungeonCrawler plugin, Profile prof) {
        NpcSetup s = parse(prof.npcSetup);
        if (s == null) {
            s = new NpcSetup();
            s.apply(plugin, prof, Preset.EINFACH);
        }
        s.dropUnknown(plugin);
        return s;
    }

    private static NpcSetup parse(String line) {
        NpcSetup s = new NpcSetup();
        String[] f = line.split(";", -1);
        if (f.length != 9) return null;
        try {
            s.skill = NpcSkill.at(Integer.parseInt(f[0]));
            s.mirror = Boolean.parseBoolean(f[1]);
            s.power = Math.clamp(Integer.parseInt(f[2]), 1, MAX_POWER);
            s.enchant = Math.clamp(Integer.parseInt(f[3]), 0, Ench.MAX_LEVEL);
        } catch (NumberFormatException e) {
            return null;
        }
        s.melee = f[4];
        s.ranged = f[5];
        s.armor = f[6];
        fill(s.artifacts, f[7]);
        fill(s.tonics, f[8]);
        return s;
    }

    private String line() {
        return String.join(";", String.valueOf(skill.ordinal()), String.valueOf(mirror), String.valueOf(power),
                String.valueOf(enchant), melee, ranged, armor, String.join(",", artifacts), String.join(",", tonics));
    }

    public NpcSetup copy() {
        return parse(line());
    }

    public void save(Profile prof) {
        prof.npcSetup = line();
        prof.dirty = true;
    }

    private static void fill(String[] slots, String text) {
        String[] parts = text.split(",", -1);
        for (int i = 0; i < slots.length; i++) slots[i] = i < parts.length ? parts[i] : "";
    }

    /** Teile, die es in items.yml bzw. shops.yml nicht mehr gibt, bleiben leer. */
    private void dropUnknown(DungeonCrawler plugin) {
        Catalog c = plugin.catalog();
        if (!isType(c, melee, GearType.MELEE)) melee = "";
        if (!isType(c, ranged, GearType.RANGED)) ranged = "";
        if (!isType(c, armor, GearType.ARMOR)) armor = "";
        for (int i = 0; i < artifacts.length; i++) if (!isType(c, artifacts[i], GearType.ARTIFACT)) artifacts[i] = "";
        for (int i = 0; i < tonics.length; i++) if (plugin.tonics().get(tonics[i]) == null) tonics[i] = "";
    }

    private static boolean isType(Catalog c, String id, GearType type) {
        ItemDef d = c.get(id);
        return d != null && d.type() == type;
    }

    // ------------------------------------------------------------ Auswahl

    /** Teile zur Auswahl. Das Totem fehlt: es rettet nur Spieler. */
    public static List<ItemDef> choices(Catalog c, GearType type) {
        return c.all().stream().filter(d -> d.type() == type && !Totem.ID.equals(d.id())).toList();
    }

    /** Fertige Ausrüstung würfeln, in der Stärke passend zu der des Spielers. */
    public void apply(DungeonCrawler plugin, Profile prof, Preset p) {
        mirror = false;
        power = Math.clamp(ownPower(plugin, prof) + p.power, 1, MAX_POWER);
        enchant = p.enchant;
        Random rnd = new Random();
        melee = pick(plugin.catalog(), GearType.MELEE, p, 1, rnd).getFirst();
        ranged = pick(plugin.catalog(), GearType.RANGED, p, 1, rnd).getFirst();
        armor = pick(plugin.catalog(), GearType.ARMOR, p, 1, rnd).getFirst();
        List<String> arts = pick(plugin.catalog(), GearType.ARTIFACT, p, p.artifacts, rnd);
        for (int i = 0; i < artifacts.length; i++) artifacts[i] = i < arts.size() ? arts.get(i) : "";
        List<String> ids = new ArrayList<>(plugin.tonics().all().stream().map(Tonic::id).toList());
        Collections.shuffle(ids, rnd);
        for (int i = 0; i < tonics.length; i++) tonics[i] = i < Math.min(p.tonics, ids.size()) ? ids.get(i) : "";
    }

    /** Verschiedene Teile der passenden Seltenheit; mindestens ein Eintrag, notfalls leer. */
    private static List<String> pick(Catalog c, GearType type, Preset p, int count, Random rnd) {
        List<String> ids = new ArrayList<>();
        for (ItemDef d : choices(c, type)) if (p.rarities.contains(d.rarity())) ids.add(d.id());
        if (ids.size() < count) for (ItemDef d : choices(c, type)) if (!ids.contains(d.id())) ids.add(d.id());
        Collections.shuffle(ids, rnd);
        if (ids.isEmpty()) return List.of("");
        return ids.subList(0, Math.min(count, ids.size()));
    }

    /** Übernimmt die eigene Ausrüstung als Ausgangspunkt, um einzelne Plätze zu ändern. */
    public void unmirror(DungeonCrawler plugin, Profile prof) {
        if (!mirror) return;
        mirror = false;
        power = ownPower(plugin, prof);
        melee = id(plugin, prof.melee);
        ranged = id(plugin, prof.ranged);
        armor = id(plugin, prof.armor);
        int level = 0;
        for (ItemStack it : new ItemStack[]{prof.melee, prof.ranged, prof.armor}) {
            Gear g = Gear.read(it, plugin.catalog());
            if (g != null) for (int l : g.enchants.values()) level = Math.max(level, l);
        }
        enchant = Math.min(level, Ench.MAX_LEVEL);
        for (int i = 0; i < artifacts.length; i++) {
            String id = id(plugin, prof.artifacts[i]);
            artifacts[i] = Totem.ID.equals(id) ? "" : id;
        }
        List<Tonic> belt = plugin.tonics().belt(prof);
        for (int i = 0; i < tonics.length; i++) tonics[i] = i < belt.size() ? belt.get(i).id() : "";
    }

    private static String id(DungeonCrawler plugin, ItemStack it) {
        Gear g = Gear.read(it, plugin.catalog());
        return g == null ? "" : g.def.id();
    }

    /** Durchschnittliche Stärke der angelegten Waffen und Rüstung. */
    public static int ownPower(DungeonCrawler plugin, Profile prof) {
        int sum = 0, n = 0;
        for (ItemStack it : new ItemStack[]{prof.melee, prof.ranged, prof.armor}) {
            Gear g = Gear.read(it, plugin.catalog());
            if (g == null) continue;
            sum += g.power;
            n++;
        }
        return n == 0 ? 1 : Math.max(1, Math.round(sum / (float) n));
    }

    // ------------------------------------------------------------ Ergebnis

    /** Fertige Ausrüstung des NPCs; leere Plätze sind null bzw. fehlen in den Listen. */
    public record Kit(Gear melee, Gear ranged, Gear armor, List<Gear> artifacts, List<Tonic> tonics) {}

    public Kit kit(DungeonCrawler plugin, Profile prof) {
        Catalog c = plugin.catalog();
        List<Gear> arts = new ArrayList<>();
        if (mirror) {
            for (ItemStack it : prof.artifacts) {
                Gear g = Gear.read(it, c);
                if (g != null && !Totem.ID.equals(g.def.id())) arts.add(g);
            }
            return new Kit(Gear.read(prof.melee, c), Gear.read(prof.ranged, c), Gear.read(prof.armor, c), arts, plugin.tonics().belt(prof));
        }
        for (String id : artifacts) {
            Gear g = gear(c, id);
            if (g != null) arts.add(g);
        }
        List<Tonic> belt = Arrays.stream(tonics).map(plugin.tonics()::get).filter(java.util.Objects::nonNull).toList();
        return new Kit(gear(c, melee), gear(c, ranged), gear(c, armor), arts, belt);
    }

    /** Teil mit der eingestellten Stärke, alle Verzauberungen auf der eingestellten Stufe. */
    public Gear gear(Catalog c, String id) {
        ItemDef d = c.get(id);
        if (d == null) return null;
        Gear g = Gear.roll(d, power, new Random(id.hashCode())); // immer dieselben Verzauberungen: Menü und Kampf stimmen überein
        g.enchants.replaceAll((e, l) -> Math.max(l, enchant));
        return g;
    }

    /**
     * Wie stark der NPC im Vergleich zum Spieler ist (1 = gleich gute, vollständige Ausrüstung bei mittlerem Können).
     * Daran bemisst sich die Belohnung, damit sich ein absichtlich schwacher Gegner nicht lohnt.
     */
    public double challenge(DungeonCrawler plugin, Profile prof) {
        Kit k = kit(plugin, prof);
        double complete = (k.melee != null || k.ranged != null ? 0.4 : 0) + (k.armor != null ? 0.3 : 0)
                + 0.2 * Math.min(1, k.artifacts.size() / 3.0) + 0.1 * Math.min(1, k.tonics.size() / 3.0);
        double gear = mirror ? 1 : Math.clamp(power / (double) ownPower(plugin, prof), 0.2, 1.25);
        return skill.reward * gear * complete;
    }
}
