package de.dungeoncrawler.gui;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.combat.CombatListener;
import de.dungeoncrawler.data.Profile;
import de.dungeoncrawler.potion.Tonic;
import de.dungeoncrawler.potion.TonicManager;
import de.dungeoncrawler.shop.ShopDef;
import de.dungeoncrawler.util.Text;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** Trank-Händler: kauft Tränke für den Trankgürtel. Linksklick 1 Stück, Shift-Klick bis zum Maximum. */
public final class PotionMenu extends Menu {
    private static final int[] SLOTS = {20, 21, 22, 23, 24, 29, 30, 31, 32, 33};

    private final TonicManager tonics;
    private final Profile prof;

    public PotionMenu(DungeonCrawler plugin, Player player, ShopDef def) {
        super(player, def.theme(), def.title());
        this.tonics = plugin.tonics();
        this.prof = plugin.dungeon().profile(player);
    }

    @Override
    protected void render() {
        ItemStack balance = CombatListener.crystalStack(1);
        ItemMeta bm = balance.getItemMeta();
        bm.itemName(Text.item("<#7ff0dc>Kristalle: " + prof.crystals));
        bm.lore(Text.lore(List.of("<gray>Tränke landen im Trankgürtel (Slot 7).")));
        balance.setItemMeta(bm);
        set(4, balance, null);

        int i = 0;
        for (Tonic t : tonics.all()) {
            if (i >= SLOTS.length) break;
            int have = tonics.count(prof, t.id());
            boolean full = have >= tonics.maxCarry();
            boolean afford = prof.crystals >= t.price();
            List<String> lore = new ArrayList<>();
            lore.add("<gray>Im Gürtel: <white>" + have + "/" + tonics.maxCarry());
            lore.add("");
            lore.add((afford ? "<#7ff0dc>" : "<red>") + "Preis: " + t.price() + " Kristalle");
            if (full) lore.add("<dark_gray>Gürtel für diesen Trank voll");
            else if (!afford) lore.add("<dark_gray>Nicht genug Kristalle");
            else {
                lore.add("<yellow>Klicken: 1 kaufen");
                lore.add("<yellow>Shift-Klick: auffüllen");
            }
            set(SLOTS[i++], tonics.item(t, Math.max(1, have), lore), e -> buy(t, e));
        }
        if (i == 0) {
            set(22, icon(Material.GLASS_BOTTLE, "<gray>Keine Tränke", "<dark_gray>shops.yml: Abschnitt 'tonics' ist leer."), null);
        }
        set(49, icon(Material.BARRIER, "<red>Schließen"), e -> player.closeInventory());
    }

    private void buy(Tonic t, InventoryClickEvent e) {
        int space = tonics.maxCarry() - tonics.count(prof, t.id());
        if (space <= 0) {
            deny("Davon trägst du schon " + tonics.maxCarry() + " Stück.");
            return;
        }
        int want = e.isShiftClick() ? space : 1;
        int affordable = t.price() <= 0 ? want : (int) Math.min(want, prof.crystals / t.price());
        if (affordable <= 0) {
            deny("Dir fehlen " + (t.price() - prof.crystals) + " Kristalle.");
            return;
        }
        prof.crystals -= (long) affordable * t.price();
        prof.dirty = true;
        tonics.add(player, t, affordable);
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_YES, 0.7f, 1f);
        player.playSound(player.getLocation(), Sound.ITEM_BOTTLE_FILL, 0.6f, 1f);
        Text.send(player, "Gekauft: " + affordable + "x " + t.name() + " <dark_gray>(Trankgürtel)");
        redraw();
    }
}
