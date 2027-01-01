package de.dungeoncrawler.arena;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Arena-Punkte aller Spieler in arena-rangliste.yml. Bewusst getrennt von den Spielerprofilen, damit die Rangliste
 * auch Spieler zeigt, die gerade offline sind, ohne alle Profile zu laden.
 */
public final class ArenaScores {
    public static final class Entry {
        public final UUID id;
        public String name;
        public int score, wins, losses;

        Entry(UUID id, String name) {
            this.id = id;
            this.name = name;
        }

        public int fights() {
            return wins + losses;
        }
    }

    private final JavaPlugin plugin;
    private final File file;
    private final Map<UUID, Entry> entries = new HashMap<>();

    public ArenaScores(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "arena-rangliste.yml");
        ConfigurationSection sec = YamlConfiguration.loadConfiguration(file).getConfigurationSection("players");
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            try {
                Entry e = new Entry(UUID.fromString(key), sec.getString(key + ".name", "?"));
                e.score = Math.max(0, sec.getInt(key + ".score"));
                e.wins = sec.getInt(key + ".wins");
                e.losses = sec.getInt(key + ".losses");
                entries.put(e.id, e);
            } catch (IllegalArgumentException ex) {
                plugin.getLogger().warning("arena-rangliste.yml: ungültiger Eintrag '" + key + "'");
            }
        }
    }

    public int score(UUID id) {
        Entry e = entries.get(id);
        return e == null ? 0 : e.score;
    }

    /** Eintrag eines Spielers; ohne bisherigen Kampf ein leerer, der noch nicht in der Rangliste steht. */
    public Entry get(UUID id, String name) {
        Entry e = entries.get(id);
        return e == null ? new Entry(id, name) : e;
    }

    public void record(UUID winner, String winnerName, int points, UUID loser, String loserName) {
        Entry w = entries.computeIfAbsent(winner, id -> new Entry(id, winnerName));
        w.name = winnerName;
        w.score += points;
        w.wins++;
        Entry l = entries.computeIfAbsent(loser, id -> new Entry(id, loserName));
        l.name = loserName;
        l.losses++;
        save();
    }

    /** Rangliste: höchster Score zuerst, bei Gleichstand mehr Siege. */
    public List<Entry> ranking() {
        List<Entry> out = new ArrayList<>(entries.values());
        out.sort(Comparator.comparingInt((Entry e) -> e.score).thenComparingInt(e -> e.wins).reversed()
                .thenComparing(e -> e.name));
        return out;
    }

    /** Platz in der Rangliste (ab 1) oder 0, wenn der Spieler noch nicht gekämpft hat. */
    public int rank(UUID id) {
        List<Entry> list = ranking();
        for (int i = 0; i < list.size(); i++) if (list.get(i).id.equals(id)) return i + 1;
        return 0;
    }

    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        y.options().setHeader(List.of("Punkte der PvP-Arena (wird vom Plugin geschrieben)."));
        for (Entry e : ranking()) {
            String base = "players." + e.id;
            y.set(base + ".name", e.name);
            y.set(base + ".score", e.score);
            y.set(base + ".wins", e.wins);
            y.set(base + ".losses", e.losses);
        }
        try {
            y.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("arena-rangliste.yml konnte nicht gespeichert werden: " + ex.getMessage());
        }
    }
}
