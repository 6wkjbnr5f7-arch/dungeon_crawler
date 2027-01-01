package de.dungeoncrawler.gui;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.arena.ArenaManager;
import de.dungeoncrawler.arena.ArenaScores;
import de.dungeoncrawler.hud.Glyphs;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;

/** PvP-Arena am Kartentisch: eigener Score, Gegnersuche, Herausforderungen, NPC-Gegner, Team-Kämpfe und Rangliste. */
public final class ArenaMenu extends Menu {
    private static final int[] SLOTS = {19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};

    private final DungeonCrawler plugin;
    private final Glyphs.GuiTheme theme;
    /** Titel des Missionsmenüs, für den Weg zurück. */
    private final String backTitle;

    public ArenaMenu(DungeonCrawler plugin, Player player, Glyphs.GuiTheme theme, String backTitle) {
        super(player, theme, "PvP-Arena");
        this.plugin = plugin;
        this.theme = theme;
        this.backTitle = backTitle;
    }

    @Override
    protected void render() {
        ArenaManager arena = plugin.arena();
        ArenaScores.Entry own = arena.scores().get(player.getUniqueId(), player.getName());
        int rank = arena.scores().rank(player.getUniqueId());
        set(4, head(player, "<gold>" + player.getName(), List.of(
                "<gray>Score: <yellow>" + own.score,
                "<gray>Siege: <green>" + own.wins + " <gray>· Niederlagen: <red>" + own.losses,
                "<gray>Rangliste: <white>" + (rank == 0 ? "noch kein Kampf" : "Platz " + rank))), null);

        if (arena.searching(player)) {
            set(11, icon(Material.CLOCK, "<yellow>Gegnersuche läuft ...", "<gray>Sobald sich ein Gegner findet, geht es los.", "",
                    "<yellow>Klicken zum Abbrechen"), e -> {
                arena.cancelSearch(player);
                click();
                redraw();
            });
        } else {
            set(11, icon(Material.IRON_SWORD, "<green>Gegner suchen", "<gray>Du kämpfst gegen den Suchenden",
                    "<gray>mit dem ähnlichsten Score.", "", "<yellow>Klicken zum Suchen"), e -> {
                arena.search(player);
                click();
                redraw();
            });
        }
        set(13, icon(Material.BOOK, "<gold>So funktioniert es", "<gray>Duell eins gegen eins mit deiner Ausrüstung.",
                "<gray>Beide starten mit vollem Leben.", "",
                "<gray>Der Sieger bekommt Punkte und eine Belohnung.", "<gray>Hat der Gegner einen höheren Score als du,",
                "<gray>gibt es mehr, bei niedrigerem weniger.", "", "<green>Wer verliert, verliert nichts.",
                "<dark_gray>Das Totem der Wiederkehr "
                        + (plugin.getConfig().getBoolean("arena.totem", false) ? "wirkt auch hier." : "wirkt hier nicht.")), null);
        set(15, icon(Material.GOLD_INGOT, "<gold>Rangliste", ranking(plugin, 10)), null);

        List<Player> rivals = arena.available(player);
        if (rivals.isEmpty()) {
            set(22, icon(Material.GRAY_DYE, "<gray>Gerade ist kein Gegner da", "<dark_gray>Andere Spieler im Dungeon erscheinen hier."), null);
        }
        for (int i = 0; i < Math.min(SLOTS.length, rivals.size()); i++) {
            Player rival = rivals.get(i);
            ArenaScores.Entry s = arena.scores().get(rival.getUniqueId(), rival.getName());
            ArenaManager.Reward r = arena.reward(player.getUniqueId(), rival.getUniqueId());
            set(SLOTS[i], head(rival, "<gold>" + rival.getName(), List.of(
                    "<gray>Score: <yellow>" + s.score,
                    "<gray>Siege: <green>" + s.wins + " <gray>· Niederlagen: <red>" + s.losses, "",
                    "<gray>Dein Sieg bringt:",
                    "<yellow>+" + r.points() + " Punkte",
                    "<#7ff0dc>" + r.crystals() + " Kristalle <gray>· " + r.xp() + " EP",
                    "<gray>" + Math.round(r.itemChance() * 100) + " % Chance auf ein Item", "",
                    "<yellow>Klicken zum Herausfordern")), e -> {
                player.closeInventory();
                if (rival.isOnline()) arena.challenge(player, rival);
                else deny("Der Spieler ist nicht mehr da.");
            });
        }
        if (arena.npcsEnabled()) {
            set(arena.teams().enabled() ? 39 : 40, icon(Material.ARMOR_STAND, "<gold>Gegen einen NPC kämpfen", "<gray>Du bestimmst, wie gut er kämpft",
                    "<gray>und welche Ausrüstung er trägt.", "", "<gray>Zählt nicht für den Score.", "<yellow>Klicken zum Einstellen"), e -> {
                click();
                new NpcMenu(plugin, player, theme, backTitle).open();
            });
        }
        if (arena.teams().enabled()) {
            set(arena.npcsEnabled() ? 41 : 40, icon(Material.ORANGE_BANNER, "<gold>Team-Kampf", "<gray>Zwei Teams aus Spielern, NPCs",
                    "<gray>und Monstern, beliebig gemischt.", "", "<yellow>Klicken zum Zusammenstellen"), e -> {
                click();
                new TeamMenu(plugin, player, theme, backTitle).open();
            });
        }
        set(49, icon(Material.ARROW, "<gray>Zurück zu den Missionen"), e -> {
            click();
            new MissionMenu(plugin, player, theme, backTitle).open();
        });
    }

    /** Zeilen der Rangliste, bester Spieler zuerst. */
    public static List<String> ranking(DungeonCrawler plugin, int max) {
        List<String> out = new ArrayList<>();
        List<ArenaScores.Entry> list = plugin.arena().scores().ranking();
        for (int i = 0; i < Math.min(max, list.size()); i++) {
            ArenaScores.Entry e = list.get(i);
            out.add("<gray>" + (i + 1) + ". <white>" + e.name + " <yellow>" + e.score + " <dark_gray>(" + e.wins + " von " + e.fights() + " gewonnen)");
        }
        if (out.isEmpty()) out.add("<gray>Noch keine Kämpfe.");
        return out;
    }

    private static ItemStack head(Player p, String name, List<String> lore) {
        ItemStack it = icon(Material.PLAYER_HEAD, name, lore);
        if (it.getItemMeta() instanceof SkullMeta meta) {
            meta.setOwningPlayer(p);
            it.setItemMeta(meta);
        }
        return it;
    }
}
