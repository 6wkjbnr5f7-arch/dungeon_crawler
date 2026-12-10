package de.dungeoncrawler.gear;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.logging.Logger;

/** Lädt items.yml und artifacts.yml. */
public final class Catalog {
    private final Map<String, ItemDef> items = new LinkedHashMap<>();
    private final Map<String, ConfigurationSection> artifacts = new LinkedHashMap<>();
    private String starterMelee, starterRanged, starterArmor;
    private List<String> starterArtifacts = List.of();

    public void load(YamlConfiguration itemsYml, YamlConfiguration artifactsYml, Logger log) {
        items.clear();
        artifacts.clear();
        ConfigurationSection sec = itemsYml.getConfigurationSection("items");
        if (sec != null) {
            for (String id : sec.getKeys(false)) {
                ConfigurationSection s = sec.getConfigurationSection(id);
                if (s == null) continue;
                try {
                    GearType type = GearType.valueOf(s.getString("type", "MELEE").toUpperCase());
                    Material mat = Material.matchMaterial(s.getString("material", "PAPER"));
                    if (mat == null) throw new IllegalArgumentException("Unbekanntes Material " + s.getString("material"));
                    // Papier (kollidiert mit Banknoten-Plugins) und Plattenbruchstück ("Music Disc"-Zeile
                    // im Tooltip) aus älteren items.yml auf das aktuelle Grund-Material umstellen, siehe Gear.BASE
                    if (Gear.LEGACY_BASES.contains(mat)) mat = Gear.BASE;
                    Rarity rarity = Rarity.valueOf(s.getString("rarity", "COMMON").toUpperCase());
                    Ench sig = s.isString("signature") ? Ench.parse(s.getString("signature")) : null;
                    items.put(id, new ItemDef(id, type, mat, s.getString("name", id), rarity,
                            s.getDouble("damage", 1), s.getDouble("speed", 1.6), s.getDouble("armor", 0),
                            sig, s.getString("description", ""), Math.max(0.1, s.getDouble("price-multiplier", 1)),
                            Math.max(0, s.getDouble("weight", 1)), s.getBoolean("drop-only", false)));
                } catch (Exception e) {
                    log.warning("items.yml: Eintrag '" + id + "' fehlerhaft: " + e.getMessage());
                }
            }
        }
        starterMelee = itemsYml.getString("starter.melee", "wandererklinge");
        starterRanged = itemsYml.getString("starter.ranged", "jaegerbogen");
        starterArmor = itemsYml.getString("starter.armor", "wanderjacke");
        starterArtifacts = itemsYml.getStringList("starter.artifacts");

        ConfigurationSection a = artifactsYml.getConfigurationSection("artifacts");
        if (a != null) {
            for (String id : a.getKeys(false)) artifacts.put(id, a.getConfigurationSection(id));
        }
        log.info(items.size() + " Items und " + artifacts.size() + " Artefakt-Konfigurationen geladen.");
    }

    public ItemDef get(String id) {
        return id == null ? null : items.get(id);
    }

    public Collection<ItemDef> all() {
        return items.values();
    }

    public ConfigurationSection artifact(String id) {
        ConfigurationSection s = artifacts.get(id);
        return s != null ? s : new YamlConfiguration();
    }

    public double artifactCooldown(String id) {
        return artifact(id).getDouble("cooldown", 15);
    }

    /**
     * Zufälliges Item aus den angegebenen Typen, gewichtet nach Seltenheit (Shops, Glückskiste, Geschenke,
     * Missionsbelohnungen). Beute-Waffen (drop-only) sind hier nie dabei.
     */
    public ItemDef random(Collection<GearType> types, Random rnd) {
        List<ItemDef> pool = new ArrayList<>();
        double total = 0;
        for (ItemDef d : items.values()) {
            if (types.contains(d.type()) && !d.dropOnly()) {
                pool.add(d);
                total += d.rarity().weight * d.weight();
            }
        }
        if (pool.isEmpty()) return null;
        double r = rnd.nextDouble() * total;
        for (ItemDef d : pool) {
            r -= d.rarity().weight * d.weight();
            if (r <= 0) return d;
        }
        return pool.getLast();
    }

    public String starterMelee() { return starterMelee; }
    public String starterRanged() { return starterRanged; }
    public String starterArmor() { return starterArmor; }
    public List<String> starterArtifacts() { return starterArtifacts; }
}
