package de.dungeoncrawler.gear;

import org.bukkit.Material;

/** Eine Zeile aus items.yml. */
public record ItemDef(String id, GearType type, Material material, String name, Rarity rarity,
                      double damage, double speed, double armor, Ench signature, String description) {
}
