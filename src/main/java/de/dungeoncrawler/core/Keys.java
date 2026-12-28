package de.dungeoncrawler.core;

import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataHolder;
import org.bukkit.persistence.PersistentDataType;

/** Schlüssel für gespeicherte Daten an Items und Entities. */
public final class Keys {
    public static final String NS = "dungeoncrawler";

    // Items
    public static final NamespacedKey ITEM_ID = k("item");
    public static final NamespacedKey POWER = k("power");
    public static final NamespacedKey ENCHANTS = k("enchants");
    public static final NamespacedKey SPENT = k("spent");
    public static final NamespacedKey UID = k("uid");
    public static final NamespacedKey SPECIAL = k("special");
    public static final NamespacedKey CRYSTAL = k("crystal");

    // Entities
    public static final NamespacedKey SHOP = k("shop");
    public static final NamespacedKey RUN = k("run");
    public static final NamespacedKey DMG_MULT = k("dmg_mult");
    public static final NamespacedKey ARROW_MULT = k("arrow_mult");
    public static final NamespacedKey ARROW_FROST = k("arrow_frost");
    /** Sprengpfeil: Schaden der Explosion beim Einschlag (nur gesetzt, wenn der Zufall getroffen hat). */
    public static final NamespacedKey ARROW_BLAST = k("arrow_blast");
    /** Abpraller: Anzahl weiterer Ziele. */
    public static final NamespacedKey ARROW_BOUNCE = k("arrow_bounce");
    public static final NamespacedKey SUMMON = k("summon");
    public static final NamespacedKey BOSS = k("boss");
    public static final NamespacedKey CUSTOM = k("custom");
    public static final NamespacedKey SUMMONER = k("summoner");
    public static final NamespacedKey NOLOOT = k("noloot");
    public static final NamespacedKey LOOT_MULT = k("loot_mult");
    /** Waffen-Drop: UUID des Spielers, der ihn aufheben darf. */
    public static final NamespacedKey LOOT_OWNER = k("loot_owner");
    /** Lebensleiste (Text-Display) über einem Mob oder Spieler. */
    public static final NamespacedKey HEALTHBAR = k("healthbar");
    /** Deko-Displays eines Händlers: UUID des Händler-Villagers. */
    public static final NamespacedKey SHOP_DECO = k("shop_deco");
    /** Vom Artefakt erzeugte Block-Displays (werden nach Ablauf entfernt). */
    public static final NamespacedKey FX = k("fx");

    /** Unsichtbarer Stellvertreter eines Block-Displays für Bedrock-Spieler. */
    public static final NamespacedKey BEDROCK = k("bedrock");

    // Attribut-Modifikatoren
    public static final NamespacedKey MOD_HEALTH = k("max_health");
    public static final NamespacedKey MOD_SPEED = k("move_speed");
    public static final NamespacedKey MOD_DAMAGE = k("gear_damage");
    public static final NamespacedKey MOD_ATTACK_SPEED = k("gear_attack_speed");
    public static final NamespacedKey MOD_ARMOR = k("gear_armor");
    public static final NamespacedKey MOD_MOB_HEALTH = k("mob_health");

    private Keys() {}

    private static NamespacedKey k(String key) {
        return new NamespacedKey(NS, key);
    }

    public static String str(PersistentDataHolder h, NamespacedKey key) {
        if (h == null) return null;
        return h.getPersistentDataContainer().get(key, PersistentDataType.STRING);
    }

    public static int integer(PersistentDataContainer c, NamespacedKey key, int def) {
        Integer v = c.get(key, PersistentDataType.INTEGER);
        return v == null ? def : v;
    }

    public static double dbl(PersistentDataHolder h, NamespacedKey key, double def) {
        Double v = h.getPersistentDataContainer().get(key, PersistentDataType.DOUBLE);
        return v == null ? def : v;
    }
}
