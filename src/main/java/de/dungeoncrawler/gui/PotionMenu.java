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
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** Trank-Händler: schaltet Tränke dauerhaft für den Trankgürtel frei. Gekaufte Tränke lassen sich hier auswählen. */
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
            boolean owned = tonics.owns(prof, t.id());
            boolean afford = prof.crystals >= t.price();
            List<String> lore = new ArrayList<>();
            lore.add("<dark_gray>Wiederverwendbar, bleibt im Trankgürtel");
            lore.add("");
            if (owned) {
                lore.add("<green>✔ Gekauft");
                lore.add("<yellow>Klicken: im Gürtel auswählen");
            } else {
                lore.add((afford ? "<#7ff0dc>" : "<red>") + "Preis: " + t.price() + " Kristalle");
                lore.add(afford ? "<yellow>Klicken: kaufen" : "<dark_gray>Nicht genug Kristalle");
            }
            set(SLOTS[i++], tonics.item(t, lore), e -> buy(t));
        }
        if (i == 0) {
            set(22, icon(Material.GLASS_BOTTLE, "<gray>Keine Tränke", "<dark_gray>shops.yml: Abschnitt 'tonics' ist leer."), null);
        }
        set(49, icon(Material.BARRIER, "<red>Schließen"), e -> player.closeInventory());
    }

    private void buy(Tonic t) {
        if (tonics.owns(prof, t.id())) {
            // Schon gekauft: nur im Gürtel auswählen
            prof.selectedTonic = t.id();
            prof.dirty = true;
            tonics.refreshSlot(player);
            player.playSound(player.getLocation(), Sound.ITEM_BOTTLE_FILL, 0.6f, 1.4f);
            Text.send(player, "Im Trankgürtel ausgewählt: " + t.name());
            redraw();
            return;
        }
        if (prof.crystals < t.price()) {
            deny("Dir fehlen " + (t.price() - prof.crystals) + " Kristalle.");
            return;
        }
        prof.crystals -= t.price();
        prof.dirty = true;
        tonics.unlock(player, t);
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_YES, 0.7f, 1f);
        player.playSound(player.getLocation(), Sound.ITEM_BOTTLE_FILL, 0.6f, 1f);
        Text.send(player, "Gekauft: " + t.name() + " <dark_gray>(Trankgürtel, wiederverwendbar)");
        redraw();
    }
}
