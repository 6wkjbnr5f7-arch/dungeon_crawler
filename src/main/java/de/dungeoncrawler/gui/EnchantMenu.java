package de.dungeoncrawler.gui;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.data.Profile;
import de.dungeoncrawler.gear.Ench;
import de.dungeoncrawler.gear.Gear;
import de.dungeoncrawler.gear.GearType;
import de.dungeoncrawler.shop.ShopDef;
import de.dungeoncrawler.util.Text;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Verzauberer: Verzauberungspunkte in ausgerüstete Gegenstände investieren. */
public final class EnchantMenu extends Menu {
    private final DungeonCrawler plugin;
    private final Profile prof;

    public EnchantMenu(DungeonCrawler plugin, Player player, ShopDef def) {
        super(player, def.theme(), def.title());
        this.plugin = plugin;
        this.prof = plugin.dungeon().profile(player);
    }

    @Override
    protected void render() {
        set(4, icon(Material.EXPERIENCE_BOTTLE, "<aqua>Verzauberungspunkte: " + prof.points,
                "<gray>Du erhältst Punkte durch Stufenaufstiege.",
                "<gray>Stufe I kostet 1, II kostet 2, III kostet 3 Punkte.",
                "<gray>Beim Zerlegen bekommst du alle Punkte zurück."), null);
        row(GearType.MELEE, 10);
        row(GearType.RANGED, 28);
        row(GearType.ARMOR, 46);
    }

    private void row(GearType type, int itemSlot) {
        ItemStack stored = stored(type);
        Gear g = Gear.read(stored, plugin.catalog());
        if (g == null) {
            set(itemSlot, icon(Material.GRAY_STAINED_GLASS_PANE, "<gray>" + type.label, "<dark_gray>nichts ausgerüstet"), null);
            return;
        }
        set(itemSlot, g.toItem(plugin.catalog()), null);
        int col = 0;
        for (Map.Entry<Ench, Integer> en : g.enchants.entrySet()) {
            Ench ench = en.getKey();
            int lvl = en.getValue();
            List<String> lore = new ArrayList<>();
            lore.add("<gray>Stufe: <white>" + (lvl == 0 ? "–" : Text.roman(lvl)) + " / " + Text.roman(Ench.MAX_LEVEL));
            if (lvl > 0) lore.add("<dark_aqua>Jetzt: " + ench.describe(lvl));
            if (lvl < Ench.MAX_LEVEL) {
                int cost = lvl + 1;
                lore.add("<aqua>Nächste: " + ench.describe(lvl + 1));
                lore.add("");
                lore.add((prof.points >= cost ? "<green>" : "<red>") + "Kosten: " + cost + " Punkt" + (cost > 1 ? "e" : ""));
                lore.add("<yellow>Klicken zum Verzaubern");
            } else {
                lore.add("");
                lore.add("<gold>Maximal verzaubert");
            }
            ItemStack ic = icon(ench.icon, (lvl > 0 ? "<aqua>" : "<gray>") + ench.label, lore);
            if (lvl > 0) {
                var meta = ic.getItemMeta();
                meta.setEnchantmentGlintOverride(true);
                ic.setItemMeta(meta);
            }
            set(itemSlot + 2 + col, ic, e -> upgrade(type, ench));
            col++;
        }
    }

    private ItemStack stored(GearType type) {
        return switch (type) {
            case MELEE -> prof.melee;
            case RANGED -> prof.ranged;
            case ARMOR -> prof.armor;
            default -> null;
        };
    }

    private void upgrade(GearType type, Ench ench) {
        Gear g = Gear.read(stored(type), plugin.catalog());
        if (g == null) return;
        int lvl = g.level(ench);
        if (lvl >= Ench.MAX_LEVEL) {
            deny(null);
            return;
        }
        int cost = lvl + 1;
        if (prof.points < cost) {
            deny("Dir fehlen " + (cost - prof.points) + " Verzauberungspunkte.");
            return;
        }
        prof.points -= cost;
        g.enchants.put(ench, lvl + 1);
        g.spent += cost;
        ItemStack updated = g.toItem(plugin.catalog());
        switch (type) {
            case MELEE -> prof.melee = updated;
            case RANGED -> prof.ranged = updated;
            case ARMOR -> prof.armor = updated;
            default -> {}
        }
        prof.dirty = true;
        player.playSound(player.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 0.8f, 1.1f);
        plugin.dungeon().applyLoadout(player);
        redraw();
    }
}
