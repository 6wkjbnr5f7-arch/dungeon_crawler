package de.dungeoncrawler.data;

import de.dungeoncrawler.util.Serial;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Alle Dungeon-Daten eines Spielers (wird als YAML gespeichert). */
public final class Profile {
    public static final int STASH_SIZE = 27;
    public static final int ARTIFACT_SLOTS = 3;

    public final UUID uuid;
    public long crystals;
    public int level = 1;
    public int xp;
    public int points;
    public String difficulty = "normal";
    public final Map<String, Integer> purchases = new HashMap<>();

    public ItemStack melee, ranged, armor;
    public final ItemStack[] artifacts = new ItemStack[ARTIFACT_SLOTS];
    public final List<ItemStack> stash = new ArrayList<>();
    public final Map<String, List<ItemStack>> offers = new HashMap<>();
    /** Freigeschaltete Tränke: Trank-ID -> 1 (ältere Versionen speicherten eine Anzahl, alles über 0 zählt als gekauft). */
    public final Map<String, Integer> tonics = new HashMap<>();
    /** Veraltet (bis 1.1.3 ein einzelner ausgewählter Trank); wird beim ersten Laden in den Gürtel übernommen. */
    public String selectedTonic;
    /** Trankgürtel: bis zu 3 ausgewählte Tränke (Platz 1 = Slot 7, Platz 2 = Slot 8, Platz 3 = Nebenhand). */
    public final List<String> tonicBelt = new ArrayList<>();
    /** Postfach des Geschenkladens. */
    public final List<de.dungeoncrawler.gift.Gift> gifts = new ArrayList<>();
    /** Gewähltes Geschenkpapier. */
    public String giftPaper = "rosenrot";
    /** Geschenke, die ankamen, während der Spieler offline war (Hinweis beim nächsten Login). */
    public int unseenGifts;

    /** Zuletzt eingestellter NPC-Gegner der Arena (siehe NpcSetup), leer = noch keiner. */
    public String npcSetup = "";

    /** Quests: aktuelle Auswahl, Fortschritt, abgeholte Belohnungen. */
    public final de.dungeoncrawler.quest.QuestLog quests = new de.dungeoncrawler.quest.QuestLog();

    // Vanilla-Zustand, der beim Betreten der Dungeon-Welt gesichert wird
    public boolean inDungeon;
    public ItemStack[] backupInventory;
    public double backupHealth = 20;
    public int backupFood = 20;
    public float backupSaturation = 5;
    public int backupLevel;
    public float backupExp;
    public boolean backupHealthScaled;
    public double backupHealthScale = 20;

    /** Baumodus an? Gespeichert, damit er Neuverbinden, Neustart und Reload übersteht. */
    public boolean building;

    public boolean dirty;

    public Profile(UUID uuid) {
        this.uuid = uuid;
    }

    public boolean stashFull() {
        return stash.size() >= STASH_SIZE;
    }

    public void save(YamlConfiguration y) {
        y.set("crystals", crystals);
        y.set("level", level);
        y.set("xp", xp);
        y.set("points", points);
        y.set("difficulty", difficulty);
        y.set("purchases", purchases);
        y.set("tonics", tonics.isEmpty() ? null : tonics);
        y.set("selected-tonic", selectedTonic);
        y.set("arena-npc", npcSetup.isEmpty() ? null : npcSetup);
        quests.save(y);
        y.set("gift-paper", giftPaper);
        y.set("gifts-unseen", unseenGifts > 0 ? unseenGifts : null);
        List<Map<String, Object>> giftList = new ArrayList<>();
        for (var g : gifts) giftList.add(g.toMap());
        y.set("gifts", giftList.isEmpty() ? null : giftList);
        y.set("tonic-belt", tonicBelt.isEmpty() ? null : new ArrayList<>(tonicBelt));
        y.set("gear.melee", Serial.item(melee));
        y.set("gear.ranged", Serial.item(ranged));
        y.set("gear.armor", Serial.item(armor));
        y.set("gear.artifacts", Serial.items(artifacts));
        y.set("stash", Serial.items(stash.toArray(new ItemStack[0])));
        y.set("offers", null);
        for (Map.Entry<String, List<ItemStack>> e : offers.entrySet()) {
            y.set("offers." + e.getKey(), Serial.items(e.getValue().toArray(new ItemStack[0])));
        }
        y.set("build-mode", building ? true : null);
        y.set("backup.active", inDungeon);
        y.set("backup.inventory", backupInventory == null ? null : Serial.items(backupInventory));
        y.set("backup.health", backupHealth);
        y.set("backup.food", backupFood);
        y.set("backup.saturation", backupSaturation);
        y.set("backup.level", backupLevel);
        y.set("backup.exp", backupExp);
        y.set("backup.health-scaled", backupHealthScaled);
        y.set("backup.health-scale", backupHealthScale);
    }

    public void load(YamlConfiguration y) {
        crystals = y.getLong("crystals");
        level = Math.max(1, y.getInt("level", 1));
        xp = y.getInt("xp");
        points = y.getInt("points");
        difficulty = y.getString("difficulty", "normal");
        ConfigurationSection p = y.getConfigurationSection("purchases");
        if (p != null) for (String k : p.getKeys(false)) purchases.put(k, p.getInt(k));
        ConfigurationSection t = y.getConfigurationSection("tonics");
        if (t != null) for (String k : t.getKeys(false)) if (t.getInt(k) > 0) tonics.put(k, t.getInt(k));
        selectedTonic = y.getString("selected-tonic");
        npcSetup = y.getString("arena-npc", "");
        quests.load(y);
        giftPaper = y.getString("gift-paper", "rosenrot");
        unseenGifts = y.getInt("gifts-unseen");
        for (Map<?, ?> m : y.getMapList("gifts")) {
            var g = de.dungeoncrawler.gift.Gift.fromMap(m);
            if (g != null) gifts.add(g);
        }
        for (String id : y.getStringList("tonic-belt")) if (id != null && !id.isBlank() && !tonicBelt.contains(id)) tonicBelt.add(id);
        melee = Serial.item(y.getString("gear.melee"));
        ranged = Serial.item(y.getString("gear.ranged"));
        armor = Serial.item(y.getString("gear.armor"));
        ItemStack[] arts = Serial.items(y.getStringList("gear.artifacts"), ARTIFACT_SLOTS);
        System.arraycopy(arts, 0, artifacts, 0, ARTIFACT_SLOTS);
        for (String s : y.getStringList("stash")) {
            ItemStack it = Serial.item(s);
            if (it != null) stash.add(it);
        }
        ConfigurationSection o = y.getConfigurationSection("offers");
        if (o != null) {
            for (String k : o.getKeys(false)) {
                List<ItemStack> list = new ArrayList<>();
                for (String s : o.getStringList(k)) list.add(Serial.item(s));
                offers.put(k, list);
            }
        }
        building = y.getBoolean("build-mode");
        inDungeon = y.getBoolean("backup.active");
        List<String> inv = y.getStringList("backup.inventory");
        backupInventory = inv.isEmpty() ? null : Serial.items(inv, inv.size());
        backupHealth = y.getDouble("backup.health", 20);
        backupFood = y.getInt("backup.food", 20);
        backupSaturation = (float) y.getDouble("backup.saturation", 5);
        backupLevel = y.getInt("backup.level");
        backupExp = (float) y.getDouble("backup.exp");
        backupHealthScaled = y.getBoolean("backup.health-scaled");
        backupHealthScale = y.getDouble("backup.health-scale", 20);
    }
}
