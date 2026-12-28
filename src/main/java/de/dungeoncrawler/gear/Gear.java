package de.dungeoncrawler.gear;

import de.dungeoncrawler.bedrock.Bedrock;
import de.dungeoncrawler.core.Keys;
import de.dungeoncrawler.util.Text;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.UseCooldownComponent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Ein konkretes Ausrüstungsteil: Definition + Stärke + Verzauberungen.
 * Alle Werte stehen im PersistentDataContainer des Items, das Aussehen kommt aus dem Resource Pack.
 */
public final class Gear {
    public static final String MODEL_NS = "dungeon";
    /**
     * Grund-Material für alle Items, deren Aussehen allein aus dem Resource Pack kommt (Heiltrank, Tränke,
     * Artefakte, Menü, Kristalle). Bewusst kein Papier: Banknoten- und Scheck-Plugins (z. B. auf Vault-Basis)
     * reagieren auf Rechtsklicks mit Papier und melden dann "This note could not be validated".
     * Das Material hat keine eigene Rechtsklick-Wirkung und ist nur Träger für das Item-Modell.
     * Bewusst auch kein Plattenbruchstück mehr (bis 1.3.0): das zeigt eine fest eingebaute Tooltip-Zeile
     * ("Music Disc - 5"), die sich nicht per Item-Flag oder Tooltip-Komponente ausblenden lässt.
     * Echo-Splitter haben keine Zusatzzeile, keine Rechtsklick-Wirkung und kein 2x2-Rezept.
     */
    public static final Material BASE = Material.ECHO_SHARD;
    /** Frühere Grund-Materialien; Einträge in alten items.yml werden beim Laden auf {@link #BASE} umgestellt. */
    public static final java.util.Set<Material> LEGACY_BASES = java.util.EnumSet.of(Material.PAPER, Material.DISC_FRAGMENT_5);

    public final ItemDef def;
    public final int power;
    /** Verzauberungs-Optionen mit Stufe (0 = noch nicht freigeschaltet). */
    public final LinkedHashMap<Ench, Integer> enchants;
    public int spent;
    public final String uid;

    public Gear(ItemDef def, int power, LinkedHashMap<Ench, Integer> enchants, int spent, String uid) {
        this.def = def;
        this.power = Math.max(1, power);
        this.enchants = enchants;
        this.spent = spent;
        this.uid = uid;
    }

    // ------------------------------------------------------------ Erzeugen / Lesen

    public static Gear roll(ItemDef def, int power, Random rnd) {
        LinkedHashMap<Ench, Integer> map = new LinkedHashMap<>();
        if (def.type() != GearType.ARTIFACT) {
            List<Ench> options = new ArrayList<>();
            for (Ench e : Ench.values()) if (e.type == def.type() && e != def.signature()) options.add(e);
            Collections.shuffle(options, rnd);
            int slots = def.rarity().enchantSlots;
            if (def.signature() != null) {
                map.put(def.signature(), 1);
                slots--;
            }
            for (int i = 0; i < Math.min(slots, options.size()); i++) map.put(options.get(i), 0);
        }
        return new Gear(def, power, map, 0, UUID.randomUUID().toString());
    }

    public static Gear read(ItemStack stack, Catalog catalog) {
        if (stack == null || !stack.hasItemMeta()) return null;
        PersistentDataContainer pdc = stack.getItemMeta().getPersistentDataContainer();
        String id = pdc.get(Keys.ITEM_ID, PersistentDataType.STRING);
        ItemDef def = catalog.get(id);
        if (def == null) return null;
        LinkedHashMap<Ench, Integer> map = new LinkedHashMap<>();
        String enc = pdc.get(Keys.ENCHANTS, PersistentDataType.STRING);
        if (enc != null && !enc.isEmpty()) {
            for (String part : enc.split(";")) {
                String[] kv = part.split(":");
                Ench e = Ench.parse(kv[0]);
                if (e != null) map.put(e, kv.length > 1 ? parseInt(kv[1]) : 0);
            }
        }
        String uid = pdc.get(Keys.UID, PersistentDataType.STRING);
        return new Gear(def, Keys.integer(pdc, Keys.POWER, 1), map, Keys.integer(pdc, Keys.SPENT, 0),
                uid == null ? UUID.randomUUID().toString() : uid);
    }

    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public int level(Ench e) {
        return enchants.getOrDefault(e, 0);
    }

    // ------------------------------------------------------------ Werte

    public double powerMult() {
        return 1.0 + (power - 1) * 0.05;
    }

    /** Nahkampf: Schaden pro Treffer. Fernkampf: Schadensfaktor. */
    public double damage() {
        return def.damage() * powerMult();
    }

    public double armorPercent() {
        return Math.min(75, def.armor() + power * 0.3);
    }

    public int basePrice(int shopBase) {
        return (int) Math.round(shopBase * def.rarity().priceFactor * def.priceMult() * (1 + power * 0.02));
    }

    public int salvageValue() {
        return Math.max(3, (int) Math.round(basePrice(40) * 0.25));
    }

    // ------------------------------------------------------------ Item bauen

    public ItemStack toItem(Catalog catalog) {
        ItemStack stack = new ItemStack(def.material());
        ItemMeta meta = stack.getItemMeta();
        meta.setItemModel(new NamespacedKey(MODEL_NS, def.id()));
        meta.itemName(Text.item(def.rarity().color + def.name()));
        meta.lore(Text.lore(loreLines(catalog)));
        meta.setUnbreakable(true);
        meta.setMaxStackSize(1);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE, ItemFlag.HIDE_ENCHANTS,
                ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        if (def.rarity() == Rarity.UNIQUE) meta.setEnchantmentGlintOverride(true);

        switch (def.type()) {
            case MELEE -> {
                meta.addAttributeModifier(Attribute.ATTACK_DAMAGE, new AttributeModifier(Keys.MOD_DAMAGE,
                        def.damage() - 1.0, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
                meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(Keys.MOD_ATTACK_SPEED,
                        def.speed() - 4.0, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
            }
            case ARMOR -> {
                // ersetzt die Vanilla-Rüstungspunkte; die Reduktion berechnet das Plugin
                meta.addAttributeModifier(Attribute.ARMOR, new AttributeModifier(Keys.MOD_ARMOR, 0,
                        AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.CHEST));
                // Getragenes Aussehen aus dem Pack (assets/dungeon/equipment/<id>.json)
                equip(meta, def.id(), org.bukkit.inventory.EquipmentSlot.CHEST);
            }
            case ARTIFACT -> {
                UseCooldownComponent cd = meta.getUseCooldown();
                cd.setCooldownSeconds((float) catalog.artifactCooldown(def.id()));
                cd.setCooldownGroup(cooldownKey(def.id()));
                meta.setUseCooldown(cd);
            }
            default -> {}
        }

        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(Keys.ITEM_ID, PersistentDataType.STRING, def.id());
        pdc.set(Keys.POWER, PersistentDataType.INTEGER, power);
        pdc.set(Keys.SPENT, PersistentDataType.INTEGER, spent);
        pdc.set(Keys.UID, PersistentDataType.STRING, uid);
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Ench, Integer> e : enchants.entrySet()) {
            if (!sb.isEmpty()) sb.append(';');
            sb.append(e.getKey().name()).append(':').append(e.getValue());
        }
        pdc.set(Keys.ENCHANTS, PersistentDataType.STRING, sb.toString());
        stack.setItemMeta(meta);
        return stack;
    }

    /** Setzt das Equipment-Aussehen aus dem Resource Pack (assets/dungeon/equipment/<id>.json). */
    private static void equip(ItemMeta meta, String armorId, org.bukkit.inventory.EquipmentSlot slot) {
        var eq = meta.getEquippable();
        eq.setSlot(slot);
        eq.setModel(new NamespacedKey(MODEL_NS, armorId));
        eq.setSwappable(false);
        eq.setDispensable(false);
        eq.setEquipOnInteract(false);
        eq.setDamageOnHurt(false);
        meta.setEquippable(eq);
    }

    /**
     * Helm, Hose oder Stiefel passend zur getragenen Rüstung. Reine Anzeige: keine Werte, kein Lager-Item,
     * wird bei jedem Ausrüsten neu erzeugt (die Schadensreduktion steckt allein im Brustteil).
     */
    public static ItemStack armorPiece(ItemDef def, org.bukkit.inventory.EquipmentSlot slot) {
        ItemStack stack = new ItemStack(BASE);
        ItemMeta meta = stack.getItemMeta();
        // Eigenes Modell je Teil: Bedrock leitet auch das getragene Aussehen vom Item ab
        String model = def.id() + "_" + switch (slot) {
            case HEAD -> "helm";
            case LEGS -> "beinschutz";
            default -> "stiefel";
        };
        meta.setItemModel(new NamespacedKey(MODEL_NS, Bedrock.hasModel(model) ? model : def.id()));
        String part = switch (slot) {
            case HEAD -> "Helm";
            case LEGS -> "Beinschutz";
            case FEET -> "Stiefel";
            default -> "Teil";
        };
        meta.itemName(Text.item(def.rarity().color + def.name() + " – " + part));
        meta.lore(Text.lore(List.of("<dark_gray>Gehört zum Set " + def.name() + ".", "<dark_gray>Nur Aussehen, Werte stecken im Brustteil.")));
        meta.setMaxStackSize(1);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        equip(meta, def.id(), slot);
        meta.getPersistentDataContainer().set(Keys.SPECIAL, PersistentDataType.STRING, "armor_piece");
        stack.setItemMeta(meta);
        return stack;
    }

    public static NamespacedKey cooldownKey(String artifactId) {
        return new NamespacedKey(MODEL_NS, "cd_" + artifactId);
    }

    public List<String> loreLines(Catalog catalog) {
        List<String> l = new ArrayList<>();
        l.add("<dark_gray>" + def.rarity().label + " · " + def.type().label);
        l.add("<gray>Stärke: <yellow>" + power);
        switch (def.type()) {
            case MELEE -> {
                l.add(String.format(java.util.Locale.GERMANY, "<gray>Schaden: <white>%.1f", damage()));
                l.add(String.format(java.util.Locale.GERMANY, "<gray>Tempo: <white>%.1f/s", def.speed()));
            }
            case RANGED -> l.add(String.format(java.util.Locale.GERMANY, "<gray>Schaden: <white>x%.2f", damage()));
            case ARMOR -> l.add(String.format(java.util.Locale.GERMANY, "<gray>Schadensreduktion: <white>%.0f%%", armorPercent()));
            case ARTIFACT -> {
                l.add(String.format(java.util.Locale.GERMANY, "<gray>Abklingzeit: <white>%.0fs", catalog.artifactCooldown(def.id())));
                l.add(String.format(java.util.Locale.GERMANY, "<gray>Wirkung: <white>x%.2f", powerMult()));
            }
        }
        if (!enchants.isEmpty()) {
            l.add("");
            for (Map.Entry<Ench, Integer> e : enchants.entrySet()) {
                int lvl = e.getValue();
                String pips = "<aqua>" + "◆".repeat(lvl) + "<dark_gray>" + "◇".repeat(Ench.MAX_LEVEL - lvl);
                if (lvl > 0) {
                    l.add("<aqua>" + e.getKey().label + " " + Text.roman(lvl) + " " + pips);
                    l.add("  <dark_aqua>" + e.getKey().describe(lvl));
                } else {
                    l.add("<dark_gray>" + e.getKey().label + " " + pips);
                }
            }
        }
        if (def.description() != null && !def.description().isEmpty()) {
            l.add("");
            l.add("<dark_gray><i>" + def.description());
        }
        if (def.dropOnly()) l.add("<#c58cff>Beute – nur von Spezialgegnern und Bossen");
        return l;
    }

    // ------------------------------------------------------------ Sonder-Items

    public static boolean isSpecial(ItemStack stack, String kind) {
        if (stack == null || !stack.hasItemMeta()) return false;
        return kind.equals(stack.getItemMeta().getPersistentDataContainer().get(Keys.SPECIAL, PersistentDataType.STRING));
    }

    /** Gehört das Item zum Dungeon-Modus (Ausrüstung, Tränke, Menü, Pfeile, Kristalle)? Erkennbar an den Daten des Plugins. */
    public static boolean isDungeonItem(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) return false;
        for (NamespacedKey k : stack.getItemMeta().getPersistentDataContainer().getKeys()) {
            if (Keys.NS.equals(k.getNamespace())) return true;
        }
        return false;
    }

    public static ItemStack special(Material mat, String model, String kind, String name, List<String> lore) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        if (model != null) meta.setItemModel(NamespacedKey.fromString(model));
        meta.itemName(Text.item(name));
        if (lore != null) meta.lore(Text.lore(lore));
        meta.getPersistentDataContainer().set(Keys.SPECIAL, PersistentDataType.STRING, kind);
        meta.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP, ItemFlag.HIDE_ATTRIBUTES);
        stack.setItemMeta(meta);
        return stack;
    }
}
