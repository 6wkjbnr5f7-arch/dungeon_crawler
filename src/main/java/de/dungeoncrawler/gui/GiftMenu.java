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
import org.bukkit.OfflinePlayer;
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
    private enum Mode { MAIN, ITEMS, AMOUNT, PLAYERS, INBOX, PAPERS }

    private static final int[] GRID = {
            10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43};

    private final DungeonCrawler plugin;
    private final GiftManager gifts;
    private final Profile prof;
    private Mode mode;
    private Gift.Kind kind;
    private ItemStack chosenItem;
    private long chosenCrystals;
    private int page;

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
            case PAPERS -> papers();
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
        ItemStack surpriseIcon = icon(de.dungeoncrawler.gear.Gear.BASE, "<light_purple>Überraschungspaket",
                List.of("<gray>Ein zufälliges Item, passend zur Stufe", "<gray>des Empfängers. Was drin ist, sieht", "<gray>erst er beim Auspacken.", "",
                        "<#7ff0dc>Preis: " + surprise + " Kristalle <dark_gray>(inkl. Gebühr)", "<yellow>Klicken: Empfänger wählen"));
        ItemMeta sm = surpriseIcon.getItemMeta();
        sm.setItemModel(NamespacedKey.fromString("dungeon:glueckskiste"));
        surpriseIcon.setItemMeta(sm);
        set(24, surpriseIcon, e -> {
            kind = Gift.Kind.SURPRISE;
            page = 0;
            go(Mode.PLAYERS);
        });
        List<String> lore = new ArrayList<>();
        lore.add("<gray>Damit werden deine Geschenke verpackt.");
        lore.add("");
        for (GiftManager.Paper p : GiftManager.PAPERS.values()) lore.add((p == paper ? "<green>▶ " : "<dark_gray>  ") + Text.plain(Text.mm(p.name())));
        lore.add("");
        lore.add("<yellow>Klicken: Papier auswählen");
        set(30, wrapped(paper, "<#ff9ab8>Geschenkpapier", lore), e -> go(Mode.PAPERS));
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
                page = 0;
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
                page = 0;
                go(Mode.PLAYERS);
            });
        }
    }

    /** Empfänger: zuerst alle, die online sind, danach bekannte Spieler, die offline sind (zuletzt gesehen zuerst). */
    private record Recipient(UUID id, String name, boolean online, long lastSeen) {}

    private List<Recipient> recipients() {
        List<Recipient> online = new ArrayList<>();
        java.util.Set<UUID> seen = new java.util.HashSet<>();
        seen.add(player.getUniqueId());
        for (Player o : plugin.getServer().getOnlinePlayers()) {
            if (seen.add(o.getUniqueId())) online.add(new Recipient(o.getUniqueId(), o.getName(), true, Long.MAX_VALUE));
        }
        online.sort(java.util.Comparator.comparing(r -> r.name().toLowerCase()));
        List<Recipient> offline = new ArrayList<>();
        for (UUID id : plugin.profiles().known()) {
            if (!seen.add(id)) continue;
            OfflinePlayer op = plugin.getServer().getOfflinePlayer(id);
            if (op.getName() == null) continue;
            offline.add(new Recipient(id, op.getName(), false, op.getLastSeen()));
        }
        offline.sort(java.util.Comparator.comparingLong(Recipient::lastSeen).reversed());
        online.addAll(offline);
        return online;
    }

    private void players() {
        set(0, icon(Material.PLAYER_HEAD, "<gold>Empfänger wählen", "<gray>Oben alle, die gerade online sind,",
                "<gray>danach Spieler, die offline sind.", "<dark_gray>Offline-Spieler finden das Geschenk", "<dark_gray>beim nächsten Login im Postfach."), null);
        List<Recipient> list = recipients();
        if (list.isEmpty()) {
            set(22, icon(Material.GRAY_STAINED_GLASS_PANE, "<gray>Noch keine Mitspieler", "<dark_gray>Hier erscheint jeder, der schon einmal im Dungeon war."), null);
            return;
        }
        int pages = (list.size() + GRID.length - 1) / GRID.length;
        page = Math.max(0, Math.min(page, pages - 1));
        SimpleDateFormat fmt = new SimpleDateFormat("dd.MM.yyyy");
        for (int i = 0; i < GRID.length; i++) {
            int idx = page * GRID.length + i;
            if (idx >= list.size()) break;
            Recipient r = list.get(idx);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta sm = (SkullMeta) head.getItemMeta();
            sm.setOwningPlayer(plugin.getServer().getOfflinePlayer(r.id()));
            sm.itemName(Text.item((r.online() ? "<green>● <white>" : "<dark_gray>○ <gray>") + r.name()));
            List<String> lore = new ArrayList<>();
            lore.add(r.online() ? "<green>Online" : "<gray>Offline" + (r.lastSeen() > 0 ? " <dark_gray>(zuletzt " + fmt.format(new Date(r.lastSeen())) + ")" : ""));
            lore.add("<gray>" + summary());
            lore.add("<gray>Kosten: <#7ff0dc>" + cost() + " Kristalle");
            lore.add("");
            lore.add("<yellow>Klicken: verschicken");
            sm.lore(Text.lore(lore));
            head.setItemMeta(sm);
            set(GRID[i], head, e -> send(r.id(), r.name()));
        }
        if (page > 0) set(45, icon(Material.ARROW, "<yellow>Vorige Seite"), e -> {
            page--;
            click();
            redraw();
        });
        if (page < pages - 1) set(53, icon(Material.ARROW, "<yellow>Nächste Seite <dark_gray>(" + (page + 2) + "/" + pages + ")"), e -> {
            page++;
            click();
            redraw();
        });
    }

    private void papers() {
        set(0, icon(Material.BOOK, "<gold>Geschenkpapier", "<gray>Damit werden deine Geschenke verpackt."), null);
        List<GiftManager.Paper> list = new ArrayList<>(GiftManager.PAPERS.values());
        GiftManager.Paper current = GiftManager.paper(prof.giftPaper);
        int start = list.size() <= 7 ? 22 - list.size() / 2 : 19;
        for (int i = 0; i < list.size() && i < GRID.length; i++) {
            GiftManager.Paper p = list.get(i);
            boolean sel = p == current;
            int slot = list.size() <= 7 ? start + i : GRID[i];
            set(slot, wrapped(p, (sel ? "<green>▶ " : "") + p.name(),
                    List.of(sel ? "<green>Ausgewählt" : "<yellow>Klicken: auswählen")), e -> {
                prof.giftPaper = p.id();
                prof.dirty = true;
                player.playSound(player.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 0.8f, 1.2f);
                redraw();
            });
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

    private void send(UUID targetId, String targetName) {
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
        boolean online = plugin.getServer().getPlayer(targetId) != null;
        if (!gifts.deliver(player, targetId, kind, item, kind == Gift.Kind.CRYSTALS ? chosenCrystals : 0)) {
            deny("Das Postfach von " + targetName + " ist voll (" + gifts.maxInbox() + ").");
            return;
        }
        if (item != null) prof.stash.remove(item);
        prof.crystals -= cost;
        prof.dirty = true;
        plugin.profiles().save(prof); // sofort, damit nichts doppelt existiert
        player.playSound(player.getLocation(), Sound.ITEM_BUNDLE_INSERT, 1f, 1f);
        player.playSound(player.getLocation(), Sound.ENTITY_VILLAGER_YES, 0.6f, 1.2f);
        Text.send(player, "Verpackt und an <#ff9ab8>" + targetName + "</#ff9ab8> geschickt"
                + (online ? "." : " <gray>(offline, findet es beim nächsten Login)</gray>.")
                + " <dark_gray>(" + summary() + ", " + cost + " Kristalle)");
        chosenItem = null;
        chosenCrystals = 0;
        mode = Mode.MAIN;
        redraw();
    }

    /** Paket-Icon im gewählten Papier. */
    private static ItemStack wrapped(GiftManager.Paper paper, String name, List<String> lore) {
        ItemStack it = icon(de.dungeoncrawler.gear.Gear.BASE, name, lore);
        ItemMeta m = it.getItemMeta();
        m.setItemModel(NamespacedKey.fromString(paper.model()));
        it.setItemMeta(m);
        return it;
    }
}
