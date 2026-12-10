package de.dungeoncrawler.gear;

import org.bukkit.Material;

/**
 * Eine Zeile aus items.yml.
 *
 * @param priceMult Preisfaktor zusätzlich zur Seltenheit (items.yml: price-multiplier, Standard 1)
 * @param weight    Faktor auf die Ziehungswahrscheinlichkeit in Shops/Belohnungen (items.yml: weight, Standard 1)
 * @param dropOnly  nur als Beute von Spezialgegnern und Bossen (items.yml: drop-only), nie in Shops,
 *                  Glückskisten, Überraschungspaketen oder Missionsbelohnungen
 */
public record ItemDef(String id, GearType type, Material material, String name, Rarity rarity,
                      double damage, double speed, double armor, Ench signature, String description,
                      double priceMult, double weight, boolean dropOnly) {
}
