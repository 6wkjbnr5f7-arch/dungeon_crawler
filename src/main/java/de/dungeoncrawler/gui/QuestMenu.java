package de.dungeoncrawler.gui;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.hud.Glyphs;
import de.dungeoncrawler.quest.QuestDef;
import de.dungeoncrawler.quest.QuestManager;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** Quest-Übersicht: oben tägliche und wöchentliche Quests, dahinter je eine Seite für Abenteuer und Meilensteine. */
public final class QuestMenu extends Menu {
    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};

    private final DungeonCrawler plugin;
    private final QuestManager quests;
    /** Geöffnete Seite: null = Übersicht, sonst STORY oder MILESTONE. */
    private QuestDef.Group page;
    /** Erste Quest auf der geöffneten Seite, falls es mehr gibt, als hineinpassen. */
    private int offset;

    public QuestMenu(DungeonCrawler plugin, Player player) {
        super(player, Glyphs.GuiTheme.MISSIONS, "Quests");
        this.plugin = plugin;
        this.quests = plugin.quests();
    }

    @Override
    protected void render() {
        if (page == null) overview();
        else group();
        List<QuestDef> ready = quests.claimable(player);
        if (!ready.isEmpty()) {
            set(53, glow(icon(Material.CHEST, "<green>Alles abholen", "<gray>Fertige Quests: <white>" + ready.size(), "",
                    "<yellow>Klicken: alle Belohnungen abholen")), e -> claim(ready));
        }
    }

    private void overview() {
        set(4, icon(Material.WRITABLE_BOOK, "<gold>So funktionieren Quests", "<gray>Fortschritt zählt von selbst.",
                "<gray>Ist eine Quest geschafft, klickst du sie", "<gray>hier an und bekommst die Belohnung.", "",
                "<gray>Gegner in Missionen zählen für die", "<gray>ganze Gruppe."), null);
        row(10, QuestDef.Group.DAILY, Material.CLOCK, "Tägliche Quests");
        row(19, QuestDef.Group.WEEKLY, Material.COMPASS, "Wöchentliche Quests");
        pageButton(30, QuestDef.Group.STORY, Material.FILLED_MAP, "Abenteuer", "<gray>Eine Quest für jede Mission.");
        pageButton(32, QuestDef.Group.MILESTONE, Material.GOLD_INGOT, "Meilensteine", "<gray>Große Ziele für lange Zeit.");
        set(49, icon(Material.ARROW, "<gray>Zu den Missionen"), e -> {
            click();
            new MissionMenu(plugin, player, Glyphs.GuiTheme.MISSIONS, "Missionen").open();
        });
    }

    private void row(int slot, QuestDef.Group group, Material mat, String title) {
        List<QuestDef> list = quests.active(player, group);
        if (list.isEmpty()) return;
        set(slot, icon(mat, "<gold>" + title, "<gray>Neue Quests in <white>" + quests.timeLeft(group)), null);
        for (int i = 0; i < Math.min(QuestManager.MAX_ACTIVE, list.size()); i++) quest(slot + 1 + i, list.get(i));
    }

    private void pageButton(int slot, QuestDef.Group group, Material mat, String title, String info) {
        List<QuestDef> list = quests.active(player, group);
        if (list.isEmpty()) return;
        long done = list.stream().filter(q -> quests.claimed(player, q)).count();
        long ready = list.stream().filter(q -> quests.claimable(player, q)).count();
        List<String> lore = new ArrayList<>(List.of(info, "<gray>Abgeschlossen: <white>" + done + "/" + list.size()));
        if (ready > 0) lore.add("<green>Belohnungen bereit: " + ready);
        lore.add("");
        lore.add("<yellow>Klicken zum Öffnen");
        ItemStack it = icon(mat, "<gold>" + title, lore);
        set(slot, ready > 0 ? glow(it) : it, e -> show(group, 0));
    }

    private void group() {
        List<QuestDef> list = quests.active(player, page);
        for (int i = 0; i < SLOTS.length && offset + i < list.size(); i++) quest(SLOTS[i], list.get(offset + i));
        if (offset > 0) set(48, icon(Material.ARROW, "<gray>Vorherige Seite"), e -> show(page, Math.max(0, offset - SLOTS.length)));
        if (offset + SLOTS.length < list.size()) set(50, icon(Material.ARROW, "<gray>Nächste Seite"), e -> show(page, offset + SLOTS.length));
        set(49, icon(Material.BARRIER, "<gray>Zurück"), e -> show(null, 0));
    }

    private void show(QuestDef.Group group, int from) {
        page = group;
        offset = from;
        click();
        redraw();
    }

    private void quest(int slot, QuestDef q) {
        if (quests.claimed(player, q)) {
            set(slot, icon(Material.LIME_DYE, "<green>✔ " + q.name(), "<gray>" + q.description(), "", "<dark_gray>Belohnung abgeholt"), null);
            return;
        }
        int have = quests.progress(player, q);
        boolean done = have >= q.amount();
        List<String> lore = new ArrayList<>();
        lore.add("<gray>" + q.description());
        lore.add("");
        int filled = (int) (10L * have / q.amount());
        lore.add("<green>" + "■".repeat(filled) + "<dark_gray>" + "■".repeat(10 - filled) + " <white>" + have + "/" + q.amount());
        lore.add("");
        lore.add("<gray>Belohnung:");
        int crystals = quests.crystals(player, q), xp = quests.xp(player, q), points = q.reward().points();
        if (crystals > 0) lore.add(" <#7ff0dc>" + crystals + " Kristalle");
        if (xp > 0) lore.add(" <white>" + xp + " EP");
        if (points > 0) lore.add(" <aqua>" + points + (points == 1 ? " Verzauberungspunkt" : " Verzauberungspunkte"));
        String item = q.reward().item();
        if (!item.isEmpty()) lore.add(" <light_purple>" + (item.equals("random") ? "Ein zufälliges Item" : plugin.catalog().get(item).name()));
        if (done) {
            lore.add("");
            lore.add("<yellow>Klicken: Belohnung abholen");
        }
        ItemStack it = icon(q.icon(), (done ? "<green>" : "<gold>") + q.name(), lore);
        set(slot, done ? glow(it) : it, done ? e -> claim(List.of(q)) : null);
    }

    private void claim(List<QuestDef> list) {
        boolean any = false;
        for (QuestDef q : list) {
            String err = quests.claim(player, q);
            if (err != null) {
                deny(err);
                break;
            }
            any = true;
        }
        if (any) player.playSound(player.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.6f, 1.2f);
        redraw();
    }

    /** Knopf für andere Menüs; leuchtet, wenn eine Belohnung bereitliegt. */
    static ItemStack button(DungeonCrawler plugin, Player p) {
        int ready = plugin.quests().claimable(p).size();
        ItemStack it = icon(Material.WRITABLE_BOOK, "<gold>Quests", "<gray>Tägliche Aufgaben, Abenteuer und", "<gray>Meilensteine mit Belohnungen.", "",
                ready > 0 ? "<green>Belohnungen bereit: " + ready : "<gray>Neue tägliche Quests in <white>" + plugin.quests().timeLeft(QuestDef.Group.DAILY),
                "<yellow>Klicken zum Öffnen");
        return ready > 0 ? glow(it) : it;
    }

    static ItemStack glow(ItemStack it) {
        ItemMeta meta = it.getItemMeta();
        meta.setEnchantmentGlintOverride(true);
        it.setItemMeta(meta);
        return it;
    }
}
