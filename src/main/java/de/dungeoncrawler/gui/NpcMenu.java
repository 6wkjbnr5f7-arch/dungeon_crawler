package de.dungeoncrawler.gui;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.arena.ArenaManager;
import de.dungeoncrawler.arena.NpcSetup;
import de.dungeoncrawler.arena.NpcSkill;
import de.dungeoncrawler.data.Profile;
import de.dungeoncrawler.gear.Ench;
import de.dungeoncrawler.gear.Gear;
import de.dungeoncrawler.gear.GearType;
import de.dungeoncrawler.gear.ItemDef;
import de.dungeoncrawler.hud.Glyphs;
import de.dungeoncrawler.potion.Tonic;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Einstellungen für den NPC-Gegner der Arena: Können, fertige Ausrüstungen, einzelne Teile, Stärke und Verzauberungen. */
public final class NpcMenu extends Menu {
    private static final Material[] SKILL_ICONS = {Material.WOODEN_SWORD, Material.STONE_SWORD, Material.IRON_SWORD,
            Material.DIAMOND_SWORD, Material.NETHERITE_SWORD};
    private static final Material[] PRESET_ICONS = {Material.LEATHER_CHESTPLATE, Material.CHAINMAIL_CHESTPLATE,
            Material.IRON_CHESTPLATE, Material.DIAMOND_CHESTPLATE};

    private final DungeonCrawler plugin;
    private final Glyphs.GuiTheme theme;
    private final String backTitle;
    private final Profile prof;
    private final NpcSetup setup;
    /** Zurück zur Team-Aufstellung; null = Einzelkampf. */
    private final Runnable back;

    public NpcMenu(DungeonCrawler plugin, Player player, Glyphs.GuiTheme theme, String backTitle) {
        super(player, theme, "NPC-Gegner");
        this.plugin = plugin;
        this.theme = theme;
        this.backTitle = backTitle;
        this.prof = plugin.dungeon().profile(player);
        this.setup = NpcSetup.load(plugin, prof);
        this.back = null;
        save(); // eine gewürfelte Erstausrüstung bleibt beim nächsten Öffnen dieselbe
    }

    /** Einstellungen eines NPCs in einem Team; Änderungen gelten sofort, {@code back} öffnet wieder die Aufstellung. */
    public NpcMenu(DungeonCrawler plugin, Player player, Glyphs.GuiTheme theme, NpcSetup setup, Runnable back) {
        super(player, theme, "NPC im Team");
        this.plugin = plugin;
        this.theme = theme;
        this.backTitle = "";
        this.prof = plugin.dungeon().profile(player);
        this.setup = setup;
        this.back = back;
    }

    private void save() {
        if (back == null) setup.save(prof);
    }

    /** Änderung übernehmen, speichern und neu zeichnen. */
    private void change(Runnable r) {
        r.run();
        save();
        click();
        redraw();
    }

    @Override
    protected void render() {
        set(4, icon(Material.BOOK, "<gold>So funktioniert es", "<gray>Oben: wie gut der NPC kämpft.",
                "<gray>Darunter: fertige Ausrüstungen.", "<gray>Dann jedes Teil einzeln, zum Ändern anklicken.",
                "<gray>Unten: Stärke und Verzauberungen seiner Teile.", "",
                "<gray>Artefakte und Tränke benutzt er im Kampf selbst.", "<green>Wer verliert, verliert nichts."), null);

        NpcSkill[] skills = NpcSkill.values();
        for (int i = 0; i < skills.length; i++) {
            NpcSkill s = skills[i];
            set(11 + i, choice(SKILL_ICONS[i], s.color + s.label, setup.skill == s, List.of("<gray>" + s.description)),
                    e -> change(() -> setup.skill = s));
        }

        NpcSetup.Preset[] presets = NpcSetup.Preset.values();
        int own = NpcSetup.ownPower(plugin, prof);
        for (int i = 0; i < presets.length; i++) {
            NpcSetup.Preset p = presets[i];
            set(20 + i, icon(PRESET_ICONS[i], "<white>Ausrüstung: " + p.label, "<gray>Stärke: <yellow>" + Math.clamp(own + p.power, 1, NpcSetup.MAX_POWER)
                    + " <dark_gray>(deine: " + own + ")", "<gray>Verzauberungen: <aqua>" + (p.enchant == 0 ? "keine" : "Stufe " + p.enchant), "",
                    "<yellow>Klicken: neu zusammenstellen"), e -> change(() -> setup.apply(plugin, prof, p)));
        }
        set(24, choice(Material.PLAYER_HEAD, "<white>Ausrüstung: genau wie meine", setup.mirror,
                List.of("<gray>Dieselben Waffen, Rüstung, Artefakte", "<gray>und Tränke mit denselben Werten.")), e -> change(() -> setup.mirror = true));

        NpcSetup.Kit kit = setup.kit(plugin, prof);
        gearSlot(27, "Nahkampfwaffe", GearType.MELEE, kit.melee(), id -> setup.melee = id);
        gearSlot(28, "Fernkampfwaffe", GearType.RANGED, kit.ranged(), id -> setup.ranged = id);
        gearSlot(29, "Rüstung", GearType.ARMOR, kit.armor(), id -> setup.armor = id);
        for (int i = 0; i < 3; i++) {
            int slot = i;
            Gear g = setup.mirror ? i < kit.artifacts().size() ? kit.artifacts().get(i) : null : setup.gear(plugin.catalog(), setup.artifacts[i]);
            gearSlot(30 + i, "Artefakt " + (i + 1), GearType.ARTIFACT, g, id -> put(setup.artifacts, slot, id));
            Tonic t = setup.mirror ? i < kit.tonics().size() ? kit.tonics().get(i) : null : plugin.tonics().get(setup.tonics[i]);
            tonicSlot(33 + i, i, t);
        }

        if (setup.mirror) {
            set(40, icon(Material.ANVIL, "<yellow>Stärke wie deine Ausrüstung", "<dark_gray>Klick auf ein Teil oben, um es zu ändern."), null);
        } else {
            step(37, Material.RED_DYE, -5);
            step(38, Material.RED_DYE, -1);
            set(39, icon(Material.ANVIL, "<yellow>Stärke: " + setup.power, "<gray>Deine Ausrüstung: <yellow>" + own), null);
            step(40, Material.LIME_DYE, 1);
            step(41, Material.LIME_DYE, 5);
            set(43, icon(Material.ENCHANTED_BOOK, "<aqua>Verzauberungen: " + (setup.enchant == 0 ? "keine" : "Stufe " + setup.enchant),
                    "<gray>Gilt für Waffen und Rüstung.", "", "<yellow>Klicken: nächste Stufe"),
                    e -> change(() -> setup.enchant = (setup.enchant + 1) % (Ench.MAX_LEVEL + 1)));
        }

        if (back != null) {
            set(49, icon(Material.LIME_CONCRETE, "<green><bold>Fertig", "<gray>Zurück zu den Teams"), e -> {
                click();
                back.run();
            });
            return;
        }
        set(45, icon(Material.ARROW, "<gray>Zurück zur Arena"), e -> {
            click();
            new ArenaMenu(plugin, player, theme, backTitle).open();
        });
        ArenaManager.Reward r = plugin.arena().npcReward(player, setup);
        set(49, icon(Material.LIME_CONCRETE, "<green><bold>Kampf starten", "<gray>Gegner: " + setup.skill.color + setup.skill.fighter + " (" + setup.skill.label + ")", "",
                "<gray>Dein Sieg bringt:", "<#7ff0dc>" + r.crystals() + " Kristalle <gray>· " + r.xp() + " EP",
                "<gray>" + Math.round(r.itemChance() * 100) + " % Chance auf ein Item", "<dark_gray>Keine Score-Punkte."), e -> {
            save();
            player.closeInventory();
            // Teleport nicht direkt im Klick-Event, sondern im nächsten Tick
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) plugin.arena().fightNpc(player, setup);
            });
        });
    }

    private void step(int slot, Material dye, int by) {
        set(slot, icon(dye, "<white>Stärke " + (by > 0 ? "+" : "−") + Math.abs(by)),
                e -> change(() -> setup.power = Math.clamp(setup.power + by, 1, NpcSetup.MAX_POWER)));
    }

    private static ItemStack choice(Material mat, String name, boolean selected, List<String> lore) {
        List<String> lines = new ArrayList<>(lore);
        lines.add("");
        lines.add(selected ? "<green>✔ Ausgewählt" : "<yellow>Klicken zum Auswählen");
        ItemStack it = icon(mat, name, lines);
        if (selected) {
            ItemMeta meta = it.getItemMeta();
            meta.setEnchantmentGlintOverride(true);
            it.setItemMeta(meta);
        }
        return it;
    }

    /** Dasselbe Teil nicht doppelt: es wandert vom anderen Platz hierher. */
    private static void put(String[] slots, int slot, String id) {
        for (int i = 0; i < slots.length; i++) if (!id.isEmpty() && slots[i].equals(id)) slots[i] = "";
        slots[slot] = id;
    }

    private void gearSlot(int slot, String label, GearType type, Gear g, Consumer<String> pick) {
        ItemStack it = g == null ? icon(Material.LIGHT_GRAY_STAINED_GLASS_PANE, "<gray>" + label + ": leer", "<yellow>Klicken zum Auswählen")
                : withLore(g.toItem(plugin.catalog()), List.of("", "<dark_gray>" + label, "<yellow>Klicken zum Ändern"));
        set(slot, it, e -> {
            click();
            List<Option> options = new ArrayList<>();
            NpcSetup shown = setup.copy(); // Werte so zeigen, wie sie nach der Auswahl gelten
            shown.unmirror(plugin, prof);
            for (ItemDef d : NpcSetup.choices(plugin.catalog(), type)) options.add(new Option(d.id(), shown.gear(plugin.catalog(), d.id()).toItem(plugin.catalog())));
            new Picker(label, options, pick).open();
        });
    }

    private void tonicSlot(int slot, int index, Tonic t) {
        String label = "Trank " + (index + 1);
        ItemStack it = t == null ? icon(Material.LIGHT_GRAY_STAINED_GLASS_PANE, "<gray>" + label + ": leer", "<yellow>Klicken zum Auswählen")
                : plugin.tonics().item(t, List.of("", "<dark_gray>" + label, "<yellow>Klicken zum Ändern"));
        set(slot, it, e -> {
            click();
            List<Option> options = new ArrayList<>();
            for (Tonic o : plugin.tonics().all()) options.add(new Option(o.id(), plugin.tonics().item(o, null)));
            new Picker(label, options, id -> put(setup.tonics, index, id)).open();
        });
    }

    private record Option(String id, ItemStack icon) {}

    /** Auswahl eines Teils; danach geht es zurück in dieses Menü. */
    private final class Picker extends Menu {
        private static final int PER_PAGE = 45;

        private final List<Option> options;
        private final Consumer<String> pick;
        private int page;

        Picker(String label, List<Option> options, Consumer<String> pick) {
            super(NpcMenu.this.player, theme, label);
            this.options = options;
            this.pick = pick;
        }

        private void choose(String id) {
            setup.unmirror(plugin, prof);
            pick.accept(id);
            save();
            click();
            NpcMenu.this.open();
        }

        @Override
        protected void render() {
            int pages = Math.max(1, (options.size() + PER_PAGE - 1) / PER_PAGE);
            for (int i = 0; i < PER_PAGE && page * PER_PAGE + i < options.size(); i++) {
                Option o = options.get(page * PER_PAGE + i);
                set(i, withLore(o.icon, List.of("", "<yellow>Klicken: dem NPC geben")), e -> choose(o.id));
            }
            set(45, icon(Material.ARROW, "<gray>Zurück"), e -> {
                click();
                NpcMenu.this.open();
            });
            set(49, icon(Material.BARRIER, "<red>Platz leer lassen"), e -> choose(""));
            if (pages > 1) set(53, icon(Material.PAPER, "<gray>Seite " + (page + 1) + " von " + pages, "<yellow>Klicken: nächste Seite"), e -> {
                page = (page + 1) % pages;
                click();
                redraw();
            });
        }
    }
}
