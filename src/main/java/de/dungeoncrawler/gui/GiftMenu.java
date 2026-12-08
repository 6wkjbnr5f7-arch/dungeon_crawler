package de.dungeoncrawler.gui;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.combat.CombatListener;
import de.dungeoncrawler.data.Profile;
import de.dungeoncrawler.gift.Gift;
import de.dungeoncrawler.gift.GiftManager;
import de.dungeoncrawler.hud.Glyphs;
import de.dungeoncrawler.util.Text;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Geschenkladen. Hauptseite: verschenken (Ausrüstung, Kristalle, Überraschungspaket), Geschenkpapier wählen,
 * Postfach. Danach Empfänger auswählen; die Verpackungsgebühr wird beim Abschicken bezahlt.
 */
public final class GiftMenu extends Menu {
    private enum Mode { MAIN, ITEMS, AMOUNT, PLAYERS, INBOX }

    private static final int[] GRID = {
            10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43};

    private final DungeonCrawler plugin;
    private final GiftManager gifts;
    private final Profile prof;
    private Mode mode;
    private Gift.Kind kind;
    private ItemStack chosenItem;
    private long chosenCrystals;

    public GiftMenu(DungeonCrawler plugin, Player player, String title, boolean inbox) {
        super(player, Glyphs.GuiTheme.GIFTS, title);
        this.plugin = plugin;
        this.gifts = plugin.gifts();
        this.prof = plugin.dungeon().profile(player);
        this.mode = inbox ? Mode.INBOX : Mode.MAIN;
    }

    @Override
    protected void render() {
        set(4, balance(), null);
        switch (mode) {
            case MAIN -> main();
            case ITEMS -> items();
            case AMOUNT -> amounts();
            case PLAYERS -> players();
            case INBOX -> inbox();
        }
        if (mode == Mode.MAIN) set(49, icon(Material.BARRIER, "<red>Schließen"), e -> player.closeInventory());
        else set(49, icon(Material.ARROW, "<yellow>Zurück"), e -> go(Mode.MAIN));
    }

    private ItemStack balance() {
        ItemStack b = CombatListener.crystalStack(1);
        ItemMeta m = b.getItemMeta();
        m.itemName(Text.item("<#7ff0dc>Kristalle: " + prof.crystals));
        m.lore(Text.lore(List.of("<gray>Verpacken kostet <white>" + gifts.wrapFee() + "</white> Kristalle pro Geschenk.")));
        b.setItemMeta(m);
        return b;
    }

    private void go(Mode m) {
        mode = m;
        click();
        redraw();
    }

    // ------------------------------------------------------------ Seiten

    private void main() {
        GiftManager.Paper paper = GiftManager.paper(prof.giftPaper);
        set(20, icon(Material.CHEST, "<gold>Ausrüstung verschenken",
                "<gray>Ein Item aus deinem Lager einpacken", "<gray>und einem Mitspieler schicken.", "",
                "<dark_gray>Gebühr: " + gifts.wrapFee() + " Kristalle", "<yellow>Klicken: Item wählen"), e -> {
            kind = Gift.Kind.ITEM;
            go(Mode.ITEMS);
        });
        set(22, wrapped(paper, "<#7ff0dc>Kristalle verschenken", List.of("<gray>Kristalle in ein Paket legen.", "",
                "<dark_gray>Gebühr: " + gifts.wrapFee() + " Kristalle", "<yellow>Klicken: Betrag wählen")), e -> {
            kind = Gift.Kind.CRYSTALS;
            go(Mode.AMOUNT);
        });
        int surprise = gifts.surprisePrice() + gifts.wrapFee();
        ItemStack surpriseIcon = icon(Material.PAPER, "<light_purple>Überraschungspaket",
                List.of("<gray>Ein zufälliges Item, passend zur Stufe", "<gray>des Empfängers. Was drin ist, sieht", "<gray>erst er beim Auspacken.", "",
                        "<#7ff0dc>Preis: " + surprise + " Kristalle <dark_gray>(inkl. Gebühr)", "<yellow>Klicken: Empfänger wählen"));
        ItemMeta sm = surpriseIcon.getItemMeta();
        sm.setItemModel(NamespacedKey.fromString("dungeon:glueckskiste"));
        surpriseIcon.setItemMeta(sm);
        set(24, surpriseIcon, e -> {
            kind = Gift.Kind.SURPRISE;
            go(Mode.PLAYERS);
        });
        List<String> lore = new ArrayList<>();
        lore.add("<gray>Damit werden deine Geschenke verpackt.");
        lore.add("");
        for (GiftManager.Paper p : GiftManager.PAPERS.values()) lore.add((p == paper ? "<green>▶ " : "<dark_gray>  ") + Text.plain(Text.mm(p.name())));
        lore.add("");
        lore.add("<yellow>Klicken: nächstes Papier");
        set(30, wrapped(paper, "<#ff9ab8>Geschenkpapier", lore), e -> nextPaper());
        int n = prof.gifts.size();
        set(32, icon(n > 0 ? Material.BUNDLE : Material.BOOK, (n > 0 ? "<green>" : "<gray>") + "Postfach (" + n + ")",
                n > 0 ? List.of("<gray>Hier warten deine Geschenke.", "<yellow>Klicken: auspacken")
                        : List.of("<dark_gray>Noch keine Geschenke.")), e -> go(Mode.INBOX));
    }

    private void items() {
        set(0, icon(Material.CHEST, "<gold>Item wählen", "<gray>Nur Items aus dem Lager können", "<gray>verschenkt werden (nicht angelegte)."), null);
        if (prof.stash.isEmpty()) {
            set(22, icon(Material.GRAY_STAINED_GLASS_PANE, "<gray>Lager leer", "<dark_gray>Lege Items im Ausrüstungsmenü ins Lager."), null);
            return;
        }
        for (int i = 0; i < Math.min(GRID.length, prof.stash.size()); i++) {
            ItemStack it = prof.stash.get(i);
            set(GRID[i], withLore(it, List.of("", "<yellow>Klicken: verschenken")), e -> {
                chosenItem = it;
                go(Mode.PLAYERS);
            });
        }
    }

    private void amounts() {
        List<Integer> list = gifts.crystalAmounts();
        int start = 22 - (list.size() - 1);
        for (int i = 0; i < list.size(); i++) {
            int a = list.get(i);
            long total = a + gifts.wrapFee();
            boolean ok = prof.crystals >= total;
            ItemStack it = CombatListener.crystalStack(Math.min(99, a));
            ItemMeta m = it.getItemMeta();
            m.itemName(Text.item("<#7ff0dc>" + a + " Kristalle"));
            m.lore(Text.lore(List.of("<gray>Kostet dich " + total + " (inkl. Gebühr)", ok ? "<yellow>Klicken: Empfänger wählen" : "<red>Nicht genug Kristalle")));
            it.setItemMeta(m);
            set(start + i * 2, it, e -> {
                if (prof.crystals < total) {
                    deny("Dir fehlen " + (total - prof.crystals) + " Kristalle.");
                    return;
                }
                chosenCrystals = a;
                go(Mode.PLAYERS);
            });
        }
    }

    private void players() {
        set(0, icon(Material.PLAYER_HEAD, "<gold>Empfänger wählen", "<gray>Alle Spieler, die gerade online sind."), null);
        List<Player> list = new ArrayList<>();
        for (Player o : plugin.getServer().getOnlinePlayers()) if (!o.equals(player)) list.add(o);
        if (list.isEmpty()) {
            set(22, icon(Material.GRAY_STAINED_GLASS_PANE, "<gray>Niemand online", "<dark_gray>Geschenke gehen an Spieler, die online sind."), null);
            return;
        }
        for (int i = 0; i < Math.min(GRID.length, list.size()); i++) {
            Player o = list.get(i);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta sm = (SkullMeta) head.getItemMeta();
            sm.setOwningPlayer(o);
            sm.itemName(Text.item("<white>" + o.getName()));
            sm.lore(Text.lore(List.of("<gray>" + summary(), "<gray>Kosten: <#7ff0dc>" + cost() + " Kristalle", "", "<yellow>Klicken: verschicken")));
            head.setItemMeta(sm);
            UUID id = o.getUniqueId();
            set(GRID[i], head, e -> send(id));
        }
    }

    private void inbox() {
        set(0, icon(Material.BUNDLE, "<gold>Postfach", "<gray>Klicke ein Geschenk an, um es auszupacken.",
                "<gray>Items landen im Lager, Kristalle im Kontostand."), null);
        if (prof.gifts.isEmpty()) {
            set(22, icon(Material.GRAY_STAINED_GLASS_PANE, "<gray>Keine Geschenke", "<dark_gray>Vielleicht beim nächsten Mal!"), null);
            return;
        }
        SimpleDateFormat fmt = new SimpleDateFormat("dd.MM. HH:mm");
        List<Gift> list = new ArrayList<>(prof.gifts);
        for (int i = 0; i < Math.min(GRID.length, list.size()); i++) {
            Gift g = list.get(i);
            List<String> lore = List.of("<gray>Von: <white>" + g.fromName(), "<dark_gray>" + fmt.format(new Date(g.time())), "", "<yellow>Klicken: auspacken");
            set(GRID[i], wrapped(GiftManager.paper(g.paper()), "<#ff9ab8>Geschenk", lore), e -> {
                if (gifts.open(player, g) != null) redraw();
            });
        }
    }

    // ------------------------------------------------------------ Aktionen

    private String summary() {
        return switch (kind) {
            case ITEM -> chosenItem == null ? "?" : "Geschenk: " + Text.plain(chosenItem.getItemMeta().itemName());
            case CRYSTALS -> "Geschenk: " + chosenCrystals + " Kristalle";
            case SURPRISE -> "Geschenk: Überraschungspaket";
        };
    }

    private long cost() {
        return gifts.wrapFee() + switch (kind) {
            case ITEM -> 0;
            case CRYSTALS -> chosenCrystals;
            case SURPRISE -> gifts.surprisePrice();
        };
    }

    private void send(UUID targetId) {
        Player target = plugin.getServer().getPlayer(targetId);
        if (target == null || !target.isOnline()) {
            deny("Der Spieler ist nicht mehr online.");
            redraw();
            return;
        }
        long cost = cost();
        if (prof.crystals < cost) {
            deny("Dir fehlen " + (cost - prof.crystals) + " Kristalle.");
            return;
        }
        if (kind == Gift.Kind.ITEM && (chosenItem == null || !prof.stash.contains(chosenItem))) {
            deny("Das Item liegt nicht mehr im Lager.");
            go(Mode.ITEMS);
            return;
        }
        ItemStack item = kind == Gift.Kind.ITEM ? chosenItem : null;
        if (!gifts.deliver(player, target, kind, item, kind == Gift.Kind.CRYSTALS ? chosenCrystals : 0)) {
            deny("Das Postfach von " + target.getName() + " ist voll (" + gifts.maxInbox() + ").");
            return;
        }
        if (item != null) prof.stash.remove(item);
        prof.crystals -= cost;
        prof.dirty = true;
        plugin.profiles().save(prof); // sofort, damit nichts doppelt existiert
        player.playSound(player.getLocation(), Sound.ITEM_BUNDLE_INSERT, 1f, 1f);
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_YES, 0.6f, 1.2f);
        Text.send(player, "Verpackt und an <#ff9ab8>" + target.getName() + "</#ff9ab8> geschickt. <dark_gray>(" + summary() + ", " + cost + " Kristalle)");
        chosenItem = null;
        chosenCrystals = 0;
        mode = Mode.MAIN;
        redraw();
    }

    private void nextPaper() {
        List<String> ids = new ArrayList<>(GiftManager.PAPERS.keySet());
        int i = ids.indexOf(GiftManager.paper(prof.giftPaper).id());
        prof.giftPaper = ids.get((i + 1) % ids.size());
        prof.dirty = true;
        player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.8f, 1.2f);
        redraw();
    }

    /** Paket-Icon im gewählten Papier. */
    private static ItemStack wrapped(GiftManager.Paper paper, String name, List<String> lore) {
        ItemStack it = icon(Material.PAPER, name, lore);
        ItemMeta m = it.getItemMeta();
        m.setItemModel(NamespacedKey.fromString(paper.model()));
        it.setItemMeta(m);
        return it;
    }
}
