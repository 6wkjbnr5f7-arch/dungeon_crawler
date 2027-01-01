package de.dungeoncrawler.shop;

import de.dungeoncrawler.gear.GearType;
import de.dungeoncrawler.hud.Glyphs;
import org.bukkit.entity.Villager;

import java.util.Set;

public record ShopDef(String id, Kind kind, String name, String title, Glyphs.GuiTheme theme,
                      Villager.Profession profession, Set<GearType> pool, int basePrice, int mysteryPrice,
                      int rerollPrice, double priceIncrease) {
    public enum Kind { GEAR, ENCHANT, MISSIONS, POTIONS, GIFTS, QUESTS }
}
