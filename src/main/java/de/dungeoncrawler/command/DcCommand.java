package de.dungeoncrawler.command;

import de.dungeoncrawler.DungeonCrawler;
import de.dungeoncrawler.bedrock.Bedrock;
import de.dungeoncrawler.data.Profile;
import de.dungeoncrawler.gear.ItemDef;
import de.dungeoncrawler.arena.ArenaManager;
import de.dungeoncrawler.gui.ArenaMenu;
import de.dungeoncrawler.gui.GearMenu;
import de.dungeoncrawler.gui.MissionMenu;
import de.dungeoncrawler.hud.Glyphs;
import de.dungeoncrawler.mission.MissionDef;
import de.dungeoncrawler.shop.ShopDef;
import de.dungeoncrawler.util.Text;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/** /dc – alle Befehle des Plugins. */
public final class DcCommand implements BasicCommand {
    private static final String ADMIN = "dungeoncrawler.admin";
    private static final List<String> PLAYER_SUBS = List.of("hilfe", "ausruestung", "missionen", "kristalle", "verlassen", "geschenke", "annehmen", "ablehnen", "arena", "quests");
    private static final List<String> ADMIN_SUBS = List.of("kristalle-geben", "item", "punkte", "shop", "mission",
            "gegner", "setcamp", "bauen", "reload", "pack", "bedrock");

    private final DungeonCrawler plugin;

    public DcCommand(DungeonCrawler plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSourceStack source, String[] args) {
        CommandSender sender = source.getSender();
        String sub = args.length == 0 ? "hilfe" : args[0].toLowerCase(Locale.ROOT);
        if (ADMIN_SUBS.contains(sub) && !sender.hasPermission(ADMIN)) {
            Text.send(sender, "<red>Dazu fehlt dir die Berechtigung.");
            return;
        }
        switch (sub) {
            case "ausruestung", "gear" -> withDungeonPlayer(sender, p -> new GearMenu(plugin, p).open());
            case "missionen" -> withDungeonPlayer(sender, p -> new MissionMenu(plugin, p, Glyphs.GuiTheme.MISSIONS, "Missionen").open());
            case "kristalle" -> withPlayer(sender, p -> {
                Profile prof = plugin.dungeon().profile(p);
                Text.send(p, "Kristalle: <#7ff0dc>" + prof.crystals + "</#7ff0dc> · Stufe <gold>" + prof.level
                        + "</gold> · Verzauberungspunkte <aqua>" + prof.points);
            });
            case "verlassen" -> withPlayer(sender, p -> {
                if (plugin.arena().inDuel(p)) plugin.arena().giveUp(p);
                else plugin.missions().leave(p);
            });
            case "arena" -> arena(sender, args);
            case "quests" -> quests(sender, args);
            case "geschenke" -> withDungeonPlayer(sender, p -> new de.dungeoncrawler.gui.GiftMenu(plugin, p, "Geschenke", true).open());
            case "annehmen" -> withPlayer(sender, p -> plugin.missions().acceptInvite(p));
            case "ablehnen" -> withPlayer(sender, p -> plugin.missions().declineInvite(p));
            case "kristalle-geben" -> giveCrystals(sender, args);
            case "item" -> giveItem(sender, args);
            case "punkte" -> givePoints(sender, args);
            case "shop" -> shop(sender, args);
            case "mission" -> mission(sender, args);
            case "gegner" -> enemies(sender, args);
            case "setcamp" -> withPlayer(sender, p -> {
                plugin.dungeon().setCamp(p.getLocation());
                Text.send(p, "Lager gesetzt.");
            });
            case "bauen" -> withPlayer(sender, p -> plugin.dungeon().toggleBuild(p));
            case "reload" -> {
                plugin.loadConfigs();
                Bukkit.getOnlinePlayers().forEach(p -> {
                    plugin.dungeon().refresh(p);
                    plugin.dungeon().applyLoadout(p);
                });
                Text.send(sender, "Konfiguration neu geladen. <dark_gray>(Port/Pack-Änderungen brauchen einen Neustart)");
            }
            case "bedrock" -> Text.send(sender, plugin.bedrock().status());
            case "pack" -> withPlayer(sender, p -> {
                if (Bedrock.isBedrock(p)) {
                    Text.send(p, "Auf Bedrock kommt das Pack beim Verbinden von Geyser. Neu laden: Server verlassen und wieder beitreten.");
                    return;
                }
                plugin.pack().send(p);
                Text.send(p, "Resource Pack erneut gesendet: <dark_gray>" + plugin.pack().url(p));
            });
            default -> help(sender);
        }
    }

    private void help(CommandSender s) {
        Text.send(s, "<gold>Befehle:");
        s.sendMessage(Text.mm("<yellow>/dc ausruestung</yellow> <gray>– Ausrüstung & Lager"));
        s.sendMessage(Text.mm("<yellow>/dc missionen</yellow> <gray>– Mission auswählen"));
        s.sendMessage(Text.mm("<yellow>/dc kristalle</yellow> <gray>– Kontostand"));
        s.sendMessage(Text.mm("<yellow>/dc verlassen</yellow> <gray>– aktuelle Mission oder Duell verlassen"));
        s.sendMessage(Text.mm("<yellow>/dc arena</yellow> <gray>– PvP-Arena; auch: npc, team, suchen, abbrechen, fordern <spieler>, rangliste"));
        s.sendMessage(Text.mm("<yellow>/dc quests</yellow> <gray>– Quests ansehen und Belohnungen abholen"));
        s.sendMessage(Text.mm("<yellow>/dc geschenke</yellow> <gray>– Postfach mit erhaltenen Geschenken"));
        s.sendMessage(Text.mm("<yellow>/dc annehmen</yellow> <gray>/</gray> <yellow>/dc ablehnen</yellow> <gray>– Missions-Einladung beantworten"));
        if (s.hasPermission(ADMIN)) {
            s.sendMessage(Text.mm("<gold>Admin:"));
            s.sendMessage(Text.mm("<yellow>/dc setcamp</yellow> <gray>– Lager an deiner Position"));
            s.sendMessage(Text.mm("<yellow>/dc shop setzen <typ></yellow> <gray>– Händler hier aufstellen"));
            s.sendMessage(Text.mm("<yellow>/dc shop entfernen</yellow> <gray>– nächsten Händler entfernen"));
            s.sendMessage(Text.mm("<yellow>/dc mission neu|start-setzen|spawn-hinzu|spawns-leeren|starten|liste <id></yellow>"));
            s.sendMessage(Text.mm("<yellow>/dc mission struktur-neu|struktur-hier|struktur-tp|struktur-vergessen <id></yellow> <gray>– Missions-Strukturen"));
            s.sendMessage(Text.mm("<yellow>/dc gegner liste|spawnen <id> [anzahl]|entfernen [radius]</yellow> <gray>– Bosse & Spezialgegner testen"));
            s.sendMessage(Text.mm("<yellow>/dc kristalle-geben <spieler> <menge></yellow>"));
            s.sendMessage(Text.mm("<yellow>/dc item <spieler> <id> [stärke]</yellow>"));
            s.sendMessage(Text.mm("<yellow>/dc punkte <spieler> <anzahl></yellow>"));
            s.sendMessage(Text.mm("<yellow>/dc quests neu <spieler> | fertig <spieler> <id></yellow> <gray>– neue Auswahl / Quest als geschafft setzen"));
            s.sendMessage(Text.mm("<yellow>/dc bauen</yellow> <gray>– Baumodus an/aus"));
            s.sendMessage(Text.mm("<yellow>/dc reload</yellow>, <yellow>/dc pack</yellow>, <yellow>/dc bedrock</yellow> <gray>– Stand der Bedrock-Anbindung"));
        }
    }

    private void quests(CommandSender s, String[] a) {
        var quests = plugin.quests();
        if (!quests.enabled()) {
            Text.send(s, "<red>Quests sind auf diesem Server abgeschaltet.");
            return;
        }
        if (a.length < 2 || !s.hasPermission(ADMIN)) {
            withDungeonPlayer(s, p -> new de.dungeoncrawler.gui.QuestMenu(plugin, p).open());
            return;
        }
        Player t = a.length > 2 ? Bukkit.getPlayerExact(a[2]) : null;
        var q = a.length > 3 ? quests.get(a[3]) : null;
        if (t != null && !plugin.dungeon().isActive(t)) {
            Text.send(s, "<red>" + t.getName() + " ist nicht im Dungeon-Modus.");
        } else if (t != null && a[1].equalsIgnoreCase("neu")) {
            quests.reroll(t);
            Text.send(s, t.getName() + " hat neue tägliche und wöchentliche Quests.");
        } else if (t != null && q != null && a[1].equalsIgnoreCase("fertig")) {
            if (!quests.active(t, q.group()).contains(q)) {
                Text.send(s, "<red>" + t.getName() + " hat diese Quest gerade nicht.");
                return;
            }
            quests.advance(t, q, q.amount());
            Text.send(s, "Quest „" + q.name() + "“ ist für " + t.getName() + " geschafft.");
        } else {
            Text.send(s, "<red>/dc quests neu <spieler> | fertig <spieler> <id>");
        }
    }

    private void arena(CommandSender s, String[] a) {
        var arena = plugin.arena();
        switch (a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "") {
            case "suchen" -> withDungeonPlayer(s, arena::search);
            case "abbrechen" -> withPlayer(s, arena::cancelSearch);
            case "annehmen" -> withDungeonPlayer(s, arena::accept);
            case "ablehnen" -> withPlayer(s, arena::decline);
            case "fordern" -> withDungeonPlayer(s, p -> {
                Player t = a.length > 2 ? Bukkit.getPlayerExact(a[2]) : null;
                if (t == null) Text.send(p, "<red>/dc arena fordern <spieler>");
                else arena.challenge(p, t);
            });
            case "npc" -> withDungeonPlayer(s, p -> {
                if (arena.npcsEnabled()) new de.dungeoncrawler.gui.NpcMenu(plugin, p, Glyphs.GuiTheme.MISSIONS, "Missionen").open();
                else Text.send(p, "<red>NPC-Gegner sind auf diesem Server abgeschaltet.");
            });
            case "team" -> withDungeonPlayer(s, p -> {
                if (!arena.teams().enabled()) {
                    Text.send(p, "<red>Team-Kämpfe sind auf diesem Server abgeschaltet.");
                    return;
                }
                switch (a.length > 2 ? a[2].toLowerCase(Locale.ROOT) : "") {
                    case "annehmen" -> arena.teams().accept(p);
                    case "ablehnen" -> arena.teams().decline(p);
                    case "verlassen" -> arena.teams().leave(p);
                    default -> new de.dungeoncrawler.gui.TeamMenu(plugin, p, Glyphs.GuiTheme.MISSIONS, "Missionen").open();
                }
            });
            case "rangliste" -> {
                Text.send(s, "<gold>Rangliste der PvP-Arena:");
                for (String line : ArenaMenu.ranking(plugin, 10)) s.sendMessage(Text.mm(line));
            }
            default -> withDungeonPlayer(s, p -> {
                if (arena.enabled()) new ArenaMenu(plugin, p, Glyphs.GuiTheme.MISSIONS, "Missionen").open();
                else Text.send(p, "<red>Die PvP-Arena ist auf diesem Server abgeschaltet.");
            });
        }
    }

    // ------------------------------------------------------------ Admin

    private void giveCrystals(CommandSender s, String[] a) {
        Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null;
        Integer n = a.length > 2 ? parse(a[2]) : null;
        if (t == null || n == null) {
            Text.send(s, "<red>/dc kristalle-geben <spieler> <menge>");
            return;
        }
        plugin.dungeon().addCrystals(t, n);
        Text.send(s, t.getName() + " hat jetzt <#7ff0dc>" + plugin.dungeon().profile(t).crystals + "</#7ff0dc> Kristalle.");
    }

    private void givePoints(CommandSender s, String[] a) {
        Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null;
        Integer n = a.length > 2 ? parse(a[2]) : null;
        if (t == null || n == null) {
            Text.send(s, "<red>/dc punkte <spieler> <anzahl>");
            return;
        }
        Profile prof = plugin.dungeon().profile(t);
        prof.points = Math.max(0, prof.points + n);
        prof.dirty = true;
        Text.send(s, t.getName() + " hat jetzt <aqua>" + prof.points + "</aqua> Verzauberungspunkte.");
    }

    private void giveItem(CommandSender s, String[] a) {
        Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null;
        ItemDef def = a.length > 2 ? plugin.catalog().get(a[2]) : null;
        if (t == null || def == null) {
            Text.send(s, "<red>/dc item <spieler> <id> [stärke]");
            return;
        }
        int power = a.length > 3 && parse(a[3]) != null ? parse(a[3]) : plugin.dungeon().profile(t).level;
        Profile prof = plugin.dungeon().profile(t);
        if (prof.stashFull()) {
            Text.send(s, "<red>Das Lager von " + t.getName() + " ist voll.");
            return;
        }
        prof.stash.add(plugin.dungeon().make(def, power));
        prof.dirty = true;
        Text.send(s, def.name() + " (Stärke " + power + ") ins Lager von " + t.getName() + " gelegt.");
    }

    private void shop(CommandSender s, String[] a) {
        String action = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "";
        switch (action) {
            case "setzen" -> withPlayer(s, p -> {
                ShopDef def = a.length > 2 ? plugin.shops().get(a[2]) : null;
                if (def == null) {
                    Text.send(p, "<red>Typen: " + String.join(", ", shopIds()));
                    return;
                }
                plugin.shops().spawn(def, p.getLocation());
                Text.send(p, "Händler „" + Text.plain(Text.mm(def.name())) + "“ aufgestellt.");
            });
            case "entfernen" -> withPlayer(s, p -> Text.send(p, plugin.shops().removeNearest(p)
                    ? "Händler entfernt." : "<red>Kein Händler innerhalb von 3 Blöcken."));
            default -> Text.send(s, "<red>/dc shop setzen <typ> | entfernen  <gray>Typen: " + String.join(", ", shopIds()));
        }
    }

    private void mission(CommandSender s, String[] a) {
        String action = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "liste";
        String id = a.length > 2 ? a[2] : null;
        var mm = plugin.missions();
        switch (action) {
            case "liste" -> {
                Text.send(s, "<gold>Missionen:");
                for (MissionDef m : mm.all()) {
                    var st = plugin.structures();
                    String info;
                    if (st.uses(m)) {
                        var pl = st.placed(m.id());
                        info = "<aqua>" + st.design(m).name() + "</aqua> <gray>· " + (pl == null ? "<yellow>entsteht beim ersten Start"
                                : "<green>steht bei " + pl.origin().getBlockX() + " " + pl.origin().getBlockY() + " " + pl.origin().getBlockZ());
                    } else {
                        info = (m.ready() ? "<green>bereit" : "<red>Start fehlt") + " <gray>· Spawnpunkte: "
                                + (m.spawns().isEmpty() ? "automatisch" : m.spawns().size());
                    }
                    s.sendMessage(Text.mm(" <yellow>" + m.id() + "</yellow> <gray>– " + m.name() + " · " + info));
                }
            }
            case "neu" -> {
                if (id == null) Text.send(s, "<red>/dc mission neu <id>");
                else Text.send(s, mm.create(id) ? "Mission <yellow>" + id + "</yellow> angelegt (missions.yml bearbeiten)."
                        : "<red>Gibt es schon.");
            }
            case "start-setzen" -> withPlayer(s, p -> {
                if (!plugin.dungeon().isDungeonWorld(p.getWorld())) {
                    Text.send(p, "<red>Der Startpunkt muss in einer Dungeon-Welt liegen (config.yml → worlds).");
                    return;
                }
                Text.send(p, id != null && mm.setStart(id, p.getLocation())
                        ? "Startpunkt gesetzt." : "<red>Unbekannte Mission.");
            });
            case "spawn-hinzu" -> withPlayer(s, p -> Text.send(p, id != null && mm.addSpawn(id, p.getLocation())
                    ? "Spawnpunkt hinzugefügt." : "<red>Unbekannte Mission."));
            case "spawns-leeren" -> Text.send(s, id != null && mm.clearSpawns(id)
                    ? "Spawnpunkte gelöscht (jetzt automatisch im Kreis um den Start)." : "<red>Unbekannte Mission.");
            case "starten" -> withDungeonPlayer(s, p -> {
                MissionDef m = id == null ? null : mm.get(id);
                if (m == null) Text.send(p, "<red>Unbekannte Mission.");
                else mm.start(p, m, mm.difficulty(plugin.dungeon().profile(p).difficulty));
            });
            case "struktur-neu", "struktur-hier" -> {
                boolean arena = ArenaManager.ID.equals(id);
                MissionDef m = arena ? plugin.arena().site() : id == null ? null : mm.get(id);
                if (m == null) {
                    Text.send(s, "<red>/dc mission " + action + " <id>");
                    return;
                }
                if (arena && plugin.arena().running()) {
                    Text.send(s, "<red>In der Arena läuft gerade ein Kampf.");
                    return;
                }
                org.bukkit.Location here = null;
                if (action.equals("struktur-hier")) {
                    if (!(s instanceof org.bukkit.entity.Player p) || !plugin.dungeon().isDungeonWorld(p.getWorld())) {
                        Text.send(s, "<red>Nur als Spieler in einer Dungeon-Welt.");
                        return;
                    }
                    here = p.getLocation();
                }
                Text.send(s, "Struktur „" + plugin.structures().design(m).name() + "“ wird errichtet ...");
                plugin.structures().rebuild(m, here, () -> {
                    var pl = plugin.structures().placed(m.id());
                    Text.send(s, "<green>Fertig.</green> Start: " + pl.start().getBlockX() + " " + pl.start().getBlockY() + " " + pl.start().getBlockZ()
                            + " <gray>(/dc mission struktur-tp " + m.id() + ")");
                }, err -> Text.send(s, "<red>" + err));
            }
            case "struktur-tp" -> withPlayer(s, p -> {
                var pl = id == null ? null : plugin.structures().placed(id);
                if (pl == null) Text.send(p, "<red>Für diese Mission steht noch keine Struktur.");
                else p.teleport(pl.start());
            });
            case "struktur-vergessen" -> Text.send(s, id != null && plugin.structures().forget(id)
                    ? "Struktur vergessen. Beim nächsten Start entsteht eine neue (die alten Blöcke bleiben stehen)."
                    : "<red>Für diese Mission ist keine Struktur gespeichert.");
            default -> Text.send(s, "<red>/dc mission neu|start-setzen|spawn-hinzu|spawns-leeren|starten|liste|struktur-neu|struktur-hier|struktur-tp|struktur-vergessen <id>");
        }
    }

    private void enemies(CommandSender s, String[] a) {
        String sub = a.length < 2 ? "liste" : a[1].toLowerCase(Locale.ROOT);
        var mobs = plugin.mobs();
        switch (sub) {
            case "liste" -> {
                Text.send(s, "<gold>Bosse:");
                for (var t : mobs.types()) {
                    if (t.boss && !t.hidden) s.sendMessage(Text.mm(" <red>" + t.id + "</red> <gray>– " + t.name + ": " + t.info));
                }
                Text.send(s, "<gold>Spezialgegner:");
                for (var t : mobs.types()) {
                    if (!t.boss && !t.hidden) s.sendMessage(Text.mm(" <yellow>" + t.id + "</yellow> <gray>– " + t.name + ": " + t.info));
                }
                s.sendMessage(Text.mm("<dark_gray>In missions.yml einfach die ID statt eines Monstertyps eintragen (mobs: oder boss:)."));
            }
            case "spawnen", "spawn" -> {
                if (a.length < 3 || !mobs.has(a[2])) {
                    Text.send(s, "<red>/dc gegner spawnen <id> [anzahl] [welt x y z]  <gray>(IDs: /dc gegner liste)");
                    return;
                }
                Integer n = a.length >= 4 ? parse(a[3]) : Integer.valueOf(1);
                int count = n == null ? 1 : Math.max(1, Math.min(10, n));
                org.bukkit.Location l;
                if (a.length >= 8) { // Konsole / Befehlsblock
                    var w = Bukkit.getWorld(a[4]);
                    try {
                        l = w == null ? null : new org.bukkit.Location(w, Double.parseDouble(a[5]), Double.parseDouble(a[6]), Double.parseDouble(a[7]));
                    } catch (NumberFormatException ex) {
                        l = null;
                    }
                    if (l == null) {
                        Text.send(s, "<red>Unbekannte Welt oder Koordinaten.");
                        return;
                    }
                } else if (s instanceof Player p) {
                    l = p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(5));
                    l.setYaw(p.getLocation().getYaw() + 180);
                } else {
                    Text.send(s, "<red>Von der Konsole: /dc gegner spawnen <id> <anzahl> <welt> <x> <y> <z>");
                    return;
                }
                for (int i = 0; i < count; i++) mobs.spawn(a[2], l.clone().add(i * 1.5, 0, 0), null);
                Text.send(s, "<green>" + count + "× " + mobs.type(a[2]).name + " gespawnt.");
            }
            case "entfernen" -> {
                Integer r = a.length >= 3 ? parse(a[2]) : Integer.valueOf(30);
                int n = s instanceof Player p ? mobs.removeNear(p.getLocation(), r == null ? 30 : r) : mobs.removeAll();
                Text.send(s, "<green>" + n + " Spezialgegner entfernt.");
            }
            default -> Text.send(s, "<red>/dc gegner liste|spawnen <id> [anzahl]|entfernen [radius]");
        }
    }

    // ------------------------------------------------------------ Hilfen

    private void withPlayer(CommandSender s, java.util.function.Consumer<Player> action) {
        if (s instanceof Player p) action.accept(p);
        else Text.send(s, "<red>Nur für Spieler.");
    }

    private void withDungeonPlayer(CommandSender s, java.util.function.Consumer<Player> action) {
        withPlayer(s, p -> {
            if (plugin.arena().inDuel(p)) Text.send(p, "<red>Das geht nicht im Arena-Kampf. <gray>Aufgeben: /dc verlassen");
            else if (plugin.dungeon().isActive(p)) action.accept(p);
            else Text.send(p, "<red>Das geht nur im Dungeon-Modus (in einer Dungeon-Welt).");
        });
    }

    private static Integer parse(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private List<String> shopIds() {
        List<String> ids = new ArrayList<>();
        for (ShopDef d : plugin.shops().all()) ids.add(d.id());
        return ids;
    }

    @Override
    public Collection<String> suggest(CommandSourceStack source, String[] args) {
        CommandSender s = source.getSender();
        boolean admin = s.hasPermission(ADMIN);
        List<String> out = new ArrayList<>();
        if (args.length <= 1) {
            out.addAll(PLAYER_SUBS);
            if (admin) out.addAll(ADMIN_SUBS);
        } else if (args[0].equalsIgnoreCase("arena")) {
            if (args.length == 2) out.addAll(List.of("npc", "team", "suchen", "abbrechen", "fordern", "annehmen", "ablehnen", "rangliste"));
            else if (args.length == 3 && args[1].equalsIgnoreCase("team")) out.addAll(List.of("annehmen", "ablehnen", "verlassen"));
            else if (args.length == 3 && args[1].equalsIgnoreCase("fordern")) Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
        } else if (admin) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            switch (sub) {
                case "kristalle-geben", "item", "punkte" -> {
                    if (args.length == 2) Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
                    else if (args.length == 3 && sub.equals("item")) plugin.catalog().all().forEach(d -> out.add(d.id()));
                }
                case "quests" -> {
                    if (args.length == 2) out.addAll(List.of("neu", "fertig"));
                    else if (args.length == 3) Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
                    else if (args.length == 4 && args[1].equalsIgnoreCase("fertig")) plugin.quests().all().forEach(q -> out.add(q.id()));
                }
                case "shop" -> {
                    if (args.length == 2) out.addAll(List.of("setzen", "entfernen"));
                    else if (args.length == 3) out.addAll(shopIds());
                }
                case "gegner" -> {
                    if (args.length == 2) out.addAll(List.of("liste", "spawnen", "entfernen"));
                    else if (args.length == 3 && args[1].equalsIgnoreCase("spawnen")) plugin.mobs().types().forEach(t -> out.add(t.id));
                }
                case "mission" -> {
                    if (args.length == 2) out.addAll(List.of("liste", "neu", "start-setzen", "spawn-hinzu", "spawns-leeren", "starten",
                            "struktur-neu", "struktur-hier", "struktur-tp", "struktur-vergessen"));
                    else if (args.length == 3) {
                        plugin.missions().all().forEach(m -> out.add(m.id()));
                        if (args[1].toLowerCase(Locale.ROOT).startsWith("struktur-")) out.add(ArenaManager.ID);
                    }
                }
                default -> {}
            }
        }
        String last = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(o -> !o.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }

    @Override
    public String permission() {
        return "dungeoncrawler.play";
    }
}
