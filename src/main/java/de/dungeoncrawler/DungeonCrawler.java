package de.dungeoncrawler;

import de.dungeoncrawler.ability.AbilityListener;
import de.dungeoncrawler.ability.Abilities;
import de.dungeoncrawler.combat.CombatListener;
import de.dungeoncrawler.boss.CustomMobs;
import de.dungeoncrawler.command.DcCommand;
import de.dungeoncrawler.core.DungeonManager;
import de.dungeoncrawler.data.ProfileStore;
import de.dungeoncrawler.gear.Catalog;
import de.dungeoncrawler.gui.MenuListener;
import de.dungeoncrawler.hud.HudTask;
import de.dungeoncrawler.mission.MissionManager;
import de.dungeoncrawler.pack.PackService;
import de.dungeoncrawler.potion.TonicManager;
import de.dungeoncrawler.shop.ShopManager;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.List;

public final class DungeonCrawler extends JavaPlugin {
    private Catalog catalog;
    private ProfileStore profiles;
    private DungeonManager dungeon;
    private PackService pack;
    private ShopManager shops;
    private MissionManager missions;
    private de.dungeoncrawler.arena.ArenaManager arena;
    private CombatListener combat;
    private de.dungeoncrawler.structure.StructureManager structures;
    private Abilities abilities;
    private CustomMobs mobs;
    private TonicManager tonics;
    private de.dungeoncrawler.loot.WeaponDrops drops;
    private de.dungeoncrawler.hud.HealthBars healthBars;
    private de.dungeoncrawler.gift.GiftManager gifts;
    private de.dungeoncrawler.ability.Totem totem;
    private de.dungeoncrawler.bedrock.Bedrock bedrock;
    private de.dungeoncrawler.quest.QuestManager quests;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        for (String f : List.of("items.yml", "artifacts.yml", "shops.yml", "missions.yml", "mobs.yml", "loot.yml", "quests.yml")) {
            if (!new File(getDataFolder(), f).exists()) saveResource(f, false);
        }

        catalog = new Catalog();
        bedrock = new de.dungeoncrawler.bedrock.Bedrock(this);
        profiles = new ProfileStore(this);
        pack = new PackService(this);
        dungeon = new DungeonManager(this);
        abilities = new Abilities(this);
        shops = new ShopManager(this);
        tonics = new TonicManager(this);
        missions = new MissionManager(this);
        arena = new de.dungeoncrawler.arena.ArenaManager(this);
        structures = new de.dungeoncrawler.structure.StructureManager(this);
        mobs = new CustomMobs(this);
        drops = new de.dungeoncrawler.loot.WeaponDrops(this);
        healthBars = new de.dungeoncrawler.hud.HealthBars(this);
        gifts = new de.dungeoncrawler.gift.GiftManager(this);
        totem = new de.dungeoncrawler.ability.Totem(this);
        quests = new de.dungeoncrawler.quest.QuestManager(this);
        migrateConfig();
        migrateMechanics();
        migrateMissions();
        migrateMobs();
        migrateShops();
        // Neue Einträge in vorhandene Dateien übernehmen, jeweils in ihre Gruppe
        appendMissingEntries("items.yml", "items");
        appendMissingEntries("artifacts.yml", "artifacts");
        appendMissingEntries("shops.yml", "tonics");
        appendMissingEntries("mobs.yml", "mobs");
        appendMissingEntries("loot.yml", "mobs");
        appendMissingEntries("missions.yml", "missions");
        appendMissingEntries("quests.yml", "quests");
        tidyConfigsOnce();
        loadConfigs();
        loadWorlds();
        structures.load(); // nach den Welten, damit gespeicherte Positionen ihre Welt finden

        var pm = getServer().getPluginManager();
        pm.registerEvents(dungeon, this);
        pm.registerEvents(pack, this);
        combat = new CombatListener(this);
        pm.registerEvents(combat, this);
        pm.registerEvents(new AbilityListener(this), this);
        pm.registerEvents(new MenuListener(), this);
        pm.registerEvents(shops, this);
        pm.registerEvents(totem, this); // vor den Missionen: das Totem rettet, bevor ein Leben verloren geht
        pm.registerEvents(missions, this);
        pm.registerEvents(missions.mechanics(), this);
        pm.registerEvents(arena, this);
        pm.registerEvents(mobs, this);
        pm.registerEvents(healthBars, this);

        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register("dc", "Dungeon-Crawler-Befehle", List.of("dungeon"), new DcCommand(this)));

        pack.start();
        bedrock.start();
        tonics.start();
        healthBars.start();
        totem.start();
        new HudTask(this).runTaskTimer(this, 20L, 2L);
        getServer().getScheduler().runTaskTimer(this, profiles::saveDirty, 20L * 60, 20L * 60);
        getServer().getScheduler().runTaskTimer(this, missions::tick, 20L, 20L);
        getServer().getScheduler().runTaskTimer(this, missions.mechanics()::tick, 2L, 2L);
        getServer().getScheduler().runTaskTimer(this, arena::tick, 20L, 20L);
        getServer().getScheduler().runTaskTimer(this, quests::tick, 20L * 10, 20L * 30);
        getServer().getScheduler().runTaskTimer(this, arena::tickFight, 1L, 1L);
        getServer().getScheduler().runTaskTimer(this, mobs::tick, 1L, 1L);

        // Spieler, die beim (Neu-)Laden schon online sind
        getServer().getOnlinePlayers().forEach(dungeon::refresh);
        getLogger().info("DungeonCrawler aktiv in Welten: " + dungeon.worlds());
    }

    @Override
    public void onDisable() {
        if (missions != null) missions.stopAll("Server wird neu gestartet.");
        if (arena != null) arena.shutdown();
        if (mobs != null) mobs.shutdown();
        if (abilities != null) abilities.shutdown();
        if (healthBars != null) healthBars.shutdown();
        if (dungeon != null) getServer().getOnlinePlayers().forEach(p -> dungeon.leave(p, false));
        if (profiles != null) profiles.saveAll();
        if (pack != null) pack.stop();
        if (bedrock != null) bedrock.shutdown();
    }

    /** Lädt alle Konfigurationsdateien neu (auch per /dc reload). */
    public void loadConfigs() {
        reloadConfig();
        catalog.load(yaml("items.yml"), yaml("artifacts.yml"), getLogger());
        dungeon.loadSettings();
        shops.load(yaml("shops.yml"));
        tonics.load(yaml("shops.yml"));
        gifts.load(yaml("shops.yml"));
        mobs.load(yaml("mobs.yml"));
        drops.load(yaml("loot.yml"));
        healthBars.load();
        missions.load(yaml("missions.yml"));
        quests.load(yaml("quests.yml"));
    }

    /** Lädt bzw. erzeugt die Dungeon-Welten, falls sie noch nicht geladen sind. */
    private void loadWorlds() {
        if (!getConfig().getBoolean("auto-create-worlds", true)) return;
        for (String name : getConfig().getStringList("worlds")) {
            if (getServer().getWorld(name) != null) continue;
            try {
                getLogger().info("Lade/erzeuge Dungeon-Welt '" + name + "' ...");
                World w = getServer().createWorld(new WorldCreator(name));
                if (w == null) getLogger().warning("Welt '" + name + "' konnte nicht geladen werden.");
            } catch (Exception e) {
                getLogger().warning("Welt '" + name + "' konnte nicht geladen werden: " + e.getMessage());
            }
        }
    }

    /**
     * shops.yml älterer Versionen: Trank-Händler und Tränke ergänzen, falls sie fehlen.
     * Fügt nur Text ein (Händler direkt unter "shops:", Tränke am Ende), Kommentare und eigene Werte bleiben.
     */
    private void migrateShops() {
        File f = new File(getDataFolder(), "shops.yml");
        var res = getResource("shops.yml");
        if (!f.exists() || res == null) return;
        try {
            java.nio.file.Path path = f.toPath();
            List<String> lines = new java.util.ArrayList<>(java.nio.file.Files.readAllLines(path, java.nio.charset.StandardCharsets.UTF_8));
            List<String> def;
            try (var reader = new java.io.BufferedReader(new java.io.InputStreamReader(res, java.nio.charset.StandardCharsets.UTF_8))) {
                def = reader.lines().toList();
            }
            YamlConfiguration cur = YamlConfiguration.loadConfiguration(f);
            boolean changed = false;
            if (!cur.contains("tonics")) {
                int start = -1;
                for (int i = 0; i < def.size(); i++) if (def.get(i).startsWith("#  Tränke des Trank-Händlers")) start = i - 1;
                if (start > 0) {
                    lines.add("");
                    lines.addAll(def.subList(start, def.size()));
                    changed = true;
                }
            }
            boolean hasPotionShop = false;
            ConfigurationSection shopSec = cur.getConfigurationSection("shops");
            if (shopSec != null) for (String k : shopSec.getKeys(false)) {
                if ("POTIONS".equalsIgnoreCase(shopSec.getString(k + ".kind"))) hasPotionShop = true;
            }
            int shopsLine = lines.indexOf("shops:");
            if (!hasPotionShop && !cur.contains("shops.trankhaendler") && shopsLine >= 0) {
                int from = def.indexOf("  trankhaendler:");
                int to = from + 1;
                while (to < def.size() && def.get(to).startsWith("    ")) to++;
                if (from >= 0) {
                    lines.addAll(shopsLine + 1, def.subList(from, to));
                    changed = true;
                }
            }
            if (cur.contains("tonics") && migrateReusableTonics(lines, cur, def)) changed = true;
            // 1.2.0: Geschenkladen
            boolean hasGiftShop = false;
            if (shopSec != null) for (String k : shopSec.getKeys(false)) {
                if ("GIFTS".equalsIgnoreCase(shopSec.getString(k + ".kind"))) hasGiftShop = true;
            }
            shopsLine = lines.indexOf("shops:");
            if (!hasGiftShop && !cur.contains("shops.geschenkladen") && shopsLine >= 0) {
                int from = def.indexOf("  geschenkladen:");
                int to = from + 1;
                while (to < def.size() && def.get(to).startsWith("    ")) to++;
                if (from >= 0) {
                    lines.addAll(shopsLine + 1, def.subList(from, to));
                    changed = true;
                }
            }
            if (!cur.contains("gift-settings")) {
                int from = -1;
                for (int i = 0; i < def.size(); i++) if (def.get(i).startsWith("#  Geschenkladen (kind: GIFTS)")) from = i - 1;
                int to = def.indexOf("  max-inbox: 27");
                if (from > 0 && to > from) {
                    lines.add("");
                    lines.addAll(def.subList(from, to + 1));
                    changed = true;
                }
            }
            // 1.11.0: Questgeberin
            boolean hasQuestShop = false;
            if (shopSec != null) for (String k : shopSec.getKeys(false)) {
                if ("QUESTS".equalsIgnoreCase(shopSec.getString(k + ".kind"))) hasQuestShop = true;
            }
            if (!hasQuestShop) {
                List<String> withQuests = addShop(lines, def, "questgeberin");
                if (withQuests != null) {
                    lines = withQuests;
                    changed = true;
                }
            }
            if (!changed) return;
            java.nio.file.Files.write(path, lines, java.nio.charset.StandardCharsets.UTF_8);
            getLogger().info("shops.yml: fehlende Händler (Trank-Händler, Geschenkladen, Questgeberin) und Einstellungen ergänzt.");
        } catch (java.io.IOException e) {
            getLogger().warning("shops.yml konnte nicht aktualisiert werden: " + e.getMessage());
        }
    }

    /** Ergänzt genau diesen Händler an seiner Stelle; andere, vom Admin gelöschte Händler kommen nicht zurück. @return null, wenn nichts zu tun ist */
    private static List<String> addShop(List<String> lines, List<String> def, String id) {
        var cur = de.dungeoncrawler.config.ConfigLayout.parse(lines, "shops");
        var all = de.dungeoncrawler.config.ConfigLayout.parse(def, "shops");
        if (cur == null || all == null) return null;
        var wanted = all.entries().stream().filter(e -> e.key().equals(id) || cur.keys().contains(e.key())).toList();
        List<String> part = de.dungeoncrawler.config.ConfigLayout.serialize(def,
                new de.dungeoncrawler.config.ConfigLayout.Section(all.header(), all.end(), wanted, all.tail()));
        return de.dungeoncrawler.config.ConfigLayout.appendMissing(lines, part, "shops", new java.util.ArrayList<>());
    }

    /**
     * Ergänzt in einer vorhandenen Datei alle Einträge eines Abschnitts, die es in der mitgelieferten Version gibt,
     * in der Datei aber noch nicht (z. B. neue Waffen und Artefakte). Jeder neue Eintrag kommt in seine Gruppe
     * (hinter seinen Vorgänger aus der mitgelieferten Datei), nicht ans Ende. Arbeitet nur auf dem Text: Kommentare,
     * eigene Werte und selbst gelöschte Zeilen anderer Einträge bleiben, wie sie sind.
     */
    private void appendMissingEntries(String file, String section) {
        File f = new File(getDataFolder(), file);
        List<String> def = resourceLines(file);
        if (!f.exists() || def == null) return;
        try {
            java.nio.file.Path path = f.toPath();
            List<String> lines = java.nio.file.Files.readAllLines(path, java.nio.charset.StandardCharsets.UTF_8);
            List<String> ids = new java.util.ArrayList<>();
            List<String> result = de.dungeoncrawler.config.ConfigLayout.appendMissing(lines, def, section, ids);
            if (result == null) return;
            java.nio.file.Files.write(path, result, java.nio.charset.StandardCharsets.UTF_8);
            getLogger().info(file + ": neue Einträge ergänzt: " + String.join(", ", ids));
        } catch (java.io.IOException e) {
            getLogger().warning(file + " konnte nicht aktualisiert werden: " + e.getMessage());
        }
    }

    /** Stand der Ordnung in den Konfigurationsdateien (siehe {@link #tidyConfigsOnce()}). */
    private static final int CONFIG_LAYOUT = 2;

    /**
     * Seit 1.5.1 stehen in allen Dateien die Einträge gleicher Art gemeinsam unter einer Überschrift, unabhängig
     * davon, in welcher Version sie dazukamen. Vorhandene Dateien werden einmalig genauso geordnet: Werte, eigene
     * Einträge und eigene Kommentare bleiben, nur Reihenfolge, Überschriften und Versions-Hinweise ändern sich.
     * Vorher wird jede geänderte Datei nach backup-vor-aufraeumen/ kopiert. Nach dem Umbau wird geprüft, dass
     * die Datei genau dieselben Werte enthält, sonst bleibt sie unverändert.
     */
    private void tidyConfigsOnce() {
        File marker = new File(getDataFolder(), ".config-layout");
        try {
            if (marker.exists() && Integer.parseInt(java.nio.file.Files.readString(marker.toPath()).trim()) >= CONFIG_LAYOUT) return;
        } catch (Exception ignored) {
            // unlesbar: einfach neu aufräumen, das Ergebnis ist dasselbe
        }
        String[][] parts = {
                {"items.yml", "items"}, {"artifacts.yml", "artifacts"}, {"shops.yml", "shops"}, {"shops.yml", "tonics"},
                {"mobs.yml", "mobs"}, {"loot.yml", "mobs"}, {"missions.yml", "missions"}};
        File backupDir = new File(getDataFolder(), "backup-vor-aufraeumen");
        List<String> tidied = new java.util.ArrayList<>();
        for (String[] part : parts) {
            File f = new File(getDataFolder(), part[0]);
            List<String> def = resourceLines(part[0]);
            if (!f.exists() || def == null) continue;
            try {
                java.nio.file.Path path = f.toPath();
                List<String> lines = java.nio.file.Files.readAllLines(path, java.nio.charset.StandardCharsets.UTF_8);
                List<String> result = de.dungeoncrawler.config.ConfigLayout.tidy(lines, def, part[1]);
                if (result == null) continue;
                if (!sameValues(lines, result)) {
                    getLogger().warning(part[0] + ": Abschnitt '" + part[1] + "' konnte nicht sicher neu geordnet werden und bleibt, wie er ist.");
                    continue;
                }
                File backup = new File(backupDir, part[0]);
                if (!backup.exists()) {
                    backupDir.mkdirs();
                    java.nio.file.Files.copy(path, backup.toPath());
                }
                java.nio.file.Files.write(path, result, java.nio.charset.StandardCharsets.UTF_8);
                tidied.add(part[0] + " (" + part[1] + ")");
            } catch (java.io.IOException e) {
                getLogger().warning(part[0] + " konnte nicht neu geordnet werden: " + e.getMessage());
            }
        }
        if (!tidied.isEmpty()) {
            getLogger().info("Konfiguration neu geordnet (alle Einträge gleicher Art unter einer Überschrift): "
                    + String.join(", ", tidied) + ". Sicherung der alten Dateien: " + backupDir.getName() + "/");
        }
        try {
            java.nio.file.Files.writeString(marker.toPath(), CONFIG_LAYOUT + "\n");
        } catch (java.io.IOException e) {
            getLogger().warning(".config-layout konnte nicht geschrieben werden: " + e.getMessage());
        }
    }

    /** Prüft, ob zwei Fassungen einer YAML-Datei dieselben Werte enthalten (Reihenfolge egal). */
    private static boolean sameValues(List<String> a, List<String> b) {
        try {
            YamlConfiguration ya = new YamlConfiguration(), yb = new YamlConfiguration();
            ya.loadFromString(String.join("\n", a));
            yb.loadFromString(String.join("\n", b));
            return leafValues(ya).equals(leafValues(yb));
        } catch (org.bukkit.configuration.InvalidConfigurationException e) {
            return false;
        }
    }

    private static java.util.Map<String, Object> leafValues(YamlConfiguration y) {
        java.util.Map<String, Object> m = new java.util.HashMap<>();
        y.getValues(true).forEach((k, v) -> { if (!(v instanceof ConfigurationSection)) m.put(k, v); });
        return m;
    }

    /** Zeilen der mitgelieferten Fassung einer Datei aus dem Plugin-JAR. */
    private List<String> resourceLines(String file) {
        var res = getResource(file);
        if (res == null) return null;
        try (var reader = new java.io.BufferedReader(new java.io.InputStreamReader(res, java.nio.charset.StandardCharsets.UTF_8))) {
            return reader.lines().toList();
        } catch (java.io.IOException e) {
            return null;
        }
    }

    /** Alte Standardpreise der Tränke aus 1.1.0 bis 1.1.2 (damals Verbrauchsgut, pro Stück). */
    private static final java.util.Map<String, Integer> OLD_TONIC_PRICES =
            java.util.Map.of("glutsud", 35, "windtinktur", 25, "steinhaut", 35, "moostrunk", 30, "uhrwerkphiole", 50);

    /**
     * Seit 1.1.3 sind Tränke wiederverwendbar: einmal kaufen, danach Abklingzeit. Tränke ohne "cooldown"-Zeile
     * bekommen den neuen Standardwert, und ein unveränderter alter Stückpreis wird auf den neuen Einmalpreis gesetzt.
     * Arbeitet nur auf dem Text, damit Kommentare und eigene Werte erhalten bleiben.
     */
    private boolean migrateReusableTonics(List<String> lines, YamlConfiguration cur, List<String> def) {
        YamlConfiguration defY = YamlConfiguration.loadConfiguration(new java.io.StringReader(String.join("\n", def)));
        int start = lines.indexOf("tonics:");
        if (start < 0) return false;
        boolean changed = false;
        int i = start + 1;
        while (i < lines.size()) {
            String line = lines.get(i);
            if (!line.isBlank() && !line.startsWith(" ") && !line.startsWith("#")) break; // nächster Abschnitt
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("^  ([A-Za-z0-9_-]+):\\s*$").matcher(line);
            if (!m.matches()) { i++; continue; }
            String id = m.group(1);
            int end = i + 1;
            while (end < lines.size() && (lines.get(end).startsWith("    ") || lines.get(end).isBlank())) end++;
            if (!cur.contains("tonics." + id + ".cooldown") && defY.contains("tonics." + id + ".cooldown")) {
                int priceLine = -1;
                for (int k = i + 1; k < end; k++) if (lines.get(k).trim().startsWith("price:")) priceLine = k;
                Integer old = OLD_TONIC_PRICES.get(id);
                if (priceLine >= 0 && old != null && cur.getInt("tonics." + id + ".price", -1) == old) {
                    lines.set(priceLine, "    price: " + defY.getInt("tonics." + id + ".price"));
                }
                int insertAt = priceLine >= 0 ? priceLine : i + 1;
                lines.add(insertAt, "    cooldown: " + defY.getInt("tonics." + id + ".cooldown"));
                end++;
                changed = true;
            }
            i = end;
        }
        return changed;
    }

    /**
     * config.yml älterer Versionen: Der Abschnitt der PvP-Arena fehlt noch und kommt samt Überschrift an dieselbe
     * Stelle wie in der mitgelieferten Datei (vor die Lebensleisten). Hat die Datei ihn schon, aber noch ohne
     * NPC-Gegner oder Teams, kommen nur deren Einstellungen ans Ende des Abschnitts. Alles andere bleibt, wie es ist.
     */
    private void migrateConfig() {
        java.nio.file.Path path = getDataFolder().toPath().resolve("config.yml");
        List<String> def = resourceLines("config.yml");
        if (def == null) return;
        try {
            List<String> lines = new java.util.ArrayList<>(java.nio.file.Files.readAllLines(path, java.nio.charset.StandardCharsets.UTF_8));
            int arenaAt = -1;
            for (int i = 0; i < lines.size() && arenaAt < 0; i++) if (lines.get(i).startsWith("arena:")) arenaAt = i;
            if (arenaAt >= 0) {
                boolean npc = addArenaSettings(lines, def, arenaAt, "npc"), team = addArenaSettings(lines, def, arenaAt, "team");
                if (npc || team) {
                    java.nio.file.Files.write(path, lines, java.nio.charset.StandardCharsets.UTF_8);
                    getLogger().info("config.yml: Einstellungen der Arena ergänzt (" + (npc && team ? "NPC-Gegner, Teams" : npc ? "NPC-Gegner" : "Teams") + ").");
                }
                return;
            }
            List<String> block = def.subList(sectionStart(def, "arena:"), sectionStart(def, "healthbars:"));
            if (!lines.contains("healthbars:")) lines.add(""); // Abstand zum bisherigen Dateiende
            lines.addAll(sectionStart(lines, "healthbars:"), block);
            java.nio.file.Files.write(path, lines, java.nio.charset.StandardCharsets.UTF_8);
            getLogger().info("config.yml: Einstellungen der PvP-Arena ergänzt.");
        } catch (java.io.IOException e) {
            getLogger().warning("config.yml konnte nicht aktualisiert werden: " + e.getMessage());
        }
    }

    /** config.yml vor 1.12.0: Abschnitt der Missions-Besonderheiten samt Überschrift vor die PvP-Arena setzen. */
    private void migrateMechanics() {
        java.nio.file.Path path = getDataFolder().toPath().resolve("config.yml");
        List<String> def = resourceLines("config.yml");
        if (def == null) return;
        try {
            List<String> lines = new java.util.ArrayList<>(java.nio.file.Files.readAllLines(path, java.nio.charset.StandardCharsets.UTF_8));
            if (lines.stream().anyMatch(l -> l.startsWith("mechanics:"))) return;
            if (!lines.contains("arena:")) lines.add(""); // Abstand zum bisherigen Dateiende
            lines.addAll(sectionStart(lines, "arena:"), def.subList(sectionStart(def, "mechanics:"), sectionStart(def, "arena:")));
            java.nio.file.Files.write(path, lines, java.nio.charset.StandardCharsets.UTF_8);
            getLogger().info("config.yml: Einstellungen der Missions-Besonderheiten ergänzt.");
        } catch (java.io.IOException e) {
            getLogger().warning("config.yml konnte nicht aktualisiert werden: " + e.getMessage());
        }
    }

    /** Hängt einen Block wie "npc:" samt Kommentar an den vorhandenen Abschnitt "arena:" an. @return false, wenn er schon da ist oder nicht passt */
    private static boolean addArenaSettings(List<String> lines, List<String> def, int arenaAt, String block) {
        if (!lines.get(arenaAt).strip().equals("arena:")) return false; // z. B. einzeilig geschrieben: nicht anfassen
        int end = arenaAt + 1; // hinter die letzte Zeile des Abschnitts
        for (int i = arenaAt + 1; i < lines.size(); i++) {
            String l = lines.get(i);
            if (l.isBlank()) continue;
            if (!l.startsWith(" ")) break;
            if (l.startsWith("  " + block + ":")) return false;
            end = i + 1;
        }
        // Einrückung muss zur mitgelieferten Datei passen, sonst wäre das Ergebnis kein gültiges YAML
        String first = arenaAt + 1 < end ? lines.get(arenaAt + 1) : "  ";
        if (first.length() - first.stripLeading().length() != 2) return false;
        int from = def.indexOf("  " + block + ":"), to = from + 1;
        while (from > 0 && def.get(from - 1).startsWith("  #")) from--;
        while (to < def.size() && def.get(to).startsWith("    ")) to++;
        if (from < 0) return false;
        lines.addAll(end, def.subList(from, to));
        return true;
    }

    /** Erste Zeile eines Abschnitts einschließlich der Kommentare direkt darüber; Dateiende, wenn es ihn nicht gibt. */
    private static int sectionStart(List<String> lines, String key) {
        int i = lines.indexOf(key);
        if (i < 0) return lines.size();
        while (i > 0 && lines.get(i - 1).startsWith("#")) i--;
        return i;
    }

    /**
     * mobs.yml älterer Versionen: Der Schlackenkoloss ist jetzt nur noch 2 Blöcke hoch. Steht in der Datei
     * noch der alte Standardwert (scale: 2.1), wird er auf 1.0 gesetzt. Selbst gewählte Werte bleiben.
     * Ersetzt nur die eine Zeile im Text, damit Kommentare und Formatierung erhalten bleiben.
     */
    private void migrateMobs() {
        File f = new File(getDataFolder(), "mobs.yml");
        if (!f.exists()) return;
        try {
            java.nio.file.Path path = f.toPath();
            List<String> lines = java.nio.file.Files.readAllLines(path, java.nio.charset.StandardCharsets.UTF_8);
            boolean changed = false;
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                if (line.trim().startsWith("schlackenkoloss:") && line.matches(".*\\bscale:\\s*2\\.1\\b.*")) {
                    lines.set(i, line.replaceFirst("\\bscale:\\s*2\\.1\\b", "scale: 1.0"));
                    changed = true;
                }
            }
            if (!changed) return;
            java.nio.file.Files.write(path, lines, java.nio.charset.StandardCharsets.UTF_8);
            getLogger().info("mobs.yml: Schlackenkoloss auf die neue Größe (scale: 1.0) umgestellt.");
        } catch (java.io.IOException e) {
            getLogger().warning("mobs.yml konnte nicht aktualisiert werden: " + e.getMessage());
        }
    }

    /**
     * missions.yml älterer Versionen: Wellen der drei Standard-Missionen auf die neuen Spezialgegner
     * und Bosse umstellen. Startpunkte, Spawns und eigene Missionen bleiben unverändert.
     */
    private void migrateMissions() {
        File f = new File(getDataFolder(), "missions.yml");
        YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
        if (y.getInt("format", 1) >= 2) return;
        var res = getResource("missions.yml");
        if (res == null) return;
        YamlConfiguration def = YamlConfiguration.loadConfiguration(new java.io.InputStreamReader(res, java.nio.charset.StandardCharsets.UTF_8));
        for (String id : List.of("verfallene-mine", "sumpfwacht", "frostzitadelle")) {
            if (y.isConfigurationSection("missions." + id) && def.isList("missions." + id + ".waves")) {
                y.set("missions." + id + ".waves", def.getList("missions." + id + ".waves"));
            }
        }
        y.set("format", 2);
        try {
            y.save(f);
            getLogger().info("missions.yml: Standard-Missionen auf Bosse/Spezialgegner umgestellt.");
        } catch (java.io.IOException e) {
            getLogger().warning("missions.yml konnte nicht aktualisiert werden: " + e.getMessage());
        }
    }

    public YamlConfiguration yaml(String name) {
        return YamlConfiguration.loadConfiguration(new File(getDataFolder(), name));
    }

    public Catalog catalog() { return catalog; }
    public ProfileStore profiles() { return profiles; }
    public DungeonManager dungeon() { return dungeon; }
    public PackService pack() { return pack; }
    public de.dungeoncrawler.bedrock.Bedrock bedrock() { return bedrock; }
    public ShopManager shops() { return shops; }
    public MissionManager missions() { return missions; }
    public de.dungeoncrawler.arena.ArenaManager arena() { return arena; }
    public CombatListener combat() { return combat; }
    public de.dungeoncrawler.structure.StructureManager structures() { return structures; }
    public Abilities abilities() { return abilities; }
    public CustomMobs mobs() { return mobs; }
    public TonicManager tonics() { return tonics; }
    public de.dungeoncrawler.loot.WeaponDrops drops() { return drops; }
    public de.dungeoncrawler.gift.GiftManager gifts() { return gifts; }
    public de.dungeoncrawler.ability.Totem totem() { return totem; }
    public de.dungeoncrawler.quest.QuestManager quests() { return quests; }
}
