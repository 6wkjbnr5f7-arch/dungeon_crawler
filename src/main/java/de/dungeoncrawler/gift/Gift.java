package de.dungeoncrawler.gift;

import de.dungeoncrawler.util.Serial;
import org.bukkit.inventory.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Ein verpacktes Geschenk im Postfach eines Spielers.
 *
 * @param kind     ITEM (Ausrüstung aus dem Lager), CRYSTALS (Kristalle) oder SURPRISE (zufälliges Item, wird erst beim
 *                 Öffnen passend zur Stufe des Empfängers ausgewürfelt)
 * @param paper    Geschenkpapier (ID aus {@link GiftManager#PAPERS})
 * @param item     Inhalt bei ITEM, sonst null
 * @param crystals Inhalt bei CRYSTALS
 */
public record Gift(UUID id, UUID from, String fromName, String paper, Kind kind, ItemStack item, long crystals, long time) {

    public enum Kind { ITEM, CRYSTALS, SURPRISE }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id.toString());
        m.put("from", from.toString());
        m.put("from-name", fromName);
        m.put("paper", paper);
        m.put("kind", kind.name());
        if (item != null) m.put("item", Serial.item(item));
        if (crystals > 0) m.put("crystals", crystals);
        m.put("time", time);
        return m;
    }

    public static Gift fromMap(Map<?, ?> m) {
        try {
            Kind kind = Kind.valueOf(String.valueOf(m.get("kind")));
            ItemStack item = m.get("item") instanceof String s ? Serial.item(s) : null;
            if (kind == Kind.ITEM && item == null) return null;
            long crystals = m.get("crystals") instanceof Number n ? n.longValue() : 0;
            long time = m.get("time") instanceof Number n ? n.longValue() : 0;
            return new Gift(UUID.fromString(String.valueOf(m.get("id"))), UUID.fromString(String.valueOf(m.get("from"))),
                    String.valueOf(m.get("from-name")), String.valueOf(m.get("paper")), kind, item, crystals, time);
        } catch (Exception e) {
            return null;
        }
    }
}
