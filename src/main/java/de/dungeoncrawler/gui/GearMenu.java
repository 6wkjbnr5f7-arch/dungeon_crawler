package de.dungeoncrawler.gui;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.bedrock.Bedrock;
import de.dungeoncrawler.data.Profile;
import de.dungeoncrawler.gear.Gear;
import de.dungeoncrawler.gear.GearType;
import de.dungeoncrawler.hud.Glyphs;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * Ausrüstung & Lager.
 * Reihe 1: Nahkampf, Fernkampf, Rüstung, Info, 3 Artefakte.  Reihen 3–5: Lager (27 Plätze).
 * Klick auf Lager-Item = ausrüsten, Shift-Klick = zerlegen (Kristalle + Punkte zurück).
 * Bedrock-Spieler haben statt des Shift-Klicks einen Schalter „Zerlegen“ in der untersten Reihe.
 */
public final class GearMenu extends Menu {
    private static final int S_MELEE = 1, S_RANGED = 2, S_ARMOR = 3, S_INFO = 4, S_ART = 5, S_STASH = 18, S_SALVAGE = 45, S_QUESTS = 53;

    private final DungeonCrawler plugin;
    private final Profile prof;
    /** Artefakt aus dem Lager, das auf einen gewählten Platz wartet. */
    private int pendingArtifact = -1;
    private final boolean bedrock;
    /** Bedrock: Zerlegen ist eingeschaltet, jeder Klick auf ein Lager-Item zerlegt es. */
    private boolean salvaging;

    public GearMenu(DungeonCrawler plugin, Player player) {
        super(player, Glyphs.GuiTheme.GEAR, "Ausrüstung");
        this.plugin = plugin;
        this.bedrock = Bedrock.isBedrock(player);
        this.prof = plugin.dungeon().profile(player);
    }

    @Override
    protected void render() {
        equipped(S_MELEE, prof.melee, GearType.MELEE, "Nahkampfwaffe");
        equipped(S_RANGED, prof.ranged, GearType.RANGED, "Fernkampfwaffe");
        equipped(S_ARMOR, prof.armor, GearType.ARMOR, "Rüstung");
        for (int i = 0; i < Profile.ARTIFACT_SLOTS; i++) {
            final int idx = i;
            ItemStack art = prof.artifacts[i];
            if (art == null) {
                set(S_ART + i, icon(pendingArtifact >= 0 ? Material.LIME_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE,
                        "<gray>Artefakt-Platz " + (i + 1), "<dark_gray>leer"), e -> artifactSlot(idx));
            } else {
                List<String> extra = pendingArtifact >= 0
                        ? List.of("", "<green>Klicken: hier einsetzen")
                        : List.of("", "<yellow>Klicken: ins Lager legen");
                set(S_ART + i, withLore(art, extra), e -> artifactSlot(idx));
            }
        }

        int needed = plugin.dungeon().xpNeeded(prof.level);
        set(S_INFO, icon(Material.NETHER_STAR, "<gold>" + player.getName(),
                "<gray>Stufe: <gold>" + prof.level,
                "<gray>Erfahrung: <white>" + prof.xp + " / " + needed,
                "<gray>Verzauberungspunkte: <aqua>" + prof.points,
                "<gray>Kristalle: <#7ff0dc>" + prof.crystals,
                "",
                "<dark_gray>Klick auf Lager-Item: ausrüsten",
                "<dark_gray>" + (bedrock ? "Schalter „Zerlegen“ unten: Kristalle zurück" : "Shift-Klick: zerlegen (Kristalle zurück)")), null);

        for (int i = 0; i < Profile.STASH_SIZE; i++) {
            if (i >= prof.stash.size()) break;
            final int idx = i;
            Gear g = Gear.read(prof.stash.get(i), plugin.catalog());
            ItemStack shown = prof.stash.get(i);
            if (g != null) {
                String use = pendingArtifact == i ? "<green>Wähle oben einen Artefakt-Platz" : "<yellow>Klicken: ausrüsten";
                String salvage = "zerlegen (+" + g.salvageValue() + " Kristalle" + (g.spent > 0 ? ", +" + g.spent + " Punkte" : "") + ")";
                shown = withLore(g.toItem(plugin.catalog()), !bedrock ? List.of("", use, "<red>Shift-Klick: " + salvage)
                        : List.of("", salvaging ? "<red>Klicken: " + salvage : use));
            }
            set(S_STASH + i, shown, e -> stashClick(idx, e));
        }
        if (bedrock) {
            set(S_SALVAGE, salvaging
                            ? icon(Material.LIME_DYE, "<red>Zerlegen: an", "<gray>Klick auf ein Lager-Item zerlegt es.", "<yellow>Klicken: ausschalten")
                            : icon(Material.GRAY_DYE, "<gray>Zerlegen: aus", "<gray>Klick auf ein Lager-Item rüstet es aus.", "<yellow>Klicken: einschalten"),
                    e -> {
                        salvaging = !salvaging;
                        pendingArtifact = -1;
                        click();
                        redraw();
                    });
        }
        if (plugin.quests().enabled()) {
            set(S_QUESTS, QuestMenu.button(plugin, player), e -> {
                click();
                new QuestMenu(plugin, player).open();
            });
        }
        set(49, icon(Material.BARRIER, "<red>Schließen"), e -> player.closeInventory());
    }

    private void equipped(int slot, ItemStack item, GearType type, String label) {
        if (item == null) {
            set(slot, icon(Material.GRAY_STAINED_GLASS_PANE, "<gray>" + label, "<dark_gray>leer"), null);
            return;
        }
        set(slot, withLore(item, List.of("", "<yellow>Klicken: ins Lager legen")), e -> unequip(type));
    }

    private void unequip(GearType type) {
        if (prof.stashFull()) {
            deny("Dein Lager ist voll.");
            return;
        }
        ItemStack it = switch (type) {
            case MELEE -> prof.melee;
            case RANGED -> prof.ranged;
            case ARMOR -> prof.armor;
            default -> null;
        };
        if (it == null) return;
        prof.stash.add(it);
        switch (type) {
            case MELEE -> prof.melee = null;
            case RANGED -> prof.ranged = null;
            case ARMOR -> prof.armor = null;
            default -> {}
        }
        changed();
    }

    private void artifactSlot(int idx) {
        if (pendingArtifact >= 0 && pendingArtifact < prof.stash.size()) {
            ItemStack incoming = prof.stash.remove(pendingArtifact);
            ItemStack old = prof.artifacts[idx];
            prof.artifacts[idx] = incoming;
            if (old != null) prof.stash.add(old);
            pendingArtifact = -1;
            changed();
            return;
        }
        if (prof.artifacts[idx] == null) return;
        if (prof.stashFull()) {
            deny("Dein Lager ist voll.");
            return;
        }
        prof.stash.add(prof.artifacts[idx]);
        prof.artifacts[idx] = null;
        changed();
    }

    private void stashClick(int idx, InventoryClickEvent e) {
        if (idx >= prof.stash.size()) return;
        ItemStack item = prof.stash.get(idx);
        Gear g = Gear.read(item, plugin.catalog());
        if (g == null) {
            prof.stash.remove(idx);
            changed();
            return;
        }
        if (bedrock ? salvaging : e.isShiftClick()) {
            prof.stash.remove(idx);
            prof.crystals += g.salvageValue();
            prof.points += g.spent;
            player.playSound(player.getLocation(), Sound.BLOCK_GRINDSTONE_USE, 0.7f, 1.2f);
            pendingArtifact = -1;
            changed();
            return;
        }
        switch (g.def.type()) {
            case MELEE -> swap(idx, prof.melee, it -> prof.melee = it);
            case RANGED -> swap(idx, prof.ranged, it -> prof.ranged = it);
            case ARMOR -> swap(idx, prof.armor, it -> prof.armor = it);
            case ARTIFACT -> {
                for (int i = 0; i < Profile.ARTIFACT_SLOTS; i++) {
                    if (prof.artifacts[i] == null) {
                        prof.artifacts[i] = prof.stash.remove(idx);
                        changed();
                        return;
                    }
                }
                pendingArtifact = pendingArtifact == idx ? -1 : idx; // alle Plätze belegt -> Platz wählen
                click();
                redraw();
            }
        }
    }

    private void swap(int idx, ItemStack current, java.util.function.Consumer<ItemStack> setter) {
        ItemStack incoming = prof.stash.remove(idx);
        setter.accept(incoming);
        if (current != null) prof.stash.add(idx, current);
        changed();
    }

    private void changed() {
        prof.dirty = true;
        player.playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_GENERIC, 0.6f, 1.1f);
        plugin.dungeon().applyLoadout(player);
        redraw();
    }
}
