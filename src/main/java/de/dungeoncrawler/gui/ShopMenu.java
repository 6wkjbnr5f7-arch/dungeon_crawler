package de.dungeoncrawler.gui;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.combat.CombatListener;
import de.dungeoncrawler.data.Profile;
import de.dungeoncrawler.gear.Gear;
import de.dungeoncrawler.shop.ShopDef;
import de.dungeoncrawler.shop.ShopManager;
import de.dungeoncrawler.util.Text;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

/** Händler: 3 sichtbare Angebote, eine Glückskiste und „Angebote erneuern“. */
public final class ShopMenu extends Menu {
    private static final int[] OFFER_SLOTS = {20, 22, 24};

    private final DungeonCrawler plugin;
    private final ShopDef def;
    private final ShopManager shops;
    private final Profile prof;

    public ShopMenu(DungeonCrawler plugin, Player player, ShopDef def) {
        super(player, def.theme(), def.title());
        this.plugin = plugin;
        this.def = def;
        this.shops = plugin.shops();
        this.prof = plugin.dungeon().profile(player);
    }

    @Override
    protected void render() {
        ItemStack balance = CombatListener.crystalStack(1);
        ItemMeta bm = balance.getItemMeta();
        bm.itemName(Text.item("<#7ff0dc>Kristalle: " + prof.crystals));
        bm.lore(Text.lore(List.of("<gray>Lager: <white>" + prof.stash.size() + "/" + Profile.STASH_SIZE)));
        balance.setItemMeta(bm);
        set(4, balance, null);

        List<ItemStack> offers = shops.offers(player, def);
        for (int i = 0; i < Math.min(OFFER_SLOTS.length, offers.size()); i++) {
            final int idx = i;
            Gear g = Gear.read(offers.get(i), plugin.catalog());
            if (g == null) continue;
            int price = shops.price(player, def, g);
            boolean afford = prof.crystals >= price;
            set(OFFER_SLOTS[i], withLore(offers.get(i), List.of("",
                    (afford ? "<#7ff0dc>" : "<red>") + "Preis: " + price + " Kristalle",
                    afford ? "<yellow>Klicken zum Kaufen" : "<dark_gray>Nicht genug Kristalle")),
                    e -> buyOffer(idx, price));
        }

        int mp = shops.mysteryPrice(player, def);
        ItemStack box = icon(Material.PAPER, "<gold>Glückskiste",
                "<gray>Ein zufälliges Item aus diesem Laden.",
                "<gray>Manchmal steckt etwas Seltenes darin!",
                "",
                (prof.crystals >= mp ? "<#7ff0dc>" : "<red>") + "Preis: " + mp + " Kristalle");
        ItemMeta meta = box.getItemMeta();
        meta.setItemModel(new NamespacedKey(Gear.MODEL_NS, "glueckskiste"));
        box.setItemMeta(meta);
        set(40, box, e -> buyMystery(mp));

        set(44, icon(Material.SUNFLOWER, "<yellow>Angebote erneuern",
                "<gray>Kosten: <#7ff0dc>" + def.rerollPrice() + " Kristalle"), e -> reroll());
        set(49, icon(Material.BARRIER, "<red>Schließen"), e -> player.closeInventory());
    }

    private boolean pay(int price) {
        if (prof.stashFull()) {
            deny("Dein Lager ist voll. Zerlege oder rüste Items im Ausrüstungsmenü aus.");
            return false;
        }
        if (prof.crystals < price) {
            deny("Dir fehlen " + (price - prof.crystals) + " Kristalle.");
            return false;
        }
        prof.crystals -= price;
        prof.dirty = true;
        return true;
    }

    private void buyOffer(int idx, int price) {
        List<ItemStack> offers = shops.offers(player, def);
        if (idx >= offers.size() || !pay(price)) return;
        ItemStack bought = offers.remove(idx);
        prof.stash.add(bought);
        shops.countPurchase(player, def);
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_YES, 0.7f, 1f);
        Text.send(player, "Gekauft: " + Text.plain(bought.getItemMeta().itemName()) + " <dark_gray>(liegt im Lager)");
        redraw();
    }

    private void buyMystery(int price) {
        if (!pay(price)) return;
        ItemStack it = shops.rollItem(player, def.pool(), 1);
        if (it == null) return;
        prof.stash.add(it);
        shops.countPurchase(player, def);
        player.playSound(player.getLocation(), Sound.BLOCK_CHEST_OPEN, 0.8f, 1.2f);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.5f, 1.6f);
        Text.send(player, "Aus der Glückskiste: " + Text.plain(it.getItemMeta().itemName()) + " <dark_gray>(liegt im Lager)");
        redraw();
    }

    private void reroll() {
        if (prof.crystals < def.rerollPrice()) {
            deny("Nicht genug Kristalle.");
            return;
        }
        prof.crystals -= def.rerollPrice();
        shops.reroll(player, def);
        click();
        redraw();
    }
}
