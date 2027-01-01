package de.dungeoncrawler.gui;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.arena.ArenaManager;
import de.dungeoncrawler.arena.NpcSetup;
import de.dungeoncrawler.arena.Side;
import de.dungeoncrawler.arena.TeamSetup;
import de.dungeoncrawler.arena.TeamSetup.Member;
import de.dungeoncrawler.arena.Teams;
import de.dungeoncrawler.boss.MobType;
import de.dungeoncrawler.data.Profile;
import de.dungeoncrawler.hud.Glyphs;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Team-Kampf zusammenstellen: zwei Seiten, jeder Platz ein Spieler, NPC oder Monster. Nur der Gastgeber ändert etwas. */
public final class TeamMenu extends Menu {
    private static final int[][] SLOTS = {{18, 19, 20, 27, 28, 29}, {24, 25, 26, 33, 34, 35}};
    private static final Map<String, Material> COMMON_ICONS = Map.of("ZOMBIE", Material.ZOMBIE_HEAD, "HUSK", Material.SAND,
            "SKELETON", Material.SKELETON_SKULL, "STRAY", Material.POWDER_SNOW_BUCKET, "SPIDER", Material.STRING,
            "PILLAGER", Material.CROSSBOW, "VINDICATOR", Material.IRON_AXE);

    private final DungeonCrawler plugin;
    private final Glyphs.GuiTheme theme;
    private final String backTitle;
    private final Teams teams;
    private TeamSetup setup;

    public TeamMenu(DungeonCrawler plugin, Player player, Glyphs.GuiTheme theme, String backTitle) {
        super(player, theme, "Team-Kampf");
        this.plugin = plugin;
        this.theme = theme;
        this.backTitle = backTitle;
        this.teams = plugin.arena().teams();
        this.setup = teams.of(player);
    }

    /** Jemand anderes hat etwas geändert (Zusage, Absage). */
    public void refresh() {
        redraw();
    }

    private Profile host() {
        Player h = Bukkit.getPlayer(setup.host);
        return plugin.dungeon().profile(h == null ? player : h);
    }

    private boolean own() {
        return setup.host.equals(player.getUniqueId());
    }

    @Override
    protected void render() {
        setup = teams.of(player);
        teams.expire(setup);
        int max = TeamSetup.maxSize(plugin);
        set(4, icon(Material.BOOK, "<gold>So funktioniert es", "<gray>Stell zwei Teams zusammen, in jedem dürfen",
                "<gray>Spieler, NPCs und Monster gemischt sein.", "", "<gray>Wer besiegt ist, sieht von den Rängen aus zu.",
                "<gray>Es gewinnt das Team, das zuletzt noch steht.", "", "<gray>Je stärker das andere Team im Vergleich",
                "<gray>zu deinem ist, desto größer die Belohnung.", "<gray>Score-Punkte gibt es nur gegen Spieler.", "<green>Wer verliert, verliert nichts."), null);
        for (int side = 0; side < 2; side++) {
            Side s = Side.of(side);
            List<Member> members = setup.side(side);
            set(side == 0 ? 10 : 16, icon(s.banner, s.color + "<bold>" + s.label, "<gray>" + members.size() + " von " + max + " Plätzen besetzt"), null);
            for (int i = 0; i < Math.min(max, SLOTS[side].length); i++) {
                int at = side;
                if (i < members.size()) {
                    Member m = members.get(i);
                    List<String> lore = describe(m);
                    if (own()) {
                        lore.add("");
                        lore.add("<yellow>Klicken zum Ändern");
                    }
                    set(SLOTS[side][i], portrait(m, lore), own() ? e -> {
                        click();
                        new Edit(m).open();
                    } : null);
                } else if (own()) {
                    set(SLOTS[side][i], icon(s.pane, "<gray>Freier Platz", "<yellow>Klicken zum Hinzufügen"), e -> {
                        click();
                        new Add(at).open();
                    });
                } else {
                    set(SLOTS[side][i], icon(s.pane, "<gray>Freier Platz"), null);
                }
            }
        }
        set(22, icon(Material.IRON_SWORD, "<white>gegen"), null);

        Member self = setup.member(player.getUniqueId());
        if (self == null) {
            set(40, icon(Material.ENDER_EYE, "<gray>Du siehst nur zu", "<dark_gray>Willst du mitkämpfen, setz dich auf einen freien Platz."), null);
        } else {
            int side = setup.side(0).contains(self) ? 0 : 1;
            ArenaManager.Reward r = plugin.arena().teamReward(player.getUniqueId(), side, setup, host());
            List<String> lore = new ArrayList<>();
            if (r.points() > 0) lore.add("<yellow>+" + r.points() + " Punkte");
            lore.add("<#7ff0dc>" + r.crystals() + " Kristalle <gray>· " + r.xp() + " EP");
            lore.add("<gray>" + Math.round(r.itemChance() * 100) + " % Chance auf ein Item");
            set(40, icon(Material.GOLD_INGOT, "<gold>Dein Sieg bringt", lore), null);
        }

        set(45, icon(Material.ARROW, "<gray>Zurück zur Arena"), e -> {
            click();
            new ArenaMenu(plugin, player, theme, backTitle).open();
        });
        if (!own()) {
            set(49, icon(Material.CLOCK, "<yellow>Der Gastgeber startet den Kampf"), null);
            set(53, icon(Material.BARRIER, "<red>Team verlassen"), e -> {
                click();
                teams.leave(player);
                redraw();
            });
            return;
        }
        String missing = teams.missing(setup);
        if (missing != null) {
            set(49, icon(Material.GRAY_CONCRETE, "<gray>Noch nicht bereit", "<red>" + missing, "", "<yellow>Klicken zum Aktualisieren"), e -> {
                click();
                redraw();
            });
        } else {
            set(49, icon(Material.LIME_CONCRETE, "<green><bold>Kampf starten"), e -> {
                player.closeInventory();
                // Teleport nicht direkt im Klick-Event, sondern im nächsten Tick
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (player.isOnline()) teams.start(player);
                });
            });
        }
        set(53, icon(Material.BARRIER, "<red>Teams leeren", "<gray>Alle Plätze außer deinem werden frei."), e -> {
            click();
            teams.reset(player);
            redraw();
        });
    }

    // ------------------------------------------------------------ Darstellung

    private List<String> describe(Member m) {
        List<String> out = new ArrayList<>();
        if (m.npc != null) {
            out.add("<gray>NPC, Können: " + m.npc.skill.color + m.npc.skill.label);
            out.add(m.npc.mirror ? "<gray>Ausrüstung wie die des Gastgebers" : "<gray>Stärke der Ausrüstung: <yellow>" + m.npc.power);
        } else if (m.monster != null) {
            MobType t = plugin.mobs().has(m.monster) ? plugin.mobs().type(m.monster) : null;
            out.add("<gray>" + (t == null ? "Monster" : t.boss ? "Boss" : "Spezialgegner") + ", Stärke: <yellow>" + m.level.label);
            if (t != null && !t.info.isEmpty()) out.add("<dark_gray>" + t.info);
        } else {
            out.add("<gray>Score: <yellow>" + plugin.arena().scores().score(m.player));
            if (!m.accepted) out.add("<yellow>Eingeladen, noch keine Antwort");
            else if (m.player.equals(setup.host)) out.add("<gray>Gastgeber");
        }
        return out;
    }

    private ItemStack portrait(Member m, List<String> lore) {
        if (m.player != null) return head(m.player, (m.accepted ? "<gold>" : "<gray>") + m.name, lore);
        if (m.npc != null) return icon(Material.ARMOR_STAND, m.npc.skill.color + m.label(), lore);
        return icon(monsterIcon(m.monster), "<white>" + m.name, lore);
    }

    private static ItemStack head(java.util.UUID id, String name, List<String> lore) {
        ItemStack it = icon(Material.PLAYER_HEAD, name, lore);
        Player p = Bukkit.getPlayer(id);
        if (p != null && it.getItemMeta() instanceof SkullMeta meta) {
            meta.setOwningPlayer(p);
            it.setItemMeta(meta);
        }
        return it;
    }

    private Material monsterIcon(String id) {
        Material common = COMMON_ICONS.get(id);
        if (common != null) return common;
        MobType t = plugin.mobs().type(id);
        if (t.boss) return Material.NETHER_STAR;
        Material egg = Material.matchMaterial(t.base().name() + "_SPAWN_EGG");
        return egg == null ? Material.SPAWNER : egg;
    }

    // ------------------------------------------------------------ Platz besetzen

    private abstract class Sub extends Menu {
        Sub(String title) {
            super(TeamMenu.this.player, theme, title);
        }

        void back() {
            click();
            TeamMenu.this.open();
        }

        void backButton() {
            set(45, icon(Material.ARROW, "<gray>Zurück zu den Teams"), e -> back());
        }
    }

    private boolean full(int side) {
        return setup.side(side).size() >= TeamSetup.maxSize(plugin);
    }

    /** Was soll auf den freien Platz? */
    private final class Add extends Sub {
        private final int side;

        Add(int side) {
            super("Wer kommt dazu?");
            this.side = side;
        }

        @Override
        protected void render() {
            if (setup.member(player.getUniqueId()) == null) {
                set(13, head(player.getUniqueId(), "<gold>Ich selbst", List.of("<yellow>Klicken: mitkämpfen")), e -> {
                    if (!full(side)) setup.side(side).add(Member.player(player.getUniqueId(), player.getName()));
                    back();
                });
            }
            set(20, icon(Material.PLAYER_HEAD, "<gold>Spieler", "<gray>Lädt einen Spieler ein, der gerade", "<gray>im Dungeon ist.", "", "<yellow>Klicken zum Auswählen"), e -> {
                click();
                new PickPlayer(side).open();
            });
            if (plugin.arena().npcsEnabled()) {
                set(22, icon(Material.ARMOR_STAND, "<gold>NPC", "<gray>Kämpfer in Spielerform mit Waffen, Artefakten",
                        "<gray>und Tränken. Können und Ausrüstung", "<gray>stellst du danach ein.", "", "<yellow>Klicken zum Hinzufügen"), e -> {
                    if (full(side)) {
                        back();
                        return;
                    }
                    click();
                    NpcSetup npc = NpcSetup.load(plugin, host());
                    setup.side(side).add(Member.npc(npc));
                    new NpcMenu(plugin, player, theme, npc, TeamMenu.this::open).open();
                });
            }
            set(24, icon(Material.ZOMBIE_HEAD, "<gold>Monster", "<gray>Bosse, Spezialgegner und gewöhnliche", "<gray>Monster mit ihren Fähigkeiten.", "", "<yellow>Klicken zum Auswählen"), e -> {
                click();
                new PickMonster(side).open();
            });
            backButton();
        }
    }

    private final class PickPlayer extends Sub {
        private final int side;

        PickPlayer(int side) {
            super("Spieler einladen");
            this.side = side;
        }

        @Override
        protected void render() {
            List<Player> list = new ArrayList<>(plugin.arena().available(player));
            list.removeIf(p -> setup.member(p.getUniqueId()) != null);
            if (list.isEmpty()) set(22, icon(Material.GRAY_DYE, "<gray>Gerade ist niemand frei", "<dark_gray>Andere Spieler im Dungeon erscheinen hier."), null);
            for (int i = 0; i < Math.min(45, list.size()); i++) {
                Player p = list.get(i);
                set(i, head(p.getUniqueId(), "<gold>" + p.getName(), List.of("<gray>Score: <yellow>" + plugin.arena().scores().score(p.getUniqueId()), "",
                        "<yellow>Klicken zum Einladen")), e -> {
                    if (p.isOnline()) teams.invite(player, setup, side, p);
                    else deny("Der Spieler ist nicht mehr da.");
                    back();
                });
            }
            backButton();
        }
    }

    private final class PickMonster extends Sub {
        private final int side;

        PickMonster(int side) {
            super("Monster auswählen");
            this.side = side;
        }

        private void add(String id) {
            if (!full(side)) setup.side(side).add(Member.monster(plugin, id));
            back();
        }

        private void option(int slot, String id, String name, String info) {
            List<String> lore = new ArrayList<>();
            if (!info.isEmpty()) lore.add("<gray>" + info);
            lore.add("");
            lore.add("<yellow>Klicken: ins Team holen");
            set(slot, icon(monsterIcon(id), name, lore), e -> add(id));
        }

        @Override
        protected void render() {
            List<MobType> bosses = new ArrayList<>(), elites = new ArrayList<>();
            for (MobType t : plugin.mobs().types()) if (t.arena && !t.hidden) (t.boss ? bosses : elites).add(t);
            int slot = 0;
            for (MobType t : bosses) if (slot < 9 * 2) option(slot++, t.id, "<red>" + t.name, t.info);
            slot = (slot + 8) / 9 * 9;
            for (MobType t : elites) if (slot < 45) option(slot++, t.id, "<gold>" + t.name, t.info);
            slot = 46;
            for (Map.Entry<String, String> e : TeamSetup.COMMON.entrySet()) if (slot < 54) option(slot++, e.getKey(), "<white>" + e.getValue(), "");
            backButton();
        }
    }

    // ------------------------------------------------------------ Platz ändern

    private final class Edit extends Sub {
        private final Member m;

        Edit(Member m) {
            super("Platz ändern");
            this.m = m;
        }

        @Override
        protected void render() {
            int side = setup.side(0).contains(m) ? 0 : 1;
            boolean self = player.getUniqueId().equals(m.player);
            set(13, portrait(m, describe(m)), null);
            if (m.npc != null) {
                set(20, icon(Material.IRON_CHESTPLATE, "<gold>Können und Ausrüstung", "<yellow>Klicken zum Einstellen"), e -> {
                    click();
                    new NpcMenu(plugin, player, theme, m.npc, TeamMenu.this::open).open();
                });
            } else if (m.monster != null) {
                set(20, icon(Material.ANVIL, "<yellow>Stärke: " + m.level.label, "<gray>Normal passt zu deiner Ausrüstung.", "",
                        "<yellow>Klicken: " + m.level.next().label), e -> {
                    m.level = m.level.next();
                    click();
                    redraw();
                });
            }
            if (m.player == null) {
                set(21, icon(Material.SLIME_BALL, "<green>Verdoppeln", "<gray>Noch einer davon im selben Team."), e -> {
                    if (!full(side)) setup.side(side).add(m.copy());
                    back();
                });
            }
            Side other = Side.of(1 - side);
            set(23, icon(other.banner, other.color + "In " + other.label + " wechseln"), e -> {
                if (full(1 - side)) {
                    deny(other.label + " ist voll.");
                    return;
                }
                setup.remove(m);
                setup.side(1 - side).add(m);
                back();
            });
            set(24, icon(Material.BARRIER, self ? "<red>Nur zusehen" : "<red>Entfernen",
                    self ? "<gray>Du schaust von den Rängen aus zu." : "<gray>Macht den Platz frei."), e -> {
                teams.kick(setup, m);
                back();
            });
            backButton();
        }
    }
}
