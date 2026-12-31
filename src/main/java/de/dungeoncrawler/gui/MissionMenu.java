package de.dungeoncrawler.gui;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.data.Profile;
import de.dungeoncrawler.hud.Glyphs;
import de.dungeoncrawler.mission.Difficulty;
import de.dungeoncrawler.mission.MissionDef;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** Missionsauswahl mit Schwierigkeitsgrad. */
public final class MissionMenu extends Menu {
    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};

    private final DungeonCrawler plugin;
    private final Profile prof;
    private final Glyphs.GuiTheme theme;
    private final String title;

    public MissionMenu(DungeonCrawler plugin, Player player, Glyphs.GuiTheme theme, String title) {
        super(player, theme, title);
        this.plugin = plugin;
        this.theme = theme;
        this.title = title;
        this.prof = plugin.dungeon().profile(player);
    }

    @Override
    protected void render() {
        Difficulty diff = plugin.missions().difficulty(prof.difficulty);
        int i = 0;
        for (MissionDef m : plugin.missions().all()) {
            if (i >= SLOTS.length) break;
            List<String> lore = new ArrayList<>();
            for (String d : m.description()) lore.add("<gray>" + d);
            lore.add("");
            lore.add("<gray>Wellen: <white>" + m.waves().size());
            lore.add("<gray>Empfohlene Stärke: <yellow>" + (m.power() + diff.powerBonus()));
            lore.add("<gray>Leben der Gruppe: <red>" + m.lives());
            lore.add("<gray>Belohnung: <#7ff0dc>" + Math.round(m.rewardCrystals() * diff.rewards()) + " Kristalle"
                    + " <gray>+ " + m.rewardItems() + " Item" + (m.rewardItems() == 1 ? "" : "s"));
            var special = plugin.missions().mechanics().info(m);
            if (special != null) {
                lore.add("");
                lore.add("<gray>Besonderheit: <light_purple>" + special.name());
                lore.add("<dark_gray>" + special.shortHint());
            }
            lore.add("");
            if (plugin.missions().ready(m)) {
                lore.add("<yellow>Klicken zum Starten");
                if (plugin.structures().uses(m) && plugin.structures().placed(m.id()) == null) {
                    lore.add("<dark_gray>Beim ersten Start entsteht die " + plugin.structures().design(m).name() + ".");
                } else if (plugin.structures().uses(m) && plugin.structures().outdated(m.id())) {
                    lore.add("<dark_gray>Beim nächsten Start wird die " + plugin.structures().design(m).name() + " erweitert.");
                }
                lore.add("<dark_gray>Spieler im Umkreis von 10 Blöcken kommen mit.");
            } else {
                lore.add("<red>Noch nicht eingerichtet");
                lore.add("<dark_gray>Admin: /dc mission start-setzen " + m.id());
            }
            set(SLOTS[i++], icon(m.icon(), "<gold>" + m.name(), lore), e -> {
                player.closeInventory();
                // Teleport nicht direkt im Klick-Event, sondern im nächsten Tick
                plugin.getServer().getScheduler().runTask(plugin, () ->
                        plugin.missions().start(player, m, plugin.missions().difficulty(prof.difficulty)));
            });
        }

        if (plugin.arena().enabled()) {
            set(40, icon(Material.IRON_SWORD, "<red>PvP-Arena", "<gray>Duelle gegen andere Spieler.",
                    "<gray>Dein Score: <yellow>" + plugin.arena().scores().score(player.getUniqueId()), "",
                    "<gray>Wer verliert, verliert nichts.", "<yellow>Klicken zum Öffnen"), e -> {
                click();
                new ArenaMenu(plugin, player, theme, title).open();
            });
        }

        if (plugin.quests().enabled()) {
            set(42, QuestMenu.button(plugin, player), e -> {
                click();
                new QuestMenu(plugin, player).open();
            });
        }

        List<String> lore = new ArrayList<>();
        for (Difficulty d : plugin.missions().difficulties()) {
            lore.add((d.id().equals(diff.id()) ? "<white>▶ " : "<dark_gray>  ") + d.name());
        }
        lore.add("");
        lore.add("<yellow>Klicken zum Wechseln");
        set(49, icon(Material.COMPARATOR, "<gold>Schwierigkeit: " + diff.name(), lore), e -> cycle());
    }

    private void cycle() {
        List<Difficulty> list = new ArrayList<>(plugin.missions().difficulties());
        int idx = 0;
        for (int i = 0; i < list.size(); i++) if (list.get(i).id().equals(prof.difficulty)) idx = i;
        prof.difficulty = list.get((idx + 1) % list.size()).id();
        prof.dirty = true;
        click();
        redraw();
    }
}
